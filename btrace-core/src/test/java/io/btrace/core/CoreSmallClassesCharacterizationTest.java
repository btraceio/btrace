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
package io.btrace.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.types.BTraceMap;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.WeakHashMap;
import org.junit.jupiter.api.Test;

/** Pins the behaviour and API of Messages, VerifierException and BTraceMap. */
class CoreSmallClassesCharacterizationTest {

  private static TreeSet<String> nonPrivate(Class<?> c) {
    TreeSet<String> s = new TreeSet<>();
    for (Method m : c.getDeclaredMethods()) {
      if (!m.isSynthetic() && !Modifier.isPrivate(m.getModifiers())) {
        s.add(
            Modifier.toString(m.getModifiers() & ~Modifier.TRANSIENT)
                + " "
                + m.getName()
                + Arrays.toString(simple(m.getParameterTypes())));
      }
    }
    for (Constructor<?> k : c.getDeclaredConstructors()) {
      if (!k.isSynthetic() && !Modifier.isPrivate(k.getModifiers())) {
        s.add(
            Modifier.toString(k.getModifiers())
                + " <init>"
                + Arrays.toString(simple(k.getParameterTypes())));
      }
    }
    for (Field f : c.getDeclaredFields()) {
      if (!f.isSynthetic() && !Modifier.isPrivate(f.getModifiers())) {
        s.add(Modifier.toString(f.getModifiers()) + " field " + f.getName());
      }
    }
    return s;
  }

  private static String[] simple(Class<?>[] cs) {
    String[] out = new String[cs.length];
    for (int i = 0; i < cs.length; i++) {
      out[i] = cs[i].getSimpleName();
    }
    return out;
  }

  // ---------------------------------------------------------------- Messages

  @Test
  void messagesReadTheCoreBundle() {
    assertEquals(
        "probe handler methods must be declared void", Messages.get("return.type.should.be.void"));
    assertEquals(
        "the script class must have the @BTrace annotation", Messages.get("not.a.btrace.program"));
    assertThrows(MissingResourceException.class, () -> Messages.get("no.such.key.anywhere"));
    assertThrows(MissingResourceException.class, () -> Messages.format("no.such.key.anywhere"));
  }

  @Test
  void messagesFormatUsesMessageFormat() {
    // no placeholders: the text comes back unchanged
    assertEquals(
        Messages.get("return.type.should.be.void"),
        Messages.format("return.type.should.be.void", "ignored", 1));
    assertEquals(Messages.get("not.a.btrace.program"), Messages.format("not.a.btrace.program"));
  }

  @Test
  void messagesShape() {
    assertTrue(Modifier.isFinal(Messages.class.getModifiers()));
    assertTrue(Modifier.isPublic(Messages.class.getModifiers()));
    assertEquals(
        new TreeSet<>(
            Arrays.asList(
                "public static get[String]", "public static transient format[String, Object[]]")),
        nonPrivateWithVarargs(Messages.class));
  }

  private static TreeSet<String> nonPrivateWithVarargs(Class<?> c) {
    TreeSet<String> s = new TreeSet<>();
    for (Method m : c.getDeclaredMethods()) {
      if (!m.isSynthetic() && !Modifier.isPrivate(m.getModifiers())) {
        s.add(
            Modifier.toString(m.getModifiers())
                + " "
                + m.getName()
                + Arrays.toString(simple(m.getParameterTypes())));
      }
    }
    for (Constructor<?> k : c.getDeclaredConstructors()) {
      if (!Modifier.isPrivate(k.getModifiers())) {
        s.add("ctor");
      }
    }
    return s;
  }

  // ------------------------------------------------------ VerifierException

  @Test
  void verifierException() {
    VerifierException a = new VerifierException("bad");
    assertEquals("bad", a.getMessage());
    assertNull(a.getCause());
    IllegalStateException cause = new IllegalStateException("x");
    VerifierException b = new VerifierException(cause);
    assertSame(cause, b.getCause());
    assertEquals(cause.toString(), b.getMessage());
    assertEquals(RuntimeException.class, VerifierException.class.getSuperclass());
    assertFalse(Modifier.isFinal(VerifierException.class.getModifiers()));
    assertEquals(
        new TreeSet<>(Arrays.asList("public <init>[String]", "public <init>[Throwable]")),
        nonPrivate(VerifierException.class));
  }

  // --------------------------------------------------------------- BTraceMap

  @Test
  void btraceMapDelegates() {
    Map<String, Integer> backing = new TreeMap<>();
    BTraceMap<String, Integer> m = new BTraceMap<>(backing);
    assertTrue(m.isEmpty());
    assertNull(m.put("b", 2));
    assertEquals(2, m.put("b", 3));
    m.put("a", 1);
    assertEquals(2, backing.size(), "writes go to the backing map");
    assertEquals(2, m.size());
    assertTrue(m.containsKey("a"));
    assertTrue(m.containsValue(3));
    assertEquals(3, m.get("b"));
    assertEquals("{a=1, b=3}", m.toString());
    assertEquals(backing, m);
    assertTrue(m.equals(backing));
    assertEquals(backing.hashCode(), m.hashCode());
    assertEquals(1, m.remove("a"));
    Map<String, Integer> more = new HashMap<>();
    more.put("c", 4);
    m.putAll(more);
    assertEquals(Arrays.asList("b", "c"), new ArrayList<>(m.keySet()));
    m.clear();
    assertTrue(backing.isEmpty());
    assertThrows(NullPointerException.class, () -> new BTraceMap<String, String>(null));
  }

