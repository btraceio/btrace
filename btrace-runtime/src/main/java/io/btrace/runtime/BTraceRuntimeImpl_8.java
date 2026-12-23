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

import io.btrace.core.ArgsMap;
import io.btrace.core.comm.CommandListener;
import io.btrace.core.jfr.JfrEvent;
import java.lang.instrument.Instrumentation;
import java.lang.management.ManagementFactory;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import sun.reflect.CallerSensitive;
import sun.reflect.Reflection;

/**
 * Helper class used by BTrace built-in functions and also acts runtime "manager" for a specific
 * BTrace client and sends Commands to the CommandListener passed.
 *
 * @author A. Sundararajan
 * @author Christian Glencross (aggregation support)
 * @author Joachim Skeie (GC MBean support, advanced Deque manipulation)
 * @author KLynch
 */
@SuppressWarnings("deprecation")
public final class BTraceRuntimeImpl_8 extends BTraceRuntimeImplBase {
  public static final class Factory extends BTraceRuntimeImplFactory<BTraceRuntimeImpl_8> {
    public Factory() {
      super(new BTraceRuntimeImpl_8());
    }

    @Override
    public BTraceRuntimeImpl_8 getRuntime(
        String className, ArgsMap args, CommandListener cmdListener, Instrumentation inst) {
      return new BTraceRuntimeImpl_8(className, args, cmdListener, inst);
    }

    @Override
    public boolean isEnabled() {
      try {
        Class.forName("java.lang.Module");
        return false;
      } catch (ClassNotFoundException ignored) {
      }
      return true;
    }
  }

  private final Set<JfrEventFactoryImpl> eventFactories;

  private final boolean hasJfr;

  private final Method findBootstrapOrNullMtd;

  private static final class IsolatedBTraceClassLoader extends ClassLoader {
    IsolatedBTraceClassLoader(ClassLoader parent) {
      super(parent);
    }

    Class<?> define(String name, byte[] code) {
      return defineClass(name, code, 0, code.length);
    }
  }

  public BTraceRuntimeImpl_8() {
    boolean jfr = false;
    try {
      Class.forName("jdk.jfr.Event");
      jfr = true;
    } catch (Throwable t) {
    }
    hasJfr = jfr;
    eventFactories = hasJfr ? new java.util.concurrent.CopyOnWriteArraySet<>() : null;

    Method m = null;
    try {
      m = ClassLoader.class.getDeclaredMethod("findBootstrapClassOrNull", String.class);
      m.setAccessible(true);
    } catch (NoSuchMethodException | RuntimeException ignored) {
    }
    findBootstrapOrNullMtd = m;
  }

  public BTraceRuntimeImpl_8(
      String className, ArgsMap args, CommandListener cmdListener, Instrumentation inst) {
    super(className, args, cmdListener, inst);
    boolean jfr = false;
    try {
      Class.forName("jdk.jfr.Event");
      jfr = true;
    } catch (Throwable t) {
    }
    hasJfr = jfr;
    eventFactories = hasJfr ? new java.util.concurrent.CopyOnWriteArraySet<>() : null;

    Method m = null;
    try {
      m = ClassLoader.class.getDeclaredMethod("findBootstrapClassOrNull", String.class);
      m.setAccessible(true);
    } catch (NoSuchMethodException | RuntimeException ignored) {
    }
    findBootstrapOrNullMtd = m;
  }

