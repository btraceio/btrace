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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * @author Jaroslav Bachorik
 */
public class StackTrackingMethodVisitorTest extends InstrumentorTestBase {
  private ClassReader reader;

  @BeforeAll
  public static void setUpClass() {}

  @AfterAll
  public static void tearDownClass() {}

  @BeforeEach
  public void setUp() throws IOException {
    byte[] data = loadTargetClass("StackTrackerTest");
    System.err.println(asmify(data));
    reader = new ClassReader(data);
  }

  @AfterEach
  @Override
  public void tearDown() {}

  @Test
  public void sanityTrackerTest() throws Exception {
    // just make sure that a sufficiently complex methods won't cause
    // any problems for tracking the stack
    reader.accept(
        new ClassVisitor(Opcodes.ASM9) {
          private String clzName;

          @Override
          public void visit(
              int i, int i1, String className, String string1, String string2, String[] strings) {
            this.clzName = className;
            super.visit(i, i1, className, string1, string2, strings);
          }

          @Override
          public MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exceptions) {
            MethodVisitor mv = super.visitMethod(access, name, desc, sig, exceptions);
            return new StackTrackingMethodVisitor(
                mv, clzName, desc, ((access & Opcodes.ACC_STATIC) == Opcodes.ACC_STATIC));
          }
        },
        ClassReader.EXPAND_FRAMES);
  }

  @Test
  public void maxLocalsSurviveABranchJoin() {
    // static void m(Object a) { Object b = a; String.valueOf(a, b == null); } in effect: b is
    // stored in slot 1 before a branch taken with a value still on the operand stack, and nothing
    // touches slot 1 after the join. The join must not forget slot 1.
    int[] reported = new int[1];
    MethodVisitor sink =
        new MethodVisitor(Opcodes.ASM9) {
          @Override
          public void visitMaxs(int maxStack, int maxLocals) {
            reported[0] = maxLocals;
          }
        };
    StackTrackingMethodVisitor mv =
        new StackTrackingMethodVisitor(sink, "Fixture", "(Ljava/lang/Object;)V", true);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitVarInsn(Opcodes.ASTORE, 1);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    Label nonNull = new Label();
    Label done = new Label();
    mv.visitJumpInsn(Opcodes.IFNONNULL, nonNull);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitJumpInsn(Opcodes.GOTO, done);
    mv.visitLabel(nonNull);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitLabel(done);
    mv.visitInsn(Opcodes.POP);
    mv.visitInsn(Opcodes.POP);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
    assertEquals(2, reported[0]);
  }
}
