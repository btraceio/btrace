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
import io.btrace.core.comm.StringMapDataCommand;
import io.btrace.core.types.BTraceDeque;
import io.btrace.core.types.BTraceMap;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
    Map<String, Integer> jdk = new HashMap<>();
    s.copy(m, jdk);
    assertEquals(Collections.singletonMap("a", 1), jdk);
    s.putAll(Collections.singletonMap("b", 2), jdk);
    assertEquals(2, s.size(jdk));
    assertEquals(Integer.valueOf(1), s.remove(m, "a"));
    assertTrue(s.isEmpty(m));
    s.clear(jdk);
    assertTrue(s.isEmpty(jdk));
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
    Deque<String> d = new ArrayDeque<>();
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
}
