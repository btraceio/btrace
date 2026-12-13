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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.objectweb.asm.Opcodes.ACC_PRIVATE;
import static org.objectweb.asm.Opcodes.ACC_PUBLIC;
import static org.objectweb.asm.Opcodes.ACC_STATIC;
import static org.objectweb.asm.Opcodes.INVOKESTATIC;
import static org.objectweb.asm.Opcodes.RETURN;
import static org.objectweb.asm.Opcodes.V1_8;

import io.btrace.core.SharedSettings;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * A guarded handler may call another handler: the preprocessor splits each guarded handler into a
 * guarded entry and an unguarded body, and redirects same-class calls to the body, so the call
 * really runs instead of silently returning on the callee's re-entrancy guard.
 */
class HandlerCallAcceptanceTest {
  private static final String ON_TIMER = "Lio/btrace/core/annotations/OnTimer;";
  private static final String ON_EVENT = "Lio/btrace/core/annotations/OnEvent;";
  private static final String ON_EXIT = "Lio/btrace/core/annotations/OnExit;";

  /** A probe whose {@code caller} (annotated {@code callerAnnotation}) calls {@code callee}. */
  private static byte[] probe(String callerAnnotation, String callerDesc, String calleeAnnotation) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
    cw.visit(V1_8, ACC_PUBLIC, "test/Probe", null, "java/lang/Object", null);
    cw.visitAnnotation(Constants.BTRACE_DESC, true).visitEnd();

    MethodVisitor callee =
        cw.visitMethod(
            calleeAnnotation != null ? ACC_PUBLIC | ACC_STATIC : ACC_PRIVATE | ACC_STATIC,
            "callee",
            "()V",
            null,
            null);
    if (calleeAnnotation != null) {
      annotate(callee, calleeAnnotation);
    }
    callee.visitCode();
    callee.visitInsn(RETURN);
    callee.visitMaxs(0, 0);
    callee.visitEnd();

    MethodVisitor caller =
        cw.visitMethod(ACC_PUBLIC | ACC_STATIC, "caller", callerDesc, null, null);
    annotate(caller, callerAnnotation);
    caller.visitCode();
    caller.visitMethodInsn(INVOKESTATIC, "test/Probe", "callee", "()V", false);
    caller.visitInsn(RETURN);
    caller.visitMaxs(0, 0);
    caller.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  private static void annotate(MethodVisitor mv, String annotation) {
    AnnotationVisitor av = mv.visitAnnotation(annotation, true);
    if (ON_TIMER.equals(annotation)) {
      av.visit("value", 1000L);
    }
    av.visitEnd();
  }

  /** Collects the same-class static methods invoked from {@code methodName}. */
  private static Set<String> sameClassCalls(byte[] code, String methodName) {
    Set<String> callees = new HashSet<>();
    ClassReader cr = new ClassReader(code);
    String probeClass = cr.getClassName();
    cr.accept(
        new ClassVisitor(Opcodes.ASM9) {
          @Override
          public MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exceptions) {
            if (!name.equals(methodName)) {
              return null;
            }
            return new MethodVisitor(Opcodes.ASM9) {
              @Override
              public void visitMethodInsn(
                  int opcode, String owner, String callee, String calleeDesc, boolean itf) {
                if (opcode == INVOKESTATIC && owner.equals(probeClass)) {
                  callees.add(callee);
                }
              }
            };
          }
        },
        ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    return callees;
  }

