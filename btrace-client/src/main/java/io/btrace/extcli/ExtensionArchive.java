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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * An extension zip as {@code btracex install} reads it, before anything is written to the
 * extensions directory.
 *
 * <p>Opening it checks the entries: every name must stay inside the directory it is extracted to,
 * and there must be exactly one {@code *-api.jar} and one {@code *-impl.jar}, both at the top
 * level, where the agent looks for them. Any other entry whose name ends in either suffix, in any
 * case or directory, is refused, because the agent's file matching may ignore case. The extension's
 * id, version and license come from the api jar's manifest ({@code BTrace-Extension-*}), never from
 * the file name. The manifest must carry both the id and the version: without either, the agent
 * reads the id from {@code META-INF/btrace-extension.properties} instead, which could name another
 * extension. The manifest is read through {@link JarFile}, as the agent reads it. License texts are
 * the zip's top-level {@code LICENSE*} and {@code NOTICE*} files, or else those under {@code
 * META-INF/} in the api jar.
 */
final class ExtensionArchive {
  /** An extension id is used as a directory name, so it is limited to these characters. */
  private static final Pattern ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

  private static final long MAX_TEXT = 1 << 20;

  /** The most an extension zip may unpack to, all entries together. */
  static final long MAX_EXTRACTED = 1L << 30;

  final Path zip;
  final String id;
  final String version;

  /** The declared SPDX expression, or {@code null} when the manifest has none. */
  final String license;

  /** License and notice texts by file name, in the order found. */
  final Map<String, String> licenseTexts;

  private final List<String> entries;

  private ExtensionArchive(
      Path zip,
      String id,
      String version,
      String license,
      Map<String, String> licenseTexts,
      List<String> entries) {
    this.zip = zip;
    this.id = id;
    this.version = version;
    this.license = license;
    this.licenseTexts = licenseTexts;
    this.entries = entries;
  }

  static ExtensionArchive open(Path zip) throws IOException {
    List<String> names = new ArrayList<>();
    String api = null;
    String impl = null;
    Map<String, String> texts = new LinkedHashMap<>();
    try (ZipFile zf = new ZipFile(zip.toFile())) {
      Enumeration<? extends ZipEntry> en = zf.entries();
      while (en.hasMoreElements()) {
        ZipEntry e = en.nextElement();
        String name = e.getName();
        checkEntryName(name);
        if (e.isDirectory()) {
          continue;
        }
        names.add(name);
        String base = baseName(name);
        String lower = base.toLowerCase(Locale.ROOT);
        if (lower.endsWith("-api.jar")) {
          if (api != null) {
            throw new IOException("Invalid extension zip: more than one *-api.jar (" + name + ")");
          }
          checkTopLevelJar(name, base, "-api.jar");
          api = name;
        } else if (lower.endsWith("-impl.jar")) {
          if (impl != null) {
            throw new IOException("Invalid extension zip: more than one *-impl.jar (" + name + ")");
          }
          checkTopLevelJar(name, base, "-impl.jar");
          impl = name;
        } else if (name.indexOf('/') < 0 && isLicenseFile(base)) {
          texts.put(base, readText(zf, e));
        }
      }
      if (api == null || impl == null) {
        throw new IOException("Invalid extension zip: missing *-api.jar or *-impl.jar");
      }
      Attributes attrs;
      Path apiCopy = Files.createTempFile("btracex-api", ".jar");
      try {
        try (InputStream in = zf.getInputStream(zf.getEntry(api))) {
          copyAtMost(in, apiCopy, MAX_EXTRACTED, MAX_EXTRACTED);
        }
        try (JarFile jar = new JarFile(apiCopy.toFile())) {
          Manifest mf = jar.getManifest();
          attrs = mf != null ? mf.getMainAttributes() : new Attributes();
          if (texts.isEmpty()) {
            readJarLicenseTexts(jar, texts);
          }
        }
      } finally {
        Files.deleteIfExists(apiCopy);
      }
      String id = trimToNull(attrs.getValue("BTrace-Extension-Id"));
      if (id == null) {
        throw new IOException(
            "Invalid extension zip: " + api + " has no BTrace-Extension-Id in its manifest");
      }
      if (!ID.matcher(id).matches()) {
        throw new IOException("Invalid extension id in manifest: '" + id + "'");
      }
      String version = trimToNull(attrs.getValue("BTrace-Extension-Version"));
      if (version == null) {
        throw new IOException(
            "Invalid extension zip: " + api + " has no BTrace-Extension-Version in its manifest");
      }
      String implAttr = trimToNull(attrs.getValue("BTrace-Extension-Impl"));
      if (implAttr != null && !implAttr.equals(impl)) {
        throw new IOException(
            "Invalid extension zip: "
                + api
                + " names "
                + implAttr
                + " as its implementation, but the zip's *-impl.jar is "
                + impl);
      }
      return new ExtensionArchive(
          zip,
          id,
          version,
          trimToNull(attrs.getValue("BTrace-Extension-License")),
          Collections.unmodifiableMap(texts),
          Collections.unmodifiableList(names));
    }
  }

