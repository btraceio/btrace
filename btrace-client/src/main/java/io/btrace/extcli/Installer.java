/*
 * Copyright (c) 2008, 2024, Jaroslav Bachorik <j.bachorik@btrace.io>.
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

import java.io.Console;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * {@code btracex install}: fetches an extension zip, checks it, and puts it into the extensions
 * directory.
 *
 * <p>Sources and what is checked for each:
 *
 * <ul>
 *   <li>{@code gh:<owner>/<repo>@<tag>[/<asset or id>]}: the release's extension zip, which must
 *       match the digest GitHub publishes for it and carry a GitHub artifact attestation (SLSA
 *       build provenance) signed by a workflow of that repository ({@link
 *       GitHubSource#identityRegex}). The attestation is checked in process with the installed
 *       {@link VerifierBundle}, or else with the {@code gh} CLI; with neither, the install is
 *       refused. An extension installed from a GitHub repository is only replaced from the same
 *       repository, and an id starting with {@code btrace-} only from {@code gh:btraceio/btrace} or
 *       an {@code io.btrace} coordinate from Maven Central, unless {@code --replace-source} is
 *       given. An id that differs only in case from an installed one is refused.
 *   <li>{@code groupId:artifactId:version}: downloaded over https from each {@code --repo} in turn;
 *       the zip must match the {@code .sha256} (or else {@code .sha1}) file published next to it.
 *   <li>A local {@code .zip} or an https URL: nothing can be checked, so these need {@code
 *       --trust-unverified}. Plain http is refused.
 * </ul>
 *
 * <p>The extension's declared license is shown, and accepted as {@link LicenseGate} decides, before
 * anything is written. What was fetched, how it was checked and how the license was accepted is
 * recorded in the extension's {@link SourceRecord}.
 *
 * <p>The extension's id comes from its manifest. It must equal {@code --id} and, for a coordinate,
 * the artifactId. The zip is extracted into a staging directory beside the extensions directory and
 * moved into place only when complete, so a failed install leaves an installed version as it was.
 */
