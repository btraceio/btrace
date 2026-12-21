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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.objectweb.asm.Opcodes.AASTORE;
import static org.objectweb.asm.Opcodes.ACC_PRIVATE;
import static org.objectweb.asm.Opcodes.ACC_PUBLIC;
import static org.objectweb.asm.Opcodes.ACC_STATIC;
import static org.objectweb.asm.Opcodes.ACONST_NULL;
import static org.objectweb.asm.Opcodes.ANEWARRAY;
import static org.objectweb.asm.Opcodes.ATHROW;
import static org.objectweb.asm.Opcodes.CHECKCAST;
import static org.objectweb.asm.Opcodes.DUP;
import static org.objectweb.asm.Opcodes.GOTO;
import static org.objectweb.asm.Opcodes.IASTORE;
import static org.objectweb.asm.Opcodes.ICONST_0;
import static org.objectweb.asm.Opcodes.ICONST_1;
import static org.objectweb.asm.Opcodes.IFEQ;
import static org.objectweb.asm.Opcodes.ILOAD;
import static org.objectweb.asm.Opcodes.INVOKEINTERFACE;
import static org.objectweb.asm.Opcodes.INVOKESPECIAL;
import static org.objectweb.asm.Opcodes.INVOKESTATIC;
import static org.objectweb.asm.Opcodes.INVOKEVIRTUAL;
import static org.objectweb.asm.Opcodes.IRETURN;
import static org.objectweb.asm.Opcodes.ISTORE;
import static org.objectweb.asm.Opcodes.MONITORENTER;
import static org.objectweb.asm.Opcodes.NEW;
import static org.objectweb.asm.Opcodes.NEWARRAY;
import static org.objectweb.asm.Opcodes.POP;
import static org.objectweb.asm.Opcodes.PUTFIELD;
import static org.objectweb.asm.Opcodes.PUTSTATIC;
import static org.objectweb.asm.Opcodes.RETURN;
import static org.objectweb.asm.Opcodes.T_INT;
import static org.objectweb.asm.Opcodes.V1_8;

import io.btrace.core.Messages;
import io.btrace.core.SharedSettings;
import io.btrace.core.VerifierException;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;

/**
 * Pins down, rule by rule, what the two bytecode verifiers accept and refuse: {@code
 * MethodVerifier}, run when the agent loads a compiled probe class, and {@code
 * PersistedProbeVerifier}, run on a probe read back from a pack. Written against the original
 * classes before their clean-room rewrite (internal/cleanroom/verifiers), and passed there first.
 */
class VerifierRulesCharacterizationTest {
  private static final String PROBE = "test/Probe";
  private static final String ON_TIMER = "Lio/btrace/core/annotations/OnTimer;";

  /** Outcome of one verifier: null when accepted, else the message key it refused with. */
  private static void expect(String key, String message) {
    if (key == null) {
      assertEquals(null, message, "expected the probe to be accepted");
    } else {
      assertTrue(message != null, "expected refusal with " + key + ", was accepted");
      assertTrue(
          message.startsWith(Messages.get(key)),
          "expected refusal with " + key + " (" + Messages.get(key) + "), was: " + message);
    }
  }

  private static void check(String classKey, String packKey, byte[] probe) {
    expect(classKey, classVerifier(probe));
    expect(packKey, packVerifier(probe));
  }

  private static String classVerifier(byte[] bytes) {
    try {
      BTraceProbe probe = new BTraceProbeFactory(SharedSettings.GLOBAL).createProbe(bytes, null);
      probe.checkVerified();
      return null;
    } catch (VerifierException e) {
      return e.getMessage();
    }
  }

  private static String packVerifier(byte[] bytes) {
    try {
      PersistedProbeVerifier.verify(bytes, t -> t.equals("test/Service"));
      return null;
    } catch (VerifierException e) {
      return e.getMessage();
    }
  }

