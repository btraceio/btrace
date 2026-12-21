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

/**
 * {@code btracex install}: fetches an extension zip, checks it, and puts it into the extensions
 * directory.
 *
 * <p>Sources and what is checked for each:
 *
 * <ul>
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
  static final String UNVERIFIED = "nothing (--trust-unverified)";

  /** Command-line options of {@code btracex install}. */
  static final class Options {
    List<String> repos = Collections.singletonList("https://repo1.maven.org/maven2");
    String id;
    boolean dryRun;
    boolean trustUnverified;
    String acceptLicense;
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
    String expected = o.id != null ? o.id : fetched.expectedId;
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
            + "'. Expected an https URL, .zip path, or groupId:artifactId:version coordinate.");
  }

  private Fetched fetchCoordinate(String target, Options o) throws IOException {
    String[] parts = target.split(":");
    if (parts.length != 3) {
      throw new IllegalArgumentException("Invalid coordinate. Expected groupId:artifactId:version");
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
    Path root = extensionsRoot != null ? extensionsRoot : defaultExtensionsRoot();
    Files.createDirectories(root);
    Path work = root.resolveSibling(".btracex-work");
    Files.createDirectories(work);
    Path staging = Files.createTempDirectory(work, archive.id + "-new-");
    Path target = root.resolve(archive.id);
    Path old = null;
    try {
      archive.extractTo(staging);
      SourceRecord.write(staging, record);
      if (Files.exists(target)) {
        old = work.resolve(archive.id + "-old-" + Long.toHexString(System.nanoTime()));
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
