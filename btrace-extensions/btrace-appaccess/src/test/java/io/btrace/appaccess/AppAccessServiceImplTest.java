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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.comm.StringMapDataCommand;
import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import io.btrace.core.types.BTraceMap;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class AppAccessServiceImplTest {
  /** An application key with its own equality, by name. */
  static final class Key implements Comparable<Key> {
    final String name;

    Key(String name) {
      this.name = name;
    }

    @Override
    public boolean equals(Object o) {
      return o instanceof Key && ((Key) o).name.equals(name);
    }

    @Override
    public int hashCode() {
      return name.hashCode();
    }

    @Override
    public String toString() {
      return "Key(" + name + ")";
    }

    @Override
    public int compareTo(Key o) {
      return name.compareTo(o.name);
    }
  }

  private final RecordingContext ctx = new RecordingContext();

  private AppAccessServiceImpl service() throws Exception {
    AppAccessServiceImpl s = new AppAccessServiceImpl();
    s.initialize(ctx);
    return s;
  }

  @Test
  void declaresApplicationAccess() {
    ServiceDescriptor d = AppAccessService.class.getAnnotation(ServiceDescriptor.class);
    assertEquals(
        Collections.singletonList(Permission.APPLICATION_ACCESS), Arrays.asList(d.permissions()));
    assertTrue(Permission.APPLICATION_ACCESS.isPrivileged());
  }

  @Test
  void usesTheObjectsOwnMethods() throws Exception {
    AppAccessServiceImpl s = service();
    Key a = new Key("a");
    assertEquals("Key(a)", s.str(a));
    assertEquals("null", s.str(null));
    assertEquals("a".hashCode(), s.hash(a));
    assertEquals(0, s.hash(null));
    assertTrue(s.equals(a, new Key("a")));
    assertFalse(s.equals(a, new Key("b")));
    assertTrue(s.equals(null, null));
    assertTrue(s.compareTo(a, new Key("b")) < 0);
    assertEquals(0, s.compareTo(a, a));
    assertEquals(-1, s.compareTo(null, a));
    assertEquals(1, s.compareTo(a, null));
  }

  @Test
  void looksUpAnyMapWithTheApplicationsEquality() throws Exception {
    AppAccessServiceImpl s = service();
    Map<Key, String> app =
        Collections.unmodifiableMap(new TreeMap<>(Collections.singletonMap(new Key("a"), "x")));
    assertEquals("x", s.get(app, new Key("a")));
    assertTrue(s.containsKey(app, new Key("a")));
    assertTrue(s.containsValue(app, "x"));
    assertTrue(s.contains(Collections.singletonList(new Key("a")), new Key("a")));
    assertTrue(s.contains(new Object[] {null, new Key("a")}, new Key("a")));
    assertFalse(s.contains(new Object[] {new Key("b")}, new Key("a")));
    assertFalse(s.contains((Object[]) null, "a"));
    assertThrows(IllegalArgumentException.class, () -> s.get(null, "k"));
    assertThrows(IllegalArgumentException.class, () -> s.contains((List<String>) null, "k"));
  }

  @Test
  void changesOnlyBTraceMapsButWithAnyKey() throws Exception {
    AppAccessServiceImpl s = service();
    Map<Key, String> own = new BTraceMap<>(new HashMap<>());
    assertNull(s.put(own, new Key("a"), "x"));
    assertEquals("x", s.get(own, new Key("a")));
    assertEquals("x", s.remove(own, new Key("a")));
    s.putAll(Collections.singletonMap(new Key("b"), "y"), own);
    assertEquals("y", s.get(own, new Key("b")));
    s.copy(Collections.singletonMap(new Key("c"), "z"), own);
    assertEquals(1, own.size());
    assertEquals("z", s.get(own, new Key("c")));
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> s.put(new HashMap<>(), "k", "v"));
    assertEquals(
        "only maps from newHashMap() or newWeakMap() can be changed, not java.util.HashMap",
        e.getMessage());
    assertThrows(IllegalArgumentException.class, () -> s.putAll(own, new HashMap<>()));
  }

  @Test
  void printsWithTheObjectsOwnToString() throws Exception {
    AppAccessServiceImpl s = service();
    Map<Key, Key> own = new BTraceMap<>(new HashMap<>());
    own.put(new Key("a"), new Key("b"));
    s.printMap(own);
    s.printMap(Collections.singletonMap("k", null));
    s.printMap(null);
    assertEquals(
        Collections.singletonMap("Key(a)", "Key(b)"),
        ((StringMapDataCommand) ctx.sent.get(0)).getData());
    assertEquals(
        Collections.singletonMap("k", "null"), ((StringMapDataCommand) ctx.sent.get(1)).getData());
    assertEquals("null", ctx.sent.get(2));
  }
}
