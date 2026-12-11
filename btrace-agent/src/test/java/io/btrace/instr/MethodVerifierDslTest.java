/*
 * Copyright (c) 2008, 2024, Jaroslav Bachorik <j.bachorik@btrace.io>.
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.SharedSettings;
import io.btrace.core.VerifierException;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public class MethodVerifierDslTest {

  private static final String BOOTSTRAP_OWNER = "io/btrace/runtime/BTraceBootstrap";
  private static final String INDY_DISPATCHER = "io/btrace/runtime/IndyDispatcher";
  private static final String BOOTSTRAP_DESC =
      "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;"
          + "Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;";

  private void verifyProbeBytes(byte[] bytes) {
    BTraceProbeFactory factory = new BTraceProbeFactory(SharedSettings.GLOBAL);
    BTraceProbe probe = factory.createProbe(bytes, null);
    probe.checkVerified();
  }

  private byte[] probeWithIndy(String bootstrapOwner) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, "TestProbe", null, "java/lang/Object", null);
    cw.visitAnnotation("Lio/btrace/core/annotations/BTrace;", true).visitEnd();
    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "probe", "()V", null, null);
    AnnotationVisitor av = mv.visitAnnotation("Lio/btrace/core/annotations/OnMethod;", true);
    av.visit("clazz", "java.lang.String");
    av.visitEnd();
    mv.visitCode();
    Handle bsm =
        new Handle(Opcodes.H_INVOKESTATIC, bootstrapOwner, "bootstrap", BOOTSTRAP_DESC, false);
    mv.visitInvokeDynamicInsn("println", "()V", bsm);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(1, 0);
    mv.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  @Test
  void indyWithBTraceBootstrap_passesVerifier() {
    assertDoesNotThrow(() -> verifyProbeBytes(probeWithIndy(BOOTSTRAP_OWNER)));
  }

  @Test
  void indyWithIndyDispatcher_passesVerifier() {
    assertDoesNotThrow(() -> verifyProbeBytes(probeWithIndy(INDY_DISPATCHER)));
  }

  @Test
  void indyWithUnknownBootstrap_failsVerifier() {
    assertThrows(
        VerifierException.class, () -> verifyProbeBytes(probeWithIndy("com/evil/Bootstrap")));
  }

  @Test
  void directRecursionFailsVerifier() {
    assertRecursionFails(probeWithHandlerCall("TestProbe", "handler"));
  }

  @Test
  void mutualRecursionFailsVerifier() {
    ClassWriter cw = newProbeWriter();
    MethodVisitor handler = handler(cw, "handler");
    handler.visitMethodInsn(Opcodes.INVOKESTATIC, "TestProbe", "helper", "()V", false);
    handler.visitInsn(Opcodes.RETURN);
    handler.visitMaxs(0, 0);
    handler.visitEnd();
    MethodVisitor helper = cw.visitMethod(Opcodes.ACC_STATIC, "helper", "()V", null, null);
    helper.visitCode();
    helper.visitMethodInsn(Opcodes.INVOKESTATIC, "TestProbe", "handler", "()V", false);
    helper.visitInsn(Opcodes.RETURN);
    helper.visitMaxs(0, 0);
    helper.visitEnd();
    cw.visitEnd();

    assertRecursionFails(cw.toByteArray());
  }

  @Test
  void acyclicSameClassHelperPassesVerifier() {
    ClassWriter cw = newProbeWriter();
    MethodVisitor handler = handler(cw, "handler");
    handler.visitMethodInsn(Opcodes.INVOKESTATIC, "TestProbe", "helper", "()V", false);
    handler.visitInsn(Opcodes.RETURN);
    handler.visitMaxs(0, 0);
    handler.visitEnd();
    MethodVisitor helper = cw.visitMethod(Opcodes.ACC_STATIC, "helper", "()V", null, null);
    helper.visitCode();
    helper.visitInsn(Opcodes.RETURN);
    helper.visitMaxs(0, 0);
    helper.visitEnd();
    cw.visitEnd();

    assertDoesNotThrow(() -> verifyProbeBytes(cw.toByteArray()));
  }

  @Test
  void sameNamedExternalStaticCallDoesNotCreateLocalCycle() {
    VerifierException exception =
        assertThrows(
            VerifierException.class,
            () -> verifyProbeBytes(probeWithHandlerCall("io/btrace/External", "handler")));
    assertFalse(exception.getMessage().contains("endless loop"));
  }

  @Test
  void persistedRecursiveProbeRetainsVerificationFailure() throws Exception {
    boolean trusted = SharedSettings.GLOBAL.isTrusted();
    try {
      SharedSettings.GLOBAL.setTrusted(true);
      BTraceProbeFactory trustedFactory = new BTraceProbeFactory(SharedSettings.GLOBAL);
      BTraceProbeNode recursiveProbe =
          (BTraceProbeNode)
              trustedFactory.createProbe(probeWithHandlerCall("TestProbe", "handler"));
      BTraceProbePersisted persisted = BTraceProbePersisted.from(recursiveProbe);
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      persisted.write(new DataOutputStream(bytes));

      SharedSettings.GLOBAL.setTrusted(false);
      BTraceProbe restored =
          new BTraceProbeFactory(SharedSettings.GLOBAL).createProbe(bytes.toByteArray());
      assertFalse(restored.isVerified());
      assertRecursionFails(restored);
    } finally {
      SharedSettings.GLOBAL.setTrusted(trusted);
    }
  }

  @Test
  void persistedHandlerCallProbeKeepsBodyRedirect() throws Exception {
    BTraceProbeNode probe =
        (BTraceProbeNode)
            new BTraceProbeFactory(SharedSettings.GLOBAL)
                .createProbe(handlerCallingHandler("TestProbe"));
    assertDoesNotThrow(probe::checkVerified);
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    BTraceProbePersisted.from(probe).write(new DataOutputStream(bytes));

    BTraceProbe restored =
        new BTraceProbeFactory(SharedSettings.GLOBAL).createProbe(bytes.toByteArray());
    // the pack verifier accepts the split bytecode, body methods included
    assertDoesNotThrow(restored::checkVerified);
    // and the pack round trip keeps the split: the caller entry invokes only its own body, and
    // the handler-to-handler call inside the body targets the callee's body
    Set<String> entryCalls =
        sameClassCalls(restored.getDataHolderBytecode(), "caller");
    assertTrue(
        entryCalls.contains(Constants.HANDLER_BODY_PREFIX + "caller"),
        "entry should call its own body, got " + entryCalls);
    Set<String> bodyCalls =
        sameClassCalls(restored.getDataHolderBytecode(), Constants.HANDLER_BODY_PREFIX + "caller");
    assertTrue(
        bodyCalls.contains(Constants.HANDLER_BODY_PREFIX + "callee"),
        "body should call the callee body, got " + bodyCalls);
    assertFalse(bodyCalls.contains("callee"), "body must not call the guarded entry: " + bodyCalls);
  }

  @Test
  void lowMemoryHandlerSignatures() {
    assertDoesNotThrow(() -> verifyProbeBytes(probeWithLowMemoryHandler("()V")));
    assertDoesNotThrow(
        () -> verifyProbeBytes(probeWithLowMemoryHandler("(Ljava/lang/management/MemoryUsage;)V")));
    assertLowMemorySignatureRejected(() -> verifyProbeBytes(probeWithLowMemoryHandler(STRING_ARG)));
    assertLowMemorySignatureRejected(
        () ->
            verifyProbeBytes(probeWithLowMemoryHandler("(Ljava/lang/management/MemoryUsage;I)V")));
  }

  @Test
  void persistedLowMemoryHandlerWithWrongSignatureFailsVerification() throws Exception {
    boolean trusted = SharedSettings.GLOBAL.isTrusted();
    try {
      // A trusted probe skips MethodVerifier, so the bad handler survives into the persisted form.
      SharedSettings.GLOBAL.setTrusted(true);
      BTraceProbeNode probe =
          (BTraceProbeNode)
              new BTraceProbeFactory(SharedSettings.GLOBAL)
                  .createProbe(probeWithLowMemoryHandler(STRING_ARG, true));
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      BTraceProbePersisted.from(probe).write(new DataOutputStream(bytes));

      SharedSettings.GLOBAL.setTrusted(false);
      BTraceProbe restored =
          new BTraceProbeFactory(SharedSettings.GLOBAL).createProbe(bytes.toByteArray());
      // Restored untrusted, the probe's own request for trusted mode is refused first
      VerifierException refused = assertThrows(VerifierException.class, restored::checkVerified);
      assertTrue(refused.getMessage().contains("Trusted mode"), refused.getMessage());
    } finally {
      SharedSettings.GLOBAL.setTrusted(trusted);
    }
    // The pack verifier itself checks handler signatures, whatever produced the pack
    assertLowMemorySignatureRejected(
        () -> PersistedProbeVerifier.verify(probeWithLowMemoryHandler(STRING_ARG), t -> false));
  }

  private static final String STRING_ARG = "(Ljava/lang/String;)V";

  private static void assertLowMemorySignatureRejected(Runnable verification) {
    VerifierException exception = assertThrows(VerifierException.class, verification::run);
    assertTrue(
        exception.getMessage().contains("@OnLowMemory"),
        "unexpected verifier message: " + exception.getMessage());
  }

  private static byte[] probeWithLowMemoryHandler(String desc) {
    return probeWithLowMemoryHandler(desc, false);
  }

  private static byte[] probeWithLowMemoryHandler(String desc, boolean trusted) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, "TestProbe", null, "java/lang/Object", null);
    AnnotationVisitor btrace = cw.visitAnnotation("Lio/btrace/core/annotations/BTrace;", true);
    if (trusted) {
      btrace.visit("trusted", Boolean.TRUE);
    }
    btrace.visitEnd();
    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "onLowMemory", desc, null, null);
    AnnotationVisitor av = mv.visitAnnotation("Lio/btrace/core/annotations/OnLowMemory;", true);
    av.visit("pool", "Metaspace");
    av.visit("threshold", 1048576L);
    av.visitEnd();
    mv.visitCode();
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  private void assertRecursionFails(byte[] bytes) {
    assertRecursionFails(() -> verifyProbeBytes(bytes));
  }

  private static void assertRecursionFails(BTraceProbe probe) {
    assertRecursionFails(probe::checkVerified);
  }

  private static void assertRecursionFails(Runnable verification) {
    VerifierException exception = assertThrows(VerifierException.class, verification::run);
    assertTrue(exception.getMessage().contains("endless loop"));
  }

  private static ClassWriter newProbeWriter() {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, "TestProbe", null, "java/lang/Object", null);
    cw.visitAnnotation("Lio/btrace/core/annotations/BTrace;", true).visitEnd();
    return cw;
  }

  private static MethodVisitor handler(ClassWriter cw, String name) {
    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, name, "()V", null, null);
    AnnotationVisitor av = mv.visitAnnotation("Lio/btrace/core/annotations/OnMethod;", true);
    av.visit("clazz", "java.lang.String");
    av.visitEnd();
    mv.visitCode();
    return mv;
  }

  private static byte[] probeWithHandlerCall(String owner, String name) {
    ClassWriter cw = newProbeWriter();
    MethodVisitor handler = handler(cw, "handler");
    handler.visitMethodInsn(Opcodes.INVOKESTATIC, owner, name, "()V", false);
    handler.visitInsn(Opcodes.RETURN);
    handler.visitMaxs(0, 0);
    handler.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  /** A probe whose {@code caller} handler calls the {@code callee} handler. */
  private static byte[] handlerCallingHandler(String owner) {
    ClassWriter cw = newProbeWriter();
    MethodVisitor caller = handler(cw, "caller");
    caller.visitMethodInsn(Opcodes.INVOKESTATIC, owner, "callee", "()V", false);
    caller.visitInsn(Opcodes.RETURN);
    caller.visitMaxs(0, 0);
    caller.visitEnd();
    MethodVisitor callee = handler(cw, "callee");
    callee.visitInsn(Opcodes.RETURN);
    callee.visitMaxs(0, 0);
    callee.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  /** Collects the same-class static methods invoked from {@code methodName}. */
  private static Set<String> sameClassCalls(byte[] code, String methodName) {
    Set<String> callees = new HashSet<>();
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
                    if (opcode == Opcodes.INVOKESTATIC && owner.equals("TestProbe")) {
                      callees.add(callee);
                    }
                  }
                };
              }
            },
            ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    return callees;
  }
}
