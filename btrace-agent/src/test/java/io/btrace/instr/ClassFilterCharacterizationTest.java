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
package io.btrace.instr;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.annotations.BTrace;
import java.lang.ref.Reference;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Pins down how {@code ClassFilter} decides which classes a probe's {@code @OnMethod} clazz
 * patterns select, and its static subtype and sensitive-class checks. Written against the original
 * class before its clean-room rewrite (internal/cleanroom/instr-helpers), and passed there first.
 */
class ClassFilterCharacterizationTest {
  @BeforeAll
  static void installRuntime() throws Throwable {
    // ClassCache asks the runtime which classes are bootstrap classes, as ClassInfoTest does
    Class<?> accessImpl = Class.forName("io.btrace.runtime.BTraceRuntimeAccessImpl");
    Method m = accessImpl.getDeclaredMethod("install");
    m.setAccessible(true);
    m.invoke(null);
  }

  @Deprecated
  static class Annotated {}

  @BTrace
  static class TracingScript {}

  static class Plain {}

  interface Marker {}

  static class Base {}

  static class Child extends Base implements Marker {}

  private static ClassFilter filter(String... clazz) {
    List<OnMethod> oms = new ArrayList<>();
    for (String c : clazz) {
      OnMethod om = new OnMethod();
      om.setClazz(c);
      oms.add(om);
    }
    return new ClassFilter(oms);
  }

  @Test
  void exactNameMatches() {
    ClassFilter f = filter("java.util.ArrayList");
    assertTrue(f.isNameMatching("java.util.ArrayList"));
    assertFalse(f.isNameMatching("java.util.LinkedList"));
    assertTrue(f.isCandidate(ArrayList.class));
    assertFalse(f.isCandidate(String.class));
  }

  @Test
  void regexMatchesWholeName() {
    ClassFilter f = filter("/java\\.util\\..*List/");
    assertTrue(f.isNameMatching("java.util.ArrayList"));
    assertFalse(f.isNameMatching("java.util.ArrayListX"));
    assertFalse(f.isNameMatching("xjava.util.ArrayList"));
    assertTrue(f.isCandidate(ArrayList.class));
  }

  @Test
  void invalidRegexSelectsNothingAndDoesNotThrow() {
    ClassFilter f = filter("/[unclosed/");
    assertFalse(f.isNameMatching("[unclosed"));
    assertFalse(f.isCandidate(ArrayList.class));
  }

  @Test
  void subtypePatternMatchesSuperclassesAndInterfacesButNotNames() {
    ClassFilter byClass = filter("+java.util.AbstractList");
    assertTrue(byClass.isCandidate(ArrayList.class));
    assertFalse(byClass.isCandidate(String.class));
    assertFalse(byClass.isNameMatching("java.util.AbstractList"));

    ClassFilter byInterface = filter("+java.util.RandomAccess");
    assertTrue(byInterface.isCandidate(ArrayList.class));

    ClassFilter self = filter("+java.util.ArrayList");
    assertTrue(self.isCandidate(ArrayList.class));
  }

  @Test
  void annotationPatternsMatchRuntimeAnnotationsButNotNames() {
    ClassFilter exact = filter("@java.lang.Deprecated");
    assertTrue(exact.isCandidate(Annotated.class));
    assertFalse(exact.isCandidate(Plain.class));
    assertFalse(exact.isNameMatching("java.lang.Deprecated"));

    ClassFilter regex = filter("@/java\\.lang\\.Dep.*/");
    assertTrue(regex.isCandidate(Annotated.class));
    assertFalse(regex.isCandidate(Plain.class));
    assertFalse(regex.isNameMatching("java.lang.Deprecated"));
  }

  @Test
  void interfacesPrimitivesArraysReferenceAndScriptsAreNeverCandidates() {
    ClassFilter f =
        filter(
            "java.util.List",
            "int",
            "/.*/",
            "java.lang.ref.Reference",
            TracingScript.class.getName());
    assertFalse(f.isCandidate(List.class));
    assertFalse(f.isCandidate(int.class));
    assertFalse(f.isCandidate(String[].class));
    assertFalse(f.isCandidate(Reference.class));
    assertFalse(f.isCandidate(TracingScript.class));
    assertTrue(f.isCandidate(WeakReference.class));
  }

