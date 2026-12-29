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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.SharedSettings;
import io.btrace.core.annotations.Sampled;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.invoke.CallSite;
import java.lang.invoke.ConstantCallSite;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Runs every trace that {@link OnMethodInstrumenterTest} covers through both backends, on the same
 * target class, and checks that the results behave the same.
 *
 * <p>For each trace, both instrumented classes are linked (so HotSpot verifies them) and then run:
 * every constructor and method is called with fixed arguments. Probe calls are recorded rather than
 * dispatched to a BTrace runtime: the instrumented class is defined in its own loader with its
 * {@code IndyDispatcher} bootstrap pointed at {@link RecordingDispatcher}. The test compares, in
 * order, which handlers fire and with what arguments. Durations and the target instance's identity
 * are masked. Traces with {@link Sampled} handlers fire at random, so for those only verification
 * is compared.
 *
 * <p>Differences already known are listed in {@code backendParityKnownDifferences.txt} with the
 * reason. The test fails on a difference that is not listed, and on a listed one that no longer
 * occurs, so the list stays current. A report of every trace is written to {@code
 * build/reports/backend-parity.txt}.
 */
public class BackendParityTest extends InstrumentorTestBase {
  private static final String KNOWN_DIFFERENCES = "backendParityKnownDifferences.txt";
  private static final String DISPATCHER = "io/btrace/runtime/IndyDispatcher";
  private static final String RECORDER = Type.getInternalName(RecordingDispatcher.class);
  private static final long INVOCATION_TIMEOUT_MS = 2000;

  @Test
  void bothBackendsBehaveTheSame() throws Exception {
    InstrumentationBackend classFileApi = classFileApiBackend();
    InstrumentationBackend asm = new AsmInstrumentationBackend();

    Map<String, String> known = readKnownDifferences();
    Map<String, String> report = new TreeMap<>();
    List<String> unexpected = new ArrayList<>();
    Set<String> stillDiffering = new LinkedHashSet<>();

    for (String trace : traces()) {
      String target = OnMethodInstrumenterTest.getTargetClass(trace);
      boolean trusted = OnMethodInstrumenterTest.requestsTrustedMode(trace);

      Outcome expected = run(asm, trace, target, trusted);
      Outcome actual = run(classFileApi, trace, target, trusted);
      String difference = expected.differenceFrom(actual);

      if (difference == null) {
        report.put(trace, "same" + (expected.verifyOnly ? " (verification only)" : ""));
      } else {
        report.put(
            trace,
            "DIFFERENT: "
                + difference
                + "\n    ASM:            "
                + expected.events
                + "\n    ClassFile API:  "
                + actual.events
                + (actual.failureDetail == null
                    ? ""
                    : "\n    " + actual.failureDetail.replace("\n", "\n    ")));
        stillDiffering.add(trace);
        if (!known.containsKey(trace)) {
          unexpected.add(trace + " (" + target + "): " + difference);
        }
      }
    }
    writeReport(report);

    List<String> fixed =
        known.keySet().stream()
            .filter(t -> !stillDiffering.contains(t))
            .sorted()
            .collect(Collectors.toList());
    assertTrue(
        unexpected.isEmpty() && fixed.isEmpty(),
        () ->
            (unexpected.isEmpty()
                    ? ""
                    : "Backends differ on traces not listed in "
                        + KNOWN_DIFFERENCES
                        + ":\n  "
                        + String.join("\n  ", unexpected)
                        + "\n")
                + (fixed.isEmpty()
                    ? ""
                    : "Listed in " + KNOWN_DIFFERENCES + " but no longer different: " + fixed));
  }

  /** A varargs declaration, {@code "void (java.lang.Object...)"}, matches in both backends. */
  @Test
  void varargsDeclarationMatchesInBothBackends() throws Exception {
    for (InstrumentationBackend backend : bothBackends()) {
      Outcome outcome = run(backend, "onmethod/ArgsVarargsType", "VarargsTarget", false);
      String name = backend.getClass().getSimpleName();
      assertNull(outcome.failure, name);
      assertTrue(
          outcome.events.contains("varargs(<target instance>, Object[1])"),
          () -> name + " did not call the handler: " + outcome.events);
    }
  }

