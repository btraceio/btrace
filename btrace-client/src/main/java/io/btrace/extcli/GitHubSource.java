/*
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.btrace.extcli;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extension zips attached to GitHub releases: {@code gh:<owner>/<repo>@<tag>[/<asset>]}.
 *
 * <p>Uses the GitHub REST API: the release by tag for the asset and its published {@code digest}
 * (or a {@code SHA256SUMS} asset), and the repository's attestations for the asset's SHA-256. Only
 * SLSA build provenance attestations whose statement names that digest are returned; checking their
 * signatures is the job of an {@link AttestationCheck}. Public repositories need no token; {@code
 * GITHUB_TOKEN} or {@code GH_TOKEN} is sent to the API, never to download hosts, when set.
 */
final class GitHubSource {
  static final String API = "https://api.github.com";
  static final String BTRACE_REPO = "btraceio/btrace";
  static final String BTRACE_WORKFLOW = ".github/workflows/release.yml";
  static final String ISSUER = "https://token.actions.githubusercontent.com";
  static final String SLSA_PROVENANCE = "https://slsa.dev/provenance/v1";

  private static final Pattern TARGET =
      Pattern.compile("gh:([A-Za-z0-9-]+)/([A-Za-z0-9._-]+)@([^/\\s]+)(?:/([^/\\s]+))?");

  /** A parsed {@code gh:} target. */
  static final class Target {
    final String owner;
    final String repo;
    final String tag;

    /**
     * An asset name ending in {@code .zip}, an extension id (which selects {@code
     * <id>-<version>-extension.zip}), or {@code null} to take the release's only {@code
     * *-extension.zip}.
     */
    final String asset;

    Target(String owner, String repo, String tag, String asset) {
      this.owner = owner;
      this.repo = repo;
      this.tag = tag;
      this.asset = asset;
    }

    String repository() {
      return owner + "/" + repo;
    }

    /** The extension id the target names, or {@code null} when it names none. */
    String extensionId() {
      return asset != null && !asset.endsWith(".zip") ? asset : null;
    }

    /** Whether release asset {@code name} is what this target asks for. */
    boolean selects(String name) {
      String suffix = "-extension.zip";
      if (name == null) {
        return false;
      }
      if (asset == null) {
        return name.endsWith(suffix);
      }
      if (asset.endsWith(".zip")) {
        return asset.equals(name);
      }
      if (!name.startsWith(asset + "-") || !name.endsWith(suffix)) {
        return false;
      }
      // btrace-llm must not select btrace-llm-trace-<version>-extension.zip
      String version = name.substring(asset.length() + 1, name.length() - suffix.length());
      return !version.isEmpty() && Character.isDigit(version.charAt(0));
    }

    static Target parse(String target) {
      Matcher m = TARGET.matcher(target);
      if (!m.matches() || m.group(2).matches("\\.+") || m.group(3).matches("\\.+")) {
        throw new IllegalArgumentException(
            "Invalid GitHub target '" + target + "'. Expected gh:<owner>/<repo>@<tag>[/<asset>]");
      }
      return new Target(m.group(1), m.group(2), m.group(3), m.group(4));
    }
  }

  /** The chosen release asset. */
  static final class Asset {
    final String name;
    final String url;

    /** Lower-case hex SHA-256 published with the release, or {@code null} if none was found. */
    final String sha256;

    /** Where {@link #sha256} came from. */
    final String digestSource;

    Asset(String name, String url, String sha256, String digestSource) {
      this.name = name;
      this.url = url;
      this.sha256 = sha256;
      this.digestSource = digestSource;
    }
  }

  /** Checks attestation bundles for an artifact; see {@link Installer}. */
  interface AttestationCheck {
    /** Short name for messages and {@code .btracex-source}. */
    String name();

    /**
     * @param zip the downloaded artifact
     * @param sha256 its lower-case hex SHA-256
     * @param bundles provenance bundles (JSON) from the API naming that digest
     * @param target the release the artifact came from
     * @param identityRegex what the signing certificate's SAN must match in full
     * @throws Exception when no bundle verifies
     */
    void check(Path zip, String sha256, List<String> bundles, Target target, String identityRegex)
        throws Exception;
  }