  @Test
  void severalPatternsAreAlternatives() {
    ClassFilter f = filter("java.lang.String", "+java.util.AbstractList");
    assertTrue(f.isCandidate(String.class));
    assertTrue(f.isCandidate(ArrayList.class));
    assertFalse(f.isCandidate(Plain.class));
  }

  @Test
  void subtypeOfClassFollowsSuperclassesAndInterfaces() {
    assertTrue(ClassFilter.isSubTypeOf(ArrayList.class, "java.util.ArrayList"));
    assertTrue(ClassFilter.isSubTypeOf(ArrayList.class, "java.util.AbstractCollection"));
    assertTrue(ClassFilter.isSubTypeOf(ArrayList.class, "java.util.Collection"));
    assertTrue(ClassFilter.isSubTypeOf(ArrayList.class, "java.lang.Iterable"));
    assertTrue(ClassFilter.isSubTypeOf(ArrayList.class, "java.lang.Object"));
    assertFalse(ClassFilter.isSubTypeOf(String.class, "java.util.List"));
    assertFalse(ClassFilter.isSubTypeOf(null, "java.lang.Object"));
  }

  @Test
  void subtypeOfNamedTypeAcceptsBothNameForms() {
    String child = Child.class.getName();
    String base = Base.class.getName();
    String marker = Marker.class.getName();
    ClassLoader cl = ClassFilterCharacterizationTest.class.getClassLoader();
    assertTrue(ClassFilter.isSubTypeOf(child, cl, base));
    assertTrue(ClassFilter.isSubTypeOf(child.replace('.', '/'), cl, base));
    assertTrue(ClassFilter.isSubTypeOf(child, cl, base.replace('.', '/')));
    assertTrue(ClassFilter.isSubTypeOf(child, cl, marker));
    assertTrue(ClassFilter.isSubTypeOf(child, cl, "java.lang.String", base));
    assertTrue(ClassFilter.isSubTypeOf(child, cl, child));
    assertFalse(ClassFilter.isSubTypeOf(base, cl, child));
    assertFalse(ClassFilter.isSubTypeOf(base, cl, marker));
    assertFalse(ClassFilter.isSubTypeOf("java/lang/Object", cl, "java/lang/Object"));
    assertFalse(ClassFilter.isSubTypeOf(null, cl, "java.lang.Object"));
    assertFalse(ClassFilter.isSubTypeOf(child, cl));
  }

  @Test
  void sensitiveClassesArePrefixMatched() {
    for (String s :
        Arrays.asList(
            "java/lang/Object",
            "java/lang/String",
            "java/lang/Integer",
            "java/lang/ThreadLocal",
            "java/lang/ThreadLocal$ThreadLocalMap",
            "java/lang/invoke/MethodHandle",
            "java/lang/ref/Reference",
            "java/util/concurrent/ConcurrentHashMap",
            "jdk/internal/misc/Unsafe",
            "sun/reflect/Reflection",
            "io/btrace/instr/ClassFilter",
            "java/lang/classfile/ClassFile")) {
      assertTrue(ClassFilter.isSensitiveClass(s), s);
    }
    for (String s :
        Arrays.asList(
            "java/util/ArrayList", "java/lang/Thread", "com/example/App", "java/io/File")) {
      assertFalse(ClassFilter.isSensitiveClass(s), s);
    }
  }

  @Test
  void sensitiveMethodsAreMatchedByOwnerAndNameOnly() {
    assertTrue(ClassFilter.isSensitiveMethod("java/lang/Thread", "threadLocals", "()V"));
    assertTrue(ClassFilter.isSensitiveMethod("java/lang/Thread", "threadLocals", null));
    assertTrue(ClassFilter.isSensitiveMethod("java/lang/Thread", "dispatchUncaughtException", "x"));
    assertTrue(ClassFilter.isSensitiveMethod("java/lang/Thread", "getAndClearInterrupt", "()Z"));
    assertFalse(ClassFilter.isSensitiveMethod("java/lang/Thread", "run", "()V"));
    assertFalse(ClassFilter.isSensitiveMethod("java/lang/Object", "threadLocals", "()V"));
  }
}
