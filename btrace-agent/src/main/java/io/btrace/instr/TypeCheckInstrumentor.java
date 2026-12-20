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

import static org.objectweb.asm.Opcodes.CHECKCAST;
import static org.objectweb.asm.Opcodes.INSTANCEOF;

import org.objectweb.asm.MethodVisitor;

/**
 * Method visitor that lets subclasses emit code immediately before and after each type check
 * instruction ({@code instanceof} and {@code checkcast}) in the instrumented method.
 */
public class TypeCheckInstrumentor extends MethodInstrumentor {

  public TypeCheckInstrumentor(
      ClassLoader cl,
      MethodVisitor mv,
      MethodInstrumentorHelper mHelper,
      String parentClz,
      String superClz,
      int access,
      String name,
      String desc) {
    super(cl, mv, mHelper, parentClz, superClz, access, name, desc);
  }

  @Override
  public void visitTypeInsn(int opcode, String desc) {
    if (opcode == CHECKCAST || opcode == INSTANCEOF) {
      onBeforeTypeCheck(opcode, desc);
      super.visitTypeInsn(opcode, desc);
      onAfterTypeCheck(opcode, desc);
    } else {
      super.visitTypeInsn(opcode, desc);
    }
  }

  protected void onBeforeTypeCheck(int opcode, String desc) {
    asm.println("before type check for " + desc);
  }

  protected void onAfterTypeCheck(int opcode, String desc) {
    asm.println("after type check for " + desc);
  }
}