final class Installer {
  /** A groupId, artifactId or version: these become path segments of the repository URL. */
  private static final Pattern COORDINATE_PART = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._+-]*");

  static final String UNVERIFIED = "nothing (--trust-unverified)";
  static final String BTRACE_ID_PREFIX = "btrace-";
  static final String BTRACE_SOURCE = "gh:" + GitHubSource.BTRACE_REPO;
  static final String BTRACE_GROUP = "io.btrace";
  static final String MAVEN_CENTRAL = "https://repo1.maven.org/maven2";

  /** Command-line options of {@code btracex install}. */
  static final class Options {
    List<String> repos = Collections.singletonList(MAVEN_CENTRAL);
    String id;
    boolean dryRun;
    boolean trustUnverified;
    String acceptLicense;
    boolean replaceSource;
  }

  /** A downloaded or local zip, and what the request expects it to be. */
  static final class Fetched {
    final Path zip;
    final String expectedId;
    final String origin;

    /** What was checked, as recorded in {@code .btracex-source}. */
    final String verified;

    Fetched(Path zip, String expectedId, String origin, String verified) {
      this.zip = zip;
      this.expectedId = expectedId;
      this.origin = origin;
      this.verified = verified;
    }
  }

  private final Fetcher fetcher;
  private final Path extensionsRoot;
  private final PrintStream out;
  private final PrintStream err;
  private final LicenseGate.Prompt prompt;
  private GitHubSource github;
  private List<GitHubSource.AttestationCheck> checks;

  Installer(
      Fetcher fetcher,
      Path extensionsRoot,
      PrintStream out,
      PrintStream err,
      LicenseGate.Prompt prompt) {
    this.fetcher = fetcher;
    this.extensionsRoot = extensionsRoot;
    this.out = out;
    this.err = err;
    this.prompt = prompt;
  }

  /** Replaces the GitHub API client and the attestation checks, for tests. */
  Installer withGitHub(GitHubSource github, List<GitHubSource.AttestationCheck> checks) {
    this.github = github;
    this.checks = checks;
    return this;
  }

  static void install(String target, Options options) throws Exception {
    new Installer(new HttpsFetcher(), null, System.out, System.err, consolePrompt())
        .run(target, options);
  }

  /** A prompt on the console, or {@code null} when there is none (a pipe, a script, CI). */
  private static LicenseGate.Prompt consolePrompt() {
    Console console = System.console();
    if (console == null) {
      return null;
    }
    return question -> {
      String answer = console.readLine("%s", question);
      return answer != null && answer.trim().toLowerCase(Locale.ROOT).startsWith("y");
    };
  }

  void run(String target, Options o) throws Exception {
    Fetched fetched = fetch(target, o);
    if (fetched == null) {
      return; // dry run
    }
    ExtensionArchive archive = ExtensionArchive.open(fetched.zip);
    // every id the command names must be the one the zip declares: --id adds to the target's id
    for (String expected : new String[] {o.id, fetched.expectedId}) {
      if (expected != null && !expected.equals(archive.id)) {
        throw new IOException(
            "The zip from "
                + fetched.origin
                + " declares extension id '"
                + archive.id
                + "', not '"
                + expected
                + "'; nothing was installed");
      }
    }
    checkSource(archive.id, target, fetched.origin, o);
    String accepted = LicenseGate.check(archive, o.acceptLicense, prompt, out);
    Properties record = new Properties();
    record.setProperty(SourceRecord.ORIGIN, fetched.origin);
    record.setProperty(SourceRecord.SHA256, HttpsFetcher.digest(fetched.zip, "SHA-256"));
    record.setProperty(SourceRecord.VERIFIED, fetched.verified);
    record.setProperty(SourceRecord.LICENSE, archive.license);
    record.setProperty(SourceRecord.LICENSE_ACCEPTED, accepted);
    record.setProperty(SourceRecord.INSTALLED, Instant.now().toString());
    Path dir = place(archive, record);
    out.println(
        "Installed extension '"
            + archive.id
            + "'"
            + (archive.version != null ? " " + archive.version : "")
            + " into: "
            + dir);
    printReport(archive.id, dir);
  }

  private Fetched fetch(String target, Options o) throws IOException {
    String lower = target.toLowerCase(Locale.ROOT);
    if (lower.startsWith("http://")) {
      throw new IllegalArgumentException(
          "Refusing " + target + ": btracex downloads over https only");
    }
    if (lower.startsWith("gh:")) {
      return fetchGitHub(GitHubSource.Target.parse(target), o);
    }
    if (lower.startsWith("https://")) {
      if (o.dryRun) {
        out.println("[DRY-RUN] Would download: " + target + unverifiedNote(o));
        return null;
      }
      requireTrust(target, "a plain URL", o);
      return new Fetched(fetcher.download(target, null), null, target, UNVERIFIED);
    }
    if (target.endsWith(".zip") && Files.exists(Paths.get(target))) {
      if (o.dryRun) {
        out.println("[DRY-RUN] Would install zip: " + target + unverifiedNote(o));
        return null;
      }
      requireTrust(target, "a local zip", o);
      return new Fetched(
          Paths.get(target), null, Paths.get(target).toAbsolutePath().toString(), UNVERIFIED);
    }
    if (target.contains(":")) {
      return fetchCoordinate(target, o);
    }
    throw new IllegalArgumentException(
        "Unrecognised target: '"
            + target
            + "'. Expected gh:<owner>/<repo>@<tag>, groupId:artifactId:version, an https URL"
            + " or a .zip path.");
  }

  private Fetched fetchGitHub(GitHubSource.Target t, Options o) throws IOException {
    GitHubSource gh = github != null ? github : GitHubSource.fromEnvironment(fetcher);
    String identity = GitHubSource.identityRegex(t);
    if (o.dryRun) {
      out.println("[DRY-RUN] Would look up release " + t.tag + " of " + t.repository());
      out.println("  " + gh.releaseUrl(t));
      out.println("  attestation signer must match: " + identity);
      return null;
    }
    GitHubSource.Asset asset = gh.findAsset(t);
    String origin = "gh:" + t.repository() + "@" + t.tag + "/" + asset.name;
    out.println("Downloading " + asset.name + " from release " + t.tag + " of " + t.repository());
    Path zip = gh.download(asset);
    String sha256 = HttpsFetcher.digest(zip, "SHA-256");
    if (asset.sha256 != null) {
      if (!asset.sha256.equals(sha256)) {
        throw new IOException(
            "SHA-256 of "
                + asset.name
                + " is "
                + sha256
                + " but "
                + asset.digestSource
                + " is "
                + asset.sha256
                + "; nothing was installed");
      }
      out.println("Checked SHA-256 against " + asset.digestSource);
    }
    List<String> bundles = gh.provenanceBundles(t, sha256);
    if (bundles.isEmpty()) {
      return unattested(
          zip,
          t,
          asset,
          origin,
          t.repository() + " publishes no build provenance attestation for " + asset.name,
          o);
    }
    List<GitHubSource.AttestationCheck> usable =
        checks != null ? checks : AttestationChecks.available();
    if (usable.isEmpty()) {
      return unattested(
          zip,
          t,
          asset,
          origin,
          "No attestation verifier can run here. " + AttestationChecks.howToEnable() + ".",
          o);
    }
    GitHubSource.AttestationCheck check = usable.get(0);
    try {
      check.check(zip, sha256, bundles, t, identity);
    } catch (Exception e) {
      throw new IOException(
          "The attestation of "
              + asset.name
              + " does not verify ("
              + check.name()
              + "): "
              + e.getMessage()
              + "\nExpected a signer matching "
              + identity
              + "; nothing was installed",
          e);
    }
    out.println("Verified the build provenance attestation (" + check.name() + ")");
    return new Fetched(
        zip,
        t.extensionId(),
        origin,
        "GitHub attestation, " + check.name() + ", signer " + identity);
  }

  /**
   * A release asset without a usable attestation: refused unless trusted. Even trusted, the zip
   * must still declare the id the target named, and the warning and the record say what was
   * checked: the published SHA-256, or nothing when the release publishes none.
   */
  private Fetched unattested(
      Path zip,
      GitHubSource.Target t,
      GitHubSource.Asset asset,
      String origin,
      String why,
      Options o)
      throws IOException {
    if (!o.trustUnverified) {
      Files.deleteIfExists(zip);
      throw new IOException(why + " Pass --trust-unverified to install it anyway.");
    }
    if (asset.sha256 != null) {
      err.println(
          "Warning: "
              + why
              + " Installed with only the SHA-256 checked, against "
              + asset.digestSource
              + ".");
      return new Fetched(
          zip,
          t.extensionId(),
          origin,
          "SHA-256 against " + asset.digestSource + " only" + " (--trust-unverified)");
    }
    err.println(
        "Warning: "
            + why
            + " The release publishes no SHA-256 for "
            + asset.name
            + " either: installed with nothing checked.");
    return new Fetched(zip, t.extensionId(), origin, UNVERIFIED);
  }

  /**
   * Refuses to replace an extension installed from one GitHub repository with one from anywhere
   * else, unless {@code --replace-source} is given. Ids starting with {@code btrace-}, in any case,
   * are BTrace's: unless a record says otherwise, they come only from {@code gh:btraceio/btrace} or
   * an {@code io.btrace} coordinate from Maven Central, so a zip from elsewhere cannot replace one
   * shipped with BTrace. An id that differs only in case from an installed one is refused even with
   * {@code --replace-source}: on a case-insensitive file system it would replace that extension's
   * directory under another id.
   */
  private void checkSource(String id, String target, String origin, Options o) throws IOException {
    Path root = extensionsRoot != null ? extensionsRoot : defaultExtensionsRoot();
    String installed = installedCaseVariant(root, id);
    if (installed != null) {
      throw new IOException(
          "Extension id '"
              + id
              + "' differs only in case from the installed '"
              + installed
              + "'; nothing was installed");
    }
    if (o.replaceSource) {
      return;
    }
    Properties existing = SourceRecord.read(root.resolve(id));
    String before =
        existing != null ? sourceRepository(existing.getProperty(SourceRecord.ORIGIN)) : null;
    String now = sourceRepository(origin);
    if (before == null && id.toLowerCase(Locale.ROOT).startsWith(BTRACE_ID_PREFIX)) {
      if (BTRACE_SOURCE.equals(now) || (target.startsWith(BTRACE_GROUP + ":") && onlyCentral(o))) {
        return;
      }
      throw new IOException(
          "Extension ids starting with '"
              + BTRACE_ID_PREFIX
              + "' are BTrace's, but '"
              + id
              + "' comes from "
              + origin
              + ". Install it from "
              + BTRACE_SOURCE
              + "@<tag>/"
              + id
              + " or "
              + BTRACE_GROUP
              + ":"
              + id
              + ":<version> from Maven Central, or pass --replace-source to take it from here;"
              + " nothing was installed");
    }
    if (before == null || before.equals(now)) {
      return;
    }
    throw new IOException(
        "Extension '"
            + id
            + "' was installed from "
            + before
            + "; this one comes from "
            + origin
            + ". Pass --replace-source to switch; nothing was installed");
  }

  /**
   * The name of an installed extension directory that equals {@code id} ignoring case but not
   * exactly, or {@code null}.
   */
  private static String installedCaseVariant(Path root, String id) throws IOException {
    if (!Files.isDirectory(root)) {
      return null;
    }
    try (DirectoryStream<Path> dirs = Files.newDirectoryStream(root, Files::isDirectory)) {
      for (Path d : dirs) {
        String name = d.getFileName().toString();
        if (name.equalsIgnoreCase(id) && !name.equals(id)) {
          return name;
        }
      }
    }
    return null;
  }

  /**
   * Whether every {@code --repo} is Maven Central, where the {@code io.btrace} group is BTrace's;
   * any other repository can publish under that group, and the checksum it serves proves nothing
   * about where the zip came from.
   */
  private static boolean onlyCentral(Options o) {
    for (String repo : o.repos) {
      String base = repo.endsWith("/") ? repo.substring(0, repo.length() - 1) : repo;
      if (!MAVEN_CENTRAL.equalsIgnoreCase(base)) {
        return false;
      }
    }
    return true;
  }

  /** {@code gh:owner/repo} for a GitHub origin, lower-cased; {@code null} for any other. */
  static String sourceRepository(String origin) {
    if (origin == null || !origin.startsWith("gh:")) {
      return null;
    }
    int at = origin.indexOf('@');
    return (at < 0 ? origin : origin.substring(0, at)).toLowerCase(Locale.ROOT);
  }

  private Fetched fetchCoordinate(String target, Options o) throws IOException {
    String[] parts = target.split(":");
    if (parts.length != 3) {
      throw new IllegalArgumentException("Invalid coordinate. Expected groupId:artifactId:version");
    }
    for (String part : parts) {
      if (!COORDINATE_PART.matcher(part).matches() || part.contains("..")) {
        throw new IllegalArgumentException(
            "Invalid coordinate part '"
                + part
                + "': use only letters, digits and . _ - + (no '..'), starting with a letter or"
                + " digit");
      }
    }
    String groupPath = parts[0].replace('.', '/');
    String artifactId = parts[1];
    String version = parts[2];
    List<String> candidates = new ArrayList<>();
    for (String repo : o.repos) {
      String base = repo.endsWith("/") ? repo.substring(0, repo.length() - 1) : repo;
      String dir = base + "/" + groupPath + "/" + artifactId + "/" + version + "/";
      candidates.add(dir + artifactId + "-" + version + "-extension.zip");
      candidates.add(dir + artifactId + "-" + version + ".zip");
    }
    if (o.dryRun) {
      out.println("[DRY-RUN] Candidate URLs (each checked against its .sha256 or .sha1):");
      for (String c : candidates) {
        out.println("  " + c);
      }
      return null;
    }
    List<String> failures = new ArrayList<>();
    for (String url : candidates) {
      Path zip;
      try {
        zip = fetcher.download(url, null);
      } catch (IOException e) {
        failures.add(url + ": " + e.getMessage());
        continue;
      }
      String verified = checkPublishedChecksum(url, zip, o);
      return new Fetched(zip, artifactId, url, verified);
    }
    StringBuilder msg = new StringBuilder("Could not download ").append(target).append(". Tried:");
    for (String f : failures) {
      msg.append("\n  ").append(f);
    }
    throw new IOException(msg.toString());
  }

  /** Compares the zip with the checksum file the repository publishes next to it. */
  private String checkPublishedChecksum(String url, Path zip, Options o) throws IOException {
    String[][] kinds = {{".sha256", "SHA-256"}, {".sha1", "SHA-1"}};
    for (String[] kind : kinds) {
      String published = fetcher.text(url + kind[0], null);
      if (published == null) {
        continue;
      }
      String expected = firstToken(published);
      String actual = HttpsFetcher.digest(zip, kind[1]);
      if (!actual.equalsIgnoreCase(expected)) {
        throw new IOException(
            kind[1]
                + " of "
                + url
                + " is "
                + actual
                + " but the repository publishes "
                + expected
                + "; nothing was installed");
      }
      out.println("Checked " + kind[1] + " against " + url + kind[0]);
      return kind[1] + " published by the repository";
    }
    if (!o.trustUnverified) {
      throw new IOException(
          "The repository publishes no .sha256 or .sha1 for "
              + url
              + ", so the download cannot be checked. Pass --trust-unverified to install it"
              + " anyway.");
    }
    err.println("Warning: no checksum published for " + url + "; installed unverified");
    return UNVERIFIED;
  }

  private static String firstToken(String s) {
    String t = s.trim();
    int sp = t.indexOf(' ');
    return sp < 0 ? t : t.substring(0, sp);
  }

  private static void requireTrust(String target, String what, Options o) {
    if (!o.trustUnverified) {
      throw new IllegalArgumentException(
          target
              + " is "
              + what
              + ": btracex cannot check where it came from or that it is intact. Pass"
              + " --trust-unverified to install it anyway, or install from a Maven coordinate.");
    }
  }

  private static String unverifiedNote(Options o) {
    return o.trustUnverified ? " (unverified)" : " (needs --trust-unverified)";
  }

  /** Extracts into a staging directory and swaps it with any installed version. */
  private Path place(ExtensionArchive archive, Properties record) throws IOException {
    Path root =
        (extensionsRoot != null ? extensionsRoot : defaultExtensionsRoot())
            .toAbsolutePath()
            .normalize();
    Files.createDirectories(root);
    // The id is checked against ExtensionArchive's id pattern; this guard keeps the one path built
    // from it inside the extensions directory whatever that pattern allows.
    Path target = root.resolve(archive.id).normalize();
    if (!target.startsWith(root)) {
      throw new IOException("Extension id '" + archive.id + "' escapes " + root);
    }
    if (target.equals(root)) {
      throw new IOException("Extension id '" + archive.id + "' names " + root + " itself");
    }
    Path work = root.resolveSibling(".btracex-work");
    Files.createDirectories(work);
    Path staging = Files.createTempDirectory(work, "new-");
    Path old = null;
    try {
      archive.extractTo(staging);
      SourceRecord.write(staging, record);
      if (Files.exists(target)) {
        old = work.resolve("old-" + Long.toHexString(System.nanoTime()));
        Files.move(target, old);
      }
      try {
        Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException e) {
        Files.move(staging, target);
      }
    } catch (IOException | RuntimeException e) {
      if (old != null && !Files.exists(target)) {
        Files.move(old, target);
        old = null;
      }
      throw e;
    } finally {
      deleteTree(staging);
      if (old != null) {
        deleteTree(old);
      }
    }
    return target;
  }

  private void printReport(String id, Path dir) {
    ExtensionReport rep;
    try {
      rep = ExtensionInspector.inspect(dir);
    } catch (IOException | RuntimeException e) {
      err.println("Note: could not inspect the installed extension: " + e);
      return;
    }
    out.println(rep);
    out.println();
    out.println("Hint: To enable/disable this extension for implementations, edit your policy:");
    out.println("  btracex policy edit --home");
    out.println("Or set explicitly:");
    out.println(
        "  btracex policy set --allowExtensions "
            + id
            + " --policy-file ~/.btrace/permissions.properties");
    if (rep.privileged) {
      out.println();
      out.println(
          "Note: This extension requires privileged permissions. You can allow all privileged"
              + " extensions with:");
      out.println(
          "  btracex policy set --allowPrivileged true --policy-file"
              + " ~/.btrace/permissions.properties");
    }
  }

  static Path defaultExtensionsRoot() {
    String home = System.getenv("BTRACE_HOME");
    if (home != null && !home.isEmpty()) {
      return Paths.get(home, "extensions");
    }
    return Paths.get(System.getProperty("user.home"), ".btrace", "extensions");
  }

  static void deleteTree(Path dir) throws IOException {
    if (!Files.exists(dir)) {
      return;
    }
    Files.walkFileTree(
        dir,
        new SimpleFileVisitor<Path>() {
          @Override
          public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
              throws IOException {
            Files.delete(file);
            return FileVisitResult.CONTINUE;
          }

          @Override
          public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
            if (e != null) {
              throw e;
            }
            Files.delete(d);
            return FileVisitResult.CONTINUE;
          }
        });
  }
}
