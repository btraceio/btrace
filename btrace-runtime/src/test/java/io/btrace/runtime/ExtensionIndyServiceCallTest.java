/*
 * Copyright (c) 2008, 2024, Jaroslav Bachorik <j.bachorik@btrace.io>.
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
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.btrace.extension.ExtensionBridge;
import java.lang.invoke.CallSite;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Linkage of direct service calls, which replace perf counter and {@code @Property} calls. */
class ExtensionIndyServiceCallTest {
  /** The service interface a probe calls. */
  public interface Counters {
    void put(long value, String name);

    long get(String name);
  }

  /** Its implementation, as the extension's isolated loader would hand it back. */
  public static class CountersImpl implements Counters {
    private final Map<String, Long> values = new HashMap<>();

    public CountersImpl() {}

    @Override
    public void put(long value, String name) {
      values.put(name, value);
    }

    @Override
    public long get(String name) {
      return values.getOrDefault(name, -1L);
    }
  }

  /** Stand-in for the probe class: service instances are cached per caller. */
  static final class Probe {
    static MethodHandles.Lookup lookup() {
      return MethodHandles.lookup();
    }
  }

  private ExtensionBridge previousBridge;

  @BeforeEach
  void installBridge() {
    previousBridge = ExtensionIndy.bridge;
    ExtensionIndy.bridge =
        name -> name.equals(Counters.class.getName()) ? CountersImpl.class : null;
  }

  @AfterEach
  void restoreBridge() {
    ExtensionIndy.bridge = previousBridge;
  }

  private static MethodHandle link(String method, MethodType type, int drop) throws Exception {
    CallSite cs =
        ExtensionIndy.bootstrapServiceCall(
            Probe.lookup(), method, type, Counters.class.getName(), drop);
    return cs.dynamicInvoker();
  }

  @Test
  void callsTheServiceWithLongArgument() throws Throwable {
    MethodHandle put = link("put", MethodType.methodType(void.class, long.class, String.class), 0);
    MethodHandle get = link("get", MethodType.methodType(long.class, String.class), 0);

    put.invoke(Long.MAX_VALUE, "c");

    assertEquals(Long.MAX_VALUE, (long) get.invoke("c"));
  }

  @Test
  void dropsTheLeadingRuntimeReceiver() throws Throwable {
    // a 2.x persisted probe calls the runtime object, which stays on the stack below the arguments
    MethodHandle put =
        link("put", MethodType.methodType(void.class, Object.class, long.class, String.class), 1);
    MethodHandle get =
        link("get", MethodType.methodType(long.class, Object.class, String.class), 1);

    put.invoke(new Object(), 7L, "c");

    assertEquals(7L, (long) get.invoke((Object) null, "c"));
  }

  @Test
  void missingServiceFailsToLink() {
    assertThrows(
        ClassNotFoundException.class,
        () ->
            ExtensionIndy.bootstrapServiceCall(
                Probe.lookup(),
                "get",
                MethodType.methodType(long.class, String.class),
                "x.Missing",
                0));
  }
}
