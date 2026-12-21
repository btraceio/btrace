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

import io.btrace.core.comm.NumberDataCommand;
import io.btrace.core.comm.NumberMapDataCommand;
import io.btrace.core.comm.StringMapDataCommand;
import io.btrace.core.extensions.Extension;
import io.btrace.core.types.BTraceCollection;
import io.btrace.core.types.BTraceDeque;
import io.btrace.core.types.BTraceMap;
import java.lang.ref.Reference;
import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Collections, atomics and references for a probe's own data; only BTrace's own collections and JDK
 * classes are operated on, so no application code is run. Only BTrace's own maps and collections
 * are changed: a JDK map or collection the probe got from the application is only read.
 */
public final class CollectionsServiceImpl extends Extension implements CollectionsService {

  public CollectionsServiceImpl() {}

  // ---- acceptance helpers ----

  private static boolean isJdk(Object o) {
    return o.getClass().getClassLoader() == null;
  }

  private static <M extends Map<?, ?>> M checkMap(M map) {
    if (map == null) {
      throw new IllegalArgumentException("map is null");
    }
    if (!(map instanceof BTraceMap) && !isJdk(map)) {
      throw new IllegalArgumentException("unsupported map: " + map.getClass().getName());
    }
    return map;
  }

  private static <C extends Collection<?>> C checkCollection(C c) {
    if (c == null) {
      throw new IllegalArgumentException("collection is null");
    }
    if (!(c instanceof BTraceCollection) && !isJdk(c)) {
      throw new IllegalArgumentException("unsupported collection: " + c.getClass().getName());
    }
    return c;
  }

  /** A map the probe may change: one created by {@link #newHashMap()} or {@link #newWeakMap()}. */
  private static <M extends Map<?, ?>> M ownMap(M map) {
    if (map == null) {
      throw new IllegalArgumentException("map is null");
    }
    if (!(map instanceof BTraceMap)) {
      throw new IllegalArgumentException(
          "only maps from newHashMap() or newWeakMap() can be changed, not "
              + map.getClass().getName());
    }
    return map;
  }

  /** A collection the probe may change: one created by {@link #newDeque()}. */
  private static <C extends Collection<?>> C ownCollection(C c) {
    if (c == null) {
      throw new IllegalArgumentException("collection is null");
    }
    if (!(c instanceof BTraceCollection)) {
      throw new IllegalArgumentException(
          "only collections from newDeque() can be changed, not " + c.getClass().getName());
    }
    return c;
  }

  private static <T> T checkJdk(T o, String what) {
    if (o == null) {
      throw new IllegalArgumentException(what + " is null");
    }
    if (!isJdk(o)) {
      throw new IllegalArgumentException("unsupported " + what + ": " + o.getClass().getName());
    }
    return o;
  }

  private static AtomicInteger checkAtomic(AtomicInteger a) {
    return checkJdk(a, "atomic");
  }

  private static AtomicLong checkAtomic(AtomicLong a) {
    return checkJdk(a, "atomic");
  }

  private static boolean safeEquals(Object a, Object b) {
    if (a == null) {
      return b == null;
    }
    if (a instanceof String) {
      return a.equals(b);
    }
    if (isJdk(a) && (b == null || isJdk(b))) {
      return a.equals(b);
    }
    return a == b;
  }

  private static String text(Object o) {
    if (o == null) {
      return null;
    }
    if (isJdk(o)) {
      return o.toString();
    }
    return o.getClass().getName() + "@" + Integer.toHexString(System.identityHashCode(o));
  }

  private static boolean isAcceptedMap(Map<?, ?> map) {
    return map instanceof BTraceMap || isJdk(map);
  }

  // ---- printing ----

  @Override
  public void printMap(Map<?, ?> map) {
    if (map == null) {
      getContext().send("null");
      return;
    }
    if (isAcceptedMap(map)) {
      Map<String, String> data = new HashMap<String, String>();
      synchronized (map) {
        for (Map.Entry<?, ?> e : map.entrySet()) {
          data.put(text(e.getKey()), text(e.getValue()));
        }
      }
      getContext().send(new StringMapDataCommand(null, data));
    } else {
      getContext().send(text(map));
    }
  }

