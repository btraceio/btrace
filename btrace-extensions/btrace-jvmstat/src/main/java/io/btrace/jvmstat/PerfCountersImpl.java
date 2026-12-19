/*
 * Copyright (c) 2008, 2016, Oracle and/or its affiliates. All rights reserved.
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the Classpath exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */

package io.btrace.jvmstat;

import io.btrace.core.extensions.Extension;
import io.btrace.core.extensions.RequiresExports;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads perf counters through jvmstat and creates the counters of {@code @Export} fields through
 * the JDK perf API. Both are JDK internals reached reflectively, so the extension compiles without
 * them and works on Java 8 ({@code sun.misc.Perf}, jvmstat from {@code tools.jar}) as well as on
 * Java 9+ ({@code jdk.internal.perf.Perf}, the {@code jdk.internal.jvmstat} module).
 *
 * @author A. Sundararajan
 */
@RequiresExports({"java.base/jdk.internal.perf", "jdk.internal.jvmstat/sun.jvmstat.monitor"})
public final class PerfCountersImpl extends Extension implements PerfCounters {
  // perf counter variability - we always variable variability
  private static final int V_Variable = 3;
  // perf counter units
  private static final int V_None = 1;
  private static final int V_String = 5;
  private static final int PERF_STRING_LIMIT = 256;

  private static final String NO_JVMSTAT =
      "jvmstat not supported, do you have tools.jar (or classes.jar) in CLASSPATH?";

  // performance counters created for @Export fields, shared by all probes of this JVM; the JDK
  // perf memory cannot free a counter, so a redeployed probe reuses the one it created before
  private static final Map<String, Counter> counters = new ConcurrentHashMap<>();

  /** A perf counter buffer and whether it holds a number (a long) or a string. */
  private static final class Counter {
    final boolean string;
    final ByteBuffer buffer;

    Counter(boolean string, ByteBuffer buffer) {
      this.string = string;
      this.buffer = buffer;
    }
  }

  private static volatile Object perf;
  private static volatile Method createLong;
  private static volatile Method createByteArray;

  private volatile Object thisVm;
  private volatile Method findByName;
  private volatile Method getValue;

  public PerfCountersImpl() {}

  // --- reading counters (jvmstat) ---

  @Override
  public long perfInt(String name) {
    Object value = counterValue(name);
    if (value instanceof Integer || value instanceof Long) {
      return ((Number) value).intValue();
    }
    throw new IllegalArgumentException(name + " is not an int");
  }

  @Override
  public long perfLong(String name) {
    Object value = counterValue(name);
    if (value instanceof Long) {
      return (Long) value;
    }
    throw new IllegalArgumentException(name + " is not a long");
  }

  @Override
  public String perfString(String name) {
    Object value = counterValue(name);
    if (value instanceof String) {
      return (String) value;
    }
    throw new IllegalArgumentException(name + " is not a string");
  }

