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
package io.btrace;

import io.btrace.core.BTraceRuntime;
import io.btrace.core.extensions.SafeValues;

/**
 * Flat core DSL for BTrace scripts. All methods are auto-imported by the compiler. At runtime,
 * every INVOKESTATIC to this class is rewritten to INVOKEDYNAMIC by the post-processor; these
 * static bodies serve as compile-time targets and fallbacks only.
 */
public final class BTrace {

  private BTrace() {}

  // --- Output ---

  public static void print(String s) {
    BTraceRuntime.print(s);
  }

  /** Prints {@link #str(Object)} of the value. */
  public static void print(Object o) {
    BTraceRuntime.print(str(o));
  }

  /** Prints the value. */
  public static void print(boolean b) {
    BTraceRuntime.print(str(b));
  }

  /** Prints the value. */
  public static void print(char c) {
    BTraceRuntime.print(str(c));
  }

  /** Prints the value. */
  public static void print(int i) {
    BTraceRuntime.print(str(i));
  }

  /** Prints the value. */
  public static void print(long l) {
    BTraceRuntime.print(str(l));
  }

  /** Prints the value. */
  public static void print(float f) {
    BTraceRuntime.print(str(f));
  }

  /** Prints the value. */
  public static void print(double d) {
    BTraceRuntime.print(str(d));
  }

  public static void println(String s) {
    BTraceRuntime.println(s);
  }

  /** Prints {@link #str(Object)} of the value and a line separator. */
  public static void println(Object o) {
    BTraceRuntime.println(str(o));
  }

  /** Prints the value and a line separator. */
  public static void println(boolean b) {
    BTraceRuntime.println(str(b));
  }

  /** Prints the value and a line separator. */
  public static void println(char c) {
    BTraceRuntime.println(str(c));
  }

  /** Prints the value and a line separator. */
  public static void println(int i) {
    BTraceRuntime.println(str(i));
  }

  /** Prints the value and a line separator. */
  public static void println(long l) {
    BTraceRuntime.println(str(l));
  }

  /** Prints the value and a line separator. */
  public static void println(float f) {
    BTraceRuntime.println(str(f));
  }

  /** Prints the value and a line separator. */
  public static void println(double d) {
    BTraceRuntime.println(str(d));
  }

  public static void println() {
    BTraceRuntime.println();
  }

  /**
   * Prints {@code String.format(fmt, args)}, without running application code: values and
   * describable JDK objects are formatted as themselves, enum constants as their name, and any
   * other object as its {@link #str(Object)} text, so {@code %s} and {@code %h} never call its
   * {@code toString}, {@code hashCode} or {@code formatTo}.
   */
  public static void printf(String fmt, Object... args) {
    BTraceRuntime.print(String.format(fmt, DslStrings.formatArgs(args)));
  }

  /** Prints {@link #str(Object[])} of the array and a line separator. */
  public static void printArray(Object[] array) {
    BTraceRuntime.println(str(array));
  }

  // --- Strings ---

  /**
   * Text for a value without running application code: values and describable JDK objects describe
   * themselves, enum constants give their name, arrays and plain JDK collections are listed element
   * by element, and other objects give {@link #identityStr(Object)}. The {@code btrace-appaccess}
   * extension's {@code str} calls the object's own {@code toString}.
   */
  public static String str(Object o) {
    return DslStrings.str(o);
  }

  /** The elements, each through {@link #str(Object)}, as {@code [a, b, c]}. */
  public static String str(Object[] array) {
    return DslStrings.str(array);
  }

  /** The character as a one-character string. */
  public static String str(char c) {
    return String.valueOf(c);
  }

  /** The class name, {@code @} and the hexadecimal identity hash code. */
  public static String identityStr(Object o) {
    return DslStrings.identityStr(o);
  }

  public static String str(boolean b) {
    return Boolean.toString(b);
  }

  public static String str(int i) {
    return Integer.toString(i);
  }

  public static String str(long l) {
    return Long.toString(l);
  }

  public static String str(float f) {
    return Float.toString(f);
  }

  public static String str(double d) {
    return Double.toString(d);
  }

  public static String concat(String a, String b) {
    if (a == null && b == null) return "";
    return a == null ? b : b == null ? a : a + b;
  }

  public static String substr(String s, int start, int end) {
    return s == null ? "" : s.substring(start, end);
  }

  /** The substring from {@code start} to the end. */
  public static String substr(String s, int start) {
    return s == null ? "" : s.substring(start);
  }

  public static boolean matches(String s, String regex) {
    return s != null && s.matches(regex);
  }

  public static boolean startsWith(String s, String prefix) {
    return s != null && s.startsWith(prefix);
  }

