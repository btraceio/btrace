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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.types.AnyType;
import io.btrace.core.types.BTraceDeque;
import io.btrace.core.types.BTraceMap;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.AbstractList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class SafeValuesTest {
  /** An application object whose methods must never run. */
  static final class AppValue implements Comparable<AppValue> {
    @Override
    public String toString() {
      throw new AssertionError("toString() ran");
    }

    @Override
    public int hashCode() {
      throw new AssertionError("hashCode() ran");
    }

    @Override
    public boolean equals(Object o) {
      throw new AssertionError("equals() ran");
    }

    @Override
    public int compareTo(AppValue o) {
      throw new AssertionError("compareTo() ran");
    }
  }

  enum Colour {
    RED {
      @Override
      public String toString() {
        throw new AssertionError("toString() ran");
      }
    }
  }

  /** An application list: its iterator is application code. */
  static final class AppList extends AbstractList<String> {
    @Override
    public String get(int index) {
      throw new AssertionError("get() ran");
    }

    @Override
    public int size() {
      throw new AssertionError("size() ran");
    }
  }

  static final class AppArrayList extends ArrayList<String> {}

  /** An application exception: a JDK type, but its methods are application code. */
  static final class Failing extends RuntimeException {
    @Override
    public String toString() {
      throw new IllegalStateException();
    }

    @Override
    public boolean equals(Object o) {
      throw new IllegalStateException();
    }

    @Override
    public int hashCode() {
      throw new IllegalStateException();
    }
  }

  private static String id(Object o) {
    return SafeValues.identityStr(o);
  }

  @Test
  void valuesAreTheJdkValueTypes() {
    for (Object v :
        new Object[] {
          null,
          "s",
          1,
          1L,
          (short) 1,
          (byte) 1,
          1d,
          1f,
          'c',
          true,
          BigInteger.ONE,
          BigDecimal.ONE,
          String.class,
          Colour.RED
        }) {
      assertTrue(SafeValues.isValue(v), String.valueOf(v == Colour.RED ? "RED" : v));
    }
    assertFalse(SafeValues.isValue(new AppValue()));
    assertFalse(SafeValues.isValue(new ArrayList<>()));
    assertFalse(SafeValues.isValue(new AtomicInteger()));
    assertFalse(SafeValues.isValue(new BigInteger("1") {}), "a subclass may override toString");
  }

  @Test
  void safeKeysAreValuesAndDescribableJdkObjects() {
    assertTrue(SafeValues.isSafeKey("k"));
    assertTrue(SafeValues.isSafeKey(Thread.currentThread()));
    assertTrue(SafeValues.isSafeKey(new AtomicInteger()));
    assertFalse(SafeValues.isSafeKey(new AppValue()));
    assertFalse(SafeValues.isSafeKey(new ArrayList<>()), "a list hashes its elements");
  }

  @Test
  void plainContainersAreAFixedListOfJdkClasses() {
    assertTrue(SafeValues.isPlainContainer(new ArrayList<>()));
    assertTrue(SafeValues.isPlainContainer(new HashMap<>()));
    assertTrue(SafeValues.isPlainContainer(new ConcurrentHashMap<>()));
    assertTrue(SafeValues.isPlainContainer(Arrays.asList("a")));
    assertTrue(SafeValues.isPlainContainer(Collections.emptyList()));
    assertTrue(SafeValues.isPlainContainer(Collections.singletonMap("k", "v")));
    assertTrue(SafeValues.isPlainContainer(new int[0]));
    assertTrue(SafeValues.isPlainContainer(new BTraceMap<>(new HashMap<>())));
    assertTrue(SafeValues.isPlainContainer(new BTraceDeque<>(new ArrayDeque<>())));
    assertFalse(SafeValues.isPlainContainer(null));
    assertFalse(SafeValues.isPlainContainer("s"));
    assertFalse(SafeValues.isPlainContainer(new TreeMap<>()), "calls its comparator");
    assertFalse(SafeValues.isPlainContainer(Collections.unmodifiableMap(new HashMap<>())));
    assertFalse(SafeValues.isPlainContainer(Collections.synchronizedList(new ArrayList<>())));
    assertFalse(SafeValues.isPlainContainer(new AppArrayList()), "a subclass may override");
    assertFalse(SafeValues.isPlainContainer(new AppList()));
  }

  @Test
  void strWritesValuesAndPlainContainers() {
    assertEquals("null", SafeValues.str(null));
    assertEquals("s", SafeValues.str("s"));
    assertEquals("42", SafeValues.str(42));
    assertEquals("RED", SafeValues.str(Colour.RED));
    assertEquals("class java.lang.String", SafeValues.str(String.class));
    assertEquals("void", SafeValues.str(AnyType.VOID), "a void method's return placeholder");
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("a", Arrays.asList(1, null));
    m.put("b", new long[] {7});
    assertEquals("{a=[1, null], b=[7]}", SafeValues.str(m));
    assertEquals("[x, true]", SafeValues.str(new Object[] {'x', true}));
    for (Object a :
        new Object[] {
          new byte[] {1},
          new short[] {1},
          new char[] {'1'},
          new boolean[] {true},
          new float[] {1},
          new double[] {1},
          new int[] {1}
        }) {
      assertTrue(SafeValues.str(a).startsWith("[") && SafeValues.str(a).endsWith("]"));
    }
  }

  @Test
  void strNeverRunsApplicationCode() {
    AppValue v = new AppValue();
    assertEquals(id(v), SafeValues.str(v));
    assertEquals("[" + id(v) + "]", SafeValues.str(Collections.singletonList(v)));
    Map<Object, Object> m = new IdentityHashMap<>();
    m.put(v, v);
    assertEquals("{" + id(v) + "=" + id(v) + "}", SafeValues.str(m));
    List<AppValue> wrapped = Collections.unmodifiableList(new ArrayList<>());
    assertEquals(id(wrapped), SafeValues.str(wrapped));
    AppList app = new AppList();
    assertEquals(id(app), SafeValues.str(app));
  }

  @Test
  void strStopsAtCyclesAndDepth() {
    List<Object> self = new ArrayList<>();
    self.add(self);
    assertEquals("[" + id(self) + "]", SafeValues.str(self));
    Object deep = "x";
    for (int i = 0; i <= SafeValues.MAX_DEPTH; i++) {
      deep = Collections.singletonList(deep);
    }
    assertTrue(SafeValues.str(deep).contains("java.util.Collections$SingletonList@"));
  }

  @Test
  void applicationSubclassesOfDescribableJdkTypesGiveTheirIdentity() {
    Failing f = new Failing();
    assertFalse(SafeValues.isSafeKey(f));
    assertEquals(id(f), SafeValues.str(f));
    assertEquals(System.identityHashCode(f), SafeValues.hash(f));
  }

  @Test
  void hashFollowsTheCollectionContracts() {
    List<Object> list = new ArrayList<>(Arrays.asList("a", 1, null));
    assertEquals(list.hashCode(), SafeValues.hash(list));
    Set<String> set = new HashSet<>(Arrays.asList("a", "b"));
    assertEquals(set.hashCode(), SafeValues.hash(set));
    Map<String, Integer> map = new HashMap<>();
    map.put("a", 1);
    assertEquals(map.hashCode(), SafeValues.hash(map));
    assertEquals(0, SafeValues.hash(null));
    assertEquals("s".hashCode(), SafeValues.hash("s"));
  }

  @Test
  void hashNeverRunsApplicationCode() {
    AppValue v = new AppValue();
    assertEquals(System.identityHashCode(v), SafeValues.hash(v));
    assertEquals(31 + System.identityHashCode(v), SafeValues.hash(Collections.singletonList(v)));
    int[] a = {1};
    assertEquals(System.identityHashCode(a), SafeValues.hash(a));
    AppList app = new AppList();
    assertEquals(System.identityHashCode(app), SafeValues.hash(app));
  }

  @Test
  void equalsComparesValuesAndPlainContainers() {
    assertTrue(SafeValues.equals(null, null));
    assertFalse(SafeValues.equals(null, "a"));
    assertFalse(SafeValues.equals("a", null));
    assertTrue(SafeValues.equals("a", new String("a")));
    assertTrue(SafeValues.equals(Arrays.asList(1, "a"), new ArrayList<>(Arrays.asList(1, "a"))));
    assertFalse(SafeValues.equals(Arrays.asList(1), Arrays.asList(1, 2)));
    assertFalse(SafeValues.equals(Arrays.asList(1, 2), Arrays.asList(1, 3)));
    assertTrue(
        SafeValues.equals(
            new HashSet<>(Arrays.asList("a", "b")), new HashSet<>(Arrays.asList("b", "a"))));
    assertFalse(SafeValues.equals(new HashSet<>(Arrays.asList("a")), new HashSet<>()));
    Map<String, Integer> a = new HashMap<>();
    a.put("k", 1);
    Map<String, Integer> b = new LinkedHashMap<>(a);
    assertTrue(SafeValues.equals(a, b));
    b.put("k", 2);
    assertFalse(SafeValues.equals(a, b));
    b.remove("k");
    b.put("j", 1);
    assertFalse(SafeValues.equals(a, b));
    assertFalse(SafeValues.equals(a, Collections.emptyMap()));
    assertFalse(SafeValues.equals(Arrays.asList("a"), Collections.singleton("a")));
    assertFalse(SafeValues.equals(new int[] {1}, new int[] {1}), "arrays by reference");
  }

  @Test
  void equalsNeverRunsApplicationCode() {
    AppValue v = new AppValue();
    assertTrue(SafeValues.equals(v, v));
    assertFalse(SafeValues.equals(v, new AppValue()));
    assertFalse(SafeValues.equals("a", v));
    assertTrue(SafeValues.equals(Collections.singletonList(v), Collections.singletonList(v)));
    assertFalse(SafeValues.equals(new AppList(), new AppList()));
    assertTrue(SafeValues.contains(Arrays.asList("x", v), v));
    assertFalse(SafeValues.contains(Arrays.asList("x"), v));
    assertNotEquals(0, SafeValues.MAX_DEPTH);
  }
}