  @Override
  public Class<?> defineClass(byte[] code) {
    try {
      // Use stack trace instead of Reflection.getCallerClass() to avoid
      // CallerSensitive annotation requirement (only works from bootstrap CL)
      StackTraceElement[] stack = Thread.currentThread().getStackTrace();
      // stack[0] = getStackTrace, stack[1] = defineClass (this method), stack[2] = caller
      String callerClassName = stack.length > 2 ? stack[2].getClassName() : null;
      if (callerClassName == null || !callerClassName.startsWith("io.btrace.")) {
        throw new SecurityException("BTrace defineClass");
      }
      // Always define the probe in a fresh, isolated ClassLoader parented to the app CL.
      // This makes the probe class unloadable once the probe's MethodHandles and its
      // BTraceProbe.probeClass reference are cleared on unregister, while allowing the
      // probe to access the DSL and other agent classes.
      ClassLoader parent = BTraceRuntimeImpl_8.class.getClassLoader();
      if (parent == null) {
        parent = Thread.currentThread().getContextClassLoader();
      }
      IsolatedBTraceClassLoader loader = new IsolatedBTraceClassLoader(parent);
      loader.define(getClassName(), code);
      return Class.forName(getClassName(), true, loader);
    } catch (Throwable failure) {
      throw definitionFailureForTest(failure);
    }
  }

  static IllegalStateException definitionFailureForTest(Throwable failure) {
    return DefineClassSupport.failure("Java 8 runtime", failure);
  }

  @CallerSensitive
  @Override
  public Class<?> getCallerClass(int stackDec) {
    int depth = stackDec + 1;
    Class<?> c = Reflection.getCallerClass(depth);
    // a probe on this JVM lives in the auxiliary package, one frame per handler hop: the guarded
    // entry and, since the guarded-handler split, its unguarded body. Skip every auxiliary frame
    // so the counted depth lands on the traced code, like the StackWalker walks of the JDK 9+
    // implementations do.
    while (c != null && c.getName().startsWith("io.btrace.runtime.auxiliary.")) {
      depth++;
      c = Reflection.getCallerClass(depth);
    }
    return c;
  }

  @Override
  public long processId() {
    // JDK 8 has no ProcessHandle; the runtime bean's name is "<pid>@<host>" on HotSpot
    String name = ManagementFactory.getRuntimeMXBean().getName();
    int at = name.indexOf('@');
    try {
      return Long.parseLong(at > 0 ? name.substring(0, at) : name);
    } catch (NumberFormatException e) {
      return -1;
    }
  }

  /**
   * The current thread's frame classes in one stack walk. A {@code SecurityManager} subclass is
   * only used for its {@code getClassContext()}; it is never installed.
   */
  private static final class FrameClasses extends SecurityManager {
    Class<?>[] get() {
      return getClassContext();
    }
  }

  private static final FrameClasses FRAME_CLASSES = newFrameClasses();

  private static FrameClasses newFrameClasses() {
    try {
      return new FrameClasses();
    } catch (SecurityException e) { // swallow: an installed security manager forbids it; walk below
      return null;
    }
  }

  @CallerSensitive
  @Override
  protected Class<?>[] stackClasses() {
    if (FRAME_CLASSES != null) {
      // one walk; the first frames (FrameClasses, this runtime) are skipped by pickCaller
      return FRAME_CLASSES.get();
    }
    // Reflection.getCallerClass(depth) walks from the top each time, so this costs O(depth^2)
    List<Class<?>> classes = new ArrayList<>();
    // depth 0 is Reflection itself
    for (int depth = 1; ; depth++) {
      Class<?> c = Reflection.getCallerClass(depth);
      if (c == null) {
        break;
      }
      classes.add(c);
    }
    return classes.toArray(new Class<?>[0]);
  }

  @Override
  public JfrEvent.Factory createEventFactory(JfrEvent.Template template) {
    if (hasJfr) {
      JfrEventFactoryImpl factory = new JfrEventFactoryImpl(template);
      eventFactories.add(factory);
      return factory;
    }
    return () -> JfrEvent.EMPTY;
  }

  @Override
  public boolean isBootstrapClass(String className) {
    try {
      return findBootstrapOrNullMtd != null
          && findBootstrapOrNullMtd.invoke(ClassLoader.getSystemClassLoader(), className) != null;
    } catch (IllegalAccessException | InvocationTargetException ignored) {
    }
    return false;
  }

  @Override
  protected void cleanupRuntime() {
    if (hasJfr) {
      for (JfrEventFactoryImpl factory : eventFactories) {
        factory.unregister();
      }
      eventFactories.clear();
    }
  }

  @Override
  public int version() {
    return 7;
  }
}