  private final Fetcher fetcher;
  private final String api;
  private final String token;

  GitHubSource(Fetcher fetcher, String api, String token) {
    this.fetcher = fetcher;
    this.api = api;
    this.token = token;
  }

  static GitHubSource fromEnvironment(Fetcher fetcher) {
    String token = System.getenv("GITHUB_TOKEN");
    if (token == null || token.isEmpty()) {
      token = System.getenv("GH_TOKEN");
    }
    return new GitHubSource(fetcher, API, token == null || token.isEmpty() ? null : token);
  }

  String releaseUrl(Target t) {
    return api + "/repos/" + t.repository() + "/releases/tags/" + encode(t.tag);
  }

  /**
   * What the signing certificate's SAN must match for a release of {@code t}.
   *
   * <p>For BTrace's own repository, its release workflow run from {@code main} or a {@code
   * release/X.Y._} branch: releases are dispatched from those, so the certificate names the branch,
   * not the tag. For any other repository, any workflow of that repository, run from a branch or a
   * tag. The attestation's subject is the zip's SHA-256, which is what ties it to this download;
   * the tag only selects the release. Anchored, since both verifiers search rather than match.
   *
   * <p>GitHub finds a repository whatever the case of its name, but the certificate carries the
   * name as GitHub spells it, so the owner and repository match in any case. BTrace's own is
   * spelled as it is on GitHub.
   */
  static String identityRegex(Target t) {
    if (t.repository().equalsIgnoreCase(BTRACE_REPO)) {
      return "^"
          + quote("https://github.com/" + BTRACE_REPO + "/")
          + quote(BTRACE_WORKFLOW)
          + "@refs/heads/(main|release/[0-9]+\\.[0-9]+\\._)$";
    }
    return "^"
        + quote("https://github.com/")
        + "(?i:"
        + quote(t.repository())
        + ")/\\.github/workflows/[^/@]+@refs/(heads|tags)/[^@]+$";
  }

