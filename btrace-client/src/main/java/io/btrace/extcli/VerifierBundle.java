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

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The separately installed attestation verifier, {@code btrace-verify-<version>.zip}.
 *
 * <p>It needs Java 11 and about 23 MB of Sigstore libraries, so it is not in the distribution. The
 * client carries the SHA-256 of the zip built from the same sources ({@code verifier.properties},
 * generated at build time) and installs only a zip with exactly that hash, by default the one
 * attached to this version's GitHub release. On Java 8, or before it is installed, {@code btracex}
 * falls back to the {@code gh} CLI.
 */
final class VerifierBundle {
  static final String RELEASES = "https://github.com/btraceio/btrace/releases/download/";
  private static final String MARKER = ".btrace-verify.sha256";
  private static final String VERIFIER_CLASS = "io.btrace.verify.SigstoreVerifier";

  /** Verifies one Sigstore bundle for an artifact digest; see {@code SigstoreVerifier.verify}. */
  interface Check {
    void verify(byte[] sha256, String bundleJson, String identityRegex, String issuer)
        throws Exception;
  }

  /** The loaded verifier; closing it releases its jars. */
  static final class Loaded implements Check, Closeable {
    private final URLClassLoader loader;
    private final Method method;

    Loaded(URLClassLoader loader, Method method) {
      this.loader = loader;
      this.method = method;
    }

    @Override
    public void verify(byte[] sha256, String bundleJson, String identityRegex, String issuer)
        throws Exception {
      // Sigstore finds its trusted root file through the context class loader, which otherwise is
      // the launcher's and does not see the bundle's jars
      Thread thread = Thread.currentThread();
      ClassLoader previous = thread.getContextClassLoader();
      thread.setContextClassLoader(loader);
      try {
        method.invoke(null, sha256, bundleJson, identityRegex, issuer);
      } catch (InvocationTargetException e) {
        Throwable cause = e.getCause();
        throw cause instanceof Exception ? (Exception) cause : new Exception(cause);
      } finally {
        thread.setContextClassLoader(previous);
      }
    }

    @Override
    public void close() throws IOException {
      loader.close();
    }
  }

  final String asset;
  final String sha256;
  final String version;
  private final Path installDir;

  VerifierBundle(String asset, String sha256, String version, Path installDir) {
    this.asset = asset;
    this.sha256 = sha256;
    this.version = version;
    this.installDir = installDir;
  }

  /** The bundle this client was built with, installed under {@code ~/.btrace/verify/<version>}. */
  static VerifierBundle pinned() throws IOException {
    Properties p = new Properties();
    try (InputStream in = VerifierBundle.class.getResourceAsStream("verifier.properties")) {
      if (in == null) {
        throw new IOException("This btracex was built without a verifier pin");
      }
      p.load(in);
    }
    String version = p.getProperty("version");
    return new VerifierBundle(
        p.getProperty("asset"),
        p.getProperty("sha256"),
        version,
        Paths.get(System.getProperty("user.home"), ".btrace", "verify", version));
  }

  String defaultUrl() {
    return RELEASES + "v" + version + "/" + asset;
  }

  Path installDir() {
    return installDir;
  }

