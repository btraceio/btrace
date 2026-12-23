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
package io.btrace.appaccess;

import io.btrace.core.comm.StringMapDataCommand;
import io.btrace.core.extensions.Extension;
import io.btrace.core.extensions.Permission;
import io.btrace.core.types.BTraceMap;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Implementation of {@link AppAccessService}. */
public final class AppAccessServiceImpl extends Extension implements AppAccessService {
  // An agent older than 3.1.0 does not know APPLICATION_ACCESS: it drops the unknown name from
  // this extension's manifest and would link it with no permission at all. On such an agent this
  // throws, so the implementation never links there.
  static {
    Permission.valueOf("APPLICATION_ACCESS");
  }

  @Override
  public String str(Object o) {
    return String.valueOf(o);
  }

  @Override
  public int hash(Object o) {
    return o == null ? 0 : o.hashCode();
  }

  @Override
  public boolean equals(Object a, Object b) {
    return Objects.equals(a, b);
  }

  @Override
  public <T extends Comparable<? super T>> int compareTo(T a, T b) {
    if (a == b) {
      return 0;
    }
    if (a == null) {
      return -1;
    }
    if (b == null) {
      return 1;
    }
    return a.compareTo(b);
  }

  private static <M extends Map<?, ?>> M checkMap(M map) {
    if (map == null) {
      throw new IllegalArgumentException("map is null");
    }
    return map;
  }

  private static <M extends Map<?, ?>> M ownMap(M map) {
    if (!(checkMap(map) instanceof BTraceMap)) {
      throw new IllegalArgumentException(
          "only maps from newHashMap() or newWeakMap() can be changed, not "
              + map.getClass().getName());
    }
    return map;
  }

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
  public <E> boolean contains(Collection<E> c, Object o) {
    if (c == null) {
      throw new IllegalArgumentException("collection is null");
    }
    return c.contains(o);
  }

  @Override
  public boolean contains(Object[] array, Object o) {
    if (array == null) {
      return false;
    }
    for (Object e : array) {
      if (Objects.equals(o, e)) {
        return true;
      }
    }
    return false;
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
  public <K, V> void putAll(Map<K, V> src, Map<K, V> dst) {
    List<Map.Entry<K, V>> entries = entries(checkMap(src));
    ownMap(dst);
    synchronized (dst) {
      for (Map.Entry<K, V> e : entries) {
        dst.put(e.getKey(), e.getValue());
      }
    }
  }

  @Override
  public <K, V> void copy(Map<K, V> src, Map<K, V> dst) {
    List<Map.Entry<K, V>> entries = entries(checkMap(src));
    ownMap(dst);
    synchronized (dst) {
      dst.clear();
      for (Map.Entry<K, V> e : entries) {
        dst.put(e.getKey(), e.getValue());
      }
    }
  }

  // BTrace's own map is locked while copied; an application's map is read as the application would
  @SuppressWarnings("SynchronizationOnLocalVariableOrMethodParameter")
  private static <K, V> List<Map.Entry<K, V>> entries(Map<K, V> map) {
    if (map instanceof BTraceMap) {
      synchronized (map) {
        return snapshot(map);
      }
    }
    return snapshot(map);
  }

  private static <K, V> List<Map.Entry<K, V>> snapshot(Map<K, V> map) {
    List<Map.Entry<K, V>> out = new ArrayList<Map.Entry<K, V>>();
    for (Map.Entry<K, V> e : map.entrySet()) {
      out.add(new AbstractMap.SimpleImmutableEntry<K, V>(e.getKey(), e.getValue()));
    }
    return out;
  }

  @Override
  public void printMap(Map<?, ?> map) {
    if (map == null) {
      getContext().send("null");
      return;
    }
    Map<String, String> data = new HashMap<String, String>();
    for (Map.Entry<?, ?> e : entries(map)) {
      data.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
    }
    getContext().send(new StringMapDataCommand(null, data));
  }
}
