/*
 * Copyright (c) 2019, 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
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

import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.InaccessibleObjectException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import io.btrace.core.ArgsMap;
import io.btrace.core.BTraceRuntime;
import io.btrace.core.comm.CommandListener;
import io.btrace.core.jfr.JfrEvent;
import io.btrace.runtime.auxiliary.Auxiliary;

/**
 * Helper class used by BTrace built-in functions and also acts runtime "manager" for a specific
 * BTrace client and sends Commands to the CommandListener passed.
 *
 * @author A. Sundararajan
 * @author Christian Glencross (aggregation support)
 * @author Joachim Skeie (GC MBean support, advanced Deque manipulation)
 * @author KLynch
 */
public final class BTraceRuntimeImpl_9 extends BTraceRuntimeImplBase {
  public static final class Factory extends BTraceRuntimeImplFactory<BTraceRuntimeImpl_9> {
    public Factory() {
      super(new BTraceRuntimeImpl_9());
    }

    @Override
    public BTraceRuntimeImpl_9 getRuntime(
        String className, ArgsMap args, CommandListener cmdListener, Instrumentation inst) {
      return new BTraceRuntimeImpl_9(className, args, cmdListener, inst);
    }

    @Override
    public boolean isEnabled() {
      Runtime.Version version = Runtime.version();
      int major = version.version().get(0);
      return major == 9 || major == 10;
    }
  }

  private final Method findBootstrapOrNullMtd;

  public BTraceRuntimeImpl_9() {
    fixExports(BTraceRuntime.instrumentation);

    Method m = null;
    try {
      m = ClassLoader.class.getDeclaredMethod("findBootstrapClassOrNull", String.class);
      m.setAccessible(true);
    } catch (NoSuchMethodException | InaccessibleObjectException ignored) {}
    findBootstrapOrNullMtd = m;
  }

  public BTraceRuntimeImpl_9(
      String className, ArgsMap args, CommandListener cmdListener, Instrumentation inst) {
    super(className, args, cmdListener, fixExports(inst));

    Method m = null;
    try {
      m = ClassLoader.class.getDeclaredMethod("findBootstrapClassOrNull", String.class);
      m.setAccessible(true);
    } catch (NoSuchMethodException | InaccessibleObjectException ignored) {}
    findBootstrapOrNullMtd = m;
  }

  private static Instrumentation fixExports(Instrumentation instr) {
    Set<Module> myModules = Collections.singleton(BTraceRuntimeImpl_9.class.getModule());
    if (instr != null) {
      instr.redefineModule(
          String.class.getModule(),
          Collections.emptySet(),
          Map.of("jdk.internal.reflect", myModules),
          Collections.singletonMap("java.lang", myModules),
          Collections.emptySet(),
          Collections.emptyMap());
    }
    return instr;
  }

  @Override
  public Class<?> defineClass(byte[] code) {
    try {
      // Use StackWalker instead of Reflection.getCallerClass() to avoid
      // CallerSensitive annotation requirement (only works from bootstrap CL)
      Class<?> caller =
          StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
              .walk(frames -> frames.skip(1).findFirst())
              .map(StackWalker.StackFrame::getDeclaringClass)
              .orElse(null);
      if (caller == null || !caller.getName().startsWith("io.btrace.")) {
        throw new SecurityException("unsafe defineClass");
      }

      // Define the probe inside a fresh per-probe anchor class in a new unnamed
      // ClassLoader. The probe ends up in that loader; once we drop our references
      // and the HandlerRepository evicts its MethodHandles, the loader becomes
      // unreachable and the probe class is unloadable.
      // Pass the ClassLoader that can see BTraceUtils and other agent classes.
      ClassLoader parent = BTraceRuntimeImpl_9.class.getClassLoader();
      if (parent == null) {
        // If BTraceRuntimeImpl_9 is in bootstrap, use the current thread's context CL
        parent = Thread.currentThread().getContextClassLoader();
      }
      Class<?> anchor = ProbeAnchor.defineAnchor(parent);
      Class<?> clz =
          MethodHandles.privateLookupIn(anchor, MethodHandles.lookup()).defineClass(code);
      // initialize the class by creating a dummy instance
      clz.getConstructor().newInstance();
      return clz;
    } catch (Throwable failure) {
      throw definitionFailureForTest(failure);
    }
  }

  static IllegalStateException definitionFailureForTest(Throwable failure) {
    return DefineClassSupport.failure("Java 9 runtime", failure);
  }

  /**
   * Test-only helper: load the provided class bytes into the shared {@code Auxiliary}
   * loader via {@code privateLookupIn}. Used by instrumentation unit tests that inspect
   * rewritten probe bytecode alongside the agent's own classes; production probe loading
   * goes through {@link #defineClass(byte[])} which isolates each probe in its own loader.
   */
  public static Class<?> defineClassInAuxiliary(byte[] code) {
    try {
      Class<?> clz =
          MethodHandles.privateLookupIn(Auxiliary.class, MethodHandles.lookup()).defineClass(code);
      // initialize the class by creating a dummy instance
      clz.getConstructor().newInstance();
      return clz;
    } catch (Throwable failure) {
      throw definitionFailureForTest(failure);
    }
  }

  @Override
  public ClassLoader getCallerClassLoader(int stackDec) {
    AtomicInteger cont = new AtomicInteger(stackDec);
    AtomicReference<ClassLoader> cl = new AtomicReference<>(null);
    StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
        .forEach(
            f -> {
              if (f.getClassName().startsWith("io.btrace.runtime.auxiliary.")) {
                return;
              }
              if (cont.getAndDecrement() == 0) {
                cl.compareAndSet(null, f.getDeclaringClass().getClassLoader());
              }
            });
    return cl.get();
  }

  @Override
  public long processId() {
    return ProcessHandle.current().pid();
  }

  @Override
  protected Class<?>[] stackClasses() {
    return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
        .walk(s -> s.map(StackWalker.StackFrame::getDeclaringClass).toArray(Class<?>[]::new));
  }

  @Override
  public Class<?> getCallerClass(int stackDec) {
    AtomicInteger cont = new AtomicInteger(stackDec);
    AtomicReference<Class<?>> cl = new AtomicReference<>(null);
    StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
        .forEach(
            f -> {
              if (f.getClassName().startsWith("io.btrace.runtime.auxiliary.")) {
                return;
              }
              if (cont.getAndDecrement() == 0) {
                cl.compareAndSet(null, f.getDeclaringClass());
              }
            });
    return cl.get();
  }

  @Override
  public int version() {
    return 9;
  }

  @Override
  public JfrEvent.Factory createEventFactory(JfrEvent.Template template) {
    return () -> JfrEvent.EMPTY;
  }

  @Override
  public boolean isBootstrapClass(String className) {
    try {
      return findBootstrapOrNullMtd != null
          && findBootstrapOrNullMtd.invoke(ClassLoader.getSystemClassLoader(), className) != null;
    } catch (IllegalAccessException | InvocationTargetException ignored) {}
    return false;
  }

}
