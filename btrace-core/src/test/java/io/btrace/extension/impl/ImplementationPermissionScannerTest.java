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
package io.btrace.extension.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.PermissionSet;
import io.btrace.extension.ImplementationPermissions;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Enumeration;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * The ways an implementation can be unreadable. Each must come back unverified, which the bridge
 * treats as privileged: a scan that quietly reported "nothing found" would let the code link.
 */
class ImplementationPermissionScannerTest {
  private static final String BASE = "META-INF/btrace-extensions/scanned";

  @TempDir Path tmp;

  @Test
  void jarWithAClassPathAttributeIsUnverified() throws IOException {
    Manifest manifest = new Manifest();
    manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
    manifest.getMainAttributes().put(Attributes.Name.CLASS_PATH, "lib/other.jar");
    Path jar = tmp.resolve("impl.jar");
    try (OutputStream out = Files.newOutputStream(jar);
        JarOutputStream jos = new JarOutputStream(out, manifest)) {
      jos.putNextEntry(new JarEntry("ext/Plain.class"));
      jos.write(classCalling("ext/Plain"));
      jos.closeEntry();
    }

    ImplementationPermissions result =
        ImplementationPermissionScanner.scanJar(jar, PermissionSet.empty());

    assertUnverified(result, "Class-Path");
  }

  @Test
  void jarThatCannotBeOpenedIsUnverified() throws IOException {
    Path missing = tmp.resolve("missing.jar");
    assertUnverified(
        ImplementationPermissionScanner.scanJar(missing, PermissionSet.empty()), "cannot read");

    Path notAJar = tmp.resolve("broken.jar");
    Files.write(notAJar, "not a zip file".getBytes(StandardCharsets.UTF_8));
    assertUnverified(
        ImplementationPermissionScanner.scanJar(notAJar, PermissionSet.empty()), "cannot read");
  }

  @Test
  void embeddedClassDataInADirectoryIsScanned() throws IOException {
    Path dir = embeddedDir();
    write(dir.resolve("ext/Impl.classdata"), classCalling("ext/Impl"));
    write(
        dir.resolve("ext/shaded/Dialer.classdata"),
        classCalling("ext/shaded/Dialer", "java/net/Socket"));

    try (URLClassLoader loader = loaderOver(tmp)) {
      ImplementationPermissions result =
          ImplementationPermissionScanner.scanEmbedded(BASE, loader, PermissionSet.empty());

      assertTrue(result.isVerified(), String.valueOf(result.failure()));
      assertEquals(PermissionSet.of(Permission.NETWORK), result.undeclared());
      assertNotNull(result.mismatch());
    }
  }

  @Test
  void embeddedExtensionCoveredByItsDeclarationHasNoMismatch() throws IOException {
    Path dir = embeddedDir();
    write(dir.resolve("ext/Impl.classdata"), classCalling("ext/Impl", "java/net/Socket"));

    try (URLClassLoader loader = loaderOver(tmp)) {
      ImplementationPermissions result =
          ImplementationPermissionScanner.scanEmbedded(
              BASE + "/", loader, PermissionSet.of(Permission.NETWORK));

      assertTrue(result.isVerified(), String.valueOf(result.failure()));
      assertTrue(result.undeclared().isEmpty());
      assertEquals(null, result.mismatch());
    }
  }

  @Test
  void embeddedExtensionWithoutResourcesIsUnverified() throws IOException {
    try (URLClassLoader loader = loaderOver(tmp)) {
      assertUnverified(
          ImplementationPermissionScanner.scanEmbedded(BASE, loader, PermissionSet.empty()),
          "no resources found");
    }
  }

  @Test
  void embeddedClassDataThatIsNotAClassIsUnverified() throws IOException {
    Path dir = embeddedDir();
    write(dir.resolve("ext/Impl.classdata"), "garbage".getBytes(StandardCharsets.UTF_8));

    try (URLClassLoader loader = loaderOver(tmp)) {
      assertUnverified(
          ImplementationPermissionScanner.scanEmbedded(BASE, loader, PermissionSet.empty()),
          "cannot parse");
    }
  }

  @Test
  void embeddedResourcesAtAnUnsupportedLocationAreUnverified() throws IOException {
    URL remote = new URL("http://extensions.invalid/" + BASE + "/extension.properties");
    ClassLoader loader =
        new ClassLoader(null) {
          @Override
          public Enumeration<URL> getResources(String name) {
            return Collections.enumeration(Collections.singletonList(remote));
          }
        };

    assertUnverified(
        ImplementationPermissionScanner.scanEmbedded(BASE, loader, PermissionSet.empty()),
        "unsupported resource location");
  }

  @Test
  void embeddedClassDataTheLoaderCannotOpenIsUnverified() throws IOException {
    Path dir = embeddedDir();
    write(dir.resolve("ext/Impl.classdata"), classCalling("ext/Impl"));
    URL descriptor = dir.resolve("extension.properties").toUri().toURL();
    // Lists the descriptor but serves no class data, like a loader whose view differs from the
    // location the entries were listed from.
    ClassLoader loader =
        new ClassLoader(null) {
          @Override
          public Enumeration<URL> getResources(String name) {
            return Collections.enumeration(Collections.singletonList(descriptor));
          }
        };

    assertUnverified(
        ImplementationPermissionScanner.scanEmbedded(BASE, loader, PermissionSet.empty()),
        "cannot open");
  }

  private static void assertUnverified(ImplementationPermissions result, String expectedFailure) {
    assertFalse(result.isVerified());
    assertTrue(result.failure().contains(expectedFailure), result.failure());
    assertTrue(result.mismatch().contains("could not be verified"), result.mismatch());
  }

  private Path embeddedDir() throws IOException {
    Path dir = tmp.resolve(BASE);
    write(dir.resolve("extension.properties"), "id=scanned\n".getBytes(StandardCharsets.UTF_8));
    return dir;
  }

  private static URLClassLoader loaderOver(Path root) throws IOException {
    return new URLClassLoader(new URL[] {root.toUri().toURL()}, null);
  }

  private static void write(Path file, byte[] content) throws IOException {
    Files.createDirectories(file.getParent());
    Files.write(file, content);
  }

  /** A class whose only method instantiates each of the given JDK types. */
  private static byte[] classCalling(String internalName, String... jdkTypes) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, internalName, null, "java/lang/Object", null);
    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "run", "()V", null, null);
    mv.visitCode();
    for (String type : jdkTypes) {
      mv.visitTypeInsn(Opcodes.NEW, type);
      mv.visitInsn(Opcodes.DUP);
      mv.visitMethodInsn(Opcodes.INVOKESPECIAL, type, "<init>", "()V", false);
      mv.visitInsn(Opcodes.POP);
    }
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }
}
