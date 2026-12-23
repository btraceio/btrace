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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.BTrace;
import io.btrace.core.BTraceUtils;
import io.btrace.core.VerifierException;
import io.btrace.extension.PermissionPolicy;
import io.btrace.extension.RewrittenProbe;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicVerifier;

class BTraceUtilsCallsTest {
  private static final String UTILS = "io/btrace/core/BTraceUtils";
  private static final String FIELD_DESC = "Ljava/lang/reflect/Field;";
  private static final String FIELD_REF_DESC = "Lio/btrace/reflection/FieldRef;";
  private static final Predicate<String> ALL = s -> true;
  private static final Predicate<String> NONE = s -> false;

  @Test
  void everyBTraceUtilsMethodHasAnEntry() {
    List<String> unmapped = new ArrayList<>();
    for (Class<?> c : utilsClasses()) {
      for (Method m : publicStatics(c)) {
        String owner = Type.getInternalName(c);
        if (BTraceUtilsCalls.entryFor(owner, m.getName(), Type.getMethodDescriptor(m)) == null) {
          unmapped.add(owner + "." + m.getName() + Type.getMethodDescriptor(m));
        }
      }
    }
    assertEquals(new ArrayList<>(), unmapped, "BTraceUtils methods missing from the call table");
  }

  @Test
  void everyTargetExistsWithTheTableDescriptor() throws Exception {
    List<String> broken = new ArrayList<>();
    Set<String> dsl = signatures(BTrace.class);
    for (Class<?> c : utilsClasses()) {
      for (Method m : publicStatics(c)) {
        BTraceUtilsCalls.Target t =
            BTraceUtilsCalls.entryFor(
                Type.getInternalName(c), m.getName(), Type.getMethodDescriptor(m));
        if (t == null || t.removed) {
          continue;
        }
        Set<String> available =
            t.core ? dsl : signatures(Class.forName(t.service, false, getClass().getClassLoader()));
        if (!available.contains(t.name + t.desc)) {
          broken.add(c.getSimpleName() + "." + m.getName() + " -> " + t.name + t.desc);
        }
        BTraceUtilsCalls.Target compat = t.compat;
        if (compat != null
            && !signatures(Class.forName(compat.service, false, getClass().getClassLoader()))
                .contains(compat.name + compat.desc)) {
          broken.add(c.getSimpleName() + "." + m.getName() + " -> compat " + compat.name);
        }
      }
    }
    assertEquals(new ArrayList<>(), broken, "call table targets that do not exist");
  }

  /**
   * Every call, rewritten with all extensions installed, still verifies: the adapters (constant
   * arguments, swaps, the class name resolved through a new local, a widened result) keep the
   * operand stack and locals consistent. Checked with {@code compat=btrace2} off and on, since it
   * changes the target of the map calls.
   */
  @Test
  void everyRewrittenCallVerifies() {
    List<String> invalid = new ArrayList<>();
    PermissionPolicy policy = PermissionPolicy.get();
    for (String compat : new String[] {"none", "btrace2"}) {
      policy.setCompat(compat);
      try {
        for (Class<?> c : utilsClasses()) {
          for (Method m : publicStatics(c)) {
            String owner = Type.getInternalName(c);
            String desc = Type.getMethodDescriptor(m);
            ClassNode cn = rewriteClass(ALL, callWithDefaults(owner, m.getName(), desc));
            // re-read what the rewritten class writes, so that maxStack and maxLocals are its own
            ClassWriter out = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            cn.accept(out);
            ClassNode written = new ClassNode(Opcodes.ASM9);
            new ClassReader(out.toByteArray()).accept(written, 0);
            try {
              new Analyzer<>(new BasicVerifier()).analyze(written.name, method(written, "run"));
            } catch (AnalyzerException e) {
              invalid.add(compat + ": " + c.getSimpleName() + "." + m.getName() + desc + ": " + e);
            }
          }
        }
      } finally {
        policy.setCompat("none");
      }
    }
    assertEquals(new ArrayList<>(), invalid, "rewritten calls that do not verify");
  }

