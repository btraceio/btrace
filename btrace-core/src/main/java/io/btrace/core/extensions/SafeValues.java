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
package io.btrace.core.extensions;

import io.btrace.core.types.AnyType;
import io.btrace.core.types.BTraceCollection;
import io.btrace.core.types.BTraceMap;
import java.io.File;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URI;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Text, hash codes and equality of values without running application code.
 *
 * <p>An object of a JDK class is not safe by itself: {@code List.toString} calls its elements'
 * {@code toString}, {@code Collections.unmodifiableMap(m)} passes every call to {@code m}, and a
 * {@code TreeMap} calls its comparator. So these methods trust only:
 *
 * <ul>
 *   <li><b>values</b> ({@link #isValue}): {@code String}, the boxed primitives, {@code BigInteger},
 *       {@code BigDecimal}, {@code Class} and enum constants (by {@link Enum#name()}, since an enum
 *       may override {@code toString});
 *   <li><b>describable JDK objects</b>: threads, JDK throwables, files and paths, {@code URI},
 *       {@code UUID}, dates and {@code java.time} values, locales, the atomic numbers, and {@link
 *       ExtensionValue}s, which may be printed with their own {@code toString};
 *   <li><b>plain containers</b> ({@link #isPlainContainer}): arrays, BTrace's own maps and
 *       collections, and a fixed list of JDK collection classes that never call out while being
 *       iterated. They are read element by element, never locked, with nesting limited to {@value
 *       #MAX_DEPTH} levels.
 * </ul>
 *
 * <p>Everything else is handled by identity: printed as {@code class@identityHash}, hashed with
 * {@link System#identityHashCode} and compared with {@code ==}. The {@code btrace-appaccess}
 * extension offers the real {@code toString}, {@code hashCode} and {@code equals}, behind the
 * {@link Permission#APPLICATION_ACCESS} permission.
 *
 * @since 3.1.0
 */
public final class SafeValues {
  /** How deep containers inside containers are read before falling back to identity. */
  public static final int MAX_DEPTH = 8;

  private static final Set<String> PLAIN_CONTAINERS =
      new HashSet<String>(
          Arrays.asList(
              "java.util.ArrayList",
              "java.util.LinkedList",
              "java.util.ArrayDeque",
              "java.util.HashMap",
              "java.util.LinkedHashMap",
              "java.util.HashSet",
              "java.util.LinkedHashSet",
              "java.util.IdentityHashMap",
              "java.util.Arrays$ArrayList",
              "java.util.Collections$EmptyList",
              "java.util.Collections$EmptySet",
              "java.util.Collections$EmptyMap",
              "java.util.Collections$SingletonList",
              "java.util.Collections$SingletonSet",
              "java.util.Collections$SingletonMap",
              "java.util.concurrent.ConcurrentHashMap",
              "java.util.concurrent.ConcurrentLinkedQueue",
              "java.util.concurrent.ConcurrentLinkedDeque",
              "java.util.concurrent.CopyOnWriteArrayList"));

  // List.of, Set.of and Map.of (JDK 9+)
  private static final String IMMUTABLE_COLLECTIONS = "java.util.ImmutableCollections$";

  private SafeValues() {}

  private static boolean isJdk(Class<?> c) {
    return c.getClassLoader() == null;
  }

  /**
   * Whether {@code o} is a value whose {@code toString}, {@code hashCode} and {@code equals} are
   * the JDK's own: {@code null}, a {@code String}, a boxed primitive, a {@code BigInteger} or
   * {@code BigDecimal} (not a subclass), a {@code Class}, an enum constant, or {@link
   * AnyType#VOID}, the placeholder passed for the return value of a void method.
   */
  public static boolean isValue(Object o) {
    if (o == null
        || o instanceof String
        || o instanceof Class
        || o instanceof Enum
        || o == AnyType.VOID) {
      return true;
    }
    Class<?> c = o.getClass();
    return c == Integer.class
        || c == Long.class
        || c == Short.class
        || c == Byte.class
        || c == Double.class
        || c == Float.class
        || c == Character.class
        || c == Boolean.class
        || c == BigInteger.class
        || c == BigDecimal.class;
  }

  /**
   * Whether {@code o} may be used as a key of a hash map without running application code: a
   * {@linkplain #isValue value} or a describable JDK object whose {@code hashCode} and {@code
   * equals} are the JDK's own.
   */
  public static boolean isSafeKey(Object o) {
    return isValue(o) || isDescribable(o);
  }

  /**
   * Whether {@code o} is an array, one of BTrace's own maps and collections, or one of the JDK
   * collection classes that never call application code while being iterated: {@code ArrayList},
   * {@code LinkedList}, {@code ArrayDeque}, {@code HashMap}, {@code LinkedHashMap}, {@code
   * HashSet}, {@code LinkedHashSet}, {@code IdentityHashMap}, {@code ConcurrentHashMap}, {@code
   * ConcurrentLinkedQueue}, {@code ConcurrentLinkedDeque}, {@code CopyOnWriteArrayList}, {@code
   * Arrays.asList}, the empty and singleton collections, and {@code List.of}, {@code Set.of} and
   * {@code Map.of}. Wrappers ({@code unmodifiable*}, {@code synchronized*}, {@code checked*}),
   * sorted collections, which call their comparator, and subclasses are not.
   */
  public static boolean isPlainContainer(Object o) {
    if (o == null) {
      return false;
    }
    if (o instanceof BTraceMap || o instanceof BTraceCollection) {
      return true;
    }
    Class<?> c = o.getClass();
    if (c.isArray()) {
      return true;
    }
    if (!isJdk(c)) {
      return false;
    }
    String name = c.getName();
    return PLAIN_CONTAINERS.contains(name)
        || (name.startsWith(IMMUTABLE_COLLECTIONS)
            && (o instanceof Collection || o instanceof Map));
  }

  // JDK classes whose toString, hashCode and equals depend only on their own state
  private static boolean isDescribable(Object o) {
    if (o instanceof ExtensionValue) {
      return true;
    }
    Class<?> c = o.getClass();
    if (!isJdk(c)) {
      return false;
    }
    if (o instanceof Thread
        || o instanceof Throwable
        || o instanceof File
        || o instanceof Path
        || o instanceof URI
        || o instanceof UUID
        || o instanceof Date
        || o instanceof Locale
        || c == AtomicInteger.class
        || c == AtomicLong.class
        || c == AtomicBoolean.class) {
      return true;
    }
    return c.getName().startsWith("java.time.");
  }

  /** {@code class@identityHash}, or {@code "null"}. */
  public static String identityStr(Object o) {
    if (o == null) {
      return "null";
    }
    return o.getClass().getName() + "@" + Integer.toHexString(System.identityHashCode(o));
  }

  /**
   * Text for {@code o}: values and describable JDK objects describe themselves, enum constants give
   * their name, plain containers are written element by element ({@code [a, b]}, {@code {k=v}}) and
   * anything else gives {@link #identityStr}.
   */
  public static String str(Object o) {
    StringBuilder sb = new StringBuilder();
    appendStr(sb, o, 0, null);
    return sb.toString();
  }

  private static void appendStr(
      StringBuilder sb, Object o, int depth, IdentityHashMap<Object, Boolean> seen) {
    if (o == null) {
      sb.append("null");
      return;
    }
    if (o instanceof String) {
      sb.append((String) o);
      return;
    }
    if (o instanceof Enum) {
      sb.append(((Enum<?>) o).name());
      return;
    }
    if (isValue(o) || isDescribable(o)) {
      sb.append(ownText(o));
      return;
    }
    if (!isPlainContainer(o) || depth >= MAX_DEPTH) {
      sb.append(identityStr(o));
      return;
    }
    if (seen == null) {
      seen = new IdentityHashMap<Object, Boolean>();
    }
    if (seen.put(o, Boolean.TRUE) != null) {
      sb.append(identityStr(o));
      return;
    }
    int mark = sb.length();
    try {
      if (o.getClass().isArray()) {
        appendArray(sb, o, depth, seen);
      } else if (o instanceof Map) {
        sb.append('{');
        boolean first = true;
        for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
          if (!first) {
            sb.append(", ");
          }
          first = false;
          appendStr(sb, e.getKey(), depth + 1, seen);
          sb.append('=');
          appendStr(sb, e.getValue(), depth + 1, seen);
        }
        sb.append('}');
      } else {
        sb.append('[');
        boolean first = true;
        for (Object e : (Collection<?>) o) {
          if (!first) {
            sb.append(", ");
          }
          first = false;
          appendStr(sb, e, depth + 1, seen);
        }
        sb.append(']');
      }
    } catch (RuntimeException e) { // swallow: changed while read (e.g. ConcurrentModification)
      sb.setLength(mark);
      sb.append(identityStr(o));
    } finally {
      seen.remove(o);
    }
  }

  private static void appendArray(
      StringBuilder sb, Object array, int depth, IdentityHashMap<Object, Boolean> seen) {
    if (array instanceof Object[]) {
      Object[] a = (Object[]) array;
      sb.append('[');
      for (int i = 0; i < a.length; i++) {
        if (i > 0) {
          sb.append(", ");
        }
        appendStr(sb, a[i], depth + 1, seen);
      }
      sb.append(']');
    } else if (array instanceof int[]) {
      sb.append(Arrays.toString((int[]) array));
    } else if (array instanceof long[]) {
      sb.append(Arrays.toString((long[]) array));
    } else if (array instanceof byte[]) {
      sb.append(Arrays.toString((byte[]) array));
    } else if (array instanceof short[]) {
      sb.append(Arrays.toString((short[]) array));
    } else if (array instanceof char[]) {
      sb.append(Arrays.toString((char[]) array));
    } else if (array instanceof boolean[]) {
      sb.append(Arrays.toString((boolean[]) array));
    } else if (array instanceof float[]) {
      sb.append(Arrays.toString((float[]) array));
    } else {
      sb.append(Arrays.toString((double[]) array));
    }
  }

  private static String ownText(Object o) {
    try {
      String s = o.toString();
      return s != null ? s : "null";
    } catch (RuntimeException e) { // swallow: a JDK toString that fails prints as identity
      return identityStr(o);
    }
  }

  /**
   * A hash code for {@code o}: {@code hashCode()} of values and describable JDK objects, the {@link
   * List}, {@link Set} and {@link Map} contracts for plain lists, sets and maps (with their
   * contents hashed by this method), and the identity hash for anything else, arrays included.
   */
  public static int hash(Object o) {
    return hash(o, 0);
  }

  private static int hash(Object o, int depth) {
    if (o == null) {
      return 0;
    }
    if (isValue(o) || isDescribable(o)) {
      try {
        return o.hashCode();
      } catch (RuntimeException e) { // swallow: fall back to the identity hash
        return System.identityHashCode(o);
      }
    }
    if (depth >= MAX_DEPTH || o.getClass().isArray() || !isPlainContainer(o)) {
      return System.identityHashCode(o);
    }
    try {
      if (o instanceof List) {
        int h = 1;
        for (Object e : (List<?>) o) {
          h = 31 * h + hash(e, depth + 1);
        }
        return h;
      }
      if (o instanceof Set) {
        int h = 0;
        for (Object e : (Set<?>) o) {
          h += hash(e, depth + 1);
        }
        return h;
      }
      if (o instanceof Map) {
        int h = 0;
        for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
          h += hash(e.getKey(), depth + 1) ^ hash(e.getValue(), depth + 1);
        }
        return h;
      }
    } catch (RuntimeException e) { // swallow: changed while read
      return System.identityHashCode(o);
    }
    return System.identityHashCode(o);
  }

  /**
   * Whether {@code a} and {@code b} are equal: {@code equals} when both are values or describable
   * JDK objects, element by element when both are plain lists, sets or maps, and {@code ==}
   * otherwise, arrays included.
   */
  public static boolean equals(Object a, Object b) {
    return equals(a, b, 0);
  }

  private static boolean equals(Object a, Object b, int depth) {
    if (a == b) {
      return true;
    }
    if (a == null || b == null) {
      return false;
    }
    if ((isValue(a) || isDescribable(a)) && (isValue(b) || isDescribable(b))) {
      try {
        return a.equals(b);
      } catch (RuntimeException e) { // swallow: unequal unless identical
        return false;
      }
    }
    if (depth >= MAX_DEPTH
        || a.getClass().isArray()
        || !isPlainContainer(a)
        || !isPlainContainer(b)) {
      return false;
    }
    try {
      if (a instanceof List && b instanceof List) {
        Iterator<?> ia = ((List<?>) a).iterator();
        Iterator<?> ib = ((List<?>) b).iterator();
        while (ia.hasNext() && ib.hasNext()) {
          if (!equals(ia.next(), ib.next(), depth + 1)) {
            return false;
          }
        }
        return !ia.hasNext() && !ib.hasNext();
      }
      if (a instanceof Set && b instanceof Set) {
        Set<?> sa = (Set<?>) a;
        Set<?> sb = (Set<?>) b;
        return sa.size() == sb.size() && containsAll(sb, sa, depth);
      }
      if (a instanceof Map && b instanceof Map) {
        Map<?, ?> ma = (Map<?, ?>) a;
        Map<?, ?> mb = (Map<?, ?>) b;
        if (ma.size() != mb.size()) {
          return false;
        }
        outer:
        for (Map.Entry<?, ?> ea : ma.entrySet()) {
          for (Map.Entry<?, ?> eb : mb.entrySet()) {
            if (equals(ea.getKey(), eb.getKey(), depth + 1)) {
              if (equals(ea.getValue(), eb.getValue(), depth + 1)) {
                continue outer;
              }
              return false;
            }
          }
          return false;
        }
        return true;
      }
    } catch (RuntimeException e) { // swallow: changed while read
      return false;
    }
    return false;
  }

  private static boolean containsAll(Collection<?> in, Collection<?> elements, int depth) {
    for (Object e : elements) {
      if (!contains(in, e, depth)) {
        return false;
      }
    }
    return true;
  }

  private static boolean contains(Iterable<?> in, Object o, int depth) {
    for (Object e : in) {
      if (equals(e, o, depth + 1)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether {@code c}, a plain container, holds an element {@linkplain #equals(Object, Object)
   * equal} to {@code o}.
   */
  public static boolean contains(Collection<?> c, Object o) {
    return contains(c, o, -1);
  }
}
