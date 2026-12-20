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
package io.btrace.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.btrace.core.BTraceRuntime;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.invoke.MethodHandle;
import java.util.ArrayList;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class CallerClassTest {
  @Test
  void skipsRuntimeMachineryAndBTraceFrames() {
    Class<?>[] frames = {
      ExtensionContextImpl.class,
      BTraceRuntimeImplBase.class,
      Assertions.class,
      MethodHandle.class,
      BTraceRuntime.class,
      ArrayList.class,
      Thread.class
    };
    assertEquals(ArrayList.class, BTraceRuntimeImplBase.pickCaller(frames));
  }

  @Test
  void skipsTheAskingExtensionsOwnFrames() throws Exception {
    ClassLoader extension = new IsolatedLoader();
    Class<?>[] frames = {
      ExtensionContextImpl.class,
      extension.loadClass("callerclass.FakeExtension"),
      extension.loadClass("callerclass.FakeExtensionHelper"),
      Thread.class
    };
    assertEquals(Thread.class, BTraceRuntimeImplBase.pickCaller(frames));
  }

  @Test
  void nullWithoutATracedFrame() {
    assertNull(BTraceRuntimeImplBase.pickCaller(new Class<?>[] {ExtensionContextImpl.class}));
    assertNull(
        BTraceRuntimeImplBase.pickCaller(
            new Class<?>[] {ExtensionContextImpl.class, Assertions.class, BTraceRuntime.class}));
    assertNull(BTraceRuntimeImplBase.pickCaller(new Class<?>[0]));
  }

  /** Defines the callerclass test classes itself, as an extension class loader would. */
  private static final class IsolatedLoader extends ClassLoader {
    IsolatedLoader() {
      super(null);
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
      String resource = name.replace('.', '/') + ".class";
      try (InputStream in = CallerClassTest.class.getClassLoader().getResourceAsStream(resource)) {
        if (in == null) {
          throw new ClassNotFoundException(name);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        for (int n; (n = in.read(buf)) > 0; ) {
          out.write(buf, 0, n);
        }
        byte[] bytes = out.toByteArray();
        return defineClass(name, bytes, 0, bytes.length);
      } catch (IOException e) {
        throw new ClassNotFoundException(name, e);
      }
    }
  }
}
