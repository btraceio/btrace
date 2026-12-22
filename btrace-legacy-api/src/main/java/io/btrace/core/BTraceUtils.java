/*
 * Copyright (c) 2008, 2015, Oracle and/or its affiliates. All rights reserved.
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
package io.btrace.core;

import io.btrace.core.jfr.JfrEvent;
import java.io.Serializable;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.management.MemoryUsage;
import java.lang.ref.Reference;
import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * The {@code BTraceUtils} API of BTrace 3.0 and earlier, kept so old scripts still compile.
 *
 * <p>Only the compiler sees this class. Every method is {@code native} and has no body: the agent
 * rewrites each call when it loads the probe, to the core DSL ({@link io.btrace.BTrace}) or to a
 * method of an extension service, as each method's documentation says. A probe whose call cannot be
 * rewritten, because the extension is not installed, is refused.
 *
 * @deprecated Use {@link io.btrace.BTrace} and the extension services.
 */
@Deprecated
public final class BTraceUtils {
  /**
   * The extensions whose services replace a method. The compiler reads them to warn that the probe
   * needs those extensions.
   */
  @Retention(RetentionPolicy.CLASS)
  @Target(ElementType.METHOD)
  public @interface MovedTo {
    /** The extension ids: the one whose service replaces the method, then any it also calls. */
    String[] extension();
  }

  private BTraceUtils() {}

  /** Rewritten to {@code io.btrace.BTrace.$}. */
  public static native String $(int p0);

  /** Rewritten to {@code io.btrace.BTrace.$length}. */
  public static native int $length();

  /**
   * Rewritten to {@code io.btrace.utils.ClassInfoService.accessFlags} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int accessFlags(Class<?> p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.accessFlags} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native int accessFlags(Field p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.addAndGet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int addAndGet(AtomicInteger p0, int p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.addAndGet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long addAndGet(AtomicLong p0, long p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.addLast} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <V> void addLast(Deque<V> p0, V p1);

  /**
   * Rewritten to {@code io.btrace.utils.RuntimeInfoService.availableProcessors} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long availableProcessors();

  /**
   * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.bootClassPath} (extension {@code
   * btrace-sysprops}).
   */
  @MovedTo(extension = "btrace-sysprops")
  public static native String bootClassPath();