  /**
   * Extracts every entry under {@code dir}, which must be empty or absent. Entry names were checked
   * by {@link #open}; each destination is checked again after resolving.
   */
  void extractTo(Path dir) throws IOException {
    extractTo(dir, MAX_EXTRACTED);
  }

  void extractTo(Path dir, long maxBytes) throws IOException {
    Files.createDirectories(dir);
    Path root = dir.toAbsolutePath().normalize();
    long left = maxBytes;
    try (ZipFile zf = new ZipFile(zip.toFile())) {
      for (String name : entries) {
        Path dest = root.resolve(name).normalize();
        if (!dest.startsWith(root)) {
          throw new IOException("Zip entry escapes the extension directory: " + name);
        }
        if (dest.equals(root)) {
          throw new IOException("Zip entry names the extension directory itself: " + name);
        }
        Files.createDirectories(dest.getParent());
        try (InputStream in = zf.getInputStream(zf.getEntry(name))) {
          left -= copyAtMost(in, dest, left, maxBytes);
        }
      }
    }
  }

  /**
   * Copies {@code in} to {@code dest} and returns the byte count, refusing more than {@code max}.
   */
  private static long copyAtMost(InputStream in, Path dest, long max, long limit)
      throws IOException {
    try (OutputStream out = Files.newOutputStream(dest)) {
      byte[] buf = new byte[64 << 10];
      long total = 0;
      int n;
      while ((n = in.read(buf)) > 0) {
        total += n;
        if (total > max) {
          throw new IOException("Extension zip unpacks to more than " + (limit >> 20) + " MiB");
        }
        out.write(buf, 0, n);
      }
      return total;
    }
  }

  static void checkEntryName(String name) throws IOException {
    if (name.isEmpty()
        || name.startsWith("/")
        || name.indexOf('\\') >= 0
        || name.indexOf(':') >= 0
        || name.indexOf('\0') >= 0) {
      throw new IOException("Unsafe zip entry name: '" + name + "'");
    }
    for (String part : name.split("/")) {
      if (part.equals("..") || part.equals(".")) {
        throw new IOException("Unsafe zip entry name: '" + name + "'");
      }
    }
  }

  /**
   * The agent looks for {@code *-api.jar} and {@code *-impl.jar} only at the top of the extension
   * directory, so a jar anywhere else, or with the suffix in another case, would be one the
   * installer checked and the agent never reads, or the reverse.
   */
  private static void checkTopLevelJar(String name, String base, String suffix) throws IOException {
    if (name.indexOf('/') >= 0 || !base.endsWith(suffix)) {
      throw new IOException(
          "Invalid extension zip: "
              + name
              + " must be a top-level *"
              + suffix
              + ", with the suffix in lower case");
    }
  }

  private static void readJarLicenseTexts(JarFile jar, Map<String, String> texts)
      throws IOException {
    Enumeration<JarEntry> en = jar.entries();
    while (en.hasMoreElements()) {
      JarEntry e = en.nextElement();
      String name = e.getName();
      if (name.startsWith("META-INF/") && name.indexOf('/', "META-INF/".length()) < 0) {
        String base = baseName(name);
        if (isLicenseFile(base)) {
          try (InputStream in = jar.getInputStream(e)) {
            texts.put(base, readLimited(in));
          }
        }
      }
    }
  }

  private static boolean isLicenseFile(String base) {
    String upper = base.toUpperCase(Locale.ROOT);
    return upper.startsWith("LICENSE") || upper.startsWith("NOTICE") || upper.startsWith("COPYING");
  }

  private static String readText(ZipFile zf, ZipEntry e) throws IOException {
    try (InputStream in = zf.getInputStream(e)) {
      return readLimited(in);
    }
  }

  private static String readLimited(InputStream in) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[8192];
    int n;
    while ((n = in.read(buf)) > 0) {
      out.write(buf, 0, n);
      if (out.size() > MAX_TEXT) {
        throw new IOException("License text larger than 1 MiB in extension zip");
      }
    }
    return new String(out.toByteArray(), StandardCharsets.UTF_8);
  }

  private static String baseName(String name) {
    int i = name.lastIndexOf('/');
    return i < 0 ? name : name.substring(i + 1);
  }

  private static String trimToNull(String s) {
    if (s == null) {
      return null;
    }
    String t = s.trim();
    return t.isEmpty() ? null : t;
  }
}
