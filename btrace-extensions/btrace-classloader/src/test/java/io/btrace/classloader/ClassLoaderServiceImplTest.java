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
package io.btrace.classloader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class ClassLoaderServiceImplTest {
  private final RecordingContext ctx = new RecordingContext();
  private final ClassLoaderServiceImpl loaders = service();

  private ClassLoaderServiceImpl service() {
    ClassLoaderServiceImpl service = new ClassLoaderServiceImpl();
    try {
      service.initialize(ctx);
    } catch (Exception e) {
      throw new AssertionError(e);
    }
    return service;
  }

  @Test
  void looksClassesUpInTheTracedClassesLoader() {
    ctx.caller = ClassLoaderServiceImplTest.class;
    assertSame(Helper.class, loaders.classForName(Helper.class.getName()));
    // a bootstrap class as the traced class: application classes are not visible
    ctx.caller = ArrayList.class;
    assertSame(String.class, loaders.classForName("java.lang.String"));
    assertThrows(
        IllegalArgumentException.class, () -> loaders.classForName(Helper.class.getName()));
    ctx.caller = null;
    assertSame(String.class, loaders.classForName("java.lang.String"));
  }

  @Test
  void looksClassesUpInAGivenLoaderWithoutInitialising() {
    Helper.initialised = false;
    Class<?> c =
        loaders.classForName(Helper.class.getName() + "$Lazy", Helper.class.getClassLoader());
    assertEquals("Lazy", c.getSimpleName());
    assertEquals(false, Helper.initialised);
  }

  @Test
  void missingClassesAndNullNamesAreIllegalArguments() {
    IllegalArgumentException e =
        assertThrows(
            IllegalArgumentException.class,
            () -> loaders.classForName("no.such.Type", getClass().getClassLoader()));
    assertTrue(e.getMessage().contains("no.such.Type"));
    assertTrue(e.getCause() instanceof ClassNotFoundException);
    assertThrows(IllegalArgumentException.class, () -> loaders.classForName(null, null));
  }

  @Test
  void loaders() {
    ClassLoader app = getClass().getClassLoader();
    assertSame(app, loaders.loader(getClass()));
    assertNull(loaders.loader(String.class));
    assertNull(loaders.loader(null));
    assertSame(app.getParent(), loaders.parentLoader(app));
    assertNull(loaders.parentLoader(null));
    assertSame(Thread.currentThread().getContextClassLoader(), loaders.contextClassLoader());
  }

  static final class Helper {
    static boolean initialised;

    static final class Lazy {
      static {
        Helper.initialised = true;
      }
    }
  }
}
