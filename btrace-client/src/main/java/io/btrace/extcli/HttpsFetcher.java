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

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.Map;

/** The real {@link Fetcher}: https only, redirects only to https, bounded text reads. */
final class HttpsFetcher implements Fetcher {
  private static final int MAX_TEXT = 4 << 20;

  /** The largest download: an extension zip or the verifier bundle (about 21 MiB). */
  static final long MAX_DOWNLOAD = 256L << 20;

  @Override
  public Path download(String url, Map<String, String> headers) throws IOException {
    HttpURLConnection conn = open(url, headers);
    try {
      int code = conn.getResponseCode();
      checkFinalUrl(url, conn);
      if (code != 200) {
        throw new IOException("HTTP " + code + " for " + url);
      }
      Path tmp = Files.createTempFile("btracex-download-", ".zip");
      tmp.toFile().deleteOnExit();
      try (InputStream in = new BufferedInputStream(conn.getInputStream())) {
        copyLimited(in, tmp, MAX_DOWNLOAD, url);
      } catch (IOException e) {
        Files.deleteIfExists(tmp);
        throw e;
      }
      return tmp;
    } finally {
      conn.disconnect();
    }
  }

  @Override
  public String text(String url, Map<String, String> headers) throws IOException {
    HttpURLConnection conn = open(url, headers);
    try {
      int code = conn.getResponseCode();
      checkFinalUrl(url, conn);
      if (code == 404) {
        return null;
      }
      if (code != 200) {
        throw new IOException("HTTP " + code + " for " + url);
      }
      try (InputStream in = conn.getInputStream()) {
        return new String(readLimited(in, MAX_TEXT), StandardCharsets.UTF_8);
      }
    } finally {
      conn.disconnect();
    }
  }

  /** Copies {@code in} to {@code dest}, refusing more than {@code max} bytes. */
  static void copyLimited(InputStream in, Path dest, long max, String what) throws IOException {
    try (OutputStream out = Files.newOutputStream(dest)) {
      byte[] buf = new byte[64 << 10];
      long total = 0;
      int n;
      while ((n = in.read(buf)) > 0) {
        total += n;
        if (total > max) {
          throw new IOException(
              "Refusing " + what + ": larger than " + (max >> 20) + " MiB; nothing was installed");
        }
        out.write(buf, 0, n);
      }
    }
  }

  static void requireHttps(String url) throws IOException {
    if (!url.toLowerCase(Locale.ROOT).startsWith("https://")) {
      throw new IOException("Refusing " + url + ": btracex downloads over https only");
    }
  }

  private static HttpURLConnection open(String url, Map<String, String> headers)
      throws IOException {
    requireHttps(url);
    HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
    conn.setConnectTimeout(10000);
    conn.setReadTimeout(30000);
    // HttpURLConnection never follows a redirect to another protocol, so https stays https
    conn.setInstanceFollowRedirects(true);
    conn.setRequestProperty("User-Agent", "btracex");
    if (headers != null) {
      for (Map.Entry<String, String> h : headers.entrySet()) {
        conn.setRequestProperty(h.getKey(), h.getValue());
      }
    }
    return conn;
  }

  private static void checkFinalUrl(String url, HttpURLConnection conn) throws IOException {
    URL last = conn.getURL();
    if (last != null && !"https".equalsIgnoreCase(last.getProtocol())) {
      throw new IOException("Refusing " + url + ": it redirected to " + last);
    }
  }

  static byte[] readLimited(InputStream in, int max) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[8192];
    int n;
    while ((n = in.read(buf)) > 0) {
      out.write(buf, 0, n);
      if (out.size() > max) {
        throw new IOException("Response larger than " + max + " bytes");
      }
    }
    return out.toByteArray();
  }

  /** Lower-case hex digest of a file, {@code algorithm} being "SHA-256" or "SHA-1". */
  static String digest(Path file, String algorithm) throws IOException {
    MessageDigest md;
    try {
      md = MessageDigest.getInstance(algorithm);
    } catch (NoSuchAlgorithmException e) {
      throw new IOException(algorithm + " is not available", e);
    }
    try (InputStream in = Files.newInputStream(file)) {
      byte[] buf = new byte[65536];
      int n;
      while ((n = in.read(buf)) > 0) {
        md.update(buf, 0, n);
      }
    }
    StringBuilder sb = new StringBuilder();
    for (byte b : md.digest()) {
      sb.append(String.format("%02x", b & 0xff));
    }
    return sb.toString();
  }
}