  /** A public probe class with a static int field, a static helper and one timer handler. */
  private static byte[] probe(int handlerAccess, String handlerDesc, Consumer<MethodVisitor> body) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
    cw.visit(V1_8, ACC_PUBLIC, PROBE, null, "java/lang/Object", null);
    cw.visitAnnotation(Constants.BTRACE_DESC, true).visitEnd();
    cw.visitField(ACC_PUBLIC | ACC_STATIC, "count", "I", null, null).visitEnd();

    MethodVisitor helper = cw.visitMethod(ACC_PUBLIC | ACC_STATIC, "helper", "()V", null, null);
    helper.visitCode();
    helper.visitInsn(RETURN);
    helper.visitMaxs(0, 0);
    helper.visitEnd();

    MethodVisitor mv = cw.visitMethod(handlerAccess, "tick", handlerDesc, null, null);
    AnnotationVisitor timer = mv.visitAnnotation(ON_TIMER, true);
    timer.visit("value", 1000L);
    timer.visitEnd();
    mv.visitCode();
    body.accept(mv);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  private static byte[] probe(Consumer<MethodVisitor> body) {
    return probe(
        ACC_PUBLIC | ACC_STATIC,
        "()V",
        mv -> {
          body.accept(mv);
          mv.visitInsn(RETURN);
        });
  }

  @Test
  void emptyHandlerIsAccepted() {
    check(null, null, probe(mv -> {}));
  }

  @Test
  void writingAnInstanceFieldIsRefused() {
    check(
        "no.assignment",
        "no.assignment",
        probe(
            mv -> {
              mv.visitInsn(ACONST_NULL);
              mv.visitInsn(ICONST_0);
              mv.visitFieldInsn(PUTFIELD, "other/Target", "f", "I");
            }));
  }

  @Test
  void writingAStaticFieldOfAnotherClassIsRefused() {
    check(
        "no.assignment",
        "no.assignment",
        probe(
            mv -> {
              mv.visitInsn(ICONST_0);
              mv.visitFieldInsn(PUTSTATIC, "other/Target", "f", "I");
            }));
  }

  @Test
  void writingAStaticFieldOfTheProbeIsAccepted() {
    check(
        null,
        null,
        probe(
            mv -> {
              mv.visitInsn(ICONST_1);
              mv.visitFieldInsn(PUTSTATIC, PROBE, "count", "I");
            }));
  }

  @Test
  void storingIntoAnArrayIsRefused() {
    check(
        "no.assignment",
        "no.assignment",
        probe(
            mv -> {
              mv.visitInsn(ACONST_NULL);
              mv.visitTypeInsn(CHECKCAST, "[I");
              mv.visitInsn(ICONST_0);
              mv.visitInsn(ICONST_0);
              mv.visitInsn(IASTORE);
            }));
  }

  @Test
  void storingIntoAReferenceArrayIsRefused() {
    check(
        "no.assignment",
        "no.assignment",
        probe(
            mv -> {
              mv.visitInsn(ACONST_NULL);
              mv.visitTypeInsn(CHECKCAST, "[Ljava/lang/Object;");
              mv.visitInsn(ICONST_0);
              mv.visitInsn(ACONST_NULL);
              mv.visitInsn(AASTORE);
            }));
  }

  @Test
  void throwingIsRefused() {
    check(
        "no.throw",
        "no.throw",
        probe(
            ACC_PUBLIC | ACC_STATIC,
            "()V",
            mv -> {
              mv.visitInsn(ACONST_NULL);
              mv.visitInsn(ATHROW);
            }));
  }

  @Test
  void synchronizedBlockIsRefused() {
    check(
        "no.synchronized.blocks",
        "no.synchronized.blocks",
        probe(
            mv -> {
              mv.visitLdcInsn("lock");
              mv.visitInsn(MONITORENTER);
            }));
  }

  @Test
  void primitiveArrayCreationIsRefused() {
    check(
        "no.array.creation",
        "no.array.creation",
        probe(
            mv -> {
              mv.visitInsn(ICONST_1);
              mv.visitIntInsn(NEWARRAY, T_INT);
              mv.visitInsn(POP);
            }));
  }

