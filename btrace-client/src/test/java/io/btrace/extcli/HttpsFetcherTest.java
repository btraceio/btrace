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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyStore;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Talks to an https server on the loopback interface, with a certificate {@code keytool} makes for
 * 127.0.0.1 and that only these tests trust.
 */
class HttpsFetcherTest {
  private static final char[] PASSWORD = "changeit".toCharArray();
  private static final byte[] PAYLOAD = "not really a zip".getBytes(StandardCharsets.UTF_8);

  @TempDir static Path keys;

  private static HttpsServer server;
  private static SSLSocketFactory savedFactory;
  private static String base;
  private static String plainBase;
  private static final Map<String, String> seenUserAgent = new ConcurrentHashMap<>();
  private static final Map<String, String> seenToken = new ConcurrentHashMap<>();

  @TempDir Path tempDir;

  private final HttpsFetcher fetcher = new HttpsFetcher();

  @BeforeAll
  static void startServer() throws Exception {
    String exe = File.separatorChar == '\\' ? "keytool.exe" : "keytool";
    Path keytool = Paths.get(System.getProperty("java.home"), "bin", exe);
    assumeTrue(Files.isRegularFile(keytool), "no keytool in " + keytool.getParent());
    Path ks = keys.resolve("server.p12");
    Process p =
        new ProcessBuilder(
                keytool.toString(),
                "-genkeypair",
                "-alias",
                "server",
                "-keyalg",
                "RSA",
                "-keysize",
                "2048",
                "-validity",
                "2",
                "-dname",
                "CN=localhost",
                "-ext",
                "SAN=ip:127.0.0.1",
                "-storetype",
                "PKCS12",
                "-keystore",
                ks.toString(),
                "-storepass",
                new String(PASSWORD),
                "-keypass",
                new String(PASSWORD))
            .redirectErrorStream(true)
            .start();
    p.getOutputStream().close();
    String output =
        new String(HttpsFetcher.readLimited(p.getInputStream(), 1 << 20), StandardCharsets.UTF_8);
    assumeTrue(p.waitFor(60, TimeUnit.SECONDS) && p.exitValue() == 0, "keytool: " + output);

    KeyStore serverKeys = KeyStore.getInstance("PKCS12");
    try (InputStream in = Files.newInputStream(ks)) {
      serverKeys.load(in, PASSWORD);
    }
    KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
    kmf.init(serverKeys, PASSWORD);
    SSLContext serverCtx = SSLContext.getInstance("TLS");
    serverCtx.init(kmf.getKeyManagers(), null, null);

    KeyStore trusted = KeyStore.getInstance("PKCS12");
    trusted.load(null, null);
    trusted.setCertificateEntry("server", serverKeys.getCertificate("server"));
    TrustManagerFactory tmf =
        TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
    tmf.init(trusted);
    SSLContext clientCtx = SSLContext.getInstance("TLS");
    clientCtx.init(null, tmf.getTrustManagers(), null);

    server = HttpsServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
    server.setHttpsConfigurator(new HttpsConfigurator(serverCtx));
    int port = server.getAddress().getPort();
    base = "https://127.0.0.1:" + port;
    plainBase = "http://127.0.0.1:" + port;
    server.createContext("/file", ex -> respond(ex, 200, PAYLOAD));
    server.createContext("/text", ex -> respond(ex, 200, "hello".getBytes(StandardCharsets.UTF_8)));
    server.createContext("/missing", ex -> respond(ex, 404, new byte[0]));
    server.createContext("/broken", ex -> respond(ex, 500, new byte[0]));
    server.createContext("/big", ex -> respond(ex, 200, new byte[(4 << 20) + 1]));
    server.createContext("/to-https", ex -> redirect(ex, base + "/text"));
    server.createContext("/to-http", ex -> redirect(ex, plainBase + "/text"));
    server.start();

    savedFactory = HttpsURLConnection.getDefaultSSLSocketFactory();
    HttpsURLConnection.setDefaultSSLSocketFactory(clientCtx.getSocketFactory());
  }

  @AfterAll
  static void stopServer() {
    if (server != null) {
      server.stop(0);
      HttpsURLConnection.setDefaultSSLSocketFactory(savedFactory);
    }
  }

  private static void respond(HttpExchange ex, int code, byte[] body) throws IOException {
    String path = ex.getRequestURI().getPath();
    String agent = ex.getRequestHeaders().getFirst("User-Agent");
    seenUserAgent.put(path, agent != null ? agent : "");
    String token = ex.getRequestHeaders().getFirst("Authorization");
    if (token != null) {
      seenToken.put(path, token);
    }
    ex.sendResponseHeaders(code, body.length == 0 ? -1 : body.length);
    if (body.length > 0) {
      try (OutputStream os = ex.getResponseBody()) {
        os.write(body);
      }
    }
    ex.close();
  }

