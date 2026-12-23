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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.comm.NumberDataCommand;
import io.btrace.core.comm.NumberMapDataCommand;
import io.btrace.core.comm.StringMapDataCommand;
import io.btrace.core.types.BTraceDeque;
import io.btrace.core.types.BTraceMap;
import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class CollectionsServiceImplTest {
  /** An application map: its methods must never be called. */
  static final class AppMap<K, V> extends HashMap<K, V> {
    @Override
    public V get(Object key) {
      throw new AssertionError("application code ran");
    }
  }

  /** An application value whose equals must never be called. */
  static final class AppValue {
    @Override
    public boolean equals(Object o) {
      throw new AssertionError("application equals ran");
    }

    @Override
    public int hashCode() {
      return 1;
    }
  }

  /** An application collection: its methods must never be called. */
  static final class AppList<E> extends ArrayList<E> {
    @Override
    public int size() {
      throw new AssertionError("application code ran");
    }
  }

  /** An application reference: its get must never be called. */
  static final class AppRef<T> extends WeakReference<T> {
    AppRef(T referent) {
      super(referent);
    }

    @Override
    public T get() {
      throw new AssertionError("application code ran");
    }
  }

  private static String identity(Object o) {
    return o.getClass().getName() + "@" + Integer.toHexString(System.identityHashCode(o));
  }

  private final RecordingContext ctx = new RecordingContext();

  private CollectionsServiceImpl service() throws Exception {
    CollectionsServiceImpl s = new CollectionsServiceImpl();
    s.initialize(ctx);
    return s;
  }

  @Test
  void createsBTraceCollections() throws Exception {
    CollectionsServiceImpl s = service();
    assertTrue(s.newHashMap() instanceof BTraceMap);
    assertTrue(s.newWeakMap() instanceof BTraceMap);
    assertTrue(s.newDeque() instanceof BTraceDeque);
  }

  @Test
  void operatesOnOwnAndJdkMaps() throws Exception {
    CollectionsServiceImpl s = service();
    Map<String, Integer> m = s.newHashMap();
    assertNull(s.put(m, "a", 1));
    assertEquals(Integer.valueOf(1), s.get(m, "a"));
    assertTrue(s.containsKey(m, "a"));
    assertTrue(s.containsValue(m, 1));
    assertEquals(1, s.size(m));
    Map<String, Integer> copy = s.newHashMap();
    s.copy(m, copy);
    assertEquals(1, s.size(copy));
    s.putAll(Collections.singletonMap("b", 2), copy);
    assertEquals(2, s.size(copy));
    assertEquals(Integer.valueOf(1), s.remove(m, "a"));
    assertTrue(s.isEmpty(m));
    s.clear(copy);
    assertTrue(s.isEmpty(copy));
    Map<String, Integer> jdk = new HashMap<>(Collections.singletonMap("j", 7));
    assertEquals(1, s.size(jdk));
    assertTrue(s.containsValue(jdk, 7));
    s.putAll(jdk, copy);
    assertEquals(Integer.valueOf(7), s.get(copy, "j"));
  }

  /** A lookup in an application map may call its keys' equals: btrace-appaccess does those. */
  @Test
  void looksUpOnlyItsOwnMaps() throws Exception {
    CollectionsServiceImpl s = service();
    Map<String, Integer> jdk = new HashMap<>(Collections.singletonMap("j", 7));
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> s.get(jdk, "j"));
    assertTrue(e.getMessage().contains("btrace-appaccess"), e.getMessage());
    assertThrows(IllegalArgumentException.class, () -> s.containsKey(jdk, "j"));
  }

  @Test
  void refusesApplicationKeysWithoutCallingThem() throws Exception {
    CollectionsServiceImpl s = service();
    AppValue key = new AppValue();
    Map<Object, Object> own = s.newHashMap();
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> s.put(own, key, "v"));
    assertTrue(e.getMessage().contains(identity(key)), e.getMessage());
    assertTrue(e.getMessage().contains("identityStr"), e.getMessage());
    assertNull(s.get(own, key));
    assertFalse(s.containsKey(own, key));
    assertNull(s.remove(own, key));
    Map<Object, Object> src = new IdentityHashMap<>();
    src.put(key, "v");
    assertThrows(IllegalArgumentException.class, () -> s.putAll(src, own));
    assertThrows(IllegalArgumentException.class, () -> s.copy(src, own));
    assertTrue(s.isEmpty(own));
    s.put(own, Thread.currentThread(), "describable JDK keys are safe");
    assertEquals(1, s.size(own));
  }

  @Test
  void comparesApplicationValuesByReference() throws Exception {
    CollectionsServiceImpl s = service();
    AppValue v = new AppValue();
    Map<String, Object> own = s.newHashMap();
    s.put(own, "k", v);
    assertTrue(s.containsValue(own, v));
    assertFalse(s.containsValue(own, new AppValue()));
    List<Object> app = new CopyOnWriteArrayList<>(Arrays.asList("a", v));
    assertTrue(s.contains(app, v));
    assertFalse(s.contains(app, new AppValue()));
    assertArrayEquals(new Object[] {"a", v}, s.toArray(app));
  }

  /** A JDK wrapper or sorted map passes calls to application code, so it is refused. */
  @Test
  void refusesJdkWrappersAndSortedMaps() throws Exception {
    CollectionsServiceImpl s = service();
    assertThrows(
        IllegalArgumentException.class,
        () -> s.size(Collections.unmodifiableMap(new HashMap<String, String>())));
    assertThrows(
        IllegalArgumentException.class,
        () -> s.size(Collections.synchronizedList(new ArrayList<String>())));
    assertThrows(IllegalArgumentException.class, () -> s.size(new TreeMap<String, String>()));
    assertThrows(
        IllegalArgumentException.class,
        () -> s.printStringMap("m", Collections.unmodifiableMap(new HashMap<String, String>())));
    Map<Object, Object> wrapper = Collections.unmodifiableMap(new HashMap<>());
    s.printMap(wrapper);
    assertEquals(identity(wrapper), ctx.sent.get(0));
  }

  @Test
  void sendsOnlyJdkNumbers() throws Exception {
    CollectionsServiceImpl s = service();
    s.printNumber("a", new AtomicInteger(3));
    assertEquals(3, ((NumberDataCommand) ctx.sent.get(0)).getValue());
    s.printNumber("l", new AtomicLong(4));
    assertEquals(4L, ((NumberDataCommand) ctx.sent.get(1)).getValue());
    s.printNumber("n", null);
    assertNull(((NumberDataCommand) ctx.sent.get(2)).getValue());
    Number app =
        new Number() {
          @Override
          public int intValue() {
            throw new AssertionError("application code ran");
          }

          @Override
          public long longValue() {
            throw new AssertionError("application code ran");
          }

          @Override
          public float floatValue() {
            throw new AssertionError("application code ran");
          }

          @Override
          public double doubleValue() {
            throw new AssertionError("application code ran");
          }
        };
    assertThrows(IllegalArgumentException.class, () -> s.printNumber("x", app));
    assertThrows(
        IllegalArgumentException.class,
        () -> s.printNumberMap("m", Collections.singletonMap("x", app)));
  }

  @Test
  void neverChangesJdkMapsOrCollectionsFromTheApplication() throws Exception {
    CollectionsServiceImpl s = service();
    Map<String, Integer> jdk = new HashMap<>(Collections.singletonMap("j", 7));
    Map<String, Integer> own = s.newHashMap();
    assertThrows(IllegalArgumentException.class, () -> s.put(jdk, "k", 1));
    assertThrows(IllegalArgumentException.class, () -> s.remove(jdk, "j"));
    assertThrows(IllegalArgumentException.class, () -> s.clear(jdk));
    assertThrows(IllegalArgumentException.class, () -> s.putAll(own, jdk));
    assertThrows(IllegalArgumentException.class, () -> s.copy(own, jdk));
    assertEquals(Collections.singletonMap("j", 7), jdk);
    List<String> list = new ArrayList<>(Arrays.asList("x"));
    assertThrows(IllegalArgumentException.class, () -> s.copy(s.<String>newDeque(), list));
    assertEquals(Arrays.asList("x"), list);
    Deque<String> deque = new ArrayDeque<>(Arrays.asList("y"));
    assertThrows(IllegalArgumentException.class, () -> s.push(deque, "a"));
    assertThrows(IllegalArgumentException.class, () -> s.addLast(deque, "a"));
    assertThrows(IllegalArgumentException.class, () -> s.poll(deque));
    assertThrows(IllegalArgumentException.class, () -> s.removeFirst(deque));
    assertThrows(IllegalArgumentException.class, () -> s.removeLast(deque));
    assertEquals("y", s.peek(deque));
    assertEquals(1, s.size(deque));
  }

  @Test
  void refusesApplicationCollections() throws Exception {
    CollectionsServiceImpl s = service();
    Map<String, String> app = new AppMap<>();
    assertThrows(IllegalArgumentException.class, () -> s.get(app, "a"));
    assertThrows(IllegalArgumentException.class, () -> s.copy(new HashMap<>(), app));
    assertThrows(IllegalArgumentException.class, () -> s.get((Map<String, String>) null, "a"));
    assertThrows(IllegalArgumentException.class, () -> s.get(new AtomicInteger() {}));
  }

  @Test
  void containsNeverRunsApplicationEquals() throws Exception {
    CollectionsServiceImpl s = service();
    AppValue v = new AppValue();
    List<Object> list = new ArrayList<>(Arrays.asList("x", v, null));
    assertTrue(s.contains(list, "x"));
    assertTrue(s.contains(list, v));
    assertTrue(s.contains(list, null));
    assertFalse(s.contains(list, new AppValue()));
    assertTrue(s.contains(new Object[] {1, v}, 1));
    assertFalse(s.contains((Object[]) null, 1));
    assertArrayEquals(new Object[0], s.toArray(null));
  }

  @Test
  void dequesAtomicsAndReferences() throws Exception {
    CollectionsServiceImpl s = service();
    Deque<String> d = s.newDeque();
    s.push(d, "b");
    s.push(d, "a");
    s.addLast(d, "c");
    assertEquals("a", s.peekFirst(d));
    assertEquals("c", s.removeLast(d));
    assertEquals("a", s.poll(d));
    AtomicInteger i = s.newAtomicInteger(1);
    assertEquals(2, s.incrementAndGet(i));
    assertTrue(s.compareAndSet(i, 2, 5));
    AtomicLong l = s.newAtomicLong(10);
    assertEquals(10, s.getAndAdd(l, 5));
    assertEquals(15, s.get(l));
    String o = "ref";
    WeakReference<String> r = s.weakRef(o);
    assertSame(o, s.deref(r));
  }

  @Test
  void printsMapsAndNumbers() throws Exception {
    CollectionsServiceImpl s = service();
    Map<Object, Object> m = new HashMap<>();
    m.put("k", 1);
    s.printMap(m);
    assertTrue(ctx.sent.get(0) instanceof StringMapDataCommand);
    s.printMap(null);
    assertEquals("null", ctx.sent.get(1));
    s.printNumber("n", 3);
    assertTrue(ctx.sent.get(2) instanceof NumberDataCommand);
  }

  @Test
  void printsKeysAndValuesAsTextWithoutApplicationToString() throws Exception {
    CollectionsServiceImpl s = service();
    AppValue v = new AppValue();
    Map<Object, Object> own = s.newHashMap();
    s.put(own, "app", v);
    s.put(own, 1, null);
    s.printMap(own);
    StringMapDataCommand cmd = (StringMapDataCommand) ctx.sent.get(0);
    assertNull(cmd.getName());
    Map<String, String> expected = new HashMap<>();
    expected.put("app", identity(v));
    expected.put("1", null);
    assertEquals(expected, cmd.getData());
  }

  @Test
  void printsAnApplicationMapOnlyByIdentity() throws Exception {
    CollectionsServiceImpl s = service();
    AppMap<String, String> app = new AppMap<>();
    s.printMap(app);
    assertEquals(identity(app), ctx.sent.get(0));
  }

  @Test
  void printsNamedNumbersAndMaps() throws Exception {
    CollectionsServiceImpl s = service();
    s.printNumber("count", 42L);
    NumberDataCommand number = (NumberDataCommand) ctx.sent.get(0);
    assertEquals("count", number.getName());
    assertEquals(42L, number.getValue());
    Map<String, Integer> numbers = Collections.singletonMap("hits", 3);
    s.printNumberMap("stats", numbers);
    NumberMapDataCommand numberMap = (NumberMapDataCommand) ctx.sent.get(1);
    assertEquals("stats", numberMap.getName());
    assertEquals(numbers, numberMap.getData());
    Map<String, String> strings = Collections.singletonMap("state", "ok");
    s.printStringMap("labels", strings);
    StringMapDataCommand stringMap = (StringMapDataCommand) ctx.sent.get(2);
    assertEquals("labels", stringMap.getName());
    assertEquals(strings, stringMap.getData());
  }

  @Test
  void namesWhatItRefuses() throws Exception {
    CollectionsServiceImpl s = service();
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> s.size(new AppMap<String, String>()));
    assertTrue(e.getMessage().startsWith("unsupported map: " + AppMap.class.getName()));
    e = assertThrows(IllegalArgumentException.class, () -> s.size((Map<String, String>) null));
    assertEquals("map is null", e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> s.put(null, "k", "v"));
    assertEquals("map is null", e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> s.put(new HashMap<>(), "k", "v"));
    assertEquals(
        "only maps from newHashMap() or newWeakMap() can be changed, not java.util.HashMap",
        e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> s.size(new AppList<String>()));
    assertTrue(e.getMessage().startsWith("unsupported collection: " + AppList.class.getName()));
    e = assertThrows(IllegalArgumentException.class, () -> s.size((List<String>) null));
    assertEquals("collection is null", e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> s.push(null, "v"));
    assertEquals("collection is null", e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> s.push(new ArrayDeque<>(), "v"));
    assertEquals(
        "only collections from newDeque() can be changed, not java.util.ArrayDeque",
        e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> s.get((AtomicLong) null));
    assertEquals("atomic is null", e.getMessage());
    AtomicLong appLong = new AtomicLong() {};
    e = assertThrows(IllegalArgumentException.class, () -> s.get(appLong));
    assertEquals("unsupported atomic: " + appLong.getClass().getName(), e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> s.deref(null));
    assertEquals("reference is null", e.getMessage());
    e = assertThrows(IllegalArgumentException.class, () -> s.deref(new AppRef<>("x")));
    assertEquals("unsupported reference: " + AppRef.class.getName(), e.getMessage());
    assertThrows(IllegalArgumentException.class, () -> s.toArray(new AppList<String>()));
    assertThrows(IllegalArgumentException.class, () -> s.contains(new AppList<String>(), "x"));
  }

  @Test
  void weakMapsAreOwnMaps() throws Exception {
    CollectionsServiceImpl s = service();
    Map<String, String> weak = s.newWeakMap();
    String key = "k";
    assertNull(s.put(weak, key, "v"));
    assertEquals("v", s.put(weak, key, "w"));
    assertEquals("w", s.get(weak, key));
    assertTrue(s.containsKey(weak, key));
    assertFalse(s.containsValue(weak, "v"));
    assertFalse(s.isEmpty(weak));
  }

  @Test
  void copyReplacesTheContentsOfOwnMapsAndDeques() throws Exception {
    CollectionsServiceImpl s = service();
    Map<String, Integer> dst = s.newHashMap();
    s.put(dst, "old", 0);
    s.copy(Collections.singletonMap("new", 1), dst);
    assertEquals(Collections.singletonMap("new", 1), new HashMap<>(dst));

    Deque<String> d = s.newDeque();
    s.push(d, "old");
    s.copy(Arrays.asList("a", "b"), d);
    assertArrayEquals(new Object[] {"a", "b"}, s.toArray(d));
    assertEquals(2, s.size(d));
    assertFalse(s.isEmpty(d));
    assertTrue(s.isEmpty(Collections.emptyList()));
    assertArrayEquals(new Object[] {"x", "y"}, s.toArray(Arrays.asList("x", "y")));
  }

  @Test
  void containsComparesJdkValuesAndOtherwiseIdentity() throws Exception {
    CollectionsServiceImpl s = service();
    AppValue v = new AppValue();
    List<Object> list = Arrays.<Object>asList(1, "s", v);
    assertTrue(s.contains(list, Integer.valueOf(1)));
    assertFalse(s.contains(list, 1L), "Integer 1 is not Long 1");
    assertFalse(s.contains(list, new AppValue()), "a JDK element is never equal to an app value");
    assertFalse(s.contains(list, "t"));
    assertTrue(s.contains(new Object[] {null, v}, v));
    assertFalse(s.contains(new Object[] {null, v}, "s"), "an app element is compared by identity");
    assertFalse(s.contains(new Object[0], null));
    assertFalse(s.contains(Collections.emptyList(), "x"));
  }

  @Test
  void dequeReadsAndRemovals() throws Exception {
    CollectionsServiceImpl s = service();
    Deque<String> d = s.newDeque();
    assertNull(s.peek(d));
    assertNull(s.poll(d));
    assertThrows(NoSuchElementException.class, () -> s.removeFirst(d));
    assertThrows(NoSuchElementException.class, () -> s.removeLast(d));
    s.addLast(d, "a");
    s.addLast(d, "b");
    s.addLast(d, "c");
    assertEquals("a", s.peek(d));
    assertEquals("c", s.peekLast(d));
    assertEquals("a", s.removeFirst(d));
    assertEquals("b", s.peekFirst(d));
    Deque<String> jdk = new ArrayDeque<>(Arrays.asList("x", "y"));
    assertEquals("x", s.peekFirst(jdk));
    assertEquals("y", s.peekLast(jdk));
    assertEquals(2, jdk.size());
  }

  @Test
  void atomicIntegerOperations() throws Exception {
    CollectionsServiceImpl s = service();
    AtomicInteger a = s.newAtomicInteger(10);
    assertEquals(10, s.get(a));
    s.set(a, 20);
    assertEquals(20, s.get(a));
    s.lazySet(a, 30);
    assertEquals(30, s.get(a));
    assertFalse(s.compareAndSet(a, 0, 1));
    assertFalse(s.weakCompareAndSet(a, 0, 1));
    assertTrue(weakCompareAndSetUntilSuccess(s, a, 30, 31));
    assertEquals(31, s.getAndIncrement(a));
    assertEquals(32, s.getAndDecrement(a));
    assertEquals(32, s.incrementAndGet(a));
    assertEquals(31, s.decrementAndGet(a));
    assertEquals(31, s.getAndAdd(a, 4));
    assertEquals(40, s.addAndGet(a, 5));
    assertEquals(40, s.getAndSet(a, -1));
    assertEquals(-1, a.get());
  }

  @Test
  void atomicLongOperations() throws Exception {
    CollectionsServiceImpl s = service();
    AtomicLong a = s.newAtomicLong(1L << 33);
    assertEquals(1L << 33, s.get(a));
    s.set(a, 20L);
    assertEquals(20L, s.get(a));
    s.lazySet(a, 30L);
    assertEquals(30L, s.get(a));
    assertFalse(s.compareAndSet(a, 0L, 1L));
    assertTrue(s.compareAndSet(a, 30L, 31L));
    assertFalse(s.weakCompareAndSet(a, 0L, 1L));
    assertTrue(weakCompareAndSetUntilSuccess(s, a, 31L, 32L));
    assertEquals(32L, s.getAndIncrement(a));
    assertEquals(33L, s.getAndDecrement(a));
    assertEquals(33L, s.incrementAndGet(a));
    assertEquals(32L, s.decrementAndGet(a));
    assertEquals(32L, s.getAndAdd(a, 8L));
    assertEquals(45L, s.addAndGet(a, 5L));
    assertEquals(45L, s.getAndSet(a, -1L));
    assertEquals(-1L, a.get());
  }

  @Test
  void referencesHoldTheirReferent() throws Exception {
    CollectionsServiceImpl s = service();
    Object o = new Object();
    SoftReference<Object> soft = s.softRef(o);
    assertSame(o, s.deref(soft));
    assertNull(s.deref(s.weakRef(null)));
  }

  /** weakCompareAndSet may fail spuriously; retry a bounded number of times. */
  private static boolean weakCompareAndSetUntilSuccess(
      CollectionsServiceImpl s, AtomicInteger a, int expect, int update) {
    for (int i = 0; i < 1000; i++) {
      if (s.weakCompareAndSet(a, expect, update)) {
        return true;
      }
    }
    return false;
  }

  private static boolean weakCompareAndSetUntilSuccess(
      CollectionsServiceImpl s, AtomicLong a, long expect, long update) {
    for (int i = 0; i < 1000; i++) {
      if (s.weakCompareAndSet(a, expect, update)) {
        return true;
      }
    }
    return false;
  }
}