  /**
   * A call to {@code owner.name desc} with a zero or null for each argument, its result dropped.
   */
  private static Consumer<MethodVisitor> callWithDefaults(String owner, String name, String desc) {
    return mv -> {
      for (Type arg : Type.getArgumentTypes(desc)) {
        switch (arg.getSort()) {
          case Type.LONG:
            mv.visitInsn(Opcodes.LCONST_0);
            break;
          case Type.FLOAT:
            mv.visitInsn(Opcodes.FCONST_0);
            break;
          case Type.DOUBLE:
            mv.visitInsn(Opcodes.DCONST_0);
            break;
          case Type.OBJECT:
          case Type.ARRAY:
            mv.visitInsn(Opcodes.ACONST_NULL);
            break;
          default:
            mv.visitInsn(Opcodes.ICONST_0);
            break;
        }
      }
      mv.visitMethodInsn(Opcodes.INVOKESTATIC, owner, name, desc, false);
      int size = Type.getReturnType(desc).getSize();
      if (size == 1) {
        mv.visitInsn(Opcodes.POP);
      } else if (size == 2) {
        mv.visitInsn(Opcodes.POP2);
      }
    };
  }

  @Test
  void coreTargetsBecomeDslCallSites() {
    MethodNode run =
        rewrite(
            ALL,
            mv -> {
              mv.visitMethodInsn(Opcodes.INVOKESTATIC, UTILS, "$length", "()I", false);
              mv.visitInsn(Opcodes.POP);
              mv.visitMethodInsn(Opcodes.INVOKESTATIC, UTILS, "exit", "()V", false);
              mv.visitLdcInsn("a.*");
              mv.visitLdcInsn("abc");
              mv.visitMethodInsn(
                  Opcodes.INVOKESTATIC,
                  UTILS + "$Strings",
                  "matches",
                  "(Ljava/lang/String;Ljava/lang/String;)Z",
                  false);
              mv.visitInsn(Opcodes.POP);
            });
    List<AbstractInsnNode> insns = code(run);
    assertCore(insns.get(0), "$length", "()I");
    assertEquals(Opcodes.ICONST_0, insns.get(2).getOpcode());
    assertCore(insns.get(3), "exit", "(I)V");
    assertEquals(Opcodes.SWAP, insns.get(6).getOpcode());
    assertCore(insns.get(7), "matches", "(Ljava/lang/String;Ljava/lang/String;)Z");
    assertTrue(utilsCalls(run).isEmpty());
  }

  @Test
  void jstackWithoutAFrameCountPrintsAllFramesLikeJstackOfMinusOne() {
    MethodNode run =
        rewrite(
            ALL,
            mv -> {
              mv.visitMethodInsn(Opcodes.INVOKESTATIC, UTILS, "jstack", "()V", false);
              mv.visitMethodInsn(
                  Opcodes.INVOKESTATIC,
                  UTILS + "$Threads",
                  "jstackStr",
                  "()Ljava/lang/String;",
                  false);
              mv.visitInsn(Opcodes.POP);
            });
    List<AbstractInsnNode> insns = code(run);
    assertEquals(Opcodes.ICONST_M1, insns.get(0).getOpcode());
    assertService(insns.get(1), "io.btrace.utils.StackService", "jstack", "(I)V");
    assertEquals(Opcodes.ICONST_M1, insns.get(2).getOpcode());
    assertService(
        insns.get(3), "io.btrace.utils.StackService", "jstackStr", "(I)Ljava/lang/String;");
    assertTrue(utilsCalls(run).isEmpty());
  }

  @Test
  void extensionTargetsBecomeServiceCalls() {
    MethodNode run =
        rewrite(
            ALL,
            mv -> {
              mv.visitInsn(Opcodes.ACONST_NULL);
              mv.visitMethodInsn(
                  Opcodes.INVOKESTATIC, UTILS, "printMap", "(Ljava/util/Map;)V", false);
              mv.visitMethodInsn(
                  Opcodes.INVOKESTATIC, UTILS + "$Sys$Env", "availableProcessors", "()J", false);
              mv.visitInsn(Opcodes.POP2);
            });
    List<AbstractInsnNode> insns = code(run);
    assertService(
        insns.get(1), "io.btrace.utils.CollectionsService", "printMap", "(Ljava/util/Map;)V");
    assertService(insns.get(2), "io.btrace.utils.RuntimeInfoService", "availableProcessors", "()I");
    assertEquals(Opcodes.I2L, insns.get(3).getOpcode());
  }

