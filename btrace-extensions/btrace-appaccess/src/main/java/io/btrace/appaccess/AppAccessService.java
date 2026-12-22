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

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import java.util.Collection;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The application's own {@code toString}, {@code hashCode}, {@code equals} and {@code compareTo},
 * and map and collection lookups that use them.
 *
 * <p>The core DSL and {@code btrace-utils} never run application code: they print an application
 * object as {@code class@identityHash}, hash it by identity and compare it by reference, and refuse
 * maps that could call out. This service does what they refuse, which is why it needs {@link
 * Permission#APPLICATION_ACCESS}: application code may have side effects, take the application's
 * locks, re-enter instrumented methods (whose probes BTrace then skips) or throw. Its exceptions
 * propagate out of these methods as they are.
 *
 * @since 3.1.0
 */
@ServiceDescriptor(permissions = {Permission.APPLICATION_ACCESS})
public interface AppAccessService {
  /** {@link String#valueOf(Object)}: the object's own {@code toString}, or {@code "null"}. */
  @NotNull String str(@Nullable Object o);

  /** The object's own {@code hashCode}; 0 for {@code null}. */
  int hash(@Nullable Object o);

  /** {@link java.util.Objects#equals}: the object's own {@code equals}. */
  boolean equals(@Nullable Object a, @Nullable Object b);

  /**
   * {@code a.compareTo(b)}, the application's own ordering; {@code null} comes before any object.
   */
  <T extends Comparable<? super T>> int compareTo(@Nullable T a, @Nullable T b);

  /** {@link Map#get} on any map, with the keys' own {@code hashCode} and {@code equals}. */
  @Nullable <K, V> V get(@NotNull Map<K, V> map, @Nullable K key);

  /** {@link Map#containsKey} on any map. */
  <K, V> boolean containsKey(@NotNull Map<K, V> map, @Nullable K key);

  /** {@link Map#containsValue} on any map, with the values' own {@code equals}. */
  <K, V> boolean containsValue(@NotNull Map<K, V> map, @Nullable V value);

  /** {@link Collection#contains} on any collection. */
  <E> boolean contains(@NotNull Collection<E> c, @Nullable Object o);

  /** Whether the array holds an element {@link #equals(Object, Object) equal} to {@code o}. */
  boolean contains(@Nullable Object[] array, @Nullable Object o);

  /**
   * {@link Map#put} on one of BTrace's own maps (from {@code btrace-utils}' {@code newHashMap} or
   * {@code newWeakMap}), with any key.
   */
  @Nullable <K, V> V put(@NotNull Map<K, V> map, @Nullable K key, @Nullable V value);

  /** {@link Map#remove} on one of BTrace's own maps, with any key. */
  @Nullable <K, V> V remove(@NotNull Map<K, V> map, @Nullable K key);

  /** Puts every entry of {@code src}, any map, into {@code dst}, one of BTrace's own maps. */
  <K, V> void putAll(@NotNull Map<K, V> src, @NotNull Map<K, V> dst);

  /** Replaces the contents of {@code dst}, one of BTrace's own maps, with those of {@code src}. */
  <K, V> void copy(@NotNull Map<K, V> src, @NotNull Map<K, V> dst);

  /** Prints any map as key-value data, each key and value through its own {@code toString}. */
  void printMap(@Nullable Map<?, ?> map);
}