  private static void redirect(HttpExchange ex, String location) throws IOException {
    ex.getResponseHeaders().set("Location", location);
    ex.sendResponseHeaders(302, -1);
    ex.close();
  }

  @Test
  void downloadsIntoATemporaryFileWithTheGivenHeaders() throws Exception {
    Path p =
        fetcher.download(base + "/file", Collections.singletonMap("Authorization", "Bearer t0k"));
    try {
      assertArrayEquals(PAYLOAD, Files.readAllBytes(p));
      assertEquals("btracex", seenUserAgent.get("/file"));
      assertEquals("Bearer t0k", seenToken.get("/file"));
    } finally {
      Files.deleteIfExists(p);
    }
  }

  @Test
  void downloadOfAMissingFileIsAnError() {
    IOException e =
        assertThrows(IOException.class, () -> fetcher.download(base + "/missing", null));
    assertEquals("HTTP 404 for " + base + "/missing", e.getMessage());
  }

  @Test
  void readsText() throws Exception {
    assertEquals("hello", fetcher.text(base + "/text", null));
  }

  @Test
  void missingTextIsNull() throws Exception {
    assertNull(fetcher.text(base + "/missing", Collections.emptyMap()));
  }

  @Test
  void otherStatusesAreErrors() {
    IOException e = assertThrows(IOException.class, () -> fetcher.text(base + "/broken", null));
    assertEquals("HTTP 500 for " + base + "/broken", e.getMessage());
  }

  @Test
  void textIsBounded() {
    IOException e = assertThrows(IOException.class, () -> fetcher.text(base + "/big", null));
    assertEquals("Response larger than " + (4 << 20) + " bytes", e.getMessage());
  }

  @Test
  void followsRedirectsWithinHttps() throws Exception {
    assertEquals("hello", fetcher.text(base + "/to-https", null));
  }

  @Test
  void neverFollowsARedirectToHttp() {
    IOException e = assertThrows(IOException.class, () -> fetcher.text(base + "/to-http", null));
    assertEquals("HTTP 302 for " + base + "/to-http", e.getMessage());
    IOException d =
        assertThrows(IOException.class, () -> fetcher.download(base + "/to-http", null));
    assertEquals("HTTP 302 for " + base + "/to-http", d.getMessage());
  }

  @Test
  void plainHttpIsRefusedBeforeConnecting() {
    for (String url : new String[] {plainBase + "/text", "HTTP://example.com/x", "ftp://x/y"}) {
      IOException e = assertThrows(IOException.class, () -> fetcher.text(url, null));
      assertEquals("Refusing " + url + ": btracex downloads over https only", e.getMessage());
      assertThrows(IOException.class, () -> fetcher.download(url, null));
    }
  }

  @Test
  void upperCaseHttpsIsHttps() throws Exception {
    HttpsFetcher.requireHttps("HTTPS://example.com/x");
  }

  @Test
  void readLimitedAcceptsExactlyTheLimit() throws Exception {
    byte[] data = new byte[20000];
    data[19999] = 7;
    assertArrayEquals(data, HttpsFetcher.readLimited(new ByteArrayInputStream(data), 20000));
    IOException e =
        assertThrows(
            IOException.class,
            () -> HttpsFetcher.readLimited(new ByteArrayInputStream(data), 19999));
    assertEquals("Response larger than 19999 bytes", e.getMessage());
  }

  @Test
  void downloadsAreCopiedUpToTheirLimitAndRefusedBeyondIt() throws Exception {
    byte[] data = new byte[100_000];
    Path ok = tempDir.resolve("ok.zip");
    HttpsFetcher.copyLimited(new ByteArrayInputStream(data), ok, 100_000, "ok");
    assertEquals(100_000, Files.size(ok));
    IOException e =
        assertThrows(
            IOException.class,
            () ->
                HttpsFetcher.copyLimited(
                    new ByteArrayInputStream(data), tempDir.resolve("big.zip"), 99_999, "big"));
    assertTrue(e.getMessage().startsWith("Refusing big: larger than"), e.getMessage());
    assertTrue(HttpsFetcher.MAX_DOWNLOAD >= 64L << 20, "room for the verifier bundle");
  }

  @Test
  void digestsAreLowerCaseHex() throws Exception {
    Path f = Files.write(tempDir.resolve("abc"), "abc".getBytes(StandardCharsets.UTF_8));
    assertEquals(
        "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
        HttpsFetcher.digest(f, "SHA-256"));
    assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", HttpsFetcher.digest(f, "SHA-1"));
  }

  @Test
  void unknownDigestIsAnIoException() throws Exception {
    Path f = Files.write(tempDir.resolve("abc"), new byte[] {1});
    IOException e = assertThrows(IOException.class, () -> HttpsFetcher.digest(f, "NO-SUCH-MD"));
    assertEquals("NO-SUCH-MD is not available", e.getMessage());
  }
}
