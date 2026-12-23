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
package io.btrace.compiler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.Messages;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;

/**
 * Pins down the source-level rules of the script verifier (the javac processor {@code Verifier} and
 * the class, assignment and error-report parts of {@code VerifierVisitor}) and how {@code
 * Postprocessor} rewrites the fields of a short-syntax script. Written against the code as it
 * stands, ahead of the clean-room rewrite recorded in internal/cleanroom/compiler-rules.
 */
class SourceRulesCharacterizationTest {

  private static final class Result {
    final Map<String, byte[]> classes;
    final String err;

    Result(Map<String, byte[]> classes, String err) {
      this.classes = classes;
      this.err = err;
    }
  }

  private static Result compile(String fileName, String source) {
    StringWriter err = new StringWriter();
    Map<String, byte[]> classes =
        new Compiler(false)
            .compile(
                fileName,
                source,
                new PrintWriter(err),
                null,
                System.getProperty("java.class.path"));
    return new Result(classes, err.toString());
  }

  private static void assertRefused(Result r, String key) {
    assertNull(r.classes, r.err);
    assertTrue(r.err.contains(Messages.get(key)), key + " in: " + r.err);
  }

  private static void assertAccepted(Result r) {
    assertNotNull(r.classes, r.err);
  }

  @Test
  void aWellFormedScriptCompilesUnderItsQualifiedName() {
    Result r =
        compile(
            "Probe.java",
            "package p;\n"
                + "@BTrace public class Probe {\n"
                + "  @OnTimer(1000) public static void t() { println(\"x\"); }\n"
                + "}\n");
    assertAccepted(r);
    assertEquals(1, r.classes.size(), r.classes.keySet().toString());
    assertTrue(r.classes.containsKey("p.Probe"), r.classes.keySet().toString());
  }

  @Test
  void aScriptWithoutPackageCompilesUnderItsSimpleName() {
    Result r =
        compile(
            "Probe.java",
            "@BTrace public class Probe {\n"
                + "  @OnTimer(1000) public static void t() { println(\"x\"); }\n"
                + "}\n");
    assertAccepted(r);
    assertTrue(r.classes.containsKey("Probe"), r.classes.keySet().toString());
  }

  @Test
  void errorsNameFileLineMessageAndElement() {
    Result r =
        compile(
            "Probe.java",
            "@BTrace public class Probe {\n"
                + "  @OnTimer(1000) public static void t() {\n"
                + "    for (int i = 0; i < 2; i++) { println(\"x\"); }\n"
                + "  }\n"
                + "}\n");
    assertRefused(r, "no.for.loop");
    assertTrue(r.err.contains("Probe.java:3:" + Messages.get("no.for.loop") + " ["), r.err);
  }

  @Test
  void aClassWithoutBTraceAnnotationIsRefused() {
    assertRefused(
        compile("Probe.java", "public class Probe { public static void t() {} }\n"),
        "not.a.btrace.program");
  }

  @Test
  void nestedClassesAreRefused() {
    Result r =
        compile(
            "Probe.java",
            "@BTrace public class Probe {\n"
                + "  private static class Inner {}\n"
                + "  @OnTimer(1000) public static void t() {}\n"
                + "}\n");
    assertRefused(r, "no.nested.class");
    // the nested class is itself visited: not public and not annotated
    assertTrue(r.err.contains(Messages.get("class.should.be.public")), r.err);
    assertTrue(r.err.contains(Messages.get("not.a.btrace.program")), r.err);
  }

  @Test
  void localClassesAreRefused() {
    assertRefused(
        compile(
            "Probe.java",
            "@BTrace public class Probe {\n"
                + "  @OnTimer(1000) public static void t() { class Local {} }\n"
                + "}\n"),
        "no.local.class");
  }

  @Test
  void instanceFieldsAreRefusedInFullSyntax() {
    assertRefused(
        compile(
            "Probe.java",
            "@BTrace public class Probe {\n"
                + "  private long count;\n"
                + "  @OnTimer(1000) public static void t() {}\n"
                + "}\n"),
        "no.instance.variables");
  }

  @Test
  void staticFieldsAreRefusedInShortSyntax() {
    assertRefused(
        compile(
            "Probe.java",
            "@BTrace class Probe {\n"
                + "  static long count;\n"
                + "  @OnTimer(1000) void t() {}\n"
                + "}\n"),
        "no.static.variables");
  }