  @Override
  public void printNumber(String name, Number value) {
    getContext().send(new NumberDataCommand(name, value));
  }

  @Override
  public void printNumberMap(String name, Map<String, ? extends Number> data) {
    getContext().send(new NumberMapDataCommand(name, data));
  }

  @Override
  public void printStringMap(String name, Map<String, String> data) {
    getContext().send(new StringMapDataCommand(name, data));
  }

  // ---- factories ----

  @Override
  public <K, V> Map<K, V> newHashMap() {
    return new BTraceMap<K, V>(new HashMap<K, V>());
  }

  @Override
  public <K, V> Map<K, V> newWeakMap() {
    return new BTraceMap<K, V>(new WeakHashMap<K, V>());
  }

  @Override
  public <V> Deque<V> newDeque() {
    return new BTraceDeque<V>(new ArrayDeque<V>());
  }

  // ---- maps ----

  @Override
  public <K, V> V get(Map<K, V> map, K key) {
    return checkMap(map).get(key);
  }

  @Override
  public <K, V> boolean containsKey(Map<K, V> map, K key) {
    return checkMap(map).containsKey(key);
  }

  @Override
  public <K, V> boolean containsValue(Map<K, V> map, V value) {
    return checkMap(map).containsValue(value);
  }

  @Override
  public <K, V> V put(Map<K, V> map, K key, V value) {
    return ownMap(map).put(key, value);
  }

  @Override
  public <K, V> V remove(Map<K, V> map, K key) {
    return ownMap(map).remove(key);
  }

  @Override
  public <K, V> void clear(Map<K, V> map) {
    ownMap(map).clear();
  }

  @Override
  public <K, V> int size(Map<K, V> map) {
    return checkMap(map).size();
  }

  @Override
  public <K, V> boolean isEmpty(Map<K, V> map) {
    return checkMap(map).isEmpty();
  }

  @Override
  public <K, V> void putAll(Map<K, V> src, Map<K, V> dst) {
    checkMap(src);
    ownMap(dst);
    dst.putAll(src);
  }

  @Override
  public <K, V> void copy(Map<K, V> src, Map<K, V> dst) {
    checkMap(src);
    ownMap(dst);
    dst.clear();
    dst.putAll(src);
  }

  // ---- collections ----

  @Override
  public <V> void copy(Collection<V> src, Collection<V> dst) {
    checkCollection(src);
    ownCollection(dst);
    dst.clear();
    dst.addAll(src);
  }

  @Override
  public <E> int size(Collection<E> c) {
    return checkCollection(c).size();
  }

  @Override
  public <E> boolean isEmpty(Collection<E> c) {
    return checkCollection(c).isEmpty();
  }