  /**
   * A malformed declaration logs one WARN for its handler, though the handler is compared with
   * every method of the class, matches nothing, and leaves the other handler of the probe working.
   */
  @Test
  void malformedDeclarationWarnsOnceAndMatchesNothing() throws Exception {
    for (InstrumentationBackend backend : bothBackends()) {
      String name = backend.getClass().getSimpleName();
      ByteArrayOutputStream captured = new ByteArrayOutputStream();
      PrintStream stderr = System.err;
      Outcome outcome;
      System.setErr(new PrintStream(captured, true, "UTF-8"));
      try {
        outcome = run(backend, "onmethod/MalformedTypeDeclaration", "VarargsTarget", false);
      } finally {
        System.setErr(stderr);
      }
      String log = new String(captured.toByteArray(), StandardCharsets.UTF_8);
      List<String> warnings = new ArrayList<>();
      for (String line : log.split("\\R")) {
        if (line.contains("WARN") && line.contains("Probe handler malformed matches no method")) {
          warnings.add(line);
        }
      }
      assertEquals(1, warnings.size(), () -> name + " logged:\n" + log);
      assertTrue(
          warnings.get(0).contains("'void varargs' is not a type name"),
          () -> name + ": " + warnings.get(0));
      assertNull(outcome.failure, name);
      assertFalse(
          outcome.events.stream().anyMatch(e -> e.startsWith("malformed(")),
          () -> name + " called the malformed handler: " + outcome.events);
      assertTrue(
          outcome.events.contains("plain(<target instance>, \"a\")"),
          () -> name + " did not call the other handler: " + outcome.events);
    }
  }

  /** The type of a {@code Kind.CALL} location is read like the one of the probed method. */
  @Test
  void callTypeDeclarationsMatchInBothBackends() throws Exception {
    for (InstrumentationBackend backend : bothBackends()) {
      String name = backend.getClass().getSimpleName();
      ByteArrayOutputStream captured = new ByteArrayOutputStream();
      PrintStream stderr = System.err;
      Outcome outcome;
      System.setErr(new PrintStream(captured, true, "UTF-8"));
      try {
        outcome = run(backend, "onmethod/CallTypeDeclaration", "VarargsTarget", false);
      } finally {
        System.setErr(stderr);
      }
      String log = new String(captured.toByteArray(), StandardCharsets.UTF_8);
      assertNull(outcome.failure, name);
      List<String> calls = new ArrayList<>();
      for (String event : outcome.events) {
        if (event.matches("(beforeVarargs|afterPlain|byDescriptor|byRegex|malformed)\\(.*")) {
          calls.add(event);
        }
      }
      Collections.sort(calls);
      assertEquals(
          Arrays.asList(
              "afterPlain(\"plain\")",
              "beforeVarargs(\"varargs\")",
              "byDescriptor(\"varargs\")",
              "byRegex(\"plain\")"),
          calls,
          name);
      String warning = "Probe handler malformed matches no method";
      assertTrue(log.contains(warning), () -> name + " logged:\n" + log);
      assertEquals(log.indexOf(warning), log.lastIndexOf(warning), name + " warned twice");
    }
  }

  /** ASM only: the ClassFile API backend does not match methods by annotation. */
  @Test
  void annotatedMethodsMustHaveTheDeclaredType() throws Exception {
    Outcome outcome =
        run(
            new AsmInstrumentationBackend(),
            "onmethod/MatchAnnotatedType",
            "AnnotatedTarget",
            false);
    assertNull(outcome.failure);
    List<String> calls = new ArrayList<>();
    for (String event : outcome.events) {
      if (event.matches("(byName|byRegex|malformed)\\(.*")) {
        calls.add(event);
      }
    }
    Collections.sort(calls);
    assertEquals(Arrays.asList("byName(\"text\")", "byRegex(\"number\")"), calls);
  }

  private static List<InstrumentationBackend> bothBackends() {
    return Arrays.asList(new AsmInstrumentationBackend(), classFileApiBackend());
  }