  /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Byte box(byte p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Character box(char p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Double box(double p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Float box(float p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Integer box(int p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Long box(long p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Short box(short p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Boolean box(boolean p0);

  /**
   * Rewritten to {@code io.btrace.classloader.ClassLoaderService.classForName} (extension {@code
   * btrace-classloader}).
   */
  @MovedTo(extension = "btrace-classloader")
  public static native Class classForName(String p0);

  /**
   * Rewritten to {@code io.btrace.classloader.ClassLoaderService.classForName} (extension {@code
   * btrace-classloader}).
   */
  @MovedTo(extension = "btrace-classloader")
  public static native Class classForName(String p0, ClassLoader p1);

  /**
   * Rewritten to {@code io.btrace.utils.ClassInfoService.classOf} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native Class<?> classOf(Object p0);

  /**
   * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.classPath} (extension {@code
   * btrace-sysprops}).
   */
  @MovedTo(extension = "btrace-sysprops")
  public static native String classPath();

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.clear} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <K, V> void clear(Map<K, V> p0);

  /**
   * Rewritten to {@code io.btrace.utils.SpeculationService.commit} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native void commit(int p0);

  /**
   * Rewritten to {@code io.btrace.memory.MemoryService.committed} (extension {@code
   * btrace-memory}).
   */
  @MovedTo(extension = "btrace-memory")
  public static native long committed(MemoryUsage p0);

  /** Rewritten to {@code io.btrace.BTrace.compare}. */
  public static native boolean compare(Object p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.compareAndSet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean compareAndSet(AtomicInteger p0, int p1, int p2);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.compareAndSet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean compareAndSet(AtomicLong p0, long p1, long p2);

  /**
   * Rewritten to {@code io.btrace.utils.TextService.compareTo} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int compareTo(String p0, String p1);

  /**
   * Rewritten to {@code io.btrace.utils.TextService.compareToIgnoreCase} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int compareToIgnoreCase(String p0, String p1);

  /** Rewritten to {@code io.btrace.BTrace.concat}. */
  public static native String concat(String p0, String p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.contains} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <E> boolean contains(Collection<E> p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.contains} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean contains(Object[] p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.containsKey} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <K, V> boolean containsKey(Map<K, V> p0, K p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.containsValue} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <K, V> boolean containsValue(Map<K, V> p0, V p1);

  /**
   * Rewritten to {@code io.btrace.classloader.ClassLoaderService.contextClassLoader} (extension
   * {@code btrace-classloader}).
   */
  @MovedTo(extension = "btrace-classloader")
  public static native ClassLoader contextClassLoader();

  /** Rewritten to {@code io.btrace.BTrace.currentThread}. */
  public static native Thread currentThread();

  /**
   * Rewritten to {@code io.btrace.utils.RuntimeInfoService.currentThreadCpuTime} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long currentThreadCpuTime();

  /**
   * Rewritten to {@code io.btrace.utils.RuntimeInfoService.currentThreadUserTime} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long currentThreadUserTime();

  /**
   * Rewritten to {@code io.btrace.threads.ThreadsService.daemonThreadCount} (extension {@code
   * btrace-threads}).
   */
  @MovedTo(extension = "btrace-threads")
  public static native long daemonThreadCount();

  /**
   * Rewritten to {@code io.btrace.threads.ThreadsService.deadlocks} (extension {@code
   * btrace-threads}).
   */
  @MovedTo(extension = "btrace-threads")
  public static native void deadlocks();

  /**
   * Rewritten to {@code io.btrace.threads.ThreadsService.deadlocks} (extension {@code
   * btrace-threads}).
   */
  @MovedTo(extension = "btrace-threads")
  public static native void deadlocks(boolean p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.declaringClass} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native Class<?> declaringClass(Field p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.decrementAndGet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int decrementAndGet(AtomicInteger p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.decrementAndGet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long decrementAndGet(AtomicLong p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.deref} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native Object deref(Reference p0);

  /**
   * Rewritten to {@code io.btrace.utils.SpeculationService.discard} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native void discard(int p0);

  /** Rewritten to {@code io.btrace.dump.DumpService.dumpHeap} (extension {@code btrace-dump}). */
  @MovedTo(extension = "btrace-dump")
  public static native void dumpHeap(String p0);

  /** Rewritten to {@code io.btrace.dump.DumpService.dumpHeap} (extension {@code btrace-dump}). */
  @MovedTo(extension = "btrace-dump")
  public static native void dumpHeap(String p0, boolean p1);

  /** Rewritten to {@code io.btrace.BTrace.endsWith}. */
  public static native boolean endsWith(String p0, String p1);

  /** Rewritten to {@code io.btrace.BTrace.exit}. */
  public static native void exit();

  /** Rewritten to {@code io.btrace.BTrace.exit}. */
  public static native void exit(int p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.exp} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native double exp(double p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.field} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native Field field(Class<?> p0, String p1);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.field} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native Field field(Class<?> p0, String p1, boolean p2);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.field} (extension {@code
   * btrace-reflection}), with the class looked up by {@code
   * io.btrace.classloader.ClassLoaderService.classForName} (extension {@code btrace-classloader}).
   */
  @MovedTo(extension = {"btrace-reflection", "btrace-classloader"})
  public static native Field field(String p0, String p1);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.field} (extension {@code
   * btrace-reflection}), with the class looked up by {@code
   * io.btrace.classloader.ClassLoaderService.classForName} (extension {@code btrace-classloader}).
   */
  @MovedTo(extension = {"btrace-reflection", "btrace-classloader"})
  public static native Field field(String p0, String p1, boolean p2);

  /**
   * Rewritten to {@code io.btrace.memory.MemoryService.finalizationCount} (extension {@code
   * btrace-memory}).
   */
  @MovedTo(extension = "btrace-memory")
  public static native long finalizationCount();

  /**
   * Rewritten to {@code io.btrace.memory.MemoryService.freeMemory} (extension {@code
   * btrace-memory}).
   */
  @MovedTo(extension = "btrace-memory")
  public static native long freeMemory();

  /**
   * Rewritten to {@code io.btrace.jvmcontrol.JvmControlService.gc} (extension {@code
   * btrace-jvmcontrol}).
   */
  @MovedTo(extension = "btrace-jvmcontrol")
  public static native void gc();

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.get} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native Object get(Field p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.get} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native Object get(Field p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.get} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <K, V> V get(Map<K, V> p0, K p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.get} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int get(AtomicInteger p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.get} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long get(AtomicLong p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.getAndAdd} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int getAndAdd(AtomicInteger p0, int p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.getAndAdd} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long getAndAdd(AtomicLong p0, long p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.getAndDecrement} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int getAndDecrement(AtomicInteger p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.getAndDecrement} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long getAndDecrement(AtomicLong p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.getAndIncrement} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int getAndIncrement(AtomicInteger p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.getAndIncrement} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long getAndIncrement(AtomicLong p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.getAndSet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int getAndSet(AtomicInteger p0, int p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.getAndSet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long getAndSet(AtomicLong p0, long p1);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getBoolean} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native boolean getBoolean(Field p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getBoolean} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native boolean getBoolean(Field p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getByte} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native byte getByte(Field p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getByte} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native byte getByte(Field p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getChar} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native char getChar(Field p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getChar} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native char getChar(Field p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.utils.ClassInfoService.getComponentType} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native Class<?> getComponentType(Class<?> p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getDouble} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native double getDouble(Field p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getDouble} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native double getDouble(Field p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getFloat} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native float getFloat(Field p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getFloat} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native float getFloat(Field p0, Object p1);

  /** Rewritten to {@code io.btrace.BTrace.getInstrumentationLevel}. */
  public static native int getInstrumentationLevel();

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getInt} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native int getInt(Field p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getInt} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native int getInt(Field p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getLong} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native long getLong(Field p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getLong} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native long getLong(Field p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getShort} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native short getShort(Field p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.getShort} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native short getShort(Field p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.utils.ClassInfoService.getSuperclass} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native Class<?> getSuperclass(Class<?> p0);

  /**
   * Rewritten to {@code io.btrace.memory.MemoryService.getTotalGcTime} (extension {@code
   * btrace-memory}).
   */
  @MovedTo(extension = "btrace-memory")
  public static native long getTotalGcTime();

  /**
   * Rewritten to {@code io.btrace.env.EnvironmentService.getenv} (extension {@code btrace-env}).
   */
  @MovedTo(extension = "btrace-env")
  public static native Map<String, String> getenv();

  /**
   * Rewritten to {@code io.btrace.env.EnvironmentService.getenv} (extension {@code btrace-env}).
   */
  @MovedTo(extension = "btrace-env")
  public static native String getenv(String p0);

  /**
   * Rewritten to {@code io.btrace.utils.RuntimeInfoService.getpid} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int getpid();

  /**
   * Rewritten to {@code io.btrace.utils.ClassInfoService.hash} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int hash(Object p0);

  /**
   * Rewritten to {@code io.btrace.memory.MemoryService.heapUsage} (extension {@code
   * btrace-memory}).
   */
  @MovedTo(extension = "btrace-memory")
  public static native MemoryUsage heapUsage();

  /**
   * Rewritten to {@code io.btrace.utils.StackService.holdsLock} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean holdsLock(Object p0);

  /** Rewritten to {@code io.btrace.BTrace.identity}. */
  public static native int identityHashCode(Object p0);

  /** Rewritten to {@code io.btrace.BTrace.identityStr}. */
  public static native String identityStr(Object p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.incrementAndGet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int incrementAndGet(AtomicInteger p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.incrementAndGet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long incrementAndGet(AtomicLong p0);

  /** Rewritten to {@code io.btrace.utils.TextService.indexOf} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native int indexOf(String p0, String p1);

  /** Rewritten to {@code io.btrace.memory.MemoryService.init} (extension {@code btrace-memory}). */
  @MovedTo(extension = "btrace-memory")
  public static native long init(MemoryUsage p0);

  /** Rewritten to {@code io.btrace.BTrace.instanceOf}. */
  public static native boolean instanceOf(Object p0, String p1);

  /**
   * Rewritten to {@code io.btrace.utils.ClassInfoService.isArray} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean isArray(Class<?> p0);

  /**
   * Rewritten to {@code io.btrace.utils.ClassInfoService.isAssignableFrom} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean isAssignableFrom(Class<?> p0, Class<?> p1);

  /**
   * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.isBootClassPathSupported}
   * (extension {@code btrace-sysprops}).
   */
  @MovedTo(extension = "btrace-sysprops")
  public static native boolean isBootClassPathSupported();

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.isEmpty} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <E> boolean isEmpty(Collection<E> p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.isEmpty} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <K, V> boolean isEmpty(Map<K, V> p0);

  /**
   * Rewritten to {@code io.btrace.utils.NumbersService.isInfinite} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean isInfinite(double p0);

  /**
   * Rewritten to {@code io.btrace.utils.NumbersService.isInfinite} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean isInfinite(float p0);

  /**
   * Rewritten to {@code io.btrace.utils.ClassInfoService.isInstance} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean isInstance(Class<?> p0, Object p1);

  /**
   * Rewritten to {@code io.btrace.utils.ClassInfoService.isInterface} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean isInterface(Class<?> p0);

  /**
   * Rewritten to {@code io.btrace.utils.StackService.isInteruppted} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean isInteruppted();

  /** Rewritten to {@code io.btrace.utils.NumbersService.isNaN} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native boolean isNaN(double p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.isNaN} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native boolean isNaN(float p0);

  /**
   * Rewritten to {@code io.btrace.utils.ClassInfoService.isPrimitive} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean isPrimitive(Class<?> p0);

  /** Rewritten to {@code io.btrace.utils.StackService.jstack} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native void jstack();

  /** Rewritten to {@code io.btrace.utils.StackService.jstack} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native void jstack(int p0);

  /** Rewritten to {@code io.btrace.utils.StackService.jstack} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native void jstack(Throwable p0);

  /** Rewritten to {@code io.btrace.utils.StackService.jstack} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native void jstack(Throwable p0, int p1);

  /**
   * Rewritten to {@code io.btrace.threads.ThreadsService.jstackAll} (extension {@code
   * btrace-threads}).
   */
  @MovedTo(extension = "btrace-threads")
  public static native void jstackAll();

  /**
   * Rewritten to {@code io.btrace.threads.ThreadsService.jstackAll} (extension {@code
   * btrace-threads}).
   */
  @MovedTo(extension = "btrace-threads")
  public static native void jstackAll(int p0);

  /**
   * Rewritten to {@code io.btrace.threads.ThreadsService.jstackAllStr} (extension {@code
   * btrace-threads}).
   */
  @MovedTo(extension = "btrace-threads")
  public static native String jstackAllStr();

  /**
   * Rewritten to {@code io.btrace.threads.ThreadsService.jstackAllStr} (extension {@code
   * btrace-threads}).
   */
  @MovedTo(extension = "btrace-threads")
  public static native String jstackAllStr(int p0);

  /**
   * Rewritten to {@code io.btrace.utils.StackService.jstackStr} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native String jstackStr();

  /**
   * Rewritten to {@code io.btrace.utils.StackService.jstackStr} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native String jstackStr(int p0);

  /**
   * Rewritten to {@code io.btrace.utils.StackService.jstackStr} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native String jstackStr(Throwable p0);

  /**
   * Rewritten to {@code io.btrace.utils.StackService.jstackStr} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native String jstackStr(Throwable p0, int p1);

  /**
   * Rewritten to {@code io.btrace.utils.TextService.lastIndexOf} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int lastIndexOf(String p0, String p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.lazySet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native void lazySet(AtomicInteger p0, int p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.lazySet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native void lazySet(AtomicLong p0, long p1);

  /** Rewritten to {@code io.btrace.BTrace.length}. */
  public static native int length(String p0);

  /**
   * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.libraryPath} (extension {@code
   * btrace-sysprops}).
   */
  @MovedTo(extension = "btrace-sysprops")
  public static native String libraryPath();

  /**
   * Rewritten to {@code io.btrace.classloader.ClassLoaderService.loader} (extension {@code
   * btrace-classloader}).
   */
  @MovedTo(extension = "btrace-classloader")
  public static native ClassLoader loader(Class<?> p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.log} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native double log(double p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.log10} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native double log10(double p0);

  /** Rewritten to {@code io.btrace.BTrace.matches}. */
  public static native boolean matches(String p0, String p1);

  /** Rewritten to {@code io.btrace.utils.TextService.matches} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native boolean matches(Pattern p0, String p1);

  /** Rewritten to {@code io.btrace.memory.MemoryService.max} (extension {@code btrace-memory}). */
  @MovedTo(extension = "btrace-memory")
  public static native long max(MemoryUsage p0);

  /**
   * Rewritten to {@code io.btrace.memory.MemoryService.maxMemory} (extension {@code
   * btrace-memory}).
   */
  @MovedTo(extension = "btrace-memory")
  public static native long maxMemory();

  /**
   * Rewritten to {@code io.btrace.utils.ClassInfoService.name} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native String name(Class<?> p0);

  /** Rewritten to {@code io.btrace.BTrace.threadName}. */
  public static native String name(Thread p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.name} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native String name(Field p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.newAtomicInteger} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native AtomicInteger newAtomicInteger(int p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.newAtomicLong} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native AtomicLong newAtomicLong(long p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.newDeque} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <V> Deque<V> newDeque();

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.newHashMap} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <K, V> Map<K, V> newHashMap();

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.newWeakMap} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <K, V> Map<K, V> newWeakMap();

  /**
   * Rewritten to {@code io.btrace.memory.MemoryService.nonHeapUsage} (extension {@code
   * btrace-memory}).
   */
  @MovedTo(extension = "btrace-memory")
  public static native MemoryUsage nonHeapUsage();

  /**
   * Rewritten to {@code io.btrace.classloader.ClassLoaderService.parentLoader} (extension {@code
   * btrace-classloader}).
   */
  @MovedTo(extension = "btrace-classloader")
  public static native ClassLoader parentLoader(ClassLoader p0);

  /**
   * Rewritten to {@code io.btrace.utils.NumbersService.parseBoolean} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean parseBoolean(String p0);

  /**
   * Rewritten to {@code io.btrace.utils.NumbersService.parseByte} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native byte parseByte(String p0);

  /**
   * Rewritten to {@code io.btrace.utils.NumbersService.parseDouble} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native double parseDouble(String p0);

  /**
   * Rewritten to {@code io.btrace.utils.NumbersService.parseFloat} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native float parseFloat(String p0);

  /**
   * Rewritten to {@code io.btrace.utils.NumbersService.parseInt} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int parseInt(String p0);

  /**
   * Rewritten to {@code io.btrace.utils.NumbersService.parseLong} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long parseLong(String p0);

  /**
   * Rewritten to {@code io.btrace.utils.NumbersService.parseShort} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native short parseShort(String p0);

  /** Rewritten to {@code io.btrace.utils.TextService.pattern} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Pattern pattern(String p0);

  /** Rewritten to {@code io.btrace.utils.TextService.pattern} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Pattern pattern(String p0, int p1);

  /**
   * Rewritten to {@code io.btrace.threads.ThreadsService.peakThreadCount} (extension {@code
   * btrace-threads}).
   */
  @MovedTo(extension = "btrace-threads")
  public static native long peakThreadCount();

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.peek} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <V> V peek(Deque<V> p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.peekFirst} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <V> V peekFirst(Deque<V> p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.peekLast} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <V> V peekLast(Deque<V> p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.poll} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <V> V poll(Deque<V> p0);

  /** Rewritten to {@code io.btrace.BTrace.print}. */
  public static native void print(char p0);

  /** Rewritten to {@code io.btrace.BTrace.print}. */
  public static native void print(double p0);

  /** Rewritten to {@code io.btrace.BTrace.print}. */
  public static native void print(float p0);

  /** Rewritten to {@code io.btrace.BTrace.print}. */
  public static native void print(int p0);

  /** Rewritten to {@code io.btrace.BTrace.print}. */
  public static native void print(long p0);

  /** Rewritten to {@code io.btrace.BTrace.print}. */
  public static native void print(Object p0);

  /** Rewritten to {@code io.btrace.BTrace.print}. */
  public static native void print(boolean p0);

  /** Rewritten to {@code io.btrace.BTrace.printArray}. */
  public static native void printArray(Object[] p0);

  /**
   * Rewritten to {@code io.btrace.env.EnvironmentService.printEnv} (extension {@code btrace-env}).
   */
  @MovedTo(extension = "btrace-env")
  public static native void printEnv();

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.printFields} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native void printFields(Object p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.printFields} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native void printFields(Object p0, boolean p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.printMap} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native void printMap(Map p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.printNumber} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native void printNumber(String p0, Number p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.printNumberMap} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native void printNumberMap(String p0, Map<String, ? extends Number> p1);

  /**
   * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.printProperties} (extension
   * {@code btrace-sysprops}).
   */
  @MovedTo(extension = "btrace-sysprops")
  public static native void printProperties();

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.printStaticFields} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native void printStaticFields(Class<?> p0);

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.printStaticFields} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native void printStaticFields(Class<?> p0, boolean p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.printStringMap} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native void printStringMap(String p0, Map<String, String> p1);