  public static boolean endsWith(String s, String suffix) {
    return s != null && s.endsWith(suffix);
  }

  public static int length(String s) {
    return s == null ? 0 : s.length();
  }

  // --- Numbers ---

  public static long abs(long l) {
    return Math.abs(l);
  }

  public static double abs(double d) {
    return Math.abs(d);
  }

  public static long min(long a, long b) {
    return Math.min(a, b);
  }

  public static long max(long a, long b) {
    return Math.max(a, b);
  }

  public static double min(double a, double b) {
    return Math.min(a, b);
  }

  public static double max(double a, double b) {
    return Math.max(a, b);
  }

  // --- Time ---

  public static long timestamp() {
    return System.currentTimeMillis();
  }

  public static long monotonic() {
    return System.nanoTime();
  }

  // --- Threads ---

  public static Thread currentThread() {
    return Thread.currentThread();
  }

  public static String threadName(Thread t) {
    return t == null ? "" : t.getName();
  }

  public static long threadId(Thread t) {
    return t == null ? -1L : t.getId();
  }

  // --- Stack ---

  public static String stackTrace() {
    StackTraceElement[] frames = Thread.currentThread().getStackTrace();
    // frames[0] = getStackTrace, frames[1] = stackTrace (this method)
    // Start from index 2 to exclude both
    StringBuilder sb = new StringBuilder();
    for (int i = 2; i < frames.length; i++) {
      sb.append(frames[i]).append('\n');
    }
    return sb.toString();
  }

  public static void printStack() {
    StackTraceElement[] frames = Thread.currentThread().getStackTrace();
    // frames[0] = getStackTrace, frames[1] = printStack (this method)
    // Start from index 2 to exclude both
    StringBuilder sb = new StringBuilder();
    for (int i = 2; i < frames.length; i++) {
      sb.append(frames[i]).append('\n');
    }
    BTraceRuntime.println(sb.toString());
  }

  public static int stackDepth() {
    // -2: exclude getStackTrace frame and stackDepth frame itself
    return Math.max(0, Thread.currentThread().getStackTrace().length - 2);
  }

  // --- Object ---

  public static String className(Object o) {
    return o == null ? "null" : o.getClass().getName();
  }

  public static int identity(Object o) {
    return System.identityHashCode(o);
  }

  public static long size(Object o) {
    return BTraceRuntime.sizeof(o);
  }

  /**
   * Whether the object is an instance of the named class; {@code false} for {@code null}. The name
   * is matched against the object's class, its superclasses and their interfaces, without loading
   * any class. The name {@code void} matches the placeholder passed for the return value of a void
   * method.
   */
  public static boolean instanceOf(Object o, String className) {
    return o != null && BTraceRuntime.instanceOf(o, className);
  }

  /**
   * Whether two objects are equal without running application code: by {@code equals} for values
   * and describable JDK objects, element by element for plain JDK collections, by reference for
   * others. The {@code btrace-appaccess} extension's {@code equals} calls the object's own {@code
   * equals}.
   */
  public static boolean compare(Object a, Object b) {
    return SafeValues.equals(a, b);
  }

  // --- Probe context ---

  /** The class of the method that called the probe handler. */
  public static Class<?> probeClass() {
    // frames: getCallerClass's own, this method, the handler, the probed method
    return BTraceRuntime.getCallerClass(2);
  }

  /** The name of the method that called the probe handler, or {@code null}. */
  public static String probeMethod() {
    // depth 0 is this method; the handler's frame is never counted (ProbeSite skips the
    // io.btrace.runtime.auxiliary classes probes are defined in), so 1 is the probed method
    return ProbeSite.methodName(1);
  }

  /** The source line in the method that called the probe handler, or a negative number. */
  public static int probeLine() {
    return ProbeSite.lineNumber(1);
  }

  /** The script argument at {@code n}, counted from 0, or {@code null}. */
  public static String $(int n) {
    return BTraceRuntime.$(n);
  }

  /** The value of the {@code key=value} script argument, or {@code null}. */
  public static String $(String key) {
    return BTraceRuntime.$(key);
  }

  /** The number of script arguments. */
  public static int $length() {
    return BTraceRuntime.$length();
  }

  // --- Control ---

  public static void exit(int code) {
    BTraceRuntime.exit(code);
  }

  /** The instrumentation level that {@code @OnMethod(enableAt = ...)} is evaluated against. */
  public static int getInstrumentationLevel() {
    return BTraceRuntime.getInstrumentationLevel();
  }

  /** Sets the instrumentation level; a negative level is ignored. */
  public static void setInstrumentationLevel(int level) {
    if (level >= 0) {
      BTraceRuntime.setInstrumentationLevel(level);
    }
  }
}