  @Test
  void btraceMapViewsAreTheBackingViewsAndCached() {
    Map<String, Integer> backing = new HashMap<>();
    backing.put("k", 1);
    BTraceMap<String, Integer> m = new BTraceMap<>(backing);
    Set<String> ks = m.keySet();
    Set<Map.Entry<String, Integer>> es = m.entrySet();
    Collection<Integer> vs = m.values();
    assertSame(ks, m.keySet());
    assertSame(es, m.entrySet());
    assertSame(vs, m.values());
    // live views of the backing map, not copies
    backing.put("j", 2);
    assertTrue(ks.contains("j"));
    assertTrue(vs.contains(2));
    ks.remove("k");
    assertFalse(backing.containsKey("k"));
    assertEquals(backing.keySet(), ks);
  }

  @Test
  void btraceMapCloneIsEmptyAndKeepsWeakness() throws Exception {
    Method clone = BTraceMap.class.getDeclaredMethod("clone");
    assertTrue(Modifier.isProtected(clone.getModifiers()));
    assertEquals(Object.class, clone.getReturnType());
    assertEquals(
        Arrays.asList(CloneNotSupportedException.class), Arrays.asList(clone.getExceptionTypes()));
    clone.setAccessible(true);

    Map<String, Integer> strong = new HashMap<>();
    strong.put("a", 1);
    BTraceMap<String, Integer> m = new BTraceMap<>(strong);
    @SuppressWarnings("unchecked")
    BTraceMap<String, Integer> c = (BTraceMap<String, Integer>) clone.invoke(m);
    assertNotSame(m, c);
    assertTrue(c.isEmpty(), "clone does not copy the entries");
    c.put("z", 9);
    assertFalse(strong.containsKey("z"), "clone has its own backing map");
    assertTrue(backingOf(c) instanceof HashMap);

    BTraceMap<String, Integer> weak = new BTraceMap<>(new WeakHashMap<>());
    Object wc = clone.invoke(weak);
    assertTrue(backingOf(wc) instanceof WeakHashMap);

    BTraceMap<String, Integer> tree = new BTraceMap<>(new TreeMap<>());
    Object tc = clone.invoke(tree);
    assertEquals(HashMap.class, backingOf(tc).getClass(), "non-weak maps clone to a HashMap");
  }

  /** The backing map, read reflectively from whichever field holds it. */
  private static Object backingOf(Object btraceMap) throws Exception {
    for (Field f : BTraceMap.class.getDeclaredFields()) {
      if (Map.class.isAssignableFrom(f.getType())) {
        f.setAccessible(true);
        return f.get(btraceMap);
      }
    }
    throw new AssertionError("no backing map field");
  }

  @Test
  void btraceMapIsSynchronizedOnItself() throws Exception {
    List<String> methods =
        Arrays.asList(
            "size",
            "isEmpty",
            "containsKey",
            "containsValue",
            "get",
            "put",
            "remove",
            "putAll",
            "clear",
            "keySet",
            "entrySet",
            "values",
            "equals",
            "hashCode",
            "toString");
    for (Method m : BTraceMap.class.getDeclaredMethods()) {
      if (methods.contains(m.getName()) && !m.isSynthetic() && !m.isBridge()) {
        assertTrue(Modifier.isSynchronized(m.getModifiers()), m.getName() + " is synchronized");
      }
    }
  }

  @Test
  void btraceMapShape() {
    assertTrue(Modifier.isFinal(BTraceMap.class.getModifiers()));
    assertEquals(Object.class, BTraceMap.class.getSuperclass());
    assertEquals(
        new TreeSet<>(Arrays.asList("Cloneable", "Map")),
        new TreeSet<>(Arrays.asList(simple(BTraceMap.class.getInterfaces()))));
    assertEquals(2, BTraceMap.class.getTypeParameters().length);
    TreeSet<String> api = nonPrivate(BTraceMap.class);
    assertEquals(
        new TreeSet<>(
            Arrays.asList(
                "public <init>[Map]",
                "protected clone[]",
                "public synchronized clear[]",
                "public synchronized containsKey[Object]",
                "public synchronized containsValue[Object]",
                "public synchronized entrySet[]",
                "public synchronized equals[Object]",
                "public synchronized get[Object]",
                "public synchronized hashCode[]",
                "public synchronized isEmpty[]",
                "public synchronized keySet[]",
                "public synchronized put[Object, Object]",
                "public synchronized putAll[Map]",
                "public synchronized remove[Object]",
                "public synchronized size[]",
                "public synchronized toString[]",
                "public synchronized values[]")),
        api);
  }
}