  /**
   * Escapes every ASCII punctuation character with a backslash, which both Java and Go (RE2, used
   * by {@code gh}) read as that literal character, and stays readable in messages.
   */
  static String quote(String s) {
    StringBuilder sb = new StringBuilder(s.length() + 8);
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c < 128
          && !Character.isLetterOrDigit(c)
          && c != '/'
          && c != '-'
          && c != '_'
          && c != '@'
          && c != ':') {
        sb.append('\\');
      }
      sb.append(c);
    }
    return sb.toString();
  }

  Asset findAsset(Target t) throws IOException {
    String body = fetcher.text(releaseUrl(t), apiHeaders());
    if (body == null) {
      throw new IOException("No release " + t.tag + " in " + t.repository());
    }
    Map<String, Object> release = Json.object(Json.parse(body), "release");
    List<Map<String, Object>> assets = new ArrayList<>();
    for (Object a : Json.array(release.get("assets"), "release assets")) {
      assets.add(Json.object(a, "release asset"));
    }
    Map<String, Object> chosen = null;
    List<String> zips = new ArrayList<>();
    for (Map<String, Object> a : assets) {
      String name = Json.string(a, "name");
      if (t.selects(name)) {
        zips.add(name);
        chosen = a;
      }
    }
    if (zips.isEmpty()) {
      throw new IOException(
          t.asset != null
              ? "Release " + t.tag + " of " + t.repository() + " has no asset for " + t.asset
              : "Release " + t.tag + " of " + t.repository() + " has no *-extension.zip asset");
    }
    if (zips.size() > 1) {
      StringBuilder sb =
          new StringBuilder("Release ")
              .append(t.tag)
              .append(" of ")
              .append(t.repository())
              .append(" has several extension zips; name one as gh:")
              .append(t.repository())
              .append('@')
              .append(t.tag)
              .append("/<asset>:");
      for (String z : zips) {
        sb.append("\n  ").append(z);
      }
      throw new IOException(sb.toString());
    }
    String name = Json.string(chosen, "name");
    String url = Json.string(chosen, "browser_download_url");
    String digest = Json.string(chosen, "digest");
    if (digest != null && digest.startsWith("sha256:")) {
      return new Asset(name, url, digest.substring(7).toLowerCase(), "the release asset digest");
    }
    for (Map<String, Object> a : assets) {
      if ("SHA256SUMS".equals(Json.string(a, "name"))) {
        String sums = fetcher.text(Json.string(a, "browser_download_url"), null);
        String sha = sums != null ? sumFor(sums, name) : null;
        if (sha != null) {
          return new Asset(name, url, sha, "the release's SHA256SUMS");
        }
      }
    }
    return new Asset(name, url, null, null);
  }

  private static String sumFor(String sums, String name) {
    for (String line : sums.split("\n")) {
      String[] parts = line.trim().split("\\s+");
      if (parts.length == 2 && (parts[1].equals(name) || parts[1].equals("*" + name))) {
        return parts[0].toLowerCase();
      }
    }
    return null;
  }

  Path download(Asset a) throws IOException {
    return fetcher.download(a.url, null);
  }

  /** The SLSA provenance bundles of {@code t}'s repository whose statement names {@code sha256}. */
  List<String> provenanceBundles(Target t, String sha256) throws IOException {
    String url =
        api
            + "/repos/"
            + t.repository()
            + "/attestations/sha256:"
            + sha256
            + "?predicate_type=provenance";
    String body = fetcher.text(url, apiHeaders());
    List<String> out = new ArrayList<>();
    if (body == null) {
      return out;
    }
    for (Object o :
        Json.array(Json.object(Json.parse(body), "attestations").get("attestations"), "list")) {
      Map<String, Object> att = Json.object(o, "attestation");
      String bundle;
      Object inline = att.get("bundle");
      if (inline instanceof Map) {
        bundle = ExtensionReport.toJson(inline);
      } else {
        String bundleUrl = Json.string(att, "bundle_url");
        if (bundleUrl == null) {
          continue;
        }
        Path f = fetcher.download(bundleUrl, null);
        byte[] raw = Files.readAllBytes(f);
        Files.deleteIfExists(f);
        byte[] json = raw.length > 0 && raw[0] == '{' ? raw : Snappy.decompress(raw);
        bundle = new String(json, StandardCharsets.UTF_8);
      }
      if (isProvenanceFor(bundle, sha256)) {
        out.add(bundle);
      }
    }
    return out;
  }

  /** Whether the bundle's in-toto statement is SLSA provenance with {@code sha256} as a subject. */
  static boolean isProvenanceFor(String bundleJson, String sha256) {
    try {
      Map<String, Object> b = Json.object(Json.parse(bundleJson), "bundle");
      Object env = b.get("dsseEnvelope");
      if (!(env instanceof Map)) {
        return false;
      }
      String payload = Json.string(Json.object(env, "envelope"), "payload");
      Map<String, Object> stmt =
          Json.object(
              Json.parse(new String(Base64.getDecoder().decode(payload), StandardCharsets.UTF_8)),
              "statement");
      if (!SLSA_PROVENANCE.equals(Json.string(stmt, "predicateType"))) {
        return false;
      }
      for (Object s : Json.array(stmt.get("subject"), "subject")) {
        Object d = Json.object(s, "subject").get("digest");
        if (d instanceof Map
            && sha256.equalsIgnoreCase(Json.string(Json.object(d, "d"), "sha256"))) {
          return true;
        }
      }
      return false;
    } catch (IllegalArgumentException e) { // swallow: a bundle that does not parse is not one
      return false;
    }
  }

  private Map<String, String> apiHeaders() {
    Map<String, String> h = new LinkedHashMap<>();
    h.put("Accept", "application/vnd.github+json");
    h.put("X-GitHub-Api-Version", "2022-11-28");
    if (token != null) {
      h.put("Authorization", "Bearer " + token);
    }
    return h;
  }

  private static String encode(String s) {
    try {
      return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
    } catch (UnsupportedEncodingException e) {
      throw new IllegalStateException(e);
    }
  }
}