  @Override
  public <E> boolean contains(Collection<E> c, Object o) {
    for (Object e : checkCollection(c)) {
      if (safeEquals(e, o)) {
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean contains(Object[] array, Object o) {
    if (array == null) {
      return false;
    }
    for (Object e : array) {
      if (safeEquals(e, o)) {
        return true;
      }
    }
    return false;
  }

  @Override
  public <E> Object[] toArray(Collection<E> c) {
    if (c == null) {
      return new Object[0];
    }
    return checkCollection(c).toArray();
  }

  // ---- deques ----

  @Override
  public <V> void push(Deque<V> d, V v) {
    ownCollection(d).push(v);
  }

  @Override
  public <V> void addLast(Deque<V> d, V v) {
    ownCollection(d).addLast(v);
  }

  @Override
  public <V> V peek(Deque<V> d) {
    return checkCollection(d).peek();
  }

  @Override
  public <V> V peekFirst(Deque<V> d) {
    return checkCollection(d).peekFirst();
  }

  @Override
  public <V> V peekLast(Deque<V> d) {
    return checkCollection(d).peekLast();
  }

  @Override
  public <V> V poll(Deque<V> d) {
    return ownCollection(d).poll();
  }

  @Override
  public <V> V removeFirst(Deque<V> d) {
    return ownCollection(d).removeFirst();
  }

  @Override
  public <V> V removeLast(Deque<V> d) {
    return ownCollection(d).removeLast();
  }

  // ---- AtomicInteger ----

  @Override
  public AtomicInteger newAtomicInteger(int initial) {
    return new AtomicInteger(initial);
  }

  @Override
  public int get(AtomicInteger a) {
    return checkAtomic(a).get();
  }

  @Override
  public void set(AtomicInteger a, int v) {
    checkAtomic(a).set(v);
  }

  @Override
  public void lazySet(AtomicInteger a, int v) {
    checkAtomic(a).lazySet(v);
  }

  @Override
  public boolean compareAndSet(AtomicInteger a, int expect, int update) {
    return checkAtomic(a).compareAndSet(expect, update);
  }

  @Override
  public boolean weakCompareAndSet(AtomicInteger a, int expect, int update) {
    return checkAtomic(a).weakCompareAndSet(expect, update);
  }

  @Override
  public int getAndIncrement(AtomicInteger a) {
    return checkAtomic(a).getAndIncrement();
  }

  @Override
  public int getAndDecrement(AtomicInteger a) {
    return checkAtomic(a).getAndDecrement();
  }

  @Override
  public int incrementAndGet(AtomicInteger a) {
    return checkAtomic(a).incrementAndGet();
  }

  @Override
  public int decrementAndGet(AtomicInteger a) {
    return checkAtomic(a).decrementAndGet();
  }

  @Override
  public int getAndAdd(AtomicInteger a, int delta) {
    return checkAtomic(a).getAndAdd(delta);
  }

  @Override
  public int addAndGet(AtomicInteger a, int delta) {
    return checkAtomic(a).addAndGet(delta);
  }

  @Override
  public int getAndSet(AtomicInteger a, int v) {
    return checkAtomic(a).getAndSet(v);
  }

  // ---- AtomicLong ----

  @Override
  public AtomicLong newAtomicLong(long initial) {
    return new AtomicLong(initial);
  }

  @Override
  public long get(AtomicLong a) {
    return checkAtomic(a).get();
  }

  @Override
  public void set(AtomicLong a, long v) {
    checkAtomic(a).set(v);
  }

  @Override
  public void lazySet(AtomicLong a, long v) {
    checkAtomic(a).lazySet(v);
  }

  @Override
  public boolean compareAndSet(AtomicLong a, long expect, long update) {
    return checkAtomic(a).compareAndSet(expect, update);
  }

  @Override
  public boolean weakCompareAndSet(AtomicLong a, long expect, long update) {
    return checkAtomic(a).weakCompareAndSet(expect, update);
  }

  @Override
  public long getAndIncrement(AtomicLong a) {
    return checkAtomic(a).getAndIncrement();
  }

  @Override
  public long getAndDecrement(AtomicLong a) {
    return checkAtomic(a).getAndDecrement();
  }

  @Override
  public long incrementAndGet(AtomicLong a) {
    return checkAtomic(a).incrementAndGet();
  }

  @Override
  public long decrementAndGet(AtomicLong a) {
    return checkAtomic(a).decrementAndGet();
  }

  @Override
  public long getAndAdd(AtomicLong a, long delta) {
    return checkAtomic(a).getAndAdd(delta);
  }

  @Override
  public long addAndGet(AtomicLong a, long delta) {
    return checkAtomic(a).addAndGet(delta);
  }

  @Override
  public long getAndSet(AtomicLong a, long v) {
    return checkAtomic(a).getAndSet(v);
  }

  // ---- references ----

  @Override
  public <T> WeakReference<T> weakRef(T o) {
    return new WeakReference<T>(o);
  }

  @Override
  public <T> SoftReference<T> softRef(T o) {
    return new SoftReference<T>(o);
  }

  @Override
  public <T> T deref(Reference<T> ref) {
    return checkJdk(ref, "reference").get();
  }
}
