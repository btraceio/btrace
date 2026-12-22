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
package io.btrace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.btrace.core.extensions.ExtensionValue;
import io.btrace.core.extensions.SafeValues;
import io.btrace.extension.impl.ExtensionClassLoader;
import java.lang.reflect.Constructor;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Acceptance test for the clean-room {@code DslStrings} (internal/cleanroom/dsl). */
class DslStringsTest {
  enum Colour {
    RED {
      @Override
      public String toString() {
        throw new AssertionError("application code must not run");
      }
    }
  }

  static final class AppObject {
    @Override
    public String toString() {
      throw new AssertionError("application code must not run");
    }
  }

  /** Stands in for a handle an extension service returns. */
  static final class ExtensionHandle implements ExtensionValue {
    @Override
    public String toString() {
      return "handle";
    }
  }

  static final class ThrowsNpe {
    @Override
    public String toString() {
      throw new NullPointerException();
    }
  }

  static final class ThrowsIse {
    @Override
    public String toString() {
      throw new IllegalStateException();
    }
  }

  @Test
  void nullAndStrings() {
    assertEquals("null", DslStrings.str((Object) null));
    assertEquals("abc", DslStrings.str((Object) "abc"));
  }

  @Test
  void jdkObjectsDescribeThemselves() {
    assertEquals("42", DslStrings.str(Integer.valueOf(42)));
    assertEquals("[a, b]", DslStrings.str(new ArrayList<>(Arrays.asList("a", "b"))));
  }

  /** A JDK list calls its elements' toString; str lists them itself, by identity. */
  @Test
  void applicationElementsOfAJdkListGiveTheirIdentity() {
    ThrowsIse e = new ThrowsIse();
    assertEquals(
        "[" + DslStrings.identityStr(e) + "]", DslStrings.str(Collections.singletonList(e)));
  }

  /** A JDK wrapper passes every call to the application's collection, so it is not read. */
  @Test
  void jdkWrappersGiveTheirIdentity() {
    List<ThrowsNpe> wrapped = Collections.unmodifiableList(new ArrayList<>());
    assertEquals(DslStrings.identityStr(wrapped), DslStrings.str(wrapped));
  }

  @Test
  void nestedArraysAreListedToo() {
    assertEquals(
        "[[1, 2], [a]]", DslStrings.str(new Object[] {new int[] {1, 2}, new String[] {"a"}}));
  }

  @Test
  void enumsGiveTheirNameWithoutRunningTheirCode() {
    assertEquals("RED", DslStrings.str(Colour.RED));
  }

  @Test
  void applicationObjectsGiveTheirIdentity() {
    AppObject o = new AppObject();
    assertEquals(
        AppObject.class.getName() + "@" + Integer.toHexString(System.identityHashCode(o)),
        DslStrings.str(o));
  }

  /**
   * Old probes printed {@code str(field(...))}; the handle that replaced the field prints too, when
   * an extension's class loader loaded it. An application class can implement {@link
   * ExtensionValue} as well, and is printed by identity.
   */
  @Test
  void extensionValuesDescribeThemselves() throws Exception {
    ExtensionHandle app = new ExtensionHandle();
    assertEquals(SafeValues.identityStr(app), DslStrings.str(app));

    String name = ExtensionHandle.class.getName();
    ClassLoader test = getClass().getClassLoader();
    // hides the handle class from the extension loader's parent, so the extension loader defines it
    ClassLoader parent =
        new ClassLoader(test) {
          @Override
          protected Class<?> loadClass(String n, boolean resolve) throws ClassNotFoundException {
            if (n.equals(name)) {
              throw new ClassNotFoundException(n);
            }
            return super.loadClass(n, resolve);
          }
        };
    URL classes = ExtensionHandle.class.getProtectionDomain().getCodeSource().getLocation();
    try (ExtensionClassLoader ext =
        new ExtensionClassLoader("test-ext", "1.0", new URL[] {classes}, parent)) {
      Class<?> c = Class.forName(name, true, ext);
      assertSame(ext, c.getClassLoader());
      Constructor<?> ctor = c.getDeclaredConstructor();
      ctor.setAccessible(true);
      assertEquals("handle", DslStrings.str(ctor.newInstance()));
    }
  }

  @Test
  void arraysAreListedElementByElement() {
    assertEquals("null", DslStrings.str((Object[]) null));
    assertEquals("[]", DslStrings.str(new Object[0]));
    assertEquals("[1, a, null]", DslStrings.str(new Object[] {1, "a", null}));
    assertEquals("[RED]", DslStrings.str(new Object[] {Colour.RED}));
  }

  @Test
  void identityStrOfNullAndArrays() {
    assertEquals("null", DslStrings.identityStr(null));
    String[] a = new String[0];
    assertEquals(
        "[Ljava.lang.String;@" + Integer.toHexString(System.identityHashCode(a)),
        DslStrings.identityStr(a));
  }

  static final class HashesBadly {
    @Override
    public boolean equals(Object o) {
      throw new AssertionError("application code must not run");
    }

    @Override
    public int hashCode() {
      throw new AssertionError("application code must not run");
    }
  }

  /** printf's %s and %h call toString and hashCode: only safe arguments reach String.format. */
  @Test
  void formatArgumentsRunNoApplicationCode() {
    AppObject app = new AppObject();
    HashesBadly badHash = new HashesBadly();
    Object[] args =
        DslStrings.formatArgs(new Object[] {app, Colour.RED, 42, "text", null, badHash});
    String text = String.format("%s %s %d %s %s %h", args);
    assertEquals(
        SafeValues.identityStr(app)
            + " RED 42 text null "
            + Integer.toHexString(SafeValues.identityStr(badHash).hashCode()),
        text);
    assertEquals(null, DslStrings.formatArgs(null));
  }
}