  private Object counterValue(String name) {
    // getThisVm() resolves the reflective methods, so it must run before they are read
    Object vm = getThisVm();
    Object monitor;
    try {
      monitor = findByName.invoke(vm, name);
    } catch (UnsupportedOperationException e) {
      throw e;
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
    if (monitor == null) {
      throw new IllegalArgumentException("no such counter: " + name);
    }
    try {
      return getValue.invoke(monitor);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private synchronized Object getThisVm() {
    if (thisVm == null) {
      ClassLoader cl = ClassLoader.getSystemClassLoader();
      Class<?> hostClass;
      try {
        hostClass = Class.forName("sun.jvmstat.monitor.MonitoredHost", true, cl);
      } catch (ClassNotFoundException | LinkageError e) {
        throw new UnsupportedOperationException(NO_JVMSTAT);
      }
      try {
        Class<?> vmIdClass = Class.forName("sun.jvmstat.monitor.VmIdentifier", true, cl);
        Class<?> vmClass = Class.forName("sun.jvmstat.monitor.MonitoredVm", true, cl);
        Class<?> monitorClass = Class.forName("sun.jvmstat.monitor.Monitor", true, cl);
        Object localHost =
            hostClass.getMethod("getMonitoredHost", String.class).invoke(null, "localhost");
        Object vmIdent = vmIdClass.getConstructor(String.class).newInstance("0");
        Object vm = hostClass.getMethod("getMonitoredVm", vmIdClass).invoke(localHost, vmIdent);
        findByName = vmClass.getMethod("findByName", String.class);
        getValue = monitorClass.getMethod("getValue");
        thisVm = vm;
      } catch (Exception e) {
        throw new IllegalArgumentException("jvmstat perf counters not available: " + e);
      }
    }
    return thisVm;
  }

  // --- @Export counters (perf API) ---

  @Override
  public void newPerfCounter(Object value, String name, String desc) {
    char tc = desc.charAt(0);
    switch (tc) {
      case 'C':
      case 'Z':
      case 'B':
      case 'S':
      case 'I':
      case 'J':
      case 'F':
      case 'D':
        {
          long initValue = initialBits(tc, value);
          synchronized (counters) {
            Counter existing = counters.get(name);
            if (existing != null) {
              requireKind(existing, false, name);
              putPerfLong(initValue, name);
              return;
            }
            ByteBuffer b = createLong(name, initValue);
            b.order(ByteOrder.nativeOrder());
            counters.put(name, new Counter(false, b));
          }
        }
        break;

      case '[':
        break;
      case 'L':
        {
          if (desc.equals("Ljava/lang/String;")) {
            synchronized (counters) {
              Counter existing = counters.get(name);
              if (existing != null) {
                requireKind(existing, true, name);
                putPerfString(value != null ? (String) value : "", name);
                return;
              }
              byte[] buf;
              if (value != null) {
                buf = getStringBytes((String) value);
              } else {
                buf = new byte[PERF_STRING_LIMIT];
                buf[0] = '\0';
              }
              ByteBuffer b = createByteArray(name, buf);
              counters.put(name, new Counter(true, b));
            }
          }
        }
        break;
    }
  }

  /**
   * The bits a numeric counter starts with, in the form its getter reads back: floats and doubles
   * as their raw IEEE bits, booleans as 0 or 1, chars as their code.
   */
  private static long initialBits(char type, Object value) {
    if (value == null) {
      return 0L;
    }
    switch (type) {
      case 'Z':
        return ((Boolean) value) ? 1L : 0L;
      case 'C':
        return (Character) value;
      case 'F':
        return Float.floatToRawIntBits(((Number) value).floatValue());
      case 'D':
        return Double.doubleToRawLongBits(((Number) value).doubleValue());
      default:
        return ((Number) value).longValue();
    }
  }

  /**
   * The JVM refuses a second counter of the same name, so a redeployed probe that changed an
   * {@code @Export} field between a number and a String cannot get a counter of the new kind.
   */
  private static void requireKind(Counter existing, boolean string, String name) {
    if (existing.string != string) {
      throw new IllegalStateException(
          "perf counter "
              + name
              + " already exists as a "
              + (existing.string ? "string" : "number")
              + " and the JVM cannot replace it; rename the @Export field or restart the"
              + " application");
    }
  }

  private static ByteBuffer buffer(String name, boolean string) {
    Counter c = counters.get(name);
    if (c == null) {
      throw new IllegalStateException(
          "no perf counter " + name + " was created; is it an initialized @Export field?");
    }
    if (c.string != string) {
      throw new IllegalStateException(
          "perf counter " + name + " holds a " + (c.string ? "string" : "number"));
    }
    return c.buffer;
  }

  /** Return the value of integer perf. counter of given name. */
  @Override
  public int getPerfInt(String name) {
    return (int) getPerfLong(name);
  }

  /** Write the value of integer perf. counter of given name. */
  @Override
  public void putPerfInt(int value, String name) {
    putPerfLong(value, name);
  }

  /** Return the value of float perf. counter of given name. */
  @Override
  public float getPerfFloat(String name) {
    int val = getPerfInt(name);
    return Float.intBitsToFloat(val);
  }

  /** Write the value of float perf. counter of given name. */
  @Override
  public void putPerfFloat(float value, String name) {
    int i = Float.floatToRawIntBits(value);
    putPerfInt(i, name);
  }

  /** Return the value of double perf. counter of given name. */
  @Override
  public double getPerfDouble(String name) {
    return Double.longBitsToDouble(getPerfLong(name));
  }

  /** Write the value of double perf. counter of given name. */
  @Override
  public void putPerfDouble(double value, String name) {
    putPerfLong(Double.doubleToRawLongBits(value), name);
  }

  /** Return the value of long perf. counter of given name. */
  @Override
  @SuppressWarnings("SynchronizationOnLocalVariableOrMethodParameter")
  public long getPerfLong(String name) {
    ByteBuffer b = buffer(name, false);
    synchronized (b) {
      long l = b.getLong();
      b.rewind();
      return l;
    }
  }

  /** Write the value of long perf. counter of given name. */
  @Override
  @SuppressWarnings("SynchronizationOnLocalVariableOrMethodParameter")
  public void putPerfLong(long value, String name) {
    ByteBuffer b = buffer(name, false);
    synchronized (b) {
      b.putLong(value);
      b.rewind();
    }
  }

  /** Return the value of String perf. counter of given name. */
  @Override
  @SuppressWarnings("SynchronizationOnLocalVariableOrMethodParameter")
  public String getPerfString(String name) {
    ByteBuffer b = buffer(name, true);
    byte[] buf = new byte[b.limit()];
    byte t = 0;
    int i = 0;
    synchronized (b) {
      while (b.hasRemaining() && (t = b.get()) != '\0') {
        buf[i++] = t;
      }
      b.rewind();
    }
    return new String(buf, 0, i, StandardCharsets.UTF_8);
  }

  /** Write the value of String perf. counter of given name. */
  @Override
  @SuppressWarnings("SynchronizationOnLocalVariableOrMethodParameter")
  public void putPerfString(String value, String name) {
    ByteBuffer b = buffer(name, true);
    byte[] v = value.getBytes(StandardCharsets.UTF_8);
    synchronized (b) {
      // a value longer than the counter is cut at a character boundary, keeping the
      // terminating zero
      int len = Math.min(v.length, b.limit() - 1);
      if (len < v.length) {
        while (len > 0 && (v[len] & 0xC0) == 0x80) {
          len--;
        }
      }
      b.put(v, 0, len);
      b.put((byte) '\0');
      b.rewind();
    }
  }

  private static byte[] getStringBytes(String value) {
    byte[] v = value.getBytes(StandardCharsets.UTF_8);
    byte[] v1 = new byte[v.length + 1];
    System.arraycopy(v, 0, v1, 0, v.length);
    v1[v.length] = '\0';
    return v1;
  }

  private static ByteBuffer createLong(String name, long initValue) {
    try {
      initPerf();
      return (ByteBuffer) createLong.invoke(perf, name, V_Variable, V_None, initValue);
    } catch (RuntimeException e) {
      throw e;
    } catch (Exception e) {
      throw new IllegalStateException("Unable to create perf counter " + name, e);
    }
  }

  private static ByteBuffer createByteArray(String name, byte[] buf) {
    try {
      initPerf();
      return (ByteBuffer) createByteArray.invoke(perf, name, V_Variable, V_String, buf, buf.length);
    } catch (RuntimeException e) {
      throw e;
    } catch (Exception e) {
      throw new IllegalStateException("Unable to create perf counter " + name, e);
    }
  }

  private static synchronized void initPerf() throws Exception {
    if (perf != null) {
      return;
    }
    Class<?> perfClass;
    try {
      perfClass = Class.forName("jdk.internal.perf.Perf", true, null);
    } catch (ClassNotFoundException e) {
      perfClass = Class.forName("sun.misc.Perf", true, null);
    }
    Object instance = perfClass.getMethod("getPerf").invoke(null);
    createLong = perfClass.getMethod("createLong", String.class, int.class, int.class, long.class);
    createByteArray =
        perfClass.getMethod(
            "createByteArray", String.class, int.class, int.class, byte[].class, int.class);
    perf = instance;
  }
}
