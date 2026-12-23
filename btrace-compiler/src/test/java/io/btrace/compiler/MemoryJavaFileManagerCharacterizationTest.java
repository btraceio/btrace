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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.OutputStream;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.TreeSet;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Pins the behaviour and API of MemoryJavaFileManager. */
class MemoryJavaFileManagerCharacterizationTest {

  private static StandardJavaFileManager standard() {
    JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
    return javac.getStandardFileManager(null, null, null);
  }

  @Test
  void stringSourceExposesTheCode() throws Exception {
    JavaFileObject src = MemoryJavaFileManager.makeStringSource("Foo.java", "class Foo {}");
    assertEquals(JavaFileObject.Kind.SOURCE, src.getKind());
    assertEquals("class Foo {}", src.getCharContent(false).toString());
    assertEquals("class Foo {}", src.getCharContent(true).toString());
    try (BufferedReader r = new BufferedReader(src.openReader(false))) {
      assertEquals("class Foo {}", r.readLine());
    }
    assertEquals(URI.create("mfm:///Foo.java"), src.toUri());
    assertTrue(src.isNameCompatible("Foo", JavaFileObject.Kind.SOURCE));
  }

  @Test
  void toUriPrefersAnExistingFile(@TempDir Path dir) throws Exception {
    Path f = Files.createFile(dir.resolve("Probe.java"));
    assertEquals(f.toFile().toURI(), MemoryJavaFileManager.toURI(f.toString()));
    assertEquals(URI.create("mfm:///a/b/C.java"), MemoryJavaFileManager.toURI("a/b/C.java"));
    assertEquals(URI.create("mfm:///io.btrace.Foo"), MemoryJavaFileManager.toURI("io.btrace.Foo"));
    // a name that is not a valid URI path falls back to a fixed URI
    assertEquals(
        URI.create("mfm:///org/openjdk/btrace/script/java/java_source"),
        MemoryJavaFileManager.toURI("bad name with spaces"));
    assertEquals(
        URI.create("mfm:///org/openjdk/btrace/script/java/java_source"),
        MemoryJavaFileManager.toURI("x\\y"));
  }

  @Test
  void compilesIntoMemory() throws Exception {
    try (StandardJavaFileManager std = standard()) {
      MemoryJavaFileManager mfm = new MemoryJavaFileManager(std);
      JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
      StringWriter diag = new StringWriter();
      boolean ok =
          javac
              .getTask(
                  diag,
                  mfm,
                  null,
                  Arrays.asList("-proc:none"),
                  null,
                  Collections.singletonList(
                      MemoryJavaFileManager.makeStringSource(
                          "p/A.java", "package p; public class A { class In {} }")))
              .call();
      assertTrue(ok, diag.toString());
      Map<String, byte[]> classes = mfm.getClassBytes();
      assertEquals(new TreeSet<>(Arrays.asList("p.A", "p.A$In")), new TreeSet<>(classes.keySet()));
      byte[] a = classes.get("p.A");
      assertEquals(
          0xCAFEBABE,
          ((a[0] & 0xff) << 24) | ((a[1] & 0xff) << 16) | ((a[2] & 0xff) << 8) | (a[3] & 0xff));
      assertSame(classes, mfm.getClassBytes(), "the live map, not a copy");

      mfm.flush();
      assertEquals(2, mfm.getClassBytes().size(), "flush keeps the classes");
      mfm.close();
      assertTrue(mfm.getClassBytes().isEmpty(), "close starts a new, empty map");
      assertNotSame(classes, mfm.getClassBytes());
      assertEquals(2, classes.size(), "the old map is left as it was");
    }
  }

  @Test
  void classOutputIsStoredWhenTheStreamCloses() throws Exception {
    try (StandardJavaFileManager std = standard()) {
      MemoryJavaFileManager mfm = new MemoryJavaFileManager(std);
      JavaFileObject out =
          mfm.getJavaFileForOutput(
              StandardLocation.CLASS_OUTPUT, "x.Y", JavaFileObject.Kind.CLASS, null);
      assertEquals(JavaFileObject.Kind.CLASS, out.getKind());
      assertEquals(URI.create("mfm:///x.Y"), out.toUri());
      OutputStream os = out.openOutputStream();
      os.write(new byte[] {1, 2});
      os.write(3);
      assertTrue(mfm.getClassBytes().isEmpty(), "nothing stored before close");
      os.close();
      assertArrayEquals(new byte[] {1, 2, 3}, mfm.getClassBytes().get("x.Y"));

      OutputStream again = out.openOutputStream();
      again.write(7);
      again.close();
      assertArrayEquals(new byte[] {7}, mfm.getClassBytes().get("x.Y"), "a new stream replaces");
    }
  }

  @Test
  void nonClassOutputGoesToTheDelegate(@TempDir Path dir) throws Exception {
    try (StandardJavaFileManager std = standard()) {
      std.setLocation(StandardLocation.SOURCE_OUTPUT, Collections.singletonList(dir.toFile()));
      MemoryJavaFileManager mfm = new MemoryJavaFileManager(std);
      JavaFileObject src =
          mfm.getJavaFileForOutput(
              StandardLocation.SOURCE_OUTPUT, "g.Gen", JavaFileObject.Kind.SOURCE, null);
      assertNotNull(src);
      assertEquals("file", src.toUri().getScheme());
      assertTrue(src.toUri().getPath().endsWith("/g/Gen.java"), src.toUri().toString());
      assertTrue(mfm.getClassBytes().isEmpty());
    }
  }

  @Test
  void shape() throws Exception {
    assertTrue(Modifier.isFinal(MemoryJavaFileManager.class.getModifiers()));
    assertEquals(ForwardingJavaFileManager.class, MemoryJavaFileManager.class.getSuperclass());
    Method make =
        MemoryJavaFileManager.class.getDeclaredMethod(
            "makeStringSource", String.class, String.class);
    assertTrue(Modifier.isStatic(make.getModifiers()));
    assertTrue(!Modifier.isPublic(make.getModifiers()) && !Modifier.isPrivate(make.getModifiers()));
    Method uri = MemoryJavaFileManager.class.getDeclaredMethod("toURI", String.class);
    assertTrue(Modifier.isStatic(uri.getModifiers()));
    assertTrue(
        Modifier.isPublic(MemoryJavaFileManager.class.getMethod("getClassBytes").getModifiers()));
    TreeSet<String> pub = new TreeSet<>();
    for (Method m : MemoryJavaFileManager.class.getDeclaredMethods()) {
      if (Modifier.isPublic(m.getModifiers()) && !m.isSynthetic()) {
        pub.add(m.getName());
      }
    }
    assertEquals(
        new TreeSet<>(Arrays.asList("close", "flush", "getClassBytes", "getJavaFileForOutput")),
        pub);
  }
}