  /** A 2.x map lookup used the application's own equals: under compat=btrace2 it still does. */
  @Test
  void mapLookupsGoToAppAccessOnlyUnderCompat() {
    Consumer<MethodVisitor> body =
        mv -> {
          mv.visitInsn(Opcodes.ACONST_NULL);
          mv.visitInsn(Opcodes.ACONST_NULL);
          mv.visitMethodInsn(
              Opcodes.INVOKESTATIC,
              UTILS,
              "get",
              "(Ljava/util/Map;Ljava/lang/Object;)Ljava/lang/Object;",
              false);
          mv.visitInsn(Opcodes.POP);
        };
    String desc = "(Ljava/util/Map;Ljava/lang/Object;)Ljava/lang/Object;";
    assertService(
        code(rewrite(ALL, body)).get(2), "io.btrace.utils.CollectionsService", "get", desc);
    PermissionPolicy policy = PermissionPolicy.get();
    policy.setCompat("btrace2");
    try {
      assertService(
          code(rewrite(ALL, body)).get(2), "io.btrace.appaccess.AppAccessService", "get", desc);
      Predicate<String> noAppAccess = s -> !s.equals("io.btrace.appaccess.AppAccessService");
      assertService(
          code(rewrite(noAppAccess, body)).get(2),
          "io.btrace.utils.CollectionsService",
          "get",
          desc);
      // installed but blocked by the policy (deny=APPLICATION_ACCESS, say): the switch must not
      // send the call to an extension that cannot link, which would refuse a working probe
      Predicate<String> linkable = BTraceUtilsCalls.compatLinkable;
      BTraceUtilsCalls.compatLinkable = s -> !s.equals("io.btrace.appaccess.AppAccessService");
      try {
        assertService(
            code(rewrite(ALL, body)).get(2), "io.btrace.utils.CollectionsService", "get", desc);
      } finally {
        BTraceUtilsCalls.compatLinkable = linkable;
      }
    } finally {
      policy.setCompat("none");
    }
  }

  @Test
  void aProbeCallingAMissingExtensionIsRefused() {
    VerifierException e =
        assertThrows(
            VerifierException.class,
            () ->
                rewriteClass(
                    NONE,
                    mv -> {
                      mv.visitInsn(Opcodes.ACONST_NULL);
                      mv.visitMethodInsn(
                          Opcodes.INVOKESTATIC, UTILS, "printMap", "(Ljava/util/Map;)V", false);
                      mv.visitMethodInsn(Opcodes.INVOKESTATIC, UTILS, "exit", "()V", false);
                    }));
    // core DSL targets need no extension; the message names each missing one and its methods
    assertTrue(e.getMessage().endsWith("test.Probe needs btrace-utils (printMap)"), e.getMessage());
  }

  @Test
  void fieldByClassNameResolvesTheClassFirstAndFieldBecomesFieldRef() {
    ClassNode cn =
        rewriteClass(
            ALL,
            mv -> {
              mv.visitLdcInsn("java.lang.Thread");
              mv.visitLdcInsn("name");
              mv.visitInsn(Opcodes.ICONST_0);
              mv.visitMethodInsn(
                  Opcodes.INVOKESTATIC,
                  UTILS,
                  "field",
                  "(Ljava/lang/String;Ljava/lang/String;Z)" + FIELD_DESC,
                  false);
              mv.visitFieldInsn(Opcodes.PUTSTATIC, "test/Probe", "f", FIELD_DESC);
            });
    MethodNode run = method(cn, "run");
    List<AbstractInsnNode> insns = code(run);
    assertEquals(Opcodes.ISTORE, insns.get(3).getOpcode());
    assertEquals(Opcodes.SWAP, insns.get(4).getOpcode());
    assertService(
        insns.get(5),
        "io.btrace.classloader.ClassLoaderService",
        "classForName",
        "(Ljava/lang/String;)Ljava/lang/Class;");
    assertEquals(Opcodes.SWAP, insns.get(6).getOpcode());
    assertEquals(Opcodes.ILOAD, insns.get(7).getOpcode());
    assertEquals(((VarInsnNode) insns.get(3)).var, ((VarInsnNode) insns.get(7)).var);
    assertService(
        insns.get(8),
        "io.btrace.reflection.ReflectionService",
        "field",
        "(Ljava/lang/Class;Ljava/lang/String;Z)" + FIELD_REF_DESC);
    assertEquals(FIELD_REF_DESC, ((FieldInsnNode) insns.get(9)).desc);
    assertEquals(FIELD_REF_DESC, field(cn, "f").desc);
  }