  @Test
  void aSuperclassOtherThanObjectIsRefused() {
    assertRefused(
        compile(
            "Probe.java",
            "@BTrace public class Probe extends Thread {\n"
                + "  @OnTimer(1000) public static void t() {}\n"
                + "}\n"),
        "object.superclass.required");
    assertAccepted(
        compile(
            "Probe.java",
            "@BTrace public class Probe extends Object {\n"
                + "  @OnTimer(1000) public static void t() {}\n"
                + "}\n"));
    assertAccepted(
        compile(
            "Probe.java",
            "@BTrace public class Probe extends java.lang.Object {\n"
                + "  @OnTimer(1000) public static void t() {}\n"
                + "}\n"));
  }

  @Test
  void implementingAnInterfaceIsRefused() {
    assertRefused(
        compile(
            "Probe.java",
            "@BTrace public class Probe implements java.io.Serializable {\n"
                + "  @OnTimer(1000) public static void t() {}\n"
                + "}\n"),
        "no.interface.implementation");
  }

  @Test
  void assignmentsAreAllowedOnlyToTheScriptsOwnFields() {
    assertAccepted(
        compile(
            "Probe.java",
            "@BTrace public class Probe {\n"
                + "  private static long count;\n"
                + "  @OnTimer(1000) public static void t() { count = 1; Probe.count = 2; }\n"
                + "}\n"));
    assertRefused(
        compile(
            "Probe.java",
            "@BTrace public class Probe {\n"
                + "  @OnMethod(clazz = \"java.awt.Point\", method = \"move\")\n"
                + "  public static void t(@Self java.awt.Point p) { p.x = 1; }\n"
                + "}\n"),
        "no.assignment");
    assertRefused(
        compile(
            "Probe.java",
            "@BTrace public class Probe {\n"
                + "  @OnMethod(clazz = \"java.util.Arrays\", method = \"fill\")\n"
                + "  public static void t(int[] a) { a[0] = 1; }\n"
                + "}\n"),
        "no.assignment");
  }

  @Test
  void aTrustedScriptSkipsTheSourceRules() {
    String body =
        " public class Probe {\n"
            + "  @OnTimer(1000) public static void t() {\n"
            + "    for (int i = 0; i < 2; i++) { println(\"x\"); }\n"
            + "  }\n"
            + "}\n";
    assertAccepted(compile("Probe.java", "@BTrace(trusted = true)" + body));
    assertAccepted(compile("Probe.java", "@BTrace(unsafe = true)" + body));
    assertRefused(compile("Probe.java", "@BTrace(trusted = false)" + body), "no.for.loop");
  }

  @Test
  void aComputedTrustedValueWarnsAndKeepsTheRules() {
    Result r =
        compile(
            "Probe.java",
            "@BTrace(trusted = !false) public class Probe {\n"
                + "  @OnTimer(1000) public static void t() {\n"
                + "    for (int i = 0; i < 2; i++) { println(\"x\"); }\n"
                + "  }\n"
                + "}\n");
    assertRefused(r, "no.for.loop");
    assertTrue(r.err.contains(Messages.get("no.complex.unsafe.value")), r.err);
  }

  private static final class FieldInfo {
    final int access;
    final String name;
    final Object value;
    final List<String> annotations = new ArrayList<>();

    FieldInfo(int access, String name, Object value) {
      this.access = access;
      this.name = name;
      this.value = value;
    }
  }

  private static List<FieldInfo> fields(byte[] bytes) {
    List<FieldInfo> out = new ArrayList<>();
    new ClassReader(bytes)
        .accept(
            new ClassVisitor(Opcodes.ASM9) {
              @Override
              public FieldVisitor visitField(
                  int access, String name, String desc, String signature, Object value) {
                // keep the class-file flags only; ASM adds a pseudo flag for @Deprecated
                FieldInfo fi = new FieldInfo(access & 0xFFFF, name + ":" + desc, value);
                out.add(fi);
                return new FieldVisitor(Opcodes.ASM9) {
                  @Override
                  public AnnotationVisitor visitAnnotation(String type, boolean visible) {
                    StringBuilder sb = new StringBuilder(type).append(visible ? " visible" : "");
                    fi.annotations.add(sb.toString());
                    int at = fi.annotations.size() - 1;
                    return new AnnotationVisitor(Opcodes.ASM9) {
                      @Override
                      public void visit(String n, Object v) {
                        fi.annotations.set(at, fi.annotations.get(at) + " " + n + "=" + v);
                      }

                      @Override
                      public void visitEnum(String n, String d, String v) {
                        fi.annotations.set(at, fi.annotations.get(at) + " " + n + "=" + v);
                      }
                    };
                  }
                };
              }
            },
            0);
    return out;
  }

