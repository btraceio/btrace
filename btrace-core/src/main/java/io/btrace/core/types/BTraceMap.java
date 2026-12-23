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
package io.btrace.core.types;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Synchronized map used by BTrace scripts for aggregated data. Wraps a {@link HashMap} or a {@link
 * WeakHashMap}; every operation is synchronized on this instance.
 *
 * @param <K> key type
 * @param <V> value type
 */
public final class BTraceMap<K, V> implements Map<K, V>, Cloneable {
  private final Map<K, V> m;
  private final boolean isWeak;

  private transient Set<K> keySet;
  private transient Set<Map.Entry<K, V>> entrySet;
  private transient Collection<V> values;

  /**
   * Wraps the given map; the map itself is used as storage.
   *
   * @param m the map to wrap
   * @throws NullPointerException if {@code m} is {@code null}
   */
  public BTraceMap(Map<K, V> m) {
    if (m == null) {
      throw new NullPointerException();
    }
    this.m = m;
    this.isWeak = (m instanceof WeakHashMap);
  }

  /** {@inheritDoc} */
  @Override
  public synchronized int size() {
    return m.size();
  }

  /** {@inheritDoc} */
  @Override
  public synchronized boolean isEmpty() {
    return m.isEmpty();
  }

  /** {@inheritDoc} */
  @Override
  public synchronized boolean containsKey(Object key) {
    return m.containsKey(key);
  }

  /** {@inheritDoc} */
  @Override
  public synchronized boolean containsValue(Object value) {
    return m.containsValue(value);
  }

  /** {@inheritDoc} */
  @Override
  public synchronized V get(Object key) {
    return m.get(key);
  }

  /** {@inheritDoc} */
  @Override
  public synchronized V put(K key, V value) {
    return m.put(key, value);
  }

  /** {@inheritDoc} */
  @Override
  public synchronized V remove(Object key) {
    return m.remove(key);
  }

  /** {@inheritDoc} */
  @Override
  public synchronized void putAll(Map<? extends K, ? extends V> map) {
    m.putAll(map);
  }

  /** {@inheritDoc} */
  @Override
  public synchronized void clear() {
    m.clear();
  }

  /** Returns the wrapped map's live key set view. */
  @Override
  public synchronized Set<K> keySet() {
    if (keySet == null) {
      keySet = m.keySet();
    }
    return keySet;
  }

  /** Returns the wrapped map's live entry set view. */
  @Override
  public synchronized Set<Map.Entry<K, V>> entrySet() {
    if (entrySet == null) {
      entrySet = m.entrySet();
    }
    return entrySet;
  }

  /** Returns the wrapped map's live values view. */
  @Override
  public synchronized Collection<V> values() {
    if (values == null) {
      values = m.values();
    }
    return values;
  }

  /** {@inheritDoc} */
  @Override
  public synchronized boolean equals(Object o) {
    return m.equals(o);
  }

  /** {@inheritDoc} */
  @Override
  public synchronized int hashCode() {
    return m.hashCode();
  }

  /** {@inheritDoc} */
  @Override
  public synchronized String toString() {
    return m.toString();
  }

  /**
   * Returns a new, empty map of the same kind (weak or not); entries are not copied.
   *
   * @return a new empty {@code BTraceMap}
   * @throws CloneNotSupportedException never thrown
   */
  @Override
  protected Object clone() throws CloneNotSupportedException {
    return new BTraceMap<K, V>(isWeak ? new WeakHashMap<K, V>() : new HashMap<K, V>());
  }
}