  private Outcome run(InstrumentationBackend backend, String trace, String target, boolean trusted)
      throws Exception {
    startup();
    byte[] original = loadTargetClass(target);
    SharedSettings.GLOBAL.setTrusted(trusted);
    BTraceProbe probe = loadTrace(trace, trusted);

    Outcome outcome = new Outcome();
    outcome.verifyOnly = isSampled(probe);
    Map<String, Integer> durationIndex = durationIndexes(probe);

    byte[] instrumented;
    try {
      instrumented =
          backend.instrument(
              BackendParityTest.class.getClassLoader(), original, Collections.singletonList(probe));
    } catch (Throwable t) {
      outcome.failure = "instrument() threw " + t;
      return outcome;
    }
    outcome.instrumented = instrumented != null;
    byte[] code = withRecordingDispatcher(instrumented != null ? instrumented : original);
    String className = new ClassReader(code).getClassName().replace('/', '.');

    Class<?> clazz;
    RecordingDispatcher.start();
    try {
      clazz = Class.forName(className, true, new IsolatingLoader(className, code));
    } catch (Throwable t) {
      RecordingDispatcher.stop();
      outcome.failure = "does not load: " + rootCause(t);
      outcome.failureDetail = String.valueOf(t.getMessage());
      return outcome;
    }
    try {
      exercise(clazz);
    } finally {
      for (RecordingDispatcher.Call call : RecordingDispatcher.stop()) {
        outcome.events.add(call.describe(clazz, durationIndex));
      }
    }
    return outcome;
  }

  /** Calls every constructor, then every method, in a fixed order, recording what each throws. */
  private static void exercise(Class<?> clazz) {
    Object receiver = null;
    List<Constructor<?>> constructors =
        new ArrayList<>(Arrays.asList(clazz.getDeclaredConstructors()));
    constructors.sort(Comparator.comparing(BackendParityTest::signature));
    for (Constructor<?> c : constructors) {
      Object instance = invoke(c, null);
      if (receiver == null && instance != null) {
        receiver = instance;
      }
    }
    List<Method> methods = new ArrayList<>(Arrays.asList(clazz.getDeclaredMethods()));
    methods.sort(Comparator.comparing(BackendParityTest::signature));
    for (Method m : methods) {
      if (m.isSynthetic() || Modifier.isNative(m.getModifiers())) {
        continue;
      }
      if (!Modifier.isStatic(m.getModifiers()) && receiver == null) {
        continue;
      }
      invoke(m, receiver);
    }
  }

  /**
   * Calls on a thread of its own, recording into a list of its own: a target method that does not
   * return in time (some loop forever) is abandoned, and cannot add to later recordings.
   */
  private static Object invoke(Executable e, Object receiver) {
    RecordingDispatcher.mark(signature(e));
    List<RecordingDispatcher.Call> calls = Collections.synchronizedList(new ArrayList<>());
    Object[] result = new Object[1];
    Thread caller =
        new Thread(
            () -> {
              RecordingDispatcher.start(calls);
              try {
                result[0] = call(e, receiver);
              } finally {
                RecordingDispatcher.stop();
              }
            },
            "parity " + signature(e));
    caller.setDaemon(true);
    caller.start();
    try {
      caller.join(INVOCATION_TIMEOUT_MS);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
    }
    boolean finished = !caller.isAlive();
    if (!finished) {
      caller.interrupt();
    }
    synchronized (calls) {
      for (RecordingDispatcher.Call c : calls) {
        RecordingDispatcher.add(c);
      }
    }
    if (!finished) {
      // Only what was recorded before the deadline is compared, and that depends on timing
      RecordingDispatcher.mark("timed out");
      return null;
    }
    return result[0];
  }

  private static Object call(Executable e, Object receiver) {
    try {
      e.setAccessible(true);
      Object[] args =
          Arrays.stream(e.getParameterTypes()).map(BackendParityTest::argument).toArray();
      return e instanceof Constructor
          ? ((Constructor<?>) e).newInstance(args)
          : ((Method) e).invoke(receiver, args);
    } catch (InvocationTargetException ex) {
      RecordingDispatcher.mark("threw " + ex.getCause().getClass().getName());
    } catch (Throwable t) {
      RecordingDispatcher.mark("could not call: " + t.getClass().getName());
    }
    return null;
  }

  private static Object argument(Class<?> type) {
    if (type == boolean.class) return false;
    if (type == char.class) return 'a';
    if (type == byte.class) return (byte) 1;
    if (type == short.class) return (short) 1;
    if (type == int.class) return 1;
    if (type == long.class) return 1L;
    if (type == float.class) return 1f;
    if (type == double.class) return 1d;
    if (type == String.class || type == Object.class || type == CharSequence.class) return "a";
    if (type.isArray()) return Array.newInstance(type.getComponentType(), 1);
    if (!type.isInterface() && !Modifier.isAbstract(type.getModifiers())) {
      try {
        return type.getConstructor().newInstance();
      } catch (ReflectiveOperationException | RuntimeException e) {
        return null;
      }
    }
    return null;
  }

