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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PrivilegedCallsTest {
  private static final List<String> CALLS = new ArrayList<>();

  static int add(int a, long b) {
    return (int) (a + b);
  }

  static void record(String s) {
    CALLS.add(s);
  }

  static String fail(String s) throws IOException {
    throw new IOException(s);
  }

  static Object none() {
    throw new IllegalStateException("x");
  }

  private static MethodHandle find(String name, MethodType type) throws Exception {
    return MethodHandles.lookup().findStatic(PrivilegedCallsTest.class, name, type);
  }

  @Test
  void keepsTheTypeArgumentsAndResult() throws Throwable {
    MethodHandle mh =
        PrivilegedCalls.wrap(find("add", MethodType.methodType(int.class, int.class, long.class)));
    assertEquals(MethodType.methodType(int.class, int.class, long.class), mh.type());
    assertEquals(5, (int) mh.invokeExact(2, 3L));
  }

  @Test
  void callsAVoidMethod() throws Throwable {
    MethodHandle mh =
        PrivilegedCalls.wrap(find("record", MethodType.methodType(void.class, String.class)));
    CALLS.clear();
    mh.invokeExact("a");
    assertEquals(1, CALLS.size());
    assertEquals("a", CALLS.get(0));
  }

  @Test
  void rethrowsTheTargetsExceptionsUnchanged() throws Exception {
    MethodHandle checked =
        PrivilegedCalls.wrap(find("fail", MethodType.methodType(String.class, String.class)));
    IOException io = assertThrows(IOException.class, () -> checked.invoke("boom"));
    assertEquals("boom", io.getMessage());
    MethodHandle unchecked =
        PrivilegedCalls.wrap(find("none", MethodType.methodType(Object.class)));
    IllegalStateException ise = assertThrows(IllegalStateException.class, () -> unchecked.invoke());
    assertSame(IllegalStateException.class, ise.getClass());
  }
}
