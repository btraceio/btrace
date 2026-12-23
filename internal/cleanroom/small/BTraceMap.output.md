```java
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
```

- The cached view fields are private and lazily filled inside the synchronized accessors. They are marked `transient`, but this has no effect because the class is not `Serializable`.
- `equals` passes its argument straight to the wrapped map. As a result, `map.equals(map)` compares the wrapped map with the `BTraceMap` itself. That comparison still holds, because the `BTraceMap` reports the same entries.
- `clone` does not call `super.clone()` and does not synchronize, because it reads only the immutable `isWeak` flag.
- The constructor throws a bare `NullPointerException` with no message.