  private static String signature(Executable e) {
    return (e instanceof Constructor ? "<init>" : e.getName())
        + Arrays.stream(e.getParameterTypes())
            .map(Class::getSimpleName)
            .collect(Collectors.joining(",", "(", ")"));
  }

  /** Points the probe call sites' bootstrap at {@link RecordingDispatcher}. */
  private static byte[] withRecordingDispatcher(byte[] code) {
    ClassReader cr = new ClassReader(code);
    ClassWriter cw = new ClassWriter(0);
    cr.accept(
        new ClassVisitor(Opcodes.ASM9, cw) {
          @Override
          public MethodVisitor visitMethod(
              int access, String name, String desc, String signature, String[] exceptions) {
            return new MethodVisitor(
                Opcodes.ASM9, super.visitMethod(access, name, desc, signature, exceptions)) {
              @Override
              public void visitInvokeDynamicInsn(
                  String indyName, String indyDesc, Handle bsm, Object... bsmArgs) {
                if (bsm.getOwner().equals(DISPATCHER)) {
                  bsm = new Handle(bsm.getTag(), RECORDER, bsm.getName(), bsm.getDesc(), false);
                }
                super.visitInvokeDynamicInsn(indyName, indyDesc, bsm, bsmArgs);
              }
            };
          }
        },
        0);
    return cw.toByteArray();
  }

  private static boolean isSampled(BTraceProbe probe) {
    for (OnMethod om : probe.onmethods()) {
      if (om.getSamplerKind() != Sampled.Sampler.None) {
        return true;
      }
    }
    return false;
  }

  private static Map<String, Integer> durationIndexes(BTraceProbe probe) {
    Map<String, Integer> indexes = new HashMap<>();
    for (OnMethod om : probe.onmethods()) {
      indexes.put(om.getTargetName(), om.getDurationParameter());
    }
    return indexes;
  }

  private static InstrumentationBackend classFileApiBackend() {
    try {
      return (InstrumentationBackend)
          Class.forName("io.btrace.instr.ClassFileApiBackend")
              .getDeclaredConstructor()
              .newInstance();
    } catch (ReflectiveOperationException | LinkageError e) {
      Assumptions.abort("The ClassFile API backend needs JDK 24+: " + e);
      return null;
    }
  }

  private static List<String> traces() throws IOException {
    Path root = Paths.get("build/classes/traces");
    try (Stream<Path> files = Files.walk(root, FileVisitOption.FOLLOW_LINKS)) {
      return files
          .filter(Files::isRegularFile)
          .map(root::relativize)
          .map(p -> p.toString().replace('\\', '/').replace(".class", ""))
          .sorted()
          .collect(Collectors.toList());
    }
  }

