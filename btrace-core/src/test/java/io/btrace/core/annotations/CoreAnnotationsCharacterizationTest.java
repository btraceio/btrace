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
package io.btrace.core.annotations;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.Annotation;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/**
 * Pins the binary shape of the core probe annotations and enums: compiled probes refer to these
 * members by name and read their defaults, so a rewrite must keep them exactly.
 */
class CoreAnnotationsCharacterizationTest {

  /** name -> "returnType=default" (or "returnType" when there is no default). */
  private static Map<String, String> members(Class<? extends Annotation> type) {
    Map<String, String> m = new TreeMap<>();
    for (Method method : type.getDeclaredMethods()) {
      Object def = method.getDefaultValue();
      String d;
      if (def == null) {
        d = "";
      } else if (def instanceof Annotation) {
        d = "=@" + ((Annotation) def).annotationType().getSimpleName();
      } else {
        d = "=" + def;
      }
      m.put(method.getName(), method.getReturnType().getName() + d);
    }
    return m;
  }

  private static void assertShape(
      Class<? extends Annotation> type, ElementType target, String... members) {
    assertTrue(type.isAnnotation());
    assertTrue(Modifier.isPublic(type.getModifiers()));
    assertEquals(RetentionPolicy.RUNTIME, type.getAnnotation(Retention.class).value());
    assertArrayEquals(new ElementType[] {target}, type.getAnnotation(Target.class).value());
    assertNull(type.getAnnotation(Documented.class));
    assertNull(type.getAnnotation(Inherited.class));
    assertEquals(2, type.getDeclaredAnnotations().length, "only @Retention and @Target");
    Map<String, String> expected = new TreeMap<>();
    for (String s : members) {
      int i = s.indexOf(':');
      expected.put(s.substring(0, i), s.substring(i + 1));
    }
    assertEquals(expected, members(type));
    assertArrayEquals(new Class<?>[] {Annotation.class}, type.getInterfaces());
  }

  @Test
  void btrace() throws Exception {
    assertShape(
        BTrace.class,
        ElementType.TYPE,
        "name:java.lang.String=",
        "description:java.lang.String=",
        "unsafe:boolean=false",
        "trusted:boolean=false");
    Method unsafe = BTrace.class.getDeclaredMethod("unsafe");
    assertTrue(unsafe.isAnnotationPresent(Deprecated.class));
    assertFalse(BTrace.class.getDeclaredMethod("trusted").isAnnotationPresent(Deprecated.class));
    assertFalse(BTrace.class.getDeclaredMethod("name").isAnnotationPresent(Deprecated.class));
  }

  @Test
  void markerHandlers() {
    assertShape(OnError.class, ElementType.METHOD);
    assertShape(OnExit.class, ElementType.METHOD);
    assertShape(TLS.class, ElementType.FIELD);
  }

  @Test
  void valuedHandlers() {
    assertShape(OnEvent.class, ElementType.METHOD, "value:java.lang.String=");
    assertShape(OnLowMemory.class, ElementType.METHOD, "pool:java.lang.String", "threshold:long");
    assertShape(OnTimer.class, ElementType.METHOD, "value:long=1000", "from:java.lang.String=");
  }

  @Test
  void onMethod() {
    assertShape(
        OnMethod.class,
        ElementType.METHOD,
        "clazz:java.lang.String",
        "method:java.lang.String=",
        "exactTypeMatch:boolean=false",
        "type:java.lang.String=",
        "location:io.btrace.core.annotations.Location=@Location",
        "enableAt:io.btrace.core.annotations.Level=@Level");
  }

  @Test
  void onMethodNestedDefaults() throws Exception {
    Location loc = (Location) OnMethod.class.getDeclaredMethod("location").getDefaultValue();
    assertEquals(Kind.ENTRY, loc.value());
    assertEquals(Where.BEFORE, loc.where());
    assertEquals("", loc.clazz());
    assertEquals("", loc.method());
    assertEquals("", loc.field());
    assertEquals("", loc.type());
    assertEquals(0, loc.line());
    Level level = (Level) OnMethod.class.getDeclaredMethod("enableAt").getDefaultValue();
    assertEquals(Level.class, level.annotationType());
  }

  @Test
  void location() {
    assertShape(
        Location.class,
        ElementType.METHOD,
        "value:io.btrace.core.annotations.Kind=ENTRY",
        "where:io.btrace.core.annotations.Where=BEFORE",
        "clazz:java.lang.String=",
        "method:java.lang.String=",
        "field:java.lang.String=",
        "type:java.lang.String=",
        "line:int=0");
  }

  @Test
  void kindConstantsInOrder() {
    assertTrue(Modifier.isPublic(Kind.class.getModifiers()));
    assertEquals(
        Arrays.asList(
            "ARRAY_GET",
            "ARRAY_SET",
            "CALL",
            "CATCH",
            "CHECKCAST",
            "ENTRY",
            "ERROR",
            "FIELD_GET",
            "FIELD_SET",
            "INSTANCEOF",
            "LINE",
            "NEW",
            "NEWARRAY",
            "RETURN",
            "SYNC_ENTRY",
            "SYNC_EXIT",
            "THROW"),
        names(Kind.values()));
    assertEquals(0, Kind.class.getDeclaredAnnotations().length);
  }

  @Test
  void whereConstantsInOrder() {
    assertTrue(Modifier.isPublic(Where.class.getModifiers()));
    assertEquals(Arrays.asList("AFTER", "BEFORE"), names(Where.values()));
    assertEquals(0, Where.class.getDeclaredAnnotations().length);
  }

  @Test
  void enumsDeclareNoExtraMembers() {
    for (Class<?> e : new Class<?>[] {Kind.class, Where.class}) {
      for (Method m : e.getDeclaredMethods()) {
        assertTrue(
            m.getName().equals("values") || m.getName().equals("valueOf") || m.isSynthetic(),
            e.getSimpleName() + " declares " + m.getName());
      }
    }
  }

  private static List<String> names(Enum<?>[] values) {
    List<String> out = new ArrayList<>();
    for (Enum<?> v : values) {
      out.add(v.name());
    }
    return out;
  }
}