  private static FieldInfo field(List<FieldInfo> fields, String name) {
    for (FieldInfo f : fields) {
      if (f.name.equals(name)) {
        return f;
      }
    }
    throw new AssertionError(name + " not among " + fields.size() + " fields");
  }

  @Test
  void shortSyntaxFieldsBecomePublicStaticAndKeepTheirAnnotations() {
    Result r =
        compile(
            "Probe.java",
            "@BTrace class Probe {\n"
                + "  @Deprecated(since = \"hits\") private long count;\n"
                + "  @TLS long exported;\n"
                + "  protected final int limit = 5;\n"
                + "  @OnTimer(1000) void t() { count = count + 1; }\n"
                + "}\n");
    assertAccepted(r);
    List<FieldInfo> fs = fields(r.classes.get("Probe"));
    FieldInfo count = field(fs, "count:J");
    assertEquals(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, count.access);
    assertEquals("[Ljava/lang/Deprecated; visible since=hits]", count.annotations.toString());
    FieldInfo exported = field(fs, "exported:J");
    assertEquals(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, exported.access);
    assertEquals("[Lio/btrace/core/annotations/TLS; visible]", exported.annotations.toString());
    FieldInfo limit = field(fs, "limit:I");
    assertEquals(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL, limit.access);
    assertEquals(5, limit.value);
    for (FieldInfo f : fs) {
      assertFalse(
          (f.access & (Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED)) != 0, f.name + " " + f.access);
    }
  }

  private static String render(Object v) {
    if (v instanceof AnnotationNode) {
      AnnotationNode an = (AnnotationNode) v;
      StringBuilder sb = new StringBuilder("@").append(an.desc).append("(");
      if (an.values != null) {
        for (int i = 0; i < an.values.size(); i += 2) {
          sb.append(i == 0 ? "" : ", ").append(an.values.get(i)).append("=");
          sb.append(render(an.values.get(i + 1)));
        }
      }
      return sb.append(")").toString();
    }
    if (v instanceof List) {
      StringBuilder sb = new StringBuilder("{");
      for (Object o : (List<?>) v) {
        sb.append(sb.length() == 1 ? "" : ", ").append(render(o));
      }
      return sb.append("}").toString();
    }
    if (v instanceof String[]) {
      String[] e = (String[]) v;
      return e[0] + "." + e[1];
    }
    return String.valueOf(v);
  }

  @Test
  void shortSyntaxFieldsKeepEveryKindOfAnnotationValue() {
    Result r =
        compile(
            "Probe.java",
            "import io.btrace.core.jfr.JfrEvent;\n"
                + "@BTrace class Probe {\n"
                + "  @Event(name = \"E\", fields = {@Event.Field(type = Event.FieldType.INT, name = \"a\")})\n"
                + "  JfrEvent.Factory factory;\n"
                + "  @OnTimer(1000) void t() {}\n"
                + "}\n");
    assertAccepted(r);
    ClassNode cn = new ClassNode();
    new ClassReader(r.classes.get("Probe")).accept(cn, 0);
    FieldNode fn = null;
    for (FieldNode f : cn.fields) {
      if (f.name.equals("factory")) {
        fn = f;
      }
    }
    assertNotNull(fn);
    assertEquals(1, fn.visibleAnnotations.size());
    assertEquals(
        "@Lio/btrace/core/annotations/Event;(name=E, fields={@Lio/btrace/core/annotations/Event$Field;"
            + "(type=Lio/btrace/core/annotations/Event$FieldType;.INT, name=a)})",
        render(fn.visibleAnnotations.get(0)));
  }

  @Test
  void fullSyntaxFieldsAreLeftAlone() {
    Result r =
        compile(
            "Probe.java",
            "@BTrace public class Probe {\n"
                + "  @Deprecated(since = \"hits\") private static long count;\n"
                + "  @OnTimer(1000) public static void t() { count = count + 1; }\n"
                + "}\n");
    assertAccepted(r);
    FieldInfo count = field(fields(r.classes.get("Probe")), "count:J");
    assertEquals(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC, count.access);
    assertEquals("[Ljava/lang/Deprecated; visible since=hits]", count.annotations.toString());
  }
}