  /**
   * Installs the bundle from {@code from} (a local zip or an https URL; {@code null} for this
   * version's GitHub release), after checking its SHA-256 against the pin.
   */
  void install(String from, Fetcher fetcher, PrintStream out) throws IOException {
    String source = from != null ? from : defaultUrl();
    Path zip;
    if (source.toLowerCase(Locale.ROOT).startsWith("https://")
        || source.toLowerCase(Locale.ROOT).startsWith("http://")) {
      out.println("Downloading " + source);
      zip = fetcher.download(source, null);
    } else {
      zip = Paths.get(source);
      if (!Files.isRegularFile(zip)) {
        throw new IOException("No such file: " + source);
      }
    }
    String actual = HttpsFetcher.digest(zip, "SHA-256");
    if (!actual.equals(sha256)) {
      throw new IOException(
          "SHA-256 of "
              + source
              + " is "
              + actual
              + ", but this btracex expects "
              + sha256
              + " ("
              + asset
              + "); nothing was installed");
    }
    Path parent = installDir.getParent();
    Files.createDirectories(parent);
    Path staging = Files.createTempDirectory(parent, version + "-new-");
    try {
      extract(zip, staging);
      Files.write(staging.resolve(MARKER), sha256.getBytes(StandardCharsets.UTF_8));
      if (Files.exists(installDir)) {
        Installer.deleteTree(installDir);
      }
      try {
        Files.move(staging, installDir, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException e) {
        Files.move(staging, installDir);
      }
    } finally {
      Installer.deleteTree(staging);
    }
    out.println("Installed the attestation verifier into " + installDir);
  }

  private static void extract(Path zip, Path dir) throws IOException {
    Path root = dir.toAbsolutePath().normalize();
    try (ZipFile zf = new ZipFile(zip.toFile())) {
      Enumeration<? extends ZipEntry> en = zf.entries();
      while (en.hasMoreElements()) {
        ZipEntry e = en.nextElement();
        ExtensionArchive.checkEntryName(e.getName());
        Path dest = root.resolve(e.getName()).normalize();
        if (!dest.startsWith(root)) {
          throw new IOException("Zip entry escapes the verifier directory: " + e.getName());
        }
        if (e.isDirectory()) {
          Files.createDirectories(dest);
          continue;
        }
        Files.createDirectories(dest.getParent());
        try (InputStream in = zf.getInputStream(e)) {
          Files.copy(in, dest, StandardCopyOption.REPLACE_EXISTING);
        }
      }
    }
  }

  /** Whether this bundle is installed: its directory carries the pinned hash. */
  boolean installed() throws IOException {
    Path marker = installDir.resolve(MARKER);
    return Files.isRegularFile(marker)
        && new String(Files.readAllBytes(marker), StandardCharsets.UTF_8).trim().equals(sha256);
  }

  /**
   * Loads the verifier.
   *
   * @return the check, or {@code null} on Java 8 or when the bundle is not installed
   */
  Loaded load() throws IOException {
    if (javaMajor() < 11 || !installed()) {
      return null;
    }
    List<URL> jars = new ArrayList<>();
    try (DirectoryStream<Path> s = Files.newDirectoryStream(installDir.resolve("lib"), "*.jar")) {
      for (Path p : s) {
        jars.add(p.toUri().toURL());
      }
    }
    URLClassLoader loader = new URLClassLoader(jars.toArray(new URL[0]), platformLoader());
    try {
      Method m =
          Class.forName(VERIFIER_CLASS, true, loader)
              .getMethod("verify", byte[].class, String.class, String.class, String.class);
      return new Loaded(loader, m);
    } catch (ReflectiveOperationException | LinkageError e) {
      loader.close();
      throw new IOException("The installed verifier in " + installDir + " cannot be loaded", e);
    }
  }

  /** The Java 9+ platform loader, so the verifier sees every JDK module but not BTrace. */
  private static ClassLoader platformLoader() throws IOException {
    try {
      return (ClassLoader) ClassLoader.class.getMethod("getPlatformClassLoader").invoke(null);
    } catch (ReflectiveOperationException e) {
      throw new IOException("No platform class loader on this Java", e);
    }
  }

  static int javaMajor() {
    String v = System.getProperty("java.specification.version", "1.8");
    if (v.startsWith("1.")) {
      v = v.substring(2);
    }
    int dot = v.indexOf('.');
    try {
      return Integer.parseInt(dot < 0 ? v : v.substring(0, dot));
    } catch (NumberFormatException e) { // swallow: an unparseable version is treated as Java 8
      return 8;
    }
  }
}
