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
package io.btrace.compiler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.JavaFileObject.Kind;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Reads a small masked JAR, built here, through {@link MaskedJavaFileManager}: which requests it
 * answers from the {@code .classdata} entries of the shared and compile sections, and which it
 * passes on to the wrapped file manager.
 */
class MaskedJavaFileManagerTest {

  private static final String SHARED = "META-INF/btrace/shared/";
  private static final String COMPILE = "META-INF/btrace/compile/";

  @TempDir Path dir;

  private StandardJavaFileManager standard;
  private MaskedJavaFileManager manager;

  @BeforeEach
  void setUp() throws IOException {
    Path jar = dir.resolve("masked.jar");
    try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
      put(out, SHARED + "a/b/Shared.classdata", "shared");
      put(out, SHARED + "a/b/c/Nested.classdata", "nested");
      put(out, SHARED + "a/bc/Sibling.classdata", "sibling");
      put(out, SHARED + "a/b/Other.txt", "not a class");
      put(out, COMPILE + "a/b/Stub.classdata", "stub");
      put(out, "a/b/Root.class", "root");
    }
    // a plain class path entry, so the wrapped manager has something of its own to find
    Path classes = dir.resolve("classes");
    Files.createDirectories(classes.resolve("a").resolve("b"));
    Files.write(classes.resolve("a").resolve("b").resolve("Plain.class"), new byte[] {1});

    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    standard = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8);
    standard.setLocation(StandardLocation.CLASS_PATH, Collections.singletonList(classes.toFile()));
    manager = new MaskedJavaFileManager(standard, jar.toFile());
  }

  @AfterEach
  void tearDown() throws IOException {
    // the JAR must be closed for the temporary directory to be deleted on Windows
    manager.close();
  }

  private static void put(JarOutputStream out, String name, String content) throws IOException {
    out.putNextEntry(new ZipEntry(name));
    out.write(content.getBytes(StandardCharsets.UTF_8));
    out.closeEntry();
  }

  private static String read(JavaFileObject file) throws IOException {
    ByteArrayOutputStream buf = new ByteArrayOutputStream();
    try (InputStream in = file.openInputStream()) {
      byte[] b = new byte[256];
      int n;
      while ((n = in.read(b)) != -1) {
        buf.write(b, 0, n);
      }
    }
    return buf.toString(StandardCharsets.UTF_8.name());
  }

  private Set<String> binaryNames(Iterable<JavaFileObject> files) {
    Set<String> names = new TreeSet<>();
    for (JavaFileObject f : files) {
      names.add(manager.inferBinaryName(StandardLocation.CLASS_PATH, f));
    }
    return names;
  }

  @Test
  void aClassInTheSharedSectionIsReadFromItsClassData() throws IOException {
    JavaFileObject f =
        manager.getJavaFileForInput(StandardLocation.CLASS_PATH, "a.b.Shared", Kind.CLASS);
    assertTrue(f instanceof ClassDataJavaFileObject, String.valueOf(f));
    assertEquals("shared", read(f));
    assertEquals(SHARED + "a/b/Shared.class", f.getName());
    assertEquals("a.b.Shared", manager.inferBinaryName(StandardLocation.CLASS_PATH, f));
  }

  @Test
  void aClassInTheCompileSectionIsReadFromItsClassData() throws IOException {
    JavaFileObject f =
        manager.getJavaFileForInput(StandardLocation.CLASS_PATH, "a.b.Stub", Kind.CLASS);
    assertTrue(f instanceof ClassDataJavaFileObject, String.valueOf(f));
    assertEquals("stub", read(f));
  }

  @Test
  void otherClassesAreLeftToTheWrappedManager() throws IOException {
    JavaFileObject plain =
        manager.getJavaFileForInput(StandardLocation.CLASS_PATH, "a.b.Plain", Kind.CLASS);
    assertTrue(plain != null && !(plain instanceof ClassDataJavaFileObject), String.valueOf(plain));
    assertTrue(plain.getName().endsWith("Plain.class"), plain.getName());
    // an ordinary .class entry of the masked JAR is not read by this manager
    assertNull(manager.getJavaFileForInput(StandardLocation.CLASS_PATH, "a.b.Root", Kind.CLASS));
    assertNull(manager.getJavaFileForInput(StandardLocation.CLASS_PATH, "a.b.None", Kind.CLASS));
  }

  @Test
  void sourceRequestsAreNotAnsweredFromClassData() throws IOException {
    assertNull(manager.getJavaFileForInput(StandardLocation.CLASS_PATH, "a.b.Shared", Kind.SOURCE));
  }

  @Test
  void listingAPackageAddsTheClassDataOfBothSectionsToTheWrappedList() throws IOException {
    Iterable<JavaFileObject> files =
        manager.list(StandardLocation.CLASS_PATH, "a.b", EnumSet.of(Kind.CLASS), false);
    assertEquals(
        new TreeSet<>(Arrays.asList("a.b.Plain", "a.b.Shared", "a.b.Stub")), binaryNames(files));
  }

  @Test
  void listingRecursivelyAddsTheSubpackages() throws IOException {
    Iterable<JavaFileObject> files =
        manager.list(StandardLocation.CLASS_PATH, "a.b", EnumSet.of(Kind.CLASS), true);
    assertEquals(
        new TreeSet<>(Arrays.asList("a.b.Plain", "a.b.Shared", "a.b.Stub", "a.b.c.Nested")),
        binaryNames(files));
  }

  @Test
  void aPackageWhoseNameExtendsTheRequestedOneIsNotListed() throws IOException {
    Iterable<JavaFileObject> files =
        manager.list(StandardLocation.CLASS_PATH, "a.bc", EnumSet.of(Kind.CLASS), false);
    assertEquals(Collections.singleton("a.bc.Sibling"), binaryNames(files));
  }

  @Test
  void listingWithoutClassFilesIsLeftToTheWrappedManager() throws IOException {
    Set<Kind> sources = EnumSet.of(Kind.SOURCE);
    Iterable<JavaFileObject> files =
        manager.list(StandardLocation.CLASS_PATH, "a.b", sources, true);
    assertTrue(binaryNames(files).isEmpty());
  }

  @Test
  void classDataCannotBeWritten() throws IOException {
    JavaFileObject f =
        manager.getJavaFileForInput(StandardLocation.CLASS_PATH, "a.b.Shared", Kind.CLASS);
    assertThrows(UnsupportedOperationException.class, () -> f.openOutputStream());
  }

  @Test
  void closingClosesTheJarAndTheWrappedManager() throws IOException {
    JavaFileObject f =
        manager.getJavaFileForInput(StandardLocation.CLASS_PATH, "a.b.Shared", Kind.CLASS);
    manager.close();
    assertThrows(IllegalStateException.class, () -> read(f));
  }

  @Test
  void aJarThatCannotBeOpenedIsAnIoException() throws IOException {
    File notAJar = dir.resolve("not-a.jar").toFile();
    try (OutputStream out = Files.newOutputStream(notAJar.toPath())) {
      out.write("not a zip".getBytes(StandardCharsets.UTF_8));
    }
    assertThrows(IOException.class, () -> new MaskedJavaFileManager(standard, notAJar));
  }
}