  /**
   * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.printVmArguments} (extension
   * {@code btrace-sysprops}).
   */
  @MovedTo(extension = "btrace-sysprops")
  public static native void printVmArguments();

  /** Rewritten to {@code io.btrace.BTrace.println}. */
  public static native void println();

  /** Rewritten to {@code io.btrace.BTrace.println}. */
  public static native void println(char p0);

  /** Rewritten to {@code io.btrace.BTrace.println}. */
  public static native void println(double p0);

  /** Rewritten to {@code io.btrace.BTrace.println}. */
  public static native void println(float p0);

  /** Rewritten to {@code io.btrace.BTrace.println}. */
  public static native void println(int p0);

  /** Rewritten to {@code io.btrace.BTrace.println}. */
  public static native void println(long p0);

  /** Rewritten to {@code io.btrace.BTrace.println}. */
  public static native void println(Object p0);

  /** Rewritten to {@code io.btrace.BTrace.println}. */
  public static native void println(boolean p0);

  /** Rewritten to {@code io.btrace.BTrace.probeClass}. */
  public static native Class<?> probeClass();

  /** Rewritten to {@code io.btrace.BTrace.probeLine}. */
  public static native int probeLine();

  /** Rewritten to {@code io.btrace.BTrace.probeMethod}. */
  public static native String probeMethod();

  /**
   * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.properties} (extension {@code
   * btrace-sysprops}).
   */
  @MovedTo(extension = "btrace-sysprops")
  public static native Properties properties();

  /**
   * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.property} (extension {@code
   * btrace-sysprops}).
   */
  @MovedTo(extension = "btrace-sysprops")
  public static native String property(String p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.push} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <V> void push(Deque<V> p0, V p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.put} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <K, V> V put(Map<K, V> p0, K p1, V p2);

