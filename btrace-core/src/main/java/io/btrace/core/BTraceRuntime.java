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
package io.btrace.core;

import io.btrace.core.jfr.JfrEvent;
import io.btrace.core.types.AnyType;
import java.lang.instrument.Instrumentation;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.RuntimeMXBean;
import java.lang.management.ThreadMXBean;
import java.util.List;
import sun.misc.Unsafe;

@SuppressWarnings("deprecation")
public final class BTraceRuntime {
  public static final String CMD_QUEUE_LIMIT_KEY = "io.btrace.core.cmdQueueLimit";
  private static final String LINE_SEPARATOR;

  // we need Unsafe to load BTrace class bytes as
  // bootstrap class
  private static volatile Unsafe unsafe = null;
  // this field is 'back-set' by the agent at startup thus needs to remain non-final
  private static volatile BTraceRuntimeAccessor rtAccessor = new NoRuntimeAccessor();

  public static volatile Instrumentation instrumentation = null;

  static {
    LINE_SEPARATOR = System.getProperty("line.separator");
  }

  private BTraceRuntime() {}

  private static Impl getRt() {
    Impl rt = rtAccessor.getRt();
    return rt;
  }

  public static long parseLong(String value, long deflt) {
    if (value == null) {
      return deflt;
    }
    try {
      return Long.parseLong(value);
    } catch (NumberFormatException e) {
      return deflt;
    }
  }

  public static int parseInt(String value, int deflt) {
    if (value == null) {
      return deflt;
    }
    try {
      return Integer.parseInt(value);
    } catch (NumberFormatException e) {
      return deflt;
    }
  }

  // The following constants are copied from VM code
  // for jvmstat.

  public static Unsafe initUnsafe() {
    try {
      if (unsafe == null) {
        unsafe = Unsafe.getUnsafe();
      }
    } catch (SecurityException e) {
      System.err.println(
          "BTrace warning: unable to initialize Unsafe. BTrace will not function properly");
    }
    return unsafe;
  }

  public static int getInstrumentationLevel() {
    return getRt().getInstrumentationLevel();
  }

  public static void setInstrumentationLevel(int level) {
    getRt().setInstrumentationLevel(level);
  }

  public static boolean enter() {
    BTraceRuntime.Impl rt = getRt();
    return rt == null || rt.enter();
  }

  /**
   * Leave method is called by every probed method just before the probe actions end (and actual
   * probed method continues).
   */
  public static void leave() {
    BTraceRuntime.Impl rt = getRt();
    if (rt != null) {
      rt.leave();
    }
  }

  /** Handles exception from BTrace probe actions. */
  public static void handleException(Throwable th) {
    getRt().handleException(th);
  }

  /**
   * Indicates whether two given objects are "equal to" one another. For bootstrap classes, returns
   * the result of calling Object.equals() override. For non-bootstrap classes, the reference
   * identity comparison is done.
   *
   * @param obj1 first object to compare equality
   * @param obj2 second object to compare equality
   * @return <code>true</code> if the given objects are equal; <code>false</code> otherwise.
   */
  public static boolean compare(Object obj1, Object obj2) {
    if (obj1 instanceof String) {
      return obj1.equals(obj2);
    } else if (obj1.getClass().getClassLoader() == null) {
      if (obj2 == null || obj2.getClass().getClassLoader() == null) {
        return obj1.equals(obj2);
      } // else fall through..
    }
    return obj1 == obj2;
  }

  // BTrace exit built-in function
  public static void exit(int exitCode) {
    getRt().exit(exitCode);
  }

  public static long sizeof(Object obj) {
    return getRt().sizeof(obj);
  }

  // BTrace command line argument functions
  public static int $length() {
    return getRt().$length();
  }

  public static String $(int n) {
    return getRt().$(n);
  }

  public static String $(String key) {
    return getRt().$(key);
  }

  /**
   * @see io.btrace.BTrace#instanceOf(java.lang.Object, java.lang.String)
   */
  public static boolean instanceOf(Object obj, String className) {
    if (obj instanceof AnyType) {
      // the only time we can have AnyType on stack
      // is if it was passed in as a placeholder
      // for void @Return parameter value
      if (className.equalsIgnoreCase("void")) {
        return obj.equals(AnyType.VOID);
      }
      return false;
    }
    Class<?> objClass = obj.getClass();
    ClassLoader cl = objClass.getClassLoader();
    cl = cl != null ? cl : ClassLoader.getSystemClassLoader();
    try {
      Class<?> target = cl.loadClass(className);
      return target.isAssignableFrom(objClass);
    } catch (ClassNotFoundException e) {
      // non-existing class
      return false;
    }
  }

  // print/println functions
  public static void print(String str) {
    getRt().send(str);
  }

  public static void println(String str) {
    getRt().send(str + LINE_SEPARATOR);
  }

  public static void println() {
    getRt().send(LINE_SEPARATOR);
  }

  //  called from instrumentation initialization code
  public static JfrEvent.Factory createEventFactory(JfrEvent.Template template) {
    return getRt().createEventFactory(template);
  }

  public static boolean isBootstrapClass(String className) {
    return getRt().isBootstrapClass(className);
  }

  public static Class<?> getCallerClass(int stackDec) {
    return getRt().getCallerClass(stackDec + 1);
  }

  /**
   * Common BTrace runtime interface allowing access from various subsystems (core, runtime,
   * instrumentation, clients)
   */
  public interface Impl {
    void send(String msg);

    void sendCommand(Object cmd);

    boolean enter();

    void leave();

    int getInstrumentationLevel();

    void setInstrumentationLevel(int level);

    void handleException(Throwable th);

    int speculation();

    void speculate(int id);

    void commit(int id);

    void discard(int id);

    void exit(int exitCode);

    long sizeof(Object obj);

    int $length();

    String $(int n);

    String $(String key);

    String resolveFileName(String name);

    void handleEvent(Object cmd);

    void handleExit(int i);

    void shutdownCmdLine();

    List<MemoryPoolMXBean> getMemoryPoolMXBeans();

    MemoryMXBean getMemoryMXBean();

    RuntimeMXBean getRuntimeMXBean();

    ThreadMXBean getThreadMXBean();

    OperatingSystemMXBean getOperatingSystemMXBean();

    Class<?> defineClass(byte[] code);

    Class<?> getCallerClass(int stackDec);

    JfrEvent.Factory createEventFactory(JfrEvent.Template template);

    int version();

    boolean isBootstrapClass(String className);

    String getClassName();
  }

  public interface BTraceRuntimeAccessor {
    Impl getRt();
  }
}