  @Test
  void withoutTheClassLoaderExtensionFieldByClassNameIsRefused() {
    VerifierException e =
        assertThrows(
            VerifierException.class,
            () ->
                rewriteClass(
                    s -> !s.startsWith("io.btrace.classloader."),
                    mv -> {
                      mv.visitLdcInsn("java.lang.Thread");
                      mv.visitLdcInsn("name");
                      mv.visitMethodInsn(
                          Opcodes.INVOKESTATIC,
                          UTILS + "$Reflective",
                          "field",
                          "(Ljava/lang/String;Ljava/lang/String;)" + FIELD_DESC,
                          false);
                      mv.visitInsn(Opcodes.POP);
                    }));
    assertTrue(e.getMessage().endsWith("needs btrace-classloader (field)"), e.getMessage());
  }

  @Test
  void withoutTheReflectionExtensionFieldIsRefused() {
    VerifierException e =
        assertThrows(
            VerifierException.class,
            () ->
                rewriteClass(
                    s -> !s.startsWith("io.btrace.reflection."),
                    mv -> {
                      mv.visitInsn(Opcodes.ACONST_NULL);
                      mv.visitLdcInsn("name");
                      mv.visitMethodInsn(
                          Opcodes.INVOKESTATIC,
                          UTILS,
                          "field",
                          "(Ljava/lang/Class;Ljava/lang/String;)" + FIELD_DESC,
                          false);
                      mv.visitFieldInsn(Opcodes.PUTSTATIC, "test/Probe", "f", FIELD_DESC);
                    }));
    assertTrue(e.getMessage().endsWith("needs btrace-reflection (field)"), e.getMessage());
  }

  @Test
  void outsideTheAgentCallsOfMissingExtensionsStay() {
    ClassNode cn =
        build(
            mv -> {
              mv.visitInsn(Opcodes.ACONST_NULL);
              mv.visitMethodInsn(
                  Opcodes.INVOKESTATIC, UTILS, "printMap", "(Ljava/util/Map;)V", false);
              mv.visitMethodInsn(Opcodes.INVOKESTATIC, UTILS, "exit", "()V", false);
            });
    BTraceUtilsCalls.rewrite(cn, NONE, false);
    List<MethodInsnNode> left = utilsCalls(method(cn, "run"));
    assertEquals(1, left.size());
    assertEquals("printMap", left.get(0).name);
  }

  @Test
  void aCallMissingFromTheTableIsRefused() {
    VerifierException e =
        assertThrows(
            VerifierException.class,
            () ->
                rewriteClass(
                    ALL,
                    mv -> mv.visitMethodInsn(Opcodes.INVOKESTATIC, UTILS, "noSuch", "()V", false)));
    assertTrue(e.getMessage().endsWith("test.Probe: BTraceUtils.noSuch()V"), e.getMessage());
  }

  @Test
  void oneDotXCallsOfNestedMethodsOnBTraceUtilsAreFound() {
    // ProbeUpgradeVisitor_1_2 points 1.x nested class calls at BTraceUtils itself
    assertNull(BTraceUtilsCalls.entryFor(UTILS, "copy", "(Ljava/util/Map;Ljava/util/Map;)V"));
    BTraceUtilsCalls.Target t =
        BTraceUtilsCalls.targetFor(UTILS, "copy", "(Ljava/util/Map;Ljava/util/Map;)V");
    assertNotNull(t);
    assertEquals("io.btrace.utils.CollectionsService", t.service);
    assertNull(BTraceUtilsCalls.targetFor("some/Other", "strstr", "()V"));
  }

  @Test
  void aClassWithoutBTraceUtilsCallsIsUnchanged() {
    ClassNode cn = rewriteClass(ALL, mv -> {});
    assertFalse(BTraceUtilsCalls.rewrite(cn, ALL, true));
    assertFalse(BTraceUtilsCalls.isRewritten(cn), "nothing for compat=btrace2 to apply to");
  }

  @Test
  void aRewrittenClassIsMarkedOnce() {
    ClassNode cn =
        rewriteClass(
            ALL, mv -> mv.visitMethodInsn(Opcodes.INVOKESTATIC, UTILS, "jstack", "()V", false));
    assertTrue(BTraceUtilsCalls.isRewritten(cn));
    // the agent rewrites again when it loads a persisted probe
    BTraceUtilsCalls.rewrite(cn, ALL, true);
    long marks =
        cn.visibleAnnotations.stream()
            .filter(an -> RewrittenProbe.DESCRIPTOR.equals(an.desc))
            .count();
    assertEquals(1, marks);
  }

