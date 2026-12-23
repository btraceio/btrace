/*
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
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
package io.btrace.utils;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import java.lang.ref.Reference;
import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.jetbrains.annotations.Nullable;

/**
 * Maps, deques, atomics and references for a probe's own data, and printing of maps and numbers.
 *
 * <p>A probe never runs application code through these methods. They accept BTrace's own maps and
 * collections (from this service) and, for reading only, plain JDK maps and collections of the
 * application: {@code ArrayList}, {@code HashMap} and the other classes {@code
 * SafeValues.isPlainContainer} lists. Anything else, a JDK wrapper such as {@code
 * Collections.unmodifiableMap} or a sorted map included, is refused with {@link
 * IllegalArgumentException}.
 *
 * <ul>
 *   <li>The methods that change a map or collection ({@code put}, {@code remove}, {@code clear},
 *       the destination of {@code putAll} and {@code copy}, and the deque methods that add or
 *       remove) accept only BTrace's own.
 *   <li>Keys of BTrace's own maps must be values ({@code String}, boxed numbers, {@code Class},
 *       enum constants) or describable JDK objects such as threads; {@code put} refuses an
 *       application object as a key, since a hash map calls its keys' {@code hashCode} and {@code
 *       equals}. {@code get}, {@code containsKey} and {@code remove} work on BTrace's own maps only
 *       and find nothing for such a key.
 *   <li>{@code containsValue} and {@code contains} compare by {@code SafeValues.equals}: {@code
 *       equals} for values, by reference for application objects.
 * </ul>
 *
 * <p>The {@code btrace-appaccess} extension (permission {@code APPLICATION_ACCESS}) has the same
 * lookups with the application's own {@code equals} and {@code hashCode}, on any map.
 */
@ServiceDescriptor(permissions = {Permission.MESSAGING})
public interface CollectionsService {
  /**
   * Prints a map: as key-value data, each through {@code SafeValues.str}, for a BTrace or plain JDK
   * map, otherwise its identity.
   */
  void printMap(Map<?, ?> map);

  /** Prints a named number. */
  void printNumber(String name, Number value);

  /** Prints a named map of numbers. */
  void printNumberMap(String name, Map<String, ? extends Number> data);

  /** Prints a named map of strings. */
  void printStringMap(String name, Map<String, String> data);

  /** A new map for the probe's own data. */
  @Nullable <K, V> Map<K, V> newHashMap();

  /** A new map with weak keys for the probe's own data. */
  @Nullable <K, V> Map<K, V> newWeakMap();

  /** A new deque for the probe's own data. */
  @Nullable <V> Deque<V> newDeque();

  /** {@link Map#get} on one of BTrace's own maps; {@code null} for an application object key. */
  @Nullable <K, V> V get(Map<K, V> map, K key);

  /** {@link Map#containsKey} on one of BTrace's own maps. */
  <K, V> boolean containsKey(Map<K, V> map, K key);

  /** Whether the map holds a value {@code SafeValues.equals} to {@code value}. */
  <K, V> boolean containsValue(Map<K, V> map, V value);

  /** {@link Map#put}; the key must not be an application object. */
  @Nullable <K, V> V put(Map<K, V> map, K key, V value);

  /** {@link Map#remove}. */
  @Nullable <K, V> V remove(Map<K, V> map, K key);

  /** {@link Map#clear}. */
  <K, V> void clear(Map<K, V> map);

  /** {@link Map#size}. */
  <K, V> int size(Map<K, V> map);

  /** {@link Map#isEmpty}. */
  <K, V> boolean isEmpty(Map<K, V> map);

  /** Puts every entry of {@code src} into {@code dst}. */
  <K, V> void putAll(Map<K, V> src, Map<K, V> dst);

  /** Replaces the contents of {@code dst} with those of {@code src}. */
  <K, V> void copy(Map<K, V> src, Map<K, V> dst);

  /** Replaces the contents of {@code dst} with those of {@code src}. */
  <V> void copy(Collection<V> src, Collection<V> dst);

  /** {@link Collection#size}. */
  <E> int size(Collection<E> c);

  /** {@link Collection#isEmpty}. */
  <E> boolean isEmpty(Collection<E> c);

  /** Whether the collection holds an element equal to {@code o}. */
  <E> boolean contains(Collection<E> c, Object o);