  @Test
  void referenceArrayCreationIsRefused() {
    check(
        "no.array.creation",
        "no.array.creation",
        probe(
            mv -> {
              mv.visitInsn(ICONST_1);
              mv.visitTypeInsn(ANEWARRAY, "java/lang/String");
              mv.visitInsn(POP);
            }));
  }

  @Test
  void multiDimensionalArrayCreationIsRefused() {
    check(
        "no.array.creation",
        "no.array.creation",
        probe(
            mv -> {
              mv.visitInsn(ICONST_1);
              mv.visitInsn(ICONST_1);
              mv.visitMultiANewArrayInsn("[[I", 2);
              mv.visitInsn(POP);
            }));
  }

  @Test
  void objectCreationIsRefused() {
    check(
        "no.new.object",
        "no.new.object",
        probe(
            mv -> {
              mv.visitTypeInsn(NEW, "java/lang/Object");
              mv.visitInsn(DUP);
              mv.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
              mv.visitInsn(POP);
            }));
  }

  @Test
  void stringConcatenationThroughStringBuilderIsAccepted() {
    check(
        null,
        null,
        probe(
            mv -> {
              mv.visitTypeInsn(NEW, "java/lang/StringBuilder");
              mv.visitInsn(DUP);
              mv.visitMethodInsn(INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false);
              mv.visitLdcInsn("a");
              mv.visitMethodInsn(
                  INVOKEVIRTUAL,
                  "java/lang/StringBuilder",
                  "append",
                  "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
                  false);
              mv.visitMethodInsn(
                  INVOKEVIRTUAL,
                  "java/lang/StringBuilder",
                  "toString",
                  "()Ljava/lang/String;",
                  false);
              mv.visitInsn(POP);
            }));
  }

  @Test
  void backwardJumpIsRefused() {
    check(
        "no.loops",
        "no.loops",
        probe(
            mv -> {
              mv.visitInsn(ICONST_0);
              mv.visitVarInsn(ISTORE, 0);
              Label top = new Label();
              mv.visitLabel(top);
              mv.visitVarInsn(ILOAD, 0);
              Label exit = new Label();
              mv.visitJumpInsn(IFEQ, exit);
              mv.visitJumpInsn(GOTO, top);
              mv.visitLabel(exit);
            }));
  }

  @Test
  void forwardJumpIsAccepted() {
    check(
        null,
        null,
        probe(
            mv -> {
              mv.visitInsn(ICONST_0);
              mv.visitVarInsn(ISTORE, 0);
              mv.visitVarInsn(ILOAD, 0);
              Label exit = new Label();
              mv.visitJumpInsn(IFEQ, exit);
              mv.visitInsn(ICONST_1);
              mv.visitFieldInsn(PUTSTATIC, PROBE, "count", "I");
              mv.visitLabel(exit);
            }));
  }

  @Test
  void tryCatchIsRefusedOnlyByTheClassVerifier() {
    check(
        "no.catch",
        null,
        probe(
            mv -> {
              Label start = new Label();
              Label end = new Label();
              Label handler = new Label();
              Label done = new Label();
              mv.visitTryCatchBlock(start, end, handler, "java/lang/Exception");
              mv.visitLabel(start);
              mv.visitMethodInsn(INVOKESTATIC, PROBE, "helper", "()V", false);
              mv.visitLabel(end);
              mv.visitJumpInsn(GOTO, done);
              mv.visitLabel(handler);
              mv.visitInsn(POP);
              mv.visitLabel(done);
            }));
  }

  @Test
  void callingAMethodOfAnArbitraryObjectIsRefused() {
    check(
        "no.method.calls",
        "no.method.calls",
        probe(
            mv -> {
              mv.visitLdcInsn("x");
              mv.visitMethodInsn(INVOKEVIRTUAL, "java/lang/String", "length", "()I", false);
              mv.visitInsn(POP);
            }));
  }

  @Test
  void unboxingIsAccepted() {
    check(
        null,
        null,
        probe(
            mv -> {
              mv.visitInsn(ACONST_NULL);
              mv.visitTypeInsn(CHECKCAST, "java/lang/Integer");
              mv.visitMethodInsn(INVOKEVIRTUAL, "java/lang/Integer", "intValue", "()I", false);
              mv.visitInsn(POP);
            }));
  }