  @Test
  void aProbeUsingFieldOnlyDirectlyKeepsField() {
    // a trusted probe: Probe.class.getDeclaredField("f"), no BTraceUtils reflection
    ClassNode cn =
        rewriteClass(
            ALL,
            mv -> {
              mv.visitLdcInsn(Type.getObjectType("test/Probe"));
              mv.visitLdcInsn("f");
              mv.visitMethodInsn(
                  Opcodes.INVOKEVIRTUAL,
                  "java/lang/Class",
                  "getDeclaredField",
                  "(Ljava/lang/String;)" + FIELD_DESC,
                  false);
              mv.visitFieldInsn(Opcodes.PUTSTATIC, "test/Probe", "f", FIELD_DESC);
            });
    assertEquals(FIELD_DESC, field(cn, "f").desc);
    MethodInsnNode call = (MethodInsnNode) code(method(cn, "run")).get(2);
    assertEquals("(Ljava/lang/String;)" + FIELD_DESC, call.desc);
    assertEquals(FIELD_DESC, ((FieldInsnNode) code(method(cn, "run")).get(3)).desc);
  }

  @Test
  void aProbeUsingFieldBothThroughBTraceUtilsAndDirectlyIsRefused() {
    VerifierException e =
        assertThrows(
            VerifierException.class,
            () ->
                rewriteClass(
                    ALL,
                    mv -> {
                      mv.visitLdcInsn(Type.getObjectType("test/Probe"));
                      mv.visitLdcInsn("f");
                      mv.visitMethodInsn(
                          Opcodes.INVOKESTATIC,
                          UTILS,
                          "field",
                          "(Ljava/lang/Class;Ljava/lang/String;)" + FIELD_DESC,
                          false);
                      mv.visitInsn(Opcodes.ACONST_NULL);
                      mv.visitMethodInsn(
                          Opcodes.INVOKEVIRTUAL,
                          "java/lang/reflect/Field",
                          "get",
                          "(Ljava/lang/Object;)Ljava/lang/Object;",
                          false);
                      mv.visitInsn(Opcodes.POP);
                    }));
    String call = "test.Probe: java.lang.reflect.Field.get(Ljava/lang/Object;)Ljava/lang/Object;";
    assertTrue(e.getMessage().endsWith(call), e.getMessage());
  }

  @Test
  void onlyAProbeCallingTheFieldMethodsOfBTraceUtilsRemapsField() {
    ClassNode direct = build(mv -> {});
    assertFalse(BTraceUtilsCalls.remapsFieldType(direct, ALL));
    // a 1.x call before ProbeUpgradeVisitor_1_2 renamed its owner: decided on the next pass
    ClassNode oneDotX =
        build(
            mv -> {
              mv.visitInsn(Opcodes.ACONST_NULL);
              mv.visitInsn(Opcodes.ACONST_NULL);
              mv.visitMethodInsn(
                  Opcodes.INVOKESTATIC,
                  "com/sun/btrace/BTraceUtils",
                  "get",
                  "(" + FIELD_DESC + "Ljava/lang/Object;)Ljava/lang/Object;",
                  false);
              mv.visitInsn(Opcodes.POP);
            });
    assertFalse(BTraceUtilsCalls.remapsFieldType(oneDotX, ALL));
    ClassNode legacy =
        build(
            mv -> {
              mv.visitInsn(Opcodes.ACONST_NULL);
              mv.visitInsn(Opcodes.ACONST_NULL);
              mv.visitMethodInsn(
                  Opcodes.INVOKESTATIC,
                  UTILS,
                  "get",
                  "(" + FIELD_DESC + "Ljava/lang/Object;)Ljava/lang/Object;",
                  false);
              mv.visitInsn(Opcodes.POP);
            });
    assertTrue(BTraceUtilsCalls.remapsFieldType(legacy, ALL));
    assertFalse(BTraceUtilsCalls.remapsFieldType(legacy, NONE), "extension not installed");
  }

  @Test
  void aDataHolderFollowsTheDecisionOfItsFullClass() {
    // a data holder class holds the Field-typed fields but none of the calls
    ClassNode holder = build(mv -> {});
    BTraceUtilsCalls.rewrite(holder, ALL, true);
    assertEquals(FIELD_DESC, field(holder, "f").desc);
    BTraceUtilsCalls.rewrite(holder, ALL, true, true);
    assertEquals(FIELD_REF_DESC, field(holder, "f").desc);
  }

