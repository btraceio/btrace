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

import static org.objectweb.asm.Opcodes.AALOAD;
import static org.objectweb.asm.Opcodes.AASTORE;
import static org.objectweb.asm.Opcodes.BALOAD;
import static org.objectweb.asm.Opcodes.BASTORE;
import static org.objectweb.asm.Opcodes.CALOAD;
import static org.objectweb.asm.Opcodes.CASTORE;
import static org.objectweb.asm.Opcodes.DALOAD;
import static org.objectweb.asm.Opcodes.DASTORE;
import static org.objectweb.asm.Opcodes.FALOAD;
import static org.objectweb.asm.Opcodes.FASTORE;
import static org.objectweb.asm.Opcodes.IALOAD;
import static org.objectweb.asm.Opcodes.IASTORE;
import static org.objectweb.asm.Opcodes.LALOAD;
import static org.objectweb.asm.Opcodes.LASTORE;
import static org.objectweb.asm.Opcodes.SALOAD;
import static org.objectweb.asm.Opcodes.SASTORE;

import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;

public class ArrayAccessInstrumentor extends MethodInstrumentor {

  public ArrayAccessInstrumentor(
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
  public void visitInsn(int opcode) {
    if (isArrayLoad(opcode)) {
      onBeforeArrayLoad(opcode);
      super.visitInsn(opcode);
      onAfterArrayLoad(opcode);
    } else if (isArrayStore(opcode)) {
      onBeforeArrayStore(opcode);
      super.visitInsn(opcode);
      onAfterArrayStore(opcode);
    } else {
      super.visitInsn(opcode);
    }
  }

  protected void onBeforeArrayLoad(int opcode) {}

  protected void onAfterArrayLoad(int opcode) {}

  protected void onBeforeArrayStore(int opcode) {}

  protected void onAfterArrayStore(int opcode) {}

  protected final boolean locationTypeMismatch(
      Location location, Type arrayType, Type elementType) {
    String t = location.getType();
    if (t.isEmpty()) {
      return false;
    }
    return !t.equals(arrayType.getClassName()) && !t.equals(elementType.getClassName());
  }

  private static boolean isArrayLoad(int opcode) {
    switch (opcode) {
      case IALOAD:
      case LALOAD:
      case FALOAD:
      case DALOAD:
      case AALOAD:
      case BALOAD:
      case CALOAD:
      case SALOAD:
        return true;
      default:
        return false;
    }
  }

  private static boolean isArrayStore(int opcode) {
    switch (opcode) {
      case IASTORE:
      case LASTORE:
      case FASTORE:
      case DASTORE:
      case AASTORE:
      case BASTORE:
      case CASTORE:
      case SASTORE:
        return true;
      default:
        return false;
    }
  }
}
