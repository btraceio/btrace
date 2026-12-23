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
import io.btrace.core.extensions.SafeValues;
import io.btrace.core.types.BTraceCollection;
import io.btrace.core.types.BTraceDeque;
import io.btrace.core.types.BTraceMap;
import java.lang.ref.Reference;
import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;
import java.util.AbstractMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Collections, atomics and references for a probe's own data, without running application code.
 * BTrace's own maps and collections are read and changed; their keys must be {@linkplain
 * SafeValues#isSafeKey safe}. Plain JDK maps and collections of the application ({@link
 * SafeValues#isPlainContainer}) are only read, never locked and never looked up by key. Values are
 * compared and printed by the {@link SafeValues} rules.
 */
public final class CollectionsServiceImpl extends Extension implements CollectionsService {

  public CollectionsServiceImpl() {}

  // ---- acceptance helpers ----

  private static final String APPACCESS =
      "; the btrace-appaccess extension (permission APPLICATION_ACCESS) can";

  private static boolean isJdk(Object o) {
    return o.getClass().getClassLoader() == null;
  }

  /**
   * A map that may be read: BTrace's own, or a plain JDK map ({@link SafeValues#isPlainContainer})
   * of the application. Wrappers, sorted maps and other classes may run application code when read.
   */
  private static <M extends Map<?, ?>> M checkMap(M map) {
    if (map == null) {
      throw new IllegalArgumentException("map is null");
    }
    if (!SafeValues.isPlainContainer(map)) {
      throw new IllegalArgumentException(
          "unsupported map: "
              + map.getClass().getName()
              + " may run application code when read"
              + APPACCESS
              + " read it");
    }
    return map;
  }

