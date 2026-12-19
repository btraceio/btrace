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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class LegacyExtensionUsageRewriterTest {
  private static final String BRIDGE = "io/btrace/core/BTraceRuntimeBridge";
  private static final String UTILS = "io/btrace/core/BTraceUtils";

  @Test
  void perfReadsBecomeJvmstatServiceCalls() {
    byte[] rewritten =
        LegacyExtensionUsageRewriter.rewrite(
            probe(
                mv -> {
                  mv.visitLdcInsn("java.cls.loadedClasses");
                  mv.visitMethodInsn(
                      Opcodes.INVOKESTATIC, UTILS, "perfLong", "(Ljava/lang/String;)J", false);
                  mv.visitInsn(Opcodes.POP2);
                  mv.visitLdcInsn("sun.rt.javaCommand");
                  mv.visitMethodInsn(
                      Opcodes.INVOKESTATIC,
                      UTILS + "$Counters",
                      "perfString",
                      "(Ljava/lang/String;)Ljava/lang/String;",
                      false);
                  mv.visitInsn(Opcodes.POP);
                  mv.visitInsn(Opcodes.RETURN);
                },
                false,
                null));

    List<InvokeDynamicInsnNode> calls = serviceCalls(rewritten, "run");
    assertEquals(2, calls.size());
    assertCall(
        calls.get(0), "perfLong", "(Ljava/lang/String;)J", ExtensionCalls.JVMSTAT_SERVICE, 0);
    assertCall(
        calls.get(1),
        "perfString",
        "(Ljava/lang/String;)Ljava/lang/String;",
        ExtensionCalls.JVMSTAT_SERVICE,
        0);
    assertTrue(methodCalls(rewritten, "run").isEmpty());
  }

  @Test
  void runtimePerfCounterCallsDropTheRuntimeReceiver() {
    byte[] rewritten =
        LegacyExtensionUsageRewriter.rewrite(
            probe(
                mv -> {
                  mv.visitInsn(Opcodes.ACONST_NULL);
                  mv.visitTypeInsn(Opcodes.CHECKCAST, BRIDGE);
                  mv.visitLdcInsn(42L);
                  mv.visitLdcInsn("btrace.Probe.count");
                  mv.visitMethodInsn(
                      Opcodes.INVOKEINTERFACE,
                      BRIDGE,
                      "putPerfLong",
                      "(JLjava/lang/String;)V",
                      true);
                  mv.visitInsn(Opcodes.RETURN);
                },
                false,
                null));

    List<InvokeDynamicInsnNode> calls = serviceCalls(rewritten, "run");
    assertEquals(1, calls.size());
    assertCall(
        calls.get(0),
        "putPerfLong",
        "(L" + BRIDGE + ";JLjava/lang/String;)V",
        ExtensionCalls.JVMSTAT_SERVICE,
        1);
  }

  @Test
  void dtraceProbeBecomesNoOpReturningZero() throws Exception {
    byte[] rewritten =
        LegacyExtensionUsageRewriter.rewrite(
            probe(
                mv -> {
                  mv.visitLdcInsn("a");
                  mv.visitLdcInsn("b");
                  mv.visitInsn(Opcodes.ICONST_1);
                  mv.visitInsn(Opcodes.ICONST_2);
                  mv.visitMethodInsn(
                      Opcodes.INVOKESTATIC,
                      UTILS,
                      "dtraceProbe",
                      "(Ljava/lang/String;Ljava/lang/String;II)I",
                      false);
                  mv.visitLdcInsn("c");
                  mv.visitLdcInsn("d");
                  mv.visitMethodInsn(
                      Opcodes.INVOKESTATIC,
                      UTILS + "$D",
                      "probe",
                      "(Ljava/lang/String;Ljava/lang/String;)I",
                      false);
                  mv.visitInsn(Opcodes.IADD);
                  mv.visitInsn(Opcodes.IRETURN);
                },
                false,
                "()I",
                false));

    assertTrue(methodCalls(rewritten, "run").isEmpty());
    // the removed methods no longer exist, so this only runs because the calls are gone
    Class<?> clz = define(rewritten);
    Method run = clz.getMethod("run");
    assertEquals(0, run.invoke(null));
  }

  @Test
  void propertyFieldsRegisterTheMBeanBeforeRuntimeStartOnce() {
    byte[] original = probe(mv -> mv.visitInsn(Opcodes.RETURN), true, null);
    byte[] once = LegacyExtensionUsageRewriter.rewrite(original);
    byte[] twice = LegacyExtensionUsageRewriter.rewrite(once);

    assertSame(once, twice, "a second pass must find nothing to do");
    MethodNode clinit = method(once, "<clinit>");
    int registers = 0;
    AbstractInsnNode register = null;
    for (AbstractInsnNode n = clinit.instructions.getFirst(); n != null; n = n.getNext()) {
      if (ExtensionCalls.isCall(n, ExtensionCalls.JMX_SERVICE, "register")) {
        registers++;
        register = n;
      }
    }
    assertEquals(1, registers);
    AbstractInsnNode next = register.getNext();
    assertTrue(next instanceof MethodInsnNode);
    assertEquals("start", ((MethodInsnNode) next).name);
    assertEquals("(Ljava/lang/Class;)V", ((InvokeDynamicInsnNode) register).desc);
  }

  @Test
  void probeWithoutLegacyUsageIsReturnedUnchanged() {
    byte[] original = probe(mv -> mv.visitInsn(Opcodes.RETURN), false, null);
    assertSame(original, LegacyExtensionUsageRewriter.rewrite(original));
  }

  @Test
  void dtraceAnnotationIsIgnored() {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "test/DTraceProbe", null, "java/lang/Object", null);
    AnnotationVisitor av = cw.visitAnnotation("Lio/btrace/core/annotations/DTrace;", true);
    av.visit("value", "syscall:::entry { @[probefunc] = count(); }");
    av.visitEnd();
    cw.visitEnd();
    byte[] original = cw.toByteArray();
    assertArrayEquals(original, LegacyExtensionUsageRewriter.rewrite(original));
  }

  // --- helpers ---

  private interface Body {
    void emit(MethodVisitor mv);
  }

  /**
   * A probe-like class with a static method {@code run} and a static initializer that starts the
   * runtime the way preprocessed probes do.
   */
  private static byte[] probe(Body run, boolean propertyField, String runDesc) {
    return probe(run, propertyField, runDesc, true);
  }

  private static byte[] probe(
      Body run, boolean propertyField, String runDesc, boolean startRuntime) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "test/Probe", null, "java/lang/Object", null);
    if (propertyField) {
      FieldVisitor fv =
          cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "count", "J", null, null);
      fv.visitAnnotation("Lio/btrace/core/annotations/Property;", true).visitEnd();
      fv.visitEnd();
    }
    cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "rt", "L" + BRIDGE + ";", null, null)
        .visitEnd();

    if (startRuntime) {
      MethodVisitor clinit = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
      clinit.visitCode();
      clinit.visitFieldInsn(Opcodes.GETSTATIC, "test/Probe", "rt", "L" + BRIDGE + ";");
      clinit.visitMethodInsn(Opcodes.INVOKEINTERFACE, BRIDGE, "start", "()V", true);
      clinit.visitInsn(Opcodes.RETURN);
      clinit.visitMaxs(0, 0);
      clinit.visitEnd();
    }

    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "run",
            runDesc != null ? runDesc : "()V",
            null,
            null);
    mv.visitCode();
    run.emit(mv);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  private static ClassNode node(byte[] bytes) {
    ClassNode cn = new ClassNode();
    new ClassReader(bytes).accept(cn, 0);
    return cn;
  }

  private static MethodNode method(byte[] bytes, String name) {
    for (MethodNode mn : node(bytes).methods) {
      if (mn.name.equals(name)) {
        return mn;
      }
    }
    throw new AssertionError("no method " + name);
  }

  private static List<InvokeDynamicInsnNode> serviceCalls(byte[] bytes, String methodName) {
    List<InvokeDynamicInsnNode> calls = new ArrayList<>();
    for (AbstractInsnNode n = method(bytes, methodName).instructions.getFirst();
        n != null;
        n = n.getNext()) {
      if (n instanceof InvokeDynamicInsnNode) {
        calls.add((InvokeDynamicInsnNode) n);
      }
    }
    return calls;
  }

  private static List<MethodInsnNode> methodCalls(byte[] bytes, String methodName) {
    List<MethodInsnNode> calls = new ArrayList<>();
    for (AbstractInsnNode n = method(bytes, methodName).instructions.getFirst();
        n != null;
        n = n.getNext()) {
      if (n instanceof MethodInsnNode) {
        calls.add((MethodInsnNode) n);
      }
    }
    return calls;
  }

  private static void assertCall(
      InvokeDynamicInsnNode indy, String name, String desc, String service, int drop) {
    assertEquals(name, indy.name);
    assertEquals(desc, indy.desc);
    assertEquals(ExtensionCalls.INDY_OWNER, indy.bsm.getOwner());
    assertEquals(ExtensionCalls.SERVICE_CALL_BSM, indy.bsm.getName());
    assertEquals(service, indy.bsmArgs[0]);
    assertEquals(drop, indy.bsmArgs[1]);
    assertFalse(Type.getArgumentTypes(indy.desc).length < drop);
  }

  private static Class<?> define(byte[] bytes) {
    return new ClassLoader(LegacyExtensionUsageRewriterTest.class.getClassLoader()) {
      Class<?> define() {
        return defineClass("test.Probe", bytes, 0, bytes.length);
      }
    }.define();
  }
}