  /**
   * Rewritten to {@code io.btrace.utils.NumbersService.random} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native double random();

  /** Rewritten to {@code io.btrace.utils.TextService.regexp} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Pattern regexp(String p0);

  /** Rewritten to {@code io.btrace.utils.TextService.regexp} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native Pattern regexp(String p0, int p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.remove} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <K, V> V remove(Map<K, V> p0, K p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.removeFirst} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <V> V removeFirst(Deque<V> p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.removeLast} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <V> V removeLast(Deque<V> p0);

  /**
   * Rewritten to {@code io.btrace.jvmcontrol.JvmControlService.runFinalization} (extension {@code
   * btrace-jvmcontrol}).
   */
  @MovedTo(extension = "btrace-jvmcontrol")
  public static native void runFinalization();

  /** Rewritten to {@code io.btrace.dump.DumpService.serialize} (extension {@code btrace-dump}). */
  @MovedTo(extension = "btrace-dump")
  public static native void serialize(Serializable p0, String p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.set} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native void set(AtomicInteger p0, int p1);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.set} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native void set(AtomicLong p0, long p1);

  /** Rewritten to {@code io.btrace.BTrace.setInstrumentationLevel}. */
  public static native void setInstrumentationLevel(int p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.size} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <E> int size(Collection<E> p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.size} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native <K, V> int size(Map<K, V> p0);

  /** Rewritten to {@code io.btrace.BTrace.size}. */
  public static native long sizeof(Object p0);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.softRef} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native SoftReference softRef(Object p0);

  /**
   * Rewritten to {@code io.btrace.utils.SpeculationService.speculate} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native void speculate(int p0);

  /**
   * Rewritten to {@code io.btrace.utils.SpeculationService.speculation} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native int speculation();

  /** Rewritten to {@code io.btrace.BTrace.startsWith}. */
  public static native boolean startsWith(String p0, String p1);

  /** Rewritten to {@code io.btrace.BTrace.str}. */
  public static native String str(char p0);

  /** Rewritten to {@code io.btrace.BTrace.str}. */
  public static native String str(double p0);

  /** Rewritten to {@code io.btrace.BTrace.str}. */
  public static native String str(float p0);

  /** Rewritten to {@code io.btrace.BTrace.str}. */
  public static native String str(int p0);

  /** Rewritten to {@code io.btrace.BTrace.str}. */
  public static native String str(long p0);

  /** Rewritten to {@code io.btrace.BTrace.str}. */
  public static native String str(Object p0);

  /** Rewritten to {@code io.btrace.BTrace.str}. */
  public static native String str(boolean p0);

  /** Rewritten to {@code io.btrace.BTrace.str}. */
  public static native String str(Object[] p0);

  /** Rewritten to {@code io.btrace.BTrace.concat}. */
  public static native String strcat(String p0, String p1);

  /** Rewritten to {@code io.btrace.utils.TextService.strcmp} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native int strcmp(String p0, String p1);

  /** Rewritten to {@code io.btrace.utils.TextService.stricmp} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native int stricmp(String p0, String p1);

  /** Rewritten to {@code io.btrace.BTrace.length}. */
  public static native int strlen(String p0);

  /** Rewritten to {@code io.btrace.utils.TextService.strstr} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native int strstr(String p0, String p1);

  /** Rewritten to {@code io.btrace.BTrace.substr}. */
  public static native String substr(String p0, int p1);

  /** Rewritten to {@code io.btrace.BTrace.substr}. */
  public static native String substr(String p0, int p1, int p2);

  /**
   * Rewritten to {@code io.btrace.threads.ThreadsService.threadCount} (extension {@code
   * btrace-threads}).
   */
  @MovedTo(extension = "btrace-threads")
  public static native long threadCount();

  /** Rewritten to {@code io.btrace.BTrace.threadId}. */
  public static native long threadId(Thread p0);

  /**
   * Rewritten to {@code io.btrace.utils.StackService.threadState} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native Thread.State threadState(Thread p0);

  /** Rewritten to {@code io.btrace.BTrace.timestamp}. */
  public static native long timeMillis();

  /** Rewritten to {@code io.btrace.BTrace.monotonic}. */
  public static native long timeNanos();

  /**
   * Rewritten to {@code io.btrace.utils.TextService.formatTimestamp} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native String timestamp();

  /**
   * Rewritten to {@code io.btrace.utils.TextService.formatTimestamp} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native String timestamp(String p0);

  /**
   * Rewritten to {@code io.btrace.utils.TextService.toHexString} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native String toHexString(int p0);

  /**
   * Rewritten to {@code io.btrace.utils.TextService.toHexString} (extension {@code btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native String toHexString(long p0);

  /**
   * Rewritten to {@code io.btrace.memory.MemoryService.totalMemory} (extension {@code
   * btrace-memory}).
   */
  @MovedTo(extension = "btrace-memory")
  public static native long totalMemory();

  /**
   * Rewritten to {@code io.btrace.threads.ThreadsService.totalStartedThreadCount} (extension {@code
   * btrace-threads}).
   */
  @MovedTo(extension = "btrace-threads")
  public static native long totalStartedThreadCount();

  /**
   * Rewritten to {@code io.btrace.reflection.ReflectionService.type} (extension {@code
   * btrace-reflection}).
   */
  @MovedTo(extension = "btrace-reflection")
  public static native Class<?> type(Field p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native boolean unbox(Boolean p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native byte unbox(Byte p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native char unbox(Character p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native double unbox(Double p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native float unbox(Float p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native int unbox(Integer p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native long unbox(Long p0);

  /** Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}). */
  @MovedTo(extension = "btrace-utils")
  public static native short unbox(Short p0);

  /** Rewritten to {@code io.btrace.memory.MemoryService.used} (extension {@code btrace-memory}). */
  @MovedTo(extension = "btrace-memory")
  public static native long used(MemoryUsage p0);

  /**
   * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.vmArguments} (extension {@code
   * btrace-sysprops}).
   */
  @MovedTo(extension = "btrace-sysprops")
  public static native List<String> vmArguments();

  /**
   * Rewritten to {@code io.btrace.utils.RuntimeInfoService.vmStartTime} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long vmStartTime();

  /**
   * Rewritten to {@code io.btrace.utils.RuntimeInfoService.vmUptime} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native long vmUptime();

  /**
   * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.vmVersion} (extension {@code
   * btrace-sysprops}).
   */
  @MovedTo(extension = "btrace-sysprops")
  public static native String vmVersion();

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.weakCompareAndSet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean weakCompareAndSet(AtomicInteger p0, int p1, int p2);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.weakCompareAndSet} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native boolean weakCompareAndSet(AtomicLong p0, long p1, long p2);

  /**
   * Rewritten to {@code io.btrace.utils.CollectionsService.weakRef} (extension {@code
   * btrace-utils}).
   */
  @MovedTo(extension = "btrace-utils")
  public static native WeakReference weakRef(Object p0);

  /** The nested class {@code BTraceUtils.Atomic} of the old API. */
  public static final class Atomic {
    private Atomic() {}

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.addAndGet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int addAndGet(AtomicInteger p0, int p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.addAndGet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native long addAndGet(AtomicLong p0, long p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.compareAndSet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean compareAndSet(AtomicInteger p0, int p1, int p2);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.compareAndSet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean compareAndSet(AtomicLong p0, long p1, long p2);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.decrementAndGet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int decrementAndGet(AtomicInteger p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.decrementAndGet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native long decrementAndGet(AtomicLong p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.get} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int get(AtomicInteger p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.get} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native long get(AtomicLong p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.getAndAdd} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int getAndAdd(AtomicInteger p0, int p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.getAndAdd} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native long getAndAdd(AtomicLong p0, long p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.getAndDecrement} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int getAndDecrement(AtomicInteger p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.getAndDecrement} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native long getAndDecrement(AtomicLong p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.getAndIncrement} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int getAndIncrement(AtomicInteger p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.getAndIncrement} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native long getAndIncrement(AtomicLong p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.getAndSet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int getAndSet(AtomicInteger p0, int p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.getAndSet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native long getAndSet(AtomicLong p0, long p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.incrementAndGet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int incrementAndGet(AtomicInteger p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.incrementAndGet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native long incrementAndGet(AtomicLong p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.lazySet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native void lazySet(AtomicInteger p0, int p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.lazySet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native void lazySet(AtomicLong p0, long p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.newAtomicInteger} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native AtomicInteger newAtomicInteger(int p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.newAtomicLong} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native AtomicLong newAtomicLong(long p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.set} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native void set(AtomicInteger p0, int p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.set} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native void set(AtomicLong p0, long p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.weakCompareAndSet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean weakCompareAndSet(AtomicInteger p0, int p1, int p2);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.weakCompareAndSet} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean weakCompareAndSet(AtomicLong p0, long p1, long p2);
  }

  /** The nested class {@code BTraceUtils.Collections} of the old API. */
  public static final class Collections {
    private Collections() {}

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.addLast} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <V> void addLast(Deque<V> p0, V p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.clear} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> void clear(Map<K, V> p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.contains} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <E> boolean contains(Collection<E> p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.contains} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean contains(Object[] p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.containsKey} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> boolean containsKey(Map<K, V> p0, K p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.containsValue} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> boolean containsValue(Map<K, V> p0, V p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.copy} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <V> void copy(Collection<V> p0, Collection<V> p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.copy} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> void copy(Map<K, V> p0, Map<K, V> p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.get} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> V get(Map<K, V> p0, K p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.isEmpty} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <E> boolean isEmpty(Collection<E> p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.isEmpty} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> boolean isEmpty(Map<K, V> p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.newDeque} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <V> Deque<V> newDeque();

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.newHashMap} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> Map<K, V> newHashMap();

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.newWeakMap} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> Map<K, V> newWeakMap();

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.peek} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <V> V peek(Deque<V> p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.peekFirst} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <V> V peekFirst(Deque<V> p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.peekLast} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <V> V peekLast(Deque<V> p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.poll} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <V> V poll(Deque<V> p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.push} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <V> void push(Deque<V> p0, V p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.put} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> V put(Map<K, V> p0, K p1, V p2);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.putAll} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> void putAll(Map<K, V> p0, Map<K, V> p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.remove} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> V remove(Map<K, V> p0, K p1);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.removeFirst} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <V> V removeFirst(Deque<V> p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.removeLast} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <V> V removeLast(Deque<V> p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.size} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <E> int size(Collection<E> p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.size} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <K, V> int size(Map<K, V> p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.toArray} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native <E> Object[] toArray(Collection<E> p0);
  }

  /** The nested class {@code BTraceUtils.Export} of the old API. */
  public static final class Export {
    private Export() {}

    /**
     * Rewritten to {@code io.btrace.dump.DumpService.serialize} (extension {@code btrace-dump}).
     */
    @MovedTo(extension = "btrace-dump")
    public static native void serialize(Serializable p0, String p1);
  }

  /** The nested class {@code BTraceUtils.Jfr} of the old API. */
  public static final class Jfr {
    private Jfr() {}

    /** Rewritten to {@code io.btrace.jfr.JfrService.begin} (extension {@code btrace-jfr}). */
    @MovedTo(extension = "btrace-jfr")
    public static native void begin(JfrEvent p0);

    /** Rewritten to {@code io.btrace.jfr.JfrService.commit} (extension {@code btrace-jfr}). */
    @MovedTo(extension = "btrace-jfr")
    public static native void commit(JfrEvent p0);

    /** Rewritten to {@code io.btrace.jfr.JfrService.end} (extension {@code btrace-jfr}). */
    @MovedTo(extension = "btrace-jfr")
    public static native void end(JfrEvent p0);

    /**
     * Rewritten to {@code io.btrace.jfr.JfrService.prepareEvent} (extension {@code btrace-jfr}).
     */
    @MovedTo(extension = "btrace-jfr")
    public static native JfrEvent prepareEvent(JfrEvent.Factory p0);

    /**
     * Rewritten to {@code io.btrace.jfr.JfrService.setEventField} (extension {@code btrace-jfr}).
     */
    @MovedTo(extension = "btrace-jfr")
    public static native void setEventField(JfrEvent p0, String p1, byte p2);

    /**
     * Rewritten to {@code io.btrace.jfr.JfrService.setEventField} (extension {@code btrace-jfr}).
     */
    @MovedTo(extension = "btrace-jfr")
    public static native void setEventField(JfrEvent p0, String p1, char p2);

    /**
     * Rewritten to {@code io.btrace.jfr.JfrService.setEventField} (extension {@code btrace-jfr}).
     */
    @MovedTo(extension = "btrace-jfr")
    public static native void setEventField(JfrEvent p0, String p1, double p2);

    /**
     * Rewritten to {@code io.btrace.jfr.JfrService.setEventField} (extension {@code btrace-jfr}).
     */
    @MovedTo(extension = "btrace-jfr")
    public static native void setEventField(JfrEvent p0, String p1, float p2);

    /**
     * Rewritten to {@code io.btrace.jfr.JfrService.setEventField} (extension {@code btrace-jfr}).
     */
    @MovedTo(extension = "btrace-jfr")
    public static native void setEventField(JfrEvent p0, String p1, int p2);

    /**
     * Rewritten to {@code io.btrace.jfr.JfrService.setEventField} (extension {@code btrace-jfr}).
     */
    @MovedTo(extension = "btrace-jfr")
    public static native void setEventField(JfrEvent p0, String p1, long p2);

    /**
     * Rewritten to {@code io.btrace.jfr.JfrService.setEventField} (extension {@code btrace-jfr}).
     */
    @MovedTo(extension = "btrace-jfr")
    public static native void setEventField(JfrEvent p0, String p1, String p2);

    /**
     * Rewritten to {@code io.btrace.jfr.JfrService.setEventField} (extension {@code btrace-jfr}).
     */
    @MovedTo(extension = "btrace-jfr")
    public static native void setEventField(JfrEvent p0, String p1, short p2);

    /**
     * Rewritten to {@code io.btrace.jfr.JfrService.setEventField} (extension {@code btrace-jfr}).
     */
    @MovedTo(extension = "btrace-jfr")
    public static native void setEventField(JfrEvent p0, String p1, boolean p2);

    /**
     * Rewritten to {@code io.btrace.jfr.JfrService.shouldCommit} (extension {@code btrace-jfr}).
     */
    @MovedTo(extension = "btrace-jfr")
    public static native boolean shouldCommit(JfrEvent p0);
  }

  /** The nested class {@code BTraceUtils.Numbers} of the old API. */
  public static final class Numbers {
    private Numbers() {}

    /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native Byte box(byte p0);

    /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native Character box(char p0);

    /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native Double box(double p0);

    /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native Float box(float p0);

    /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native Integer box(int p0);

    /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native Long box(long p0);

    /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native Short box(short p0);

    /** Rewritten to {@code io.btrace.utils.NumbersService.box} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native Boolean box(boolean p0);

    /** Rewritten to {@code io.btrace.utils.NumbersService.exp} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native double exp(double p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.isInfinite} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean isInfinite(double p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.isInfinite} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean isInfinite(float p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.isNaN} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean isNaN(double p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.isNaN} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean isNaN(float p0);

    /** Rewritten to {@code io.btrace.utils.NumbersService.log} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native double log(double p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.log10} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native double log10(double p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.parseBoolean} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean parseBoolean(String p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.parseByte} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native byte parseByte(String p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.parseDouble} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native double parseDouble(String p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.parseFloat} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native float parseFloat(String p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.parseInt} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int parseInt(String p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.parseLong} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native long parseLong(String p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.parseShort} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native short parseShort(String p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.random} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native double random();

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean unbox(Boolean p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native byte unbox(Byte p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native char unbox(Character p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native double unbox(Double p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native float unbox(Float p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int unbox(Integer p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native long unbox(Long p0);

    /**
     * Rewritten to {@code io.btrace.utils.NumbersService.unbox} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native short unbox(Short p0);
  }

  /** The nested class {@code BTraceUtils.References} of the old API. */
  public static final class References {
    private References() {}

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.deref} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native Object deref(Reference p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.softRef} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native SoftReference softRef(Object p0);

    /**
     * Rewritten to {@code io.btrace.utils.CollectionsService.weakRef} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native WeakReference weakRef(Object p0);
  }

  /** The nested class {@code BTraceUtils.Reflective} of the old API. */
  public static final class Reflective {
    private Reflective() {}

    /**
     * Rewritten to {@code io.btrace.utils.ClassInfoService.accessFlags} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int accessFlags(Class<?> p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.accessFlags} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native int accessFlags(Field p0);

    /**
     * Rewritten to {@code io.btrace.classloader.ClassLoaderService.classForName} (extension {@code
     * btrace-classloader}).
     */
    @MovedTo(extension = "btrace-classloader")
    public static native Class<?> classForName(String p0);

    /**
     * Rewritten to {@code io.btrace.classloader.ClassLoaderService.classForName} (extension {@code
     * btrace-classloader}).
     */
    @MovedTo(extension = "btrace-classloader")
    public static native Class<?> classForName(String p0, ClassLoader p1);

    /**
     * Rewritten to {@code io.btrace.utils.ClassInfoService.classOf} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native Class<?> classOf(Object p0);

    /**
     * Rewritten to {@code io.btrace.classloader.ClassLoaderService.contextClassLoader} (extension
     * {@code btrace-classloader}).
     */
    @MovedTo(extension = "btrace-classloader")
    public static native ClassLoader contextClassLoader();

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.declaringClass} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native Class<?> declaringClass(Field p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.field} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native Field field(Class p0, String p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.field} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native Field field(Class p0, String p1, boolean p2);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.field} (extension {@code
     * btrace-reflection}), with the class looked up by {@code
     * io.btrace.classloader.ClassLoaderService.classForName} (extension {@code
     * btrace-classloader}).
     */
    @MovedTo(extension = {"btrace-reflection", "btrace-classloader"})
    public static native Field field(String p0, String p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.field} (extension {@code
     * btrace-reflection}), with the class looked up by {@code
     * io.btrace.classloader.ClassLoaderService.classForName} (extension {@code
     * btrace-classloader}).
     */
    @MovedTo(extension = {"btrace-reflection", "btrace-classloader"})
    public static native Field field(String p0, String p1, boolean p2);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.get} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native Object get(String p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.get} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native Object get(Field p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.get} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native Object get(Field p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getBoolean} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native boolean getBoolean(String p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getBoolean} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native boolean getBoolean(Field p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getBoolean} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native boolean getBoolean(Field p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getBooleanStatic} (extension
     * {@code btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native boolean getBooleanStatic(String p0, Class p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getByte} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native byte getByte(String p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getByte} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native byte getByte(Field p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getByte} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native byte getByte(Field p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getByteStatic} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native byte getByteStatic(String p0, Class p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getChar} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native char getChar(String p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getChar} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native char getChar(Field p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getChar} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native char getChar(Field p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getCharStatic} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native char getCharStatic(String p0, Class p1);

    /**
     * Rewritten to {@code io.btrace.utils.ClassInfoService.getComponentType} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native Class<?> getComponentType(Class<?> p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getDoubleStatic} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native double getDouble(String p0, Class p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getDouble} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native double getDouble(String p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getDouble} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native double getDouble(Field p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getDouble} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native double getDouble(Field p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getFloat} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native float getFloat(String p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getFloat} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native float getFloat(Field p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getFloat} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native float getFloat(Field p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getFloatStatic} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native float getFloatStatic(String p0, Class p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getInt} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native int getInt(String p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getInt} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native int getInt(Field p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getInt} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native int getInt(Field p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getIntStatic} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native int getIntStatic(String p0, Class p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getLong} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native long getLong(String p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getLong} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native long getLong(Field p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getLong} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native long getLong(Field p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getLongStatic} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native long getLongStatic(String p0, Class p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getShort} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native short getShort(String p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getShort} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native short getShort(Field p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getShort} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native short getShort(Field p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getShortStatic} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native short getShortStatic(String p0, Class p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.getStatic} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native Object getStatic(String p0, Class p1);

    /**
     * Rewritten to {@code io.btrace.utils.ClassInfoService.getSuperclass} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native Class<?> getSuperclass(Class<?> p0);

    /**
     * Rewritten to {@code io.btrace.utils.ClassInfoService.isArray} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean isArray(Class<?> p0);

    /**
     * Rewritten to {@code io.btrace.utils.ClassInfoService.isAssignableFrom} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean isAssignableFrom(Class<?> p0, Class<?> p1);

    /**
     * Rewritten to {@code io.btrace.utils.ClassInfoService.isInstance} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean isInstance(Class<?> p0, Object p1);

    /**
     * Rewritten to {@code io.btrace.utils.ClassInfoService.isInterface} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean isInterface(Class<?> p0);

    /**
     * Rewritten to {@code io.btrace.utils.ClassInfoService.isPrimitive} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean isPrimitive(Class<?> p0);

    /**
     * Rewritten to {@code io.btrace.utils.ClassInfoService.name} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native String name(Class<?> p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.name} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native String name(Field p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.printFields} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native void printFields(Object p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.printFields} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native void printFields(Object p0, boolean p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.printStaticFields} (extension
     * {@code btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native void printStaticFields(Class p0);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.printStaticFields} (extension
     * {@code btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native void printStaticFields(Class p0, boolean p1);

    /**
     * Rewritten to {@code io.btrace.reflection.ReflectionService.type} (extension {@code
     * btrace-reflection}).
     */
    @MovedTo(extension = "btrace-reflection")
    public static native Class<?> type(Field p0);
  }

  /** The nested class {@code BTraceUtils.Speculation} of the old API. */
  public static final class Speculation {
    private Speculation() {}

    /**
     * Rewritten to {@code io.btrace.utils.SpeculationService.commit} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native void commit(int p0);

    /**
     * Rewritten to {@code io.btrace.utils.SpeculationService.discard} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native void discard(int p0);

    /**
     * Rewritten to {@code io.btrace.utils.SpeculationService.speculate} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native void speculate(int p0);

    /**
     * Rewritten to {@code io.btrace.utils.SpeculationService.speculation} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int speculation();
  }

  /** The nested class {@code BTraceUtils.Strings} of the old API. */
  public static final class Strings {
    private Strings() {}

    /** Rewritten to {@code io.btrace.utils.TextService.append} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native Appendable append(Appendable p0, String p1);

    /**
     * Rewritten to {@code io.btrace.utils.TextService.compareTo} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int compareTo(String p0, String p1);

    /**
     * Rewritten to {@code io.btrace.utils.TextService.compareToIgnoreCase} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int compareToIgnoreCase(String p0, String p1);

    /** Rewritten to {@code io.btrace.BTrace.concat}. */
    public static native String concat(String p0, String p1);

    /** Rewritten to {@code io.btrace.BTrace.endsWith}. */
    public static native boolean endsWith(String p0, String p1);

    /**
     * Rewritten to {@code io.btrace.utils.TextService.indexOf} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int indexOf(String p0, String p1);

    /**
     * Rewritten to {@code io.btrace.utils.TextService.lastIndexOf} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int lastIndexOf(String p0, String p1);

    /** Rewritten to {@code io.btrace.utils.TextService.length} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native int length(Appendable p0);

    /** Rewritten to {@code io.btrace.BTrace.length}. */
    public static native int length(String p0);

    /** Rewritten to {@code io.btrace.BTrace.matches}. */
    public static native boolean matches(String p0, String p1);

    /**
     * Rewritten to {@code io.btrace.utils.TextService.matches} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean matches(Pattern p0, String p1);

    /**
     * Rewritten to {@code io.btrace.utils.TextService.newStringBuilder} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native Appendable newStringBuilder();

    /**
     * Rewritten to {@code io.btrace.utils.TextService.newStringBuilder} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native Appendable newStringBuilder(boolean p0);

    /**
     * Rewritten to {@code io.btrace.utils.TextService.pattern} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native Pattern pattern(String p0);

    /**
     * Rewritten to {@code io.btrace.utils.TextService.pattern} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native Pattern pattern(String p0, int p1);

    /** Rewritten to {@code io.btrace.utils.TextService.regexp} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native Pattern regexp(String p0);

    /** Rewritten to {@code io.btrace.utils.TextService.regexp} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native Pattern regexp(String p0, int p1);

    /** Rewritten to {@code io.btrace.BTrace.startsWith}. */
    public static native boolean startsWith(String p0, String p1);

    /** Rewritten to {@code io.btrace.BTrace.str}. */
    public static native String str(char p0);

    /** Rewritten to {@code io.btrace.BTrace.str}. */
    public static native String str(double p0);

    /** Rewritten to {@code io.btrace.BTrace.str}. */
    public static native String str(float p0);

    /** Rewritten to {@code io.btrace.BTrace.str}. */
    public static native String str(int p0);

    /** Rewritten to {@code io.btrace.BTrace.str}. */
    public static native String str(long p0);

    /** Rewritten to {@code io.btrace.BTrace.str}. */
    public static native String str(Object p0);

    /** Rewritten to {@code io.btrace.BTrace.str}. */
    public static native String str(boolean p0);

    /** Rewritten to {@code io.btrace.BTrace.str}. */
    public static native String str(Object[] p0);

    /** Rewritten to {@code io.btrace.BTrace.concat}. */
    public static native String strcat(String p0, String p1);

    /** Rewritten to {@code io.btrace.utils.TextService.strcmp} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native int strcmp(String p0, String p1);

    /**
     * Rewritten to {@code io.btrace.utils.TextService.stricmp} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int stricmp(String p0, String p1);

    /** Rewritten to {@code io.btrace.BTrace.length}. */
    public static native int strlen(String p0);

    /** Rewritten to {@code io.btrace.utils.TextService.strstr} (extension {@code btrace-utils}). */
    @MovedTo(extension = "btrace-utils")
    public static native int strstr(String p0, String p1);

    /** Rewritten to {@code io.btrace.BTrace.substr}. */
    public static native String substr(String p0, int p1);

    /** Rewritten to {@code io.btrace.BTrace.substr}. */
    public static native String substr(String p0, int p1, int p2);

    /**
     * Rewritten to {@code io.btrace.utils.TextService.toHexString} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native String toHexString(int p0);

    /**
     * Rewritten to {@code io.btrace.utils.TextService.toHexString} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native String toHexString(long p0);
  }

  /** The nested class {@code BTraceUtils.Sys} of the old API. */
  public static final class Sys {
    private Sys() {}

    /** Rewritten to {@code io.btrace.BTrace.$}. */
    public static native String $(int p0);

    /** Rewritten to {@code io.btrace.BTrace.$}. */
    public static native String $(String p0);

    /** Rewritten to {@code io.btrace.BTrace.$length}. */
    public static native int $length();

    /** Rewritten to {@code io.btrace.BTrace.exit}. */
    public static native void exit();

    /** Rewritten to {@code io.btrace.BTrace.exit}. */
    public static native void exit(int p0);

    /**
     * Rewritten to {@code io.btrace.utils.RuntimeInfoService.getpid} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native int getpid();

    /** The nested class {@code BTraceUtils.Sys.Env} of the old API. */
    public static final class Env {
      private Env() {}

      /**
       * Rewritten to {@code io.btrace.utils.RuntimeInfoService.availableProcessors} (extension
       * {@code btrace-utils}).
       */
      @MovedTo(extension = "btrace-utils")
      public static native long availableProcessors();

      /**
       * Rewritten to {@code io.btrace.env.EnvironmentService.getenv} (extension {@code
       * btrace-env}).
       */
      @MovedTo(extension = "btrace-env")
      public static native Map<String, String> getenv();

      /**
       * Rewritten to {@code io.btrace.env.EnvironmentService.getenv} (extension {@code
       * btrace-env}).
       */
      @MovedTo(extension = "btrace-env")
      public static native String getenv(String p0);

      /**
       * Rewritten to {@code io.btrace.env.EnvironmentService.printEnv} (extension {@code
       * btrace-env}).
       */
      @MovedTo(extension = "btrace-env")
      public static native void printEnv();

      /**
       * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.printProperties} (extension
       * {@code btrace-sysprops}).
       */
      @MovedTo(extension = "btrace-sysprops")
      public static native void printProperties();

      /**
       * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.properties} (extension
       * {@code btrace-sysprops}).
       */
      @MovedTo(extension = "btrace-sysprops")
      public static native Properties properties();

      /**
       * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.property} (extension {@code
       * btrace-sysprops}).
       */
      @MovedTo(extension = "btrace-sysprops")
      public static native String property(String p0);
    }

    /** The nested class {@code BTraceUtils.Sys.Memory} of the old API. */
    public static final class Memory {
      private Memory() {}

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.committed} (extension {@code
       * btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native long committed(MemoryUsage p0);

      /**
       * Rewritten to {@code io.btrace.dump.DumpService.dumpHeap} (extension {@code btrace-dump}).
       */
      @MovedTo(extension = "btrace-dump")
      public static native void dumpHeap(String p0);

      /**
       * Rewritten to {@code io.btrace.dump.DumpService.dumpHeap} (extension {@code btrace-dump}).
       */
      @MovedTo(extension = "btrace-dump")
      public static native void dumpHeap(String p0, boolean p1);

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.finalizationCount} (extension {@code
       * btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native long finalizationCount();

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.freeMemory} (extension {@code
       * btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native long freeMemory();

      /**
       * Rewritten to {@code io.btrace.jvmcontrol.JvmControlService.gc} (extension {@code
       * btrace-jvmcontrol}).
       */
      @MovedTo(extension = "btrace-jvmcontrol")
      public static native void gc();

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.getMemoryPoolUsage} (extension {@code
       * btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native String getMemoryPoolUsage(String p0);

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.getTotalGcTime} (extension {@code
       * btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native long getTotalGcTime();

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.heapUsage} (extension {@code
       * btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native MemoryUsage heapUsage();

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.init} (extension {@code btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native long init(MemoryUsage p0);

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.max} (extension {@code btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native long max(MemoryUsage p0);

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.maxMemory} (extension {@code
       * btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native long maxMemory();

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.nonHeapUsage} (extension {@code
       * btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native MemoryUsage nonHeapUsage();

      /**
       * Rewritten to {@code io.btrace.jvmcontrol.JvmControlService.runFinalization} (extension
       * {@code btrace-jvmcontrol}).
       */
      @MovedTo(extension = "btrace-jvmcontrol")
      public static native void runFinalization();

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.totalMemory} (extension {@code
       * btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native long totalMemory();

      /**
       * Rewritten to {@code io.btrace.memory.MemoryService.used} (extension {@code btrace-memory}).
       */
      @MovedTo(extension = "btrace-memory")
      public static native long used(MemoryUsage p0);
    }

    /** The nested class {@code BTraceUtils.Sys.VM} of the old API. */
    public static final class VM {
      private VM() {}

      /**
       * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.bootClassPath} (extension
       * {@code btrace-sysprops}).
       */
      @MovedTo(extension = "btrace-sysprops")
      public static native String bootClassPath();

      /**
       * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.classPath} (extension {@code
       * btrace-sysprops}).
       */
      @MovedTo(extension = "btrace-sysprops")
      public static native String classPath();

      /**
       * Rewritten to {@code io.btrace.utils.RuntimeInfoService.currentThreadCpuTime} (extension
       * {@code btrace-utils}).
       */
      @MovedTo(extension = "btrace-utils")
      public static native long currentThreadCpuTime();

      /**
       * Rewritten to {@code io.btrace.utils.RuntimeInfoService.currentThreadUserTime} (extension
       * {@code btrace-utils}).
       */
      @MovedTo(extension = "btrace-utils")
      public static native long currentThreadUserTime();

      /**
       * Rewritten to {@code io.btrace.threads.ThreadsService.daemonThreadCount} (extension {@code
       * btrace-threads}).
       */
      @MovedTo(extension = "btrace-threads")
      public static native long daemonThreadCount();

      /**
       * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.isBootClassPathSupported}
       * (extension {@code btrace-sysprops}).
       */
      @MovedTo(extension = "btrace-sysprops")
      public static native boolean isBootClassPathSupported();

      /**
       * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.libraryPath} (extension
       * {@code btrace-sysprops}).
       */
      @MovedTo(extension = "btrace-sysprops")
      public static native String libraryPath();

      /**
       * Rewritten to {@code io.btrace.threads.ThreadsService.peakThreadCount} (extension {@code
       * btrace-threads}).
       */
      @MovedTo(extension = "btrace-threads")
      public static native long peakThreadCount();

      /**
       * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.printVmArguments} (extension
       * {@code btrace-sysprops}).
       */
      @MovedTo(extension = "btrace-sysprops")
      public static native void printVmArguments();

      /**
       * Rewritten to {@code io.btrace.utils.RuntimeInfoService.processCPUTime} (extension {@code
       * btrace-utils}).
       */
      @MovedTo(extension = "btrace-utils")
      public static native long processCPUTime();

      /**
       * Rewritten to {@code io.btrace.utils.RuntimeInfoService.systemLoadAverage} (extension {@code
       * btrace-utils}).
       */
      @MovedTo(extension = "btrace-utils")
      public static native double systemLoadAverage();

      /**
       * Rewritten to {@code io.btrace.threads.ThreadsService.threadCount} (extension {@code
       * btrace-threads}).
       */
      @MovedTo(extension = "btrace-threads")
      public static native long threadCount();

      /**
       * Rewritten to {@code io.btrace.threads.ThreadsService.totalStartedThreadCount} (extension
       * {@code btrace-threads}).
       */
      @MovedTo(extension = "btrace-threads")
      public static native long totalStartedThreadCount();

      /**
       * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.vmArguments} (extension
       * {@code btrace-sysprops}).
       */
      @MovedTo(extension = "btrace-sysprops")
      public static native List<String> vmArguments();

      /**
       * Rewritten to {@code io.btrace.utils.RuntimeInfoService.vmStartTime} (extension {@code
       * btrace-utils}).
       */
      @MovedTo(extension = "btrace-utils")
      public static native long vmStartTime();

      /**
       * Rewritten to {@code io.btrace.utils.RuntimeInfoService.vmUptime} (extension {@code
       * btrace-utils}).
       */
      @MovedTo(extension = "btrace-utils")
      public static native long vmUptime();

      /**
       * Rewritten to {@code io.btrace.sysprops.SystemPropertiesService.vmVersion} (extension {@code
       * btrace-sysprops}).
       */
      @MovedTo(extension = "btrace-sysprops")
      public static native String vmVersion();
    }
  }

  /** The nested class {@code BTraceUtils.Threads} of the old API. */
  public static final class Threads {
    private Threads() {}

    /** Rewritten to {@code io.btrace.BTrace.currentThread}. */
    public static native Thread currentThread();

    /**
     * Rewritten to {@code io.btrace.threads.ThreadsService.deadlocks} (extension {@code
     * btrace-threads}).
     */
    @MovedTo(extension = "btrace-threads")
    public static native void deadlocks();

    /**
     * Rewritten to {@code io.btrace.threads.ThreadsService.deadlocks} (extension {@code
     * btrace-threads}).
     */
    @MovedTo(extension = "btrace-threads")
    public static native void deadlocks(boolean p0);

    /**
     * Rewritten to {@code io.btrace.utils.StackService.holdsLock} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean holdsLock(Object p0);

    /**
     * Rewritten to {@code io.btrace.utils.StackService.isInteruppted} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native boolean isInteruppted();

    /**
     * Rewritten to {@code io.btrace.utils.StackService.jstack} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native void jstack();

    /**
     * Rewritten to {@code io.btrace.utils.StackService.jstack} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native void jstack(int p0);

    /**
     * Rewritten to {@code io.btrace.utils.StackService.jstack} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native void jstack(Throwable p0);

    /**
     * Rewritten to {@code io.btrace.utils.StackService.jstack} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native void jstack(Throwable p0, int p1);

    /**
     * Rewritten to {@code io.btrace.threads.ThreadsService.jstackAll} (extension {@code
     * btrace-threads}).
     */
    @MovedTo(extension = "btrace-threads")
    public static native void jstackAll();

    /**
     * Rewritten to {@code io.btrace.threads.ThreadsService.jstackAll} (extension {@code
     * btrace-threads}).
     */
    @MovedTo(extension = "btrace-threads")
    public static native void jstackAll(int p0);

    /**
     * Rewritten to {@code io.btrace.threads.ThreadsService.jstackAllStr} (extension {@code
     * btrace-threads}).
     */
    @MovedTo(extension = "btrace-threads")
    public static native String jstackAllStr();

    /**
     * Rewritten to {@code io.btrace.threads.ThreadsService.jstackAllStr} (extension {@code
     * btrace-threads}).
     */
    @MovedTo(extension = "btrace-threads")
    public static native String jstackAllStr(int p0);

    /**
     * Rewritten to {@code io.btrace.utils.StackService.jstackStr} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native String jstackStr();

    /**
     * Rewritten to {@code io.btrace.utils.StackService.jstackStr} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native String jstackStr(int p0);

    /**
     * Rewritten to {@code io.btrace.utils.StackService.jstackStr} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native String jstackStr(Throwable p0);

    /**
     * Rewritten to {@code io.btrace.utils.StackService.jstackStr} (extension {@code btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native String jstackStr(Throwable p0, int p1);

    /** Rewritten to {@code io.btrace.BTrace.threadName}. */
    public static native String name(Thread p0);

    /** Rewritten to {@code io.btrace.BTrace.threadId}. */
    public static native long threadId(Thread p0);

    /**
     * Rewritten to {@code io.btrace.utils.StackService.threadState} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native Thread.State threadState(Thread p0);
  }

  /** The nested class {@code BTraceUtils.Time} of the old API. */
  public static final class Time {
    private Time() {}

    /** Rewritten to {@code io.btrace.BTrace.timestamp}. */
    public static native long millis();

    /** Rewritten to {@code io.btrace.BTrace.monotonic}. */
    public static native long nanos();

    /**
     * Rewritten to {@code io.btrace.utils.TextService.formatTimestamp} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native String timestamp();

    /**
     * Rewritten to {@code io.btrace.utils.TextService.formatTimestamp} (extension {@code
     * btrace-utils}).
     */
    @MovedTo(extension = "btrace-utils")
    public static native String timestamp(String p0);
  }
}