  private static <C extends Collection<?>> C checkCollection(C c) {
    if (c == null) {
      throw new IllegalArgumentException("collection is null");
    }
    if (!SafeValues.isPlainContainer(c)) {
      throw new IllegalArgumentException(
          "unsupported collection: "
              + c.getClass().getName()
              + " may run application code when read"
              + APPACCESS
              + " read it");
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

  /**
   * A map that may be looked up by key: only BTrace's own, whose keys are all {@linkplain
   * SafeValues#isSafeKey safe}. A lookup in an application map calls its keys' {@code equals} or
   * changes an access-ordered map.
   */
  private static <M extends Map<?, ?>> M lookupMap(M map) {
    if (map == null) {
      throw new IllegalArgumentException("map is null");
    }
    if (!(map instanceof BTraceMap)) {
      throw new IllegalArgumentException(
          "only maps from newHashMap() or newWeakMap() can be looked up by key, not "
              + map.getClass().getName()
              + APPACCESS
              + " look up application maps");
    }
    return map;
  }

  /**
   * A key for one of BTrace's own maps: a hash map calls its keys' {@code hashCode} and {@code
   * equals}, so an application object is refused.
   */
  private static <K> K checkKey(K key) {
    if (!SafeValues.isSafeKey(key)) {
      throw new IllegalArgumentException(
          "an application object cannot be a map key: "
              + SafeValues.identityStr(key)
              + " (use identityStr(o) as the key"
              + APPACCESS
              + " use it as it is)");
    }
    return key;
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

  /** A number that can be sent without running application code. */
  private static Number number(Object n) {
    if (n == null || (n instanceof Number && SafeValues.isValue(n))) {
      return (Number) n;
    }
    if (n.getClass() == AtomicInteger.class) {
      return Integer.valueOf(((AtomicInteger) n).get());
    }
    if (n.getClass() == AtomicLong.class) {
      return Long.valueOf(((AtomicLong) n).get());
    }
    throw new IllegalArgumentException("not a JDK number: " + SafeValues.identityStr(n));
  }

  // a key or value as text; null stays null
  private static String text(Object o) {
    return o == null ? null : SafeValues.str(o);
  }

  /** The entries of a readable map; BTrace's own is locked while copied, an application's never. */
  private static List<Map.Entry<Object, Object>> entries(Map<?, ?> map) {
    List<Map.Entry<Object, Object>> out = new ArrayList<Map.Entry<Object, Object>>();
    if (map instanceof BTraceMap) {
      synchronized (map) {
        copyEntries(map, out);
      }
    } else {
      copyEntries(map, out);
    }
    return out;
  }

  private static void copyEntries(Map<?, ?> map, List<Map.Entry<Object, Object>> out) {
    for (Map.Entry<?, ?> e : map.entrySet()) {
      out.add(new AbstractMap.SimpleImmutableEntry<Object, Object>(e.getKey(), e.getValue()));
    }
  }

  private static <E> List<Object> elements(Collection<E> c) {
    if (c instanceof BTraceCollection) {
      synchronized (c) {
        return new ArrayList<Object>(c);
      }
    }
    return new ArrayList<Object>(c);
  }

  // ---- printing ----

  @Override
  public void printMap(Map<?, ?> map) {
    if (map == null) {
      getContext().send("null");
      return;
    }
    if (!SafeValues.isPlainContainer(map)) {
      getContext().send(SafeValues.identityStr(map));
      return;
    }
    Map<String, String> data = new HashMap<String, String>();
    for (Map.Entry<Object, Object> e : entries(map)) {
      data.put(text(e.getKey()), text(e.getValue()));
    }
    getContext().send(new StringMapDataCommand(null, data));
  }

  @Override
  public void printNumber(String name, Number value) {
    getContext().send(new NumberDataCommand(name, number(value)));
  }

  @Override
  public void printNumberMap(String name, Map<String, ? extends Number> data) {
    Map<String, Number> copy = new HashMap<String, Number>();
    for (Map.Entry<Object, Object> e : entries(checkMap(data))) {
      copy.put(text(e.getKey()), number(e.getValue()));
    }
    getContext().send(new NumberMapDataCommand(name, copy));
  }

  @Override
  public void printStringMap(String name, Map<String, String> data) {
    Map<String, String> copy = new HashMap<String, String>();
    for (Map.Entry<Object, Object> e : entries(checkMap(data))) {
      copy.put(text(e.getKey()), text(e.getValue()));
    }
    getContext().send(new StringMapDataCommand(name, copy));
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
    lookupMap(map);
    return SafeValues.isSafeKey(key) ? map.get(key) : null;
  }

  @Override
  public <K, V> boolean containsKey(Map<K, V> map, K key) {
    lookupMap(map);
    return SafeValues.isSafeKey(key) && map.containsKey(key);
  }

  @Override
  public <K, V> boolean containsValue(Map<K, V> map, V value) {
    for (Map.Entry<Object, Object> e : entries(checkMap(map))) {
      if (SafeValues.equals(e.getValue(), value)) {
        return true;
      }
    }
    return false;
  }

  @Override
  public <K, V> V put(Map<K, V> map, K key, V value) {
    return ownMap(map).put(checkKey(key), value);
  }

  @Override
  public <K, V> V remove(Map<K, V> map, K key) {
    ownMap(map);
    return SafeValues.isSafeKey(key) ? map.remove(key) : null;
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
    List<Map.Entry<Object, Object>> entries = keyedEntries(src);
    ownMap(dst);
    putEntries(entries, dst);
  }

  @Override
  public <K, V> void copy(Map<K, V> src, Map<K, V> dst) {
    List<Map.Entry<Object, Object>> entries = keyedEntries(src);
    ownMap(dst);
    synchronized (dst) {
      dst.clear();
      putEntries(entries, dst);
    }
  }

  // the entries of src, all of whose keys may go into one of BTrace's own maps
  private static List<Map.Entry<Object, Object>> keyedEntries(Map<?, ?> src) {
    List<Map.Entry<Object, Object>> entries = entries(checkMap(src));
    for (Map.Entry<Object, Object> e : entries) {
      checkKey(e.getKey());
    }
    return entries;
  }

  @SuppressWarnings("unchecked")
  private static <K, V> void putEntries(List<Map.Entry<Object, Object>> entries, Map<K, V> dst) {
    synchronized (dst) {
      for (Map.Entry<Object, Object> e : entries) {
        dst.put((K) e.getKey(), (V) e.getValue());
      }
    }
  }

  // ---- collections ----

  @Override
  @SuppressWarnings("unchecked")
  public <V> void copy(Collection<V> src, Collection<V> dst) {
    List<Object> elements = elements(checkCollection(src));
    ownCollection(dst);
    synchronized (dst) {
      dst.clear();
      dst.addAll((Collection<? extends V>) elements);
    }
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
    for (Object e : elements(checkCollection(c))) {
      if (SafeValues.equals(e, o)) {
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
      if (SafeValues.equals(e, o)) {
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
    return elements(checkCollection(c)).toArray();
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
