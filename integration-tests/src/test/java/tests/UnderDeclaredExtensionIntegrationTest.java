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
package tests;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Enumeration;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tests.harness.Completion;

/**
 * An extension packaged with a manifest that declares fewer privileged permissions than its code
 * uses, attached to a real target through the real client.
 *
 * <p>The extension is the plugin-built {@code btrace-ext-test}, whose implementation needs {@code
 * CLASSLOADER}, re-packaged here with an empty {@code BTrace-Extension-Permissions}. The agent used
 * to read only that attribute, so the re-packaged extension linked under the default policy as if
 * it were unprivileged.
 */
public class UnderDeclaredExtensionIntegrationTest extends RuntimeTest {
  private static final String EXTENSION = "btrace-ext-test";
  private static final String PERMISSIONS = "BTrace-Extension-Permissions";

  @TempDir Path work;

  @BeforeAll
  public static void setup() throws Exception {
    classSetup();
  }

  @BeforeEach
  @Override
  public void reset() {
    super.reset();
    try (ServerSocket ss = new ServerSocket(0)) {
      btracePort = ss.getLocalPort();
    } catch (IOException e) {
      throw new RuntimeException("Failed to find a free port", e);
    }
  }

  @Test
  public void underDeclaredExtensionIsNotLinkedByDefault() throws Exception {
    stageUnderDeclaredExtension();
    // No allowPrivileged and no allowExtensions: only an unprivileged extension may link.
    permissionsOverride = policy("allowPrivileged=false\n");

    testDynamic(
        "resources.Main",
        "btrace/ExternalTypeAdapterExplicitTest.java",
        Completion.untilEitherContains("was not deployed"),
        new ResultValidator() {
          @Override
          public void validate(String stdout, String stderr, int retcode, String jfrFile) {
            String all = stdout + stderr;
            assertTrue(
                all.contains(EXTENSION + ": Blocked privileged extension."),
                "the refusal must reach the client:\n" + all);
            assertTrue(
                all.contains("uses privileged permissions not declared by the extension")
                    && all.contains("CLASSLOADER"),
                "the client must be told which permissions the code uses undeclared:\n" + all);
            assertFalse(
                all.contains("explicit-tag="), "an under-declared extension linked:\n" + all);
          }
        });
  }

  @Test
  public void underDeclaredExtensionAllowedByPolicyLinksWithAWarning() throws Exception {
    stageUnderDeclaredExtension();
    permissionsOverride = policy("allowExtensions=" + EXTENSION + "\n");

    testDynamic(
        "resources.Main",
        "btrace/ExternalTypeAdapterExplicitTest.java",
        Completion.untilContains("explicit-tag=ext-data-explicit-ok"),
        new ResultValidator() {
          @Override
          public void validate(String stdout, String stderr, int retcode, String jfrFile) {
            String all = stdout + stderr;
            assertTrue(
                stdout.contains("explicit-tag=ext-data-explicit-ok"),
                "the operator allowed the extension, so it must link:\n" + all);
            assertTrue(
                all.contains("[BTRACE WARN] extension " + EXTENSION + ":")
                    && all.contains("uses privileged permissions not declared by the extension"),
                "the mismatch must still be reported to the client:\n" + all);
          }
        });
  }

  private String policy(String content) throws IOException {
    Path policy = work.resolve("permissions.properties");
    Files.write(policy, content.getBytes(StandardCharsets.UTF_8));
    return policy.toString();
  }

  /**
   * Copies the staged client home, so that neither the client nor the agent can see the original
   * extension, and empties the permission declaration of the copy.
   */
  private void stageUnderDeclaredExtension() throws IOException {
    Path stagedLibs =
        Paths.get(System.getProperty("btrace.externalType.client.libs")).toAbsolutePath();
    Path stagedExtension =
        Paths.get(System.getProperty("btrace.externalType.extensions"))
            .toAbsolutePath()
            .resolve(EXTENSION);
    assertTrue(Files.isRegularFile(stagedLibs.resolve("btrace.jar")), "no staged engine");
    assertTrue(Files.isDirectory(stagedExtension), "no staged extension");

    Path libs = Files.createDirectories(work.resolve("home/libs"));
    Path extension = Files.createDirectories(work.resolve("home/extensions").resolve(EXTENSION));
    Files.copy(stagedLibs.resolve("btrace.jar"), libs.resolve("btrace.jar"));
    Path apiJar = null;
    try (DirectoryStream<Path> files = Files.newDirectoryStream(stagedExtension)) {
      for (Path file : files) {
        if (!Files.isRegularFile(file)) {
          continue;
        }
        Path copy = extension.resolve(file.getFileName().toString());
        Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
        if (copy.getFileName().toString().endsWith("-api.jar")) {
          apiJar = copy;
        }
      }
    }
    assertNotNull(apiJar, "staged extension has no API jar: " + stagedExtension);
    clearDeclaredPermissions(apiJar);

    try (Stream<Path> implJars = Files.list(extension)) {
      assertTrue(
          implJars.anyMatch(f -> f.getFileName().toString().endsWith("-impl.jar")),
          "staged extension has no implementation jar: " + stagedExtension);
    }
    targetExtensionPath = extension.getParent().toString();
    clientBtraceLibs = libs.toString();
    attachDelayMs = 500;
  }

  private static void clearDeclaredPermissions(Path apiJar) throws IOException {
    Path rewritten = apiJar.resolveSibling(apiJar.getFileName() + ".tmp");
    try (JarFile in = new JarFile(apiJar.toFile())) {
      Manifest manifest = new Manifest(in.getManifest());
      String declared = manifest.getMainAttributes().getValue(PERMISSIONS);
      // Otherwise emptying the declaration changes nothing and both tests prove nothing.
      assertTrue(
          declared != null && declared.contains("CLASSLOADER"),
          "the plugin-built extension is expected to declare CLASSLOADER, got: " + declared);
      manifest.getMainAttributes().putValue(PERMISSIONS, "");
      try (OutputStream out = Files.newOutputStream(rewritten);
          JarOutputStream jarOut = new JarOutputStream(out, manifest)) {
        Enumeration<JarEntry> entries = in.entries();
        byte[] buffer = new byte[8192];
        while (entries.hasMoreElements()) {
          JarEntry entry = entries.nextElement();
          if (entry.getName().equalsIgnoreCase(JarFile.MANIFEST_NAME)) {
            continue;
          }
          jarOut.putNextEntry(new JarEntry(entry.getName()));
          try (InputStream data = in.getInputStream(entry)) {
            int read;
            while ((read = data.read(buffer)) != -1) {
              jarOut.write(buffer, 0, read);
            }
          }
          jarOut.closeEntry();
        }
      }
    }
    Files.move(rewritten, apiJar, StandardCopyOption.REPLACE_EXISTING);
  }
}
