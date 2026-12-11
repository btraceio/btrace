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

import com.sun.management.ThreadMXBean;
import io.btrace.core.SharedSettings;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Measures what the two backends cost in a cold JVM, which is where an agent does most of its
 * instrumenting: at startup or right after attach, before the JIT has compiled either backend.
 * {@link InstrumentationBackendBenchmark} measures the steady state instead.
 *
 * <p>Each measurement runs in a fresh JVM. It reads every class of {@code java.base} into memory,
 * then times {@code instrument()} on them in a fixed order, reporting the elapsed time and the
 * bytes allocated after the first 1, 10, 100 and 1,000 classes and after all of them. The time
 * includes creating the backend and, for the ClassFile API backend, loading and initializing the
 * ClassFile API. Run with no arguments to launch all measurements and print medians.
 */
public final class ColdStart {
  private static final String[] BACKENDS = {"asm", "classfile"};
  private static final String[] PROBES = {"NoMatch", "AllEntry"};
  private static final int[] CHECKPOINTS = {1, 10, 100, 1_000};
  private static final int RUNS = Integer.getInteger("coldStart.runs", 5);

  private ColdStart() {}

  public static void main(String[] args) throws Exception {
    if (args.length == 3 && args[0].equals("measure")) {
      measure(args[1], args[2]);
    } else {
      drive();
    }
  }

  /** Launches {@link #RUNS} fresh JVMs per backend and probe, and prints the medians. */
  private static void drive() throws Exception {
    String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    String classpath = System.getProperty("java.class.path");
    System.out.printf(
        Locale.ROOT,
        "JDK %s, %d fresh JVMs per row; ms and MB at the first N classes of java.base%n%n",
        System.getProperty("java.version"),
        RUNS);
    StringBuilder header =
        new StringBuilder(String.format(Locale.ROOT, "%-10s %-9s", "probe", "backend"));
    for (int n : CHECKPOINTS) {
      header.append(String.format(Locale.ROOT, " %13s", "first " + n));
    }
    header.append(String.format(Locale.ROOT, " %16s", "all"));
    System.out.println(header);

    for (String probe : PROBES) {
      for (String backend : BACKENDS) {
        List<Map<String, double[]>> runs = new ArrayList<>();
        String total = null;
        for (int i = 0; i < RUNS; i++) {
          Process p =
              new ProcessBuilder(
                      java, "-cp", classpath, ColdStart.class.getName(), "measure", backend, probe)
                  .redirectErrorStream(true)
                  .start();
          Map<String, double[]> run = new LinkedHashMap<>();
          try (BufferedReader r =
              new BufferedReader(
                  new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
              if (line.startsWith("@")) {
                String[] f = line.substring(1).split(" ");
                run.put(f[0], new double[] {Double.parseDouble(f[1]), Double.parseDouble(f[2])});
              } else if (line.startsWith("classes ")) {
                total = line.substring("classes ".length());
              } else if (!line.startsWith("Picked up ")) {
                System.err.println("  [" + backend + " " + probe + "] " + line);
              }
            }
          }
          if (p.waitFor() != 0) {
            throw new IllegalStateException(
                backend + " " + probe + " exited with " + p.exitValue());
          }
          runs.add(run);
        }
        StringBuilder row =
            new StringBuilder(String.format(Locale.ROOT, "%-10s %-9s", probe, backend));
        for (String key : runs.get(0).keySet()) {
          double ms = median(runs, key, 0);
          double mb = median(runs, key, 1);
          row.append(
              String.format(
                  Locale.ROOT, key.equals("all") ? " %8.0f/%6.0f" : " %7.1f/%5.1f", ms, mb));
        }
        System.out.println(row + (total == null ? "" : "   (" + total + ")"));
      }
    }
  }

  private static double median(List<Map<String, double[]>> runs, String key, int index) {
    double[] values = runs.stream().mapToDouble(r -> r.get(key)[index]).sorted().toArray();
    return values[values.length / 2];
  }

  /** One measurement; prints {@code @<checkpoint> <ms> <MB>} lines for the driver. */
  private static void measure(String backendName, String probeName) throws Exception {
    List<byte[]> classes = readJavaBase();
    BTraceProbe probe = loadProbe(probeName);
    List<BTraceProbe> probes = Collections.singletonList(probe);
    ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    long thread = Thread.currentThread().getId();

    long allocated0 = threads.getThreadAllocatedBytes(thread);
    long t0 = System.nanoTime();
    InstrumentationBackend backend = createBackend(backendName);
    int next = 0;
    int instrumented = 0;
    int failed = 0;
    for (int i = 0; i < classes.size(); i++) {
      try {
        // null: these are bootstrap classes, as the agent sees java.base
        if (backend.instrument(null, classes.get(i), probes) != null) {
          instrumented++;
        }
      } catch (RuntimeException | LinkageError e) {
        failed++;
      }
      if (next < CHECKPOINTS.length && i + 1 == CHECKPOINTS[next]) {
        report(String.valueOf(CHECKPOINTS[next]), t0, threads, thread, allocated0);
        next++;
      }
    }
    report("all", t0, threads, thread, allocated0);
    System.out.println(
        "classes "
            + classes.size()
            + " read, "
            + instrumented
            + " instrumented, "
            + failed
            + " failed");
  }

  private static void report(
      String checkpoint, long t0, ThreadMXBean threads, long thread, long allocated0) {
    double ms = (System.nanoTime() - t0) / 1e6;
    double mb = (threads.getThreadAllocatedBytes(thread) - allocated0) / (1024d * 1024d);
    System.out.printf(Locale.ROOT, "@%s %.3f %.3f%n", checkpoint, ms, mb);
  }

  private static InstrumentationBackend createBackend(String name) throws Exception {
    if (name.equals("asm")) {
      return new AsmInstrumentationBackend();
    }
    // Loaded reflectively, as BackendSelector does
    return (InstrumentationBackend)
        Class.forName("io.btrace.instr.ClassFileApiBackend").getDeclaredConstructor().newInstance();
  }

  private static BTraceProbe loadProbe(String name) throws Exception {
    Method install =
        Class.forName("io.btrace.runtime.BTraceRuntimeAccessImpl").getDeclaredMethod("install");
    install.setAccessible(true);
    install.invoke(null);
    SharedSettings.GLOBAL.setTrusted(true);
    BTraceProbe probe =
        new BTraceProbeFactory(SharedSettings.GLOBAL)
            .createProbe(readResource("backendbench/" + name + ".class"));
    probe.checkVerified();
    return probe;
  }

  private static List<byte[]> readJavaBase() throws IOException {
    FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
    Path root = jrt.getPath("/modules/java.base");
    List<Path> paths;
    try (Stream<Path> files = Files.walk(root)) {
      paths =
          files
              .filter(p -> p.toString().endsWith(".class"))
              .filter(p -> !p.getFileName().toString().equals("module-info.class"))
              .sorted()
              .collect(Collectors.toList());
    }
    List<byte[]> classes = new ArrayList<>(paths.size());
    for (Path p : paths) {
      classes.add(Files.readAllBytes(p));
    }
    return classes;
  }

  private static byte[] readResource(String resource) throws IOException {
    try (InputStream is = ClassLoader.getSystemResourceAsStream(resource)) {
      if (is == null) {
        throw new IOException(
            "Resource not found: "
                + resource
                + " on "
                + Arrays.toString(System.getProperty("java.class.path").split(File.pathSeparator)));
      }
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      is.transferTo(bytes);
      return bytes.toByteArray();
    }
  }
}