  @Test
  void aPackedHelperTakingFieldIsFoundAfterTheRemap() {
    Set<String> ids = new HashSet<>();
    ids.add(CallGraph.methodId("read", "(" + FIELD_DESC + "Ljava/lang/Object;)Ljava/lang/Object;"));
    assertTrue(
        BTraceProbePersisted.inCallGraph(
            ids, "read", "(" + FIELD_REF_DESC + "Ljava/lang/Object;)Ljava/lang/Object;"));
    assertTrue(
        BTraceProbePersisted.inCallGraph(
            ids, "read", "(" + FIELD_DESC + "Ljava/lang/Object;)Ljava/lang/Object;"));
    assertFalse(
        BTraceProbePersisted.inCallGraph(ids, "read", "(Ljava/lang/Object;)Ljava/lang/Object;"));
  }

  private static List<Class<?>> utilsClasses() {
    List<Class<?>> classes = new ArrayList<>();
    collect(BTraceUtils.class, classes);
    return classes;
  }

  private static void collect(Class<?> c, List<Class<?>> into) {
    into.add(c);
    for (Class<?> nested : c.getDeclaredClasses()) {
      if (Modifier.isPublic(nested.getModifiers())) {
        collect(nested, into);
      }
    }
  }

  private static List<Method> publicStatics(Class<?> c) {
    return Arrays.stream(c.getDeclaredMethods())
        .filter(m -> Modifier.isPublic(m.getModifiers()) && Modifier.isStatic(m.getModifiers()))
        .filter(m -> !m.isSynthetic())
        .collect(Collectors.toList());
  }

  private static Set<String> signatures(Class<?> c) {
    Set<String> out = new HashSet<>();
    for (Method m : c.getMethods()) {
      out.add(m.getName() + Type.getMethodDescriptor(m));
    }
    return out;
  }

  private static MethodNode rewrite(Predicate<String> installed, Consumer<MethodVisitor> body) {
    return method(rewriteClass(installed, body), "run");
  }

  private static ClassNode rewriteClass(Predicate<String> installed, Consumer<MethodVisitor> body) {
    ClassNode cn = build(body);
    BTraceUtilsCalls.rewrite(cn, installed, true);
    // the rewritten class still writes
    ClassWriter out = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cn.accept(out);
    assertTrue(out.toByteArray().length > 0);
    return cn;
  }

  private static ClassNode build(Consumer<MethodVisitor> body) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "test/Probe", null, "java/lang/Object", null);
    cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "f", FIELD_DESC, null, null).visitEnd();
    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "run", "()V", null, null);
    mv.visitCode();
    body.accept(mv);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
    cw.visitEnd();
    ClassNode cn = new ClassNode(Opcodes.ASM9);
    new ClassReader(cw.toByteArray()).accept(cn, 0);
    return cn;
  }

  private static MethodNode method(ClassNode cn, String name) {
    return cn.methods.stream().filter(m -> m.name.equals(name)).findFirst().get();
  }

  private static FieldNode field(ClassNode cn, String name) {
    return cn.fields.stream().filter(f -> f.name.equals(name)).findFirst().get();
  }

  private static List<AbstractInsnNode> code(MethodNode mn) {
    List<AbstractInsnNode> out = new ArrayList<>();
    for (AbstractInsnNode insn : mn.instructions) {
      if (insn.getOpcode() >= 0) {
        out.add(insn);
      }
    }
    return out;
  }

  private static List<MethodInsnNode> utilsCalls(MethodNode mn) {
    List<MethodInsnNode> out = new ArrayList<>();
    for (AbstractInsnNode insn : mn.instructions) {
      if (insn instanceof MethodInsnNode && ((MethodInsnNode) insn).owner.startsWith(UTILS)) {
        out.add((MethodInsnNode) insn);
      }
    }
    return out;
  }

  private static void assertCore(AbstractInsnNode insn, String name, String desc) {
    InvokeDynamicInsnNode indy = (InvokeDynamicInsnNode) insn;
    assertEquals("io/btrace/runtime/BTraceBootstrap", indy.bsm.getOwner());
    assertEquals(name, indy.name);
    assertEquals(desc, indy.desc);
  }

  private static void assertService(
      AbstractInsnNode insn, String service, String name, String desc) {
    InvokeDynamicInsnNode indy = (InvokeDynamicInsnNode) insn;
    assertEquals("io/btrace/runtime/ExtensionIndy", indy.bsm.getOwner());
    assertEquals("bootstrapServiceCall", indy.bsm.getName());
    assertEquals(service, indy.bsmArgs[0]);
    assertEquals(name, indy.name);
    assertEquals(desc, indy.desc);
  }
}
