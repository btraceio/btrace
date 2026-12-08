/*
 * Copyright (c) 2008, 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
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
package io.btrace.instr;

import io.btrace.core.SharedSettings;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;

/**
 * Compares {@link AsmInstrumentationBackend} with the ClassFile API backend on identical input: the
 * same class bytes, the same compiled probe and the same class loader. One invocation is one full
 * {@code instrument()} call (parse, match, transform, stack map handling, serialization), which is
 * what the agent pays for each class it is offered. Run with the {@code gc} profiler for the bytes
 * allocated per call ({@code gc.alloc.rate.norm}).
 *
 * <p>The ClassFile API backend is normally used only for class files newer than the ASM ceiling.
 * Here both backends receive the same class files, which both can process, so their costs compare
 * directly.
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
public class InstrumentationBackendBenchmark {
  private static final String TARGET_CLASS = "io/btrace/instr/bench/BenchTarget.class";

  @Param({"asm", "classfile"})
  public String backend;

  /**
   * {@code <target>:<probe>}. {@code BenchTarget} is a small application class with probes aimed at
   * one of its methods (or every line); the JDK classes are large and get no-match or every-method
   * probes.
   */
  @Param({
    "BenchTarget:Entry",
    "BenchTarget:ReturnDuration",
    "BenchTarget:Call",
    "BenchTarget:FieldGet",
    "BenchTarget:AllLines",
    "HashMap:NoMatch",
    "HashMap:AllEntry",
    "HashMap:AllReturnDuration",
    "HashMap:AllCalls",
    "ConcurrentHashMap:NoMatch",
    "ConcurrentHashMap:AllEntry",
    "ConcurrentHashMap:AllReturnDuration",
    "ConcurrentHashMap:AllCalls"
  })
  public String scenario;

  private InstrumentationBackend instrumentation;
  private ClassLoader loader;
  private byte[] classBytes;
  private Collection<BTraceProbe> probes;

  @Setup
  public void setup() throws Exception {
    // Probe class names and ClassInfo's bootstrap checks come from the installed runtime
    Method install =
        Class.forName("io.btrace.runtime.BTraceRuntimeAccessImpl").getDeclaredMethod("install");
    install.setAccessible(true);
    install.invoke(null);
    SharedSettings.GLOBAL.setTrusted(true);

    loader = InstrumentationBackendBenchmark.class.getClassLoader();
    instrumentation = createBackend(backend);

    String[] parts = scenario.split(":", 2);
    classBytes = read(targetResource(parts[0]));
    BTraceProbe probe =
        new BTraceProbeFactory(SharedSettings.GLOBAL)
            .createProbe(read("backendbench/" + parts[1] + ".class"));
    probe.checkVerified();
    probes = Collections.singletonList(probe);

    // A backend that skips the class (null) would measure only its early exit
    boolean expectMatch = !"NoMatch".equals(parts[1]);
    byte[] instrumented = instrumentation.instrument(loader, classBytes, probes);
    if (expectMatch != (instrumented != null)) {
      throw new IllegalStateException(
          backend
              + " backend, "
              + scenario
              + ": expected the class to be "
              + (expectMatch ? "instrumented" : "skipped"));
    }
  }

  @Benchmark
  public byte[] instrument() {
    return instrumentation.instrument(loader, classBytes, probes);
  }

  private static InstrumentationBackend createBackend(String name) throws Exception {
    switch (name) {
      case "asm":
        return new AsmInstrumentationBackend();
      case "classfile":
        // Compiled for Java 24, so loaded reflectively, as BackendSelector does
        return (InstrumentationBackend)
            Class.forName("io.btrace.instr.ClassFileApiBackend")
                .getDeclaredConstructor()
                .newInstance();
      default:
        throw new IllegalArgumentException("Unknown backend: " + name);
    }
  }

  private static String targetResource(String name) {
    switch (name) {
      case "BenchTarget":
        return TARGET_CLASS;
      case "HashMap":
        return "java/util/HashMap.class";
      case "ConcurrentHashMap":
        return "java/util/concurrent/ConcurrentHashMap.class";
      default:
        throw new IllegalArgumentException("Unknown target: " + name);
    }
  }

  private static byte[] read(String resource) throws IOException {
    try (InputStream is = ClassLoader.getSystemResourceAsStream(resource)) {
      if (is == null) {
        throw new IOException("Resource not found: " + resource);
      }
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      byte[] buffer = new byte[8192];
      int read;
      while ((read = is.read(buffer)) != -1) {
        bytes.write(buffer, 0, read);
      }
      return bytes.toByteArray();
    }
  }
}