  /** Lines of {@code <trace>: <reason>}; blank lines and {@code #} comments are ignored. */
  private static Map<String, String> readKnownDifferences() throws IOException {
    Map<String, String> known = new TreeMap<>();
    Path file = Paths.get(System.getProperty("test.resources"), KNOWN_DIFFERENCES);
    for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
      String l = line.trim();
      if (l.isEmpty() || l.startsWith("#")) {
        continue;
      }
      int colon = l.indexOf(':');
      known.put(
          colon < 0 ? l : l.substring(0, colon).trim(),
          colon < 0 ? "" : l.substring(colon + 1).trim());
    }
    return known;
  }

  private static void writeReport(Map<String, String> report) throws IOException {
    Path out = Paths.get("build/reports/backend-parity.txt");
    Files.createDirectories(out.getParent());
    List<String> lines = new ArrayList<>();
    long same = report.values().stream().filter(v -> v.startsWith("same")).count();
    lines.add(same + " of " + report.size() + " traces behave the same on both backends");
    report.forEach((trace, result) -> lines.add(trace + ": " + result));
    Files.write(out, lines, StandardCharsets.UTF_8);
  }

  private static String rootCause(Throwable t) {
    while (t.getCause() != null && t.getCause() != t) {
      t = t.getCause();
    }
    String message = String.valueOf(t.getMessage());
    int newline = message.indexOf('\n');
    return t.getClass().getName() + ": " + (newline < 0 ? message : message.substring(0, newline));
  }

  private static final class Outcome {
    boolean verifyOnly;
    boolean instrumented;
    String failure;
    // The full message of a load failure (a VerifyError names the method, offset and reason)
    String failureDetail;
    final List<String> events = new ArrayList<>();

    /** Null when equivalent; otherwise what differs, ASM first. */
    String differenceFrom(Outcome other) {
      if (!Objects.equals(failure, other.failure)) {
        return "ASM "
            + (failure == null ? "ok" : failure)
            + "; ClassFile API "
            + (other.failure == null ? "ok" : other.failure);
      }
      if (failure != null || verifyOnly) {
        return null;
      }
      if (instrumented != other.instrumented) {
        return instrumented ? "only ASM instruments the class" : "only the ClassFile API does";
      }
      if (events.equals(other.events)) {
        return null;
      }
      int i = 0;
      while (i < events.size()
          && i < other.events.size()
          && events.get(i).equals(other.events.get(i))) {
        i++;
      }
      String context = i > 0 ? " after " + events.get(i - 1) : "";
      return "first difference at event "
          + i
          + context
          + ": ASM "
          + (i < events.size() ? events.get(i) : "<end>")
          + "; ClassFile API "
          + (i < other.events.size() ? other.events.get(i) : "<end>");
    }
  }

  /** Defines one class itself, so it is not resolved from the parent, which also has it. */
  private static final class IsolatingLoader extends ClassLoader {
    IsolatingLoader(String name, byte[] code) {
      super(BackendParityTest.class.getClassLoader());
      defineClass(name, code, 0, code.length);
    }
  }

  /** Stands in for {@code IndyDispatcher}: each probe call site records its arguments. */
  public static final class RecordingDispatcher {
    private static final MethodHandle RECORD;
    private static final ThreadLocal<List<Call>> CALLS = new ThreadLocal<>();

    static {
      try {
        RECORD =
            MethodHandles.lookup()
                .findStatic(
                    RecordingDispatcher.class,
                    "record",
                    MethodType.methodType(void.class, String.class, Object[].class));
      } catch (ReflectiveOperationException e) {
        throw new ExceptionInInitializerError(e);
      }
    }

    private RecordingDispatcher() {}

    public static CallSite bootstrap(
        MethodHandles.Lookup caller, String name, MethodType type, String probeClassName) {
      MethodHandle target =
          MethodHandles.insertArguments(RECORD, 0, name)
              .asCollector(Object[].class, type.parameterCount())
              .asType(type);
      return new ConstantCallSite(target);
    }

    static void record(String name, Object[] args) {
      List<Call> calls = CALLS.get();
      if (calls != null) {
        calls.add(new Call(name, args));
      }
    }

    static void mark(String what) {
      record(null, new Object[] {what});
    }

    static void start() {
      start(new ArrayList<>());
    }

    static void start(List<Call> calls) {
      CALLS.set(calls);
    }

    static void add(Call call) {
      List<Call> calls = CALLS.get();
      if (calls != null) {
        calls.add(call);
      }
    }

    static List<Call> stop() {
      List<Call> calls = CALLS.get();
      CALLS.remove();
      return calls == null ? Collections.emptyList() : calls;
    }

    static final class Call {
      final String name;
      final Object[] args;

      Call(String name, Object[] args) {
        this.name = name;
        this.args = args;
      }

      String describe(Class<?> target, Map<String, Integer> durationIndex) {
        if (name == null) {
          return "-- " + args[0];
        }
        String handler = name.substring(name.lastIndexOf('$') + 1);
        int duration = durationIndex.getOrDefault(handler, -1);
        StringBuilder sb = new StringBuilder(handler).append('(');
        for (int i = 0; i < args.length; i++) {
          if (i > 0) sb.append(", ");
          sb.append(i == duration ? "<duration>" : describeValue(args[i], target));
        }
        return sb.append(')').toString();
      }

      private static String describeValue(Object value, Class<?> target) {
        if (value == null) return "null";
        if (target.isInstance(value)) return "<target instance>";
        if (value instanceof String) return '"' + (String) value + '"';
        if (value instanceof Number || value instanceof Boolean || value instanceof Character) {
          return value.getClass().getSimpleName() + " " + value;
        }
        if (value.getClass().isArray()) {
          return value.getClass().getComponentType().getSimpleName()
              + "["
              + Array.getLength(value)
              + "]";
        }
        if (value instanceof Throwable) return value.getClass().getName();
        return "a " + value.getClass().getName();
      }
    }
  }
}