  @Test
  void otherMethodsOfAWrapperAreRefused() {
    check(
        "no.method.calls",
        "no.method.calls",
        probe(
            mv -> {
              mv.visitInsn(ACONST_NULL);
              mv.visitTypeInsn(CHECKCAST, "java/lang/Integer");
              mv.visitMethodInsn(
                  INVOKEVIRTUAL, "java/lang/Integer", "toString", "()Ljava/lang/String;", false);
              mv.visitInsn(POP);
            }));
  }

  @Test
  void boxingIsAccepted() {
    check(
        null,
        null,
        probe(
            mv -> {
              mv.visitInsn(ICONST_1);
              mv.visitMethodInsn(
                  INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false);
              mv.visitInsn(POP);
            }));
  }

  @Test
  void otherStaticMethodsOfTheJdkAreRefused() {
    check(
        "no.method.calls",
        "no.method.calls",
        probe(
            mv -> {
              mv.visitInsn(ICONST_1);
              mv.visitMethodInsn(INVOKESTATIC, "java/lang/Math", "abs", "(I)I", false);
              mv.visitInsn(POP);
            }));
  }

  @Test
  void staticHelpersOfTheProbeAreAccepted() {
    check(null, null, probe(mv -> mv.visitMethodInsn(INVOKESTATIC, PROBE, "helper", "()V", false)));
  }

  @Test
  void theCoreDslIsAccepted() {
    check(
        null,
        null,
        probe(
            mv -> {
              mv.visitLdcInsn("x");
              mv.visitMethodInsn(
                  INVOKESTATIC, "io/btrace/BTrace", "println", "(Ljava/lang/Object;)V", false);
            }));
  }

  @Test
  void otherBTraceStaticsAreAcceptedOnlyInAPack() {
    check(
        "no.method.calls",
        null,
        probe(
            mv ->
                mv.visitMethodInsn(
                    INVOKESTATIC, "io/btrace/runtime/Something", "run", "()V", false)));
  }

  @Test
  void interfaceCallsOnNonServiceTypesAreRefused() {
    check(
        "no.method.calls",
        "no.method.calls",
        probe(
            mv -> {
              mv.visitInsn(ACONST_NULL);
              mv.visitTypeInsn(CHECKCAST, "java/util/List");
              mv.visitMethodInsn(INVOKEINTERFACE, "java/util/List", "size", "()I", true);
              mv.visitInsn(POP);
            }));
  }

  @Test
  void threadLocalCallsAreAcceptedOnlyInAPack() {
    check(
        "no.method.calls",
        null,
        probe(
            mv -> {
              mv.visitInsn(ACONST_NULL);
              mv.visitTypeInsn(CHECKCAST, "java/lang/ThreadLocal");
              mv.visitMethodInsn(
                  INVOKEVIRTUAL, "java/lang/ThreadLocal", "get", "()Ljava/lang/Object;", false);
              mv.visitInsn(POP);
            }));
  }

  @Test
  void aClassLiteralBeforeACallIsRefusedOnlyByTheClassVerifier() {
    check(
        "no.class.literals",
        null,
        probe(
            mv -> {
              mv.visitLdcInsn(Type.getType("Ljava/lang/String;"));
              mv.visitInsn(POP);
              mv.visitMethodInsn(INVOKESTATIC, PROBE, "helper", "()V", false);
            }));
  }

  @Test
  void aNonPublicHandlerIsRefusedOnlyByTheClassVerifier() {
    check(
        "method.should.be.public",
        null,
        probe(ACC_PRIVATE | ACC_STATIC, "()V", mv -> mv.visitInsn(RETURN)));
  }

  @Test
  void aHandlerReturningAValueIsRefusedOnlyByTheClassVerifier() {
    check(
        "return.type.should.be.void",
        null,
        probe(
            ACC_PUBLIC | ACC_STATIC,
            "()I",
            mv -> {
              mv.visitInsn(ICONST_0);
              mv.visitInsn(IRETURN);
            }));
  }
}