  /** Whether the array holds an element equal to {@code o}. */
  boolean contains(Object[] array, Object o);

  /** {@link Collection#toArray()}; an empty array for {@code null}. */
  @Nullable <E> Object[] toArray(Collection<E> c);

  /** {@link Deque#push}. */
  <V> void push(Deque<V> d, V v);

  /** {@link Deque#addLast}. */
  <V> void addLast(Deque<V> d, V v);

  /** {@link Deque#peek}. */
  @Nullable <V> V peek(Deque<V> d);

  /** {@link Deque#peekFirst}. */
  @Nullable <V> V peekFirst(Deque<V> d);

  /** {@link Deque#peekLast}. */
  @Nullable <V> V peekLast(Deque<V> d);

  /** {@link Deque#poll}. */
  @Nullable <V> V poll(Deque<V> d);

  /** {@link Deque#removeFirst}. */
  @Nullable <V> V removeFirst(Deque<V> d);

  /** {@link Deque#removeLast}. */
  @Nullable <V> V removeLast(Deque<V> d);

  /** A new AtomicInteger. */
  @Nullable AtomicInteger newAtomicInteger(int initial);

  /** {@link AtomicInteger#get}. */
  int get(AtomicInteger a);

  /** {@link AtomicInteger#set}. */
  void set(AtomicInteger a, int v);

  /** {@link AtomicInteger#lazySet}. */
  void lazySet(AtomicInteger a, int v);

  /** {@link AtomicInteger#compareAndSet}. */
  boolean compareAndSet(AtomicInteger a, int expect, int update);

  /** {@link AtomicInteger#weakCompareAndSet}. */
  boolean weakCompareAndSet(AtomicInteger a, int expect, int update);

  /** {@link AtomicInteger#getAndIncrement}. */
  int getAndIncrement(AtomicInteger a);

  /** {@link AtomicInteger#getAndDecrement}. */
  int getAndDecrement(AtomicInteger a);

  /** {@link AtomicInteger#incrementAndGet}. */
  int incrementAndGet(AtomicInteger a);

  /** {@link AtomicInteger#decrementAndGet}. */
  int decrementAndGet(AtomicInteger a);

  /** {@link AtomicInteger#getAndAdd}. */
  int getAndAdd(AtomicInteger a, int delta);

  /** {@link AtomicInteger#addAndGet}. */
  int addAndGet(AtomicInteger a, int delta);

  /** {@link AtomicInteger#getAndSet}. */
  int getAndSet(AtomicInteger a, int v);

  /** A new AtomicLong. */
  @Nullable AtomicLong newAtomicLong(long initial);

  /** {@link AtomicLong#get}. */
  long get(AtomicLong a);

  /** {@link AtomicLong#set}. */
  void set(AtomicLong a, long v);

  /** {@link AtomicLong#lazySet}. */
  void lazySet(AtomicLong a, long v);

  /** {@link AtomicLong#compareAndSet}. */
  boolean compareAndSet(AtomicLong a, long expect, long update);

  /** {@link AtomicLong#weakCompareAndSet}. */
  boolean weakCompareAndSet(AtomicLong a, long expect, long update);

  /** {@link AtomicLong#getAndIncrement}. */
  long getAndIncrement(AtomicLong a);

  /** {@link AtomicLong#getAndDecrement}. */
  long getAndDecrement(AtomicLong a);

  /** {@link AtomicLong#incrementAndGet}. */
  long incrementAndGet(AtomicLong a);

  /** {@link AtomicLong#decrementAndGet}. */
  long decrementAndGet(AtomicLong a);

  /** {@link AtomicLong#getAndAdd}. */
  long getAndAdd(AtomicLong a, long delta);

  /** {@link AtomicLong#addAndGet}. */
  long addAndGet(AtomicLong a, long delta);

  /** {@link AtomicLong#getAndSet}. */
  long getAndSet(AtomicLong a, long v);

  /** A weak reference to {@code o}. */
  @Nullable <T> WeakReference<T> weakRef(T o);

  /** A soft reference to {@code o}. */
  @Nullable <T> SoftReference<T> softRef(T o);

  /** The referent of a JDK reference. */
  @Nullable <T> T deref(Reference<T> ref);
}