  /** Counts the {@code BTraceRuntimeBridge.leave()} calls emitted in {@code methodName}. */
  private static int runtimeExitCalls(byte[] code, String methodName) {
    int[] count = {0};
    new ClassReader(code)
        .accept(
            new ClassVisitor(Opcodes.ASM9) {
              @Override
              public MethodVisitor visitMethod(
                  int access, String name, String desc, String sig, String[] exceptions) {
                if (!name.equals(methodName)) {
                  return null;
                }
                return new MethodVisitor(Opcodes.ASM9) {
                  @Override
                  public void visitMethodInsn(
                      int opcode, String owner, String callee, String calleeDesc, boolean itf) {
                    if (opcode == Opcodes.INVOKEINTERFACE
                        && owner.equals(Constants.BTRACERTBRIDGE_INTERNAL)
                        && callee.equals("leave")
                        && calleeDesc.equals("()V")) {
                      count[0]++;
                    }
                  }
                };
              }
            },
            ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    return count[0];
  }

  @Test
  void guardedHandlerCallingGuardedHandlerRuns() {
    byte[] bytes = probe(ON_TIMER, "()V", ON_EVENT);
    // a plain class goes through the probe factory, which splits the handlers
    BTraceProbe probe = new BTraceProbeFactory(new SharedSettings()).createProbe(bytes);
    assertDoesNotThrow(probe::checkVerified);
    // the pack built from the split probe passes the persisted-probe checks: entries call
    // unannotated bodies, so the pack-path HandlerCallVerifier sees no guarded-to-guarded call
    assertDoesNotThrow(
        () ->
            PersistedProbeVerifier.verify(
                BTraceProbePersisted.from(probe).getFullBytecode(), t -> false));
    // the split reduces the caller to a guarded entry that only invokes its own body, and the
    // handler-to-handler call inside the body is redirected to the callee's body: left on the
    // guarded entry it would return at once on the callee's re-entrancy guard and silently do
    // nothing
    byte[] dataHolder = probe.getDataHolderBytecode();
    Set<String> entryCalls = sameClassCalls(dataHolder, "caller");
    assertTrue(
        entryCalls.contains(Constants.HANDLER_BODY_PREFIX + "caller"),
        "entry should call its own body, got " + entryCalls);
    Set<String> bodyCalls = sameClassCalls(dataHolder, Constants.HANDLER_BODY_PREFIX + "caller");
    assertTrue(
        bodyCalls.contains(Constants.HANDLER_BODY_PREFIX + "callee"),
        "body should call the callee body, got " + bodyCalls);
    assertFalse(bodyCalls.contains("callee"), "body must not call the guarded entry: " + bodyCalls);
    // the entry owns the enter/leave pair: a leave left in the body would clear the re-entrancy
    // guard while the calling handler is still running
    assertEquals(1, runtimeExitCalls(dataHolder, "caller"), "entry must leave exactly once");
    assertEquals(
        0,
        runtimeExitCalls(dataHolder, Constants.HANDLER_BODY_PREFIX + "caller"),
        "body must not call leave()");
    assertEquals(
        0,
        runtimeExitCalls(dataHolder, Constants.HANDLER_BODY_PREFIX + "callee"),
        "callee body must not call leave()");
  }

  @Test
  void helperAndUnguardedCallersPass() {
    BTraceProbeFactory factory = new BTraceProbeFactory(new SharedSettings());
    // a private helper is not a handler: the call keeps pointing at it
    BTraceProbe helperProbe = factory.createProbe(probe(ON_TIMER, "()V", null));
    assertDoesNotThrow(helperProbe::checkVerified);
    Set<String> bodyCalls =
        sameClassCalls(
            helperProbe.getDataHolderBytecode(), Constants.HANDLER_BODY_PREFIX + "caller");
    assertTrue(bodyCalls.contains("callee"), "helper calls must stay untouched: " + bodyCalls);

    // @OnExit runs unguarded; its call to a guarded handler is redirected to the body too
    BTraceProbe onExitProbe = factory.createProbe(probe(ON_EXIT, "(I)V", ON_EVENT));
    assertDoesNotThrow(onExitProbe::checkVerified);
    Set<String> onExitCalls = sameClassCalls(onExitProbe.getDataHolderBytecode(), "caller");
    assertTrue(
        onExitCalls.contains(Constants.HANDLER_BODY_PREFIX + "callee"),
        "the unguarded caller should call the callee body, got " + onExitCalls);
    assertFalse(
        onExitCalls.contains("callee"),
        "the unguarded caller must not call the guarded entry: " + onExitCalls);
  }
}
