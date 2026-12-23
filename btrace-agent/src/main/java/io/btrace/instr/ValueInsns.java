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
import static org.objectweb.asm.Opcodes.ACONST_NULL;
import static org.objectweb.asm.Opcodes.ARETURN;
import static org.objectweb.asm.Opcodes.BALOAD;
import static org.objectweb.asm.Opcodes.BASTORE;
import static org.objectweb.asm.Opcodes.CALOAD;
import static org.objectweb.asm.Opcodes.CASTORE;
import static org.objectweb.asm.Opcodes.CHECKCAST;
import static org.objectweb.asm.Opcodes.DALOAD;
import static org.objectweb.asm.Opcodes.DASTORE;
import static org.objectweb.asm.Opcodes.DCONST_0;
import static org.objectweb.asm.Opcodes.DRETURN;
import static org.objectweb.asm.Opcodes.DUP;
import static org.objectweb.asm.Opcodes.DUP2;
import static org.objectweb.asm.Opcodes.FALOAD;
import static org.objectweb.asm.Opcodes.FASTORE;
import static org.objectweb.asm.Opcodes.FCONST_0;
import static org.objectweb.asm.Opcodes.FRETURN;
import static org.objectweb.asm.Opcodes.IALOAD;
import static org.objectweb.asm.Opcodes.IASTORE;
import static org.objectweb.asm.Opcodes.ICONST_0;
import static org.objectweb.asm.Opcodes.INVOKESTATIC;
import static org.objectweb.asm.Opcodes.INVOKEVIRTUAL;
import static org.objectweb.asm.Opcodes.IRETURN;
import static org.objectweb.asm.Opcodes.LALOAD;
import static org.objectweb.asm.Opcodes.LASTORE;
import static org.objectweb.asm.Opcodes.LCONST_0;
import static org.objectweb.asm.Opcodes.LRETURN;
import static org.objectweb.asm.Opcodes.RETURN;
import static org.objectweb.asm.Opcodes.SALOAD;
import static org.objectweb.asm.Opcodes.SASTORE;
import static org.objectweb.asm.Opcodes.T_BOOLEAN;
import static org.objectweb.asm.Opcodes.T_BYTE;
import static org.objectweb.asm.Opcodes.T_CHAR;
import static org.objectweb.asm.Opcodes.T_DOUBLE;
import static org.objectweb.asm.Opcodes.T_FLOAT;
import static org.objectweb.asm.Opcodes.T_INT;
import static org.objectweb.asm.Opcodes.T_LONG;
import static org.objectweb.asm.Opcodes.T_SHORT;

import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;

/** Static helpers emitting instructions that copy, box, unbox or default a single stack value. */
final class ValueInsns {
  private static final String NUMBER_INTERNAL = "java/lang/Number";
  private static final String BOOLEAN_INTERNAL = "java/lang/Boolean";
  private static final String CHARACTER_INTERNAL = "java/lang/Character";

  private ValueInsns() {}

  private static char firstChar(String desc) {
    return (desc == null || desc.isEmpty()) ? '\0' : desc.charAt(0);
  }

  static void dupValue(MethodVisitor mv, String desc) {
    switch (firstChar(desc)) {
      case 'L':
      case '[':
      case 'Z':
      case 'C':
      case 'B':
      case 'S':
      case 'I':
      case 'F':
        mv.visitInsn(DUP);
        break;
      case 'J':
      case 'D':
        mv.visitInsn(DUP2);
        break;
      default:
        throw new InstrumentationException("Can not duplicate value of type: " + desc);
    }
  }

  static void dupValue(MethodVisitor mv, Type type) {
    int size = type.getSize();
    if (size == 1) {
      mv.visitInsn(DUP);
    } else if (size == 2) {
      mv.visitInsn(DUP2);
    }
  }

  static void dupReturnValue(MethodVisitor mv, int returnOpcode) {
    switch (returnOpcode) {
      case IRETURN:
      case FRETURN:
      case ARETURN:
        mv.visitInsn(DUP);
        break;
      case LRETURN:
      case DRETURN:
        mv.visitInsn(DUP2);
        break;
      case RETURN:
        break;
      default:
        throw new IllegalArgumentException("Not a return opcode: " + returnOpcode);
    }
  }

  static void dupArrayValue(MethodVisitor mv, int arrayOpcode) {
    switch (arrayOpcode) {
      case IALOAD:
      case FALOAD:
      case AALOAD:
      case BALOAD:
      case CALOAD:
      case SALOAD:
      case IASTORE:
      case FASTORE:
      case AASTORE:
      case BASTORE:
      case CASTORE:
      case SASTORE:
        mv.visitInsn(DUP);
        break;
      case LALOAD:
      case DALOAD:
      case LASTORE:
      case DASTORE:
        mv.visitInsn(DUP2);
        break;
      default:
        break;
    }
  }

  static void box(MethodVisitor mv, String desc) {
    char c = firstChar(desc);
    String wrapper;
    switch (c) {
      case 'Z':
        wrapper = BOOLEAN_INTERNAL;
        break;
      case 'C':
        wrapper = CHARACTER_INTERNAL;
        break;
      case 'B':
        wrapper = "java/lang/Byte";
        break;
      case 'S':
        wrapper = "java/lang/Short";
        break;
      case 'I':
        wrapper = "java/lang/Integer";
        break;
      case 'J':
        wrapper = "java/lang/Long";
        break;
      case 'F':
        wrapper = "java/lang/Float";
        break;
      case 'D':
        wrapper = "java/lang/Double";
        break;
      default:
        return;
    }
    mv.visitMethodInsn(INVOKESTATIC, wrapper, "valueOf", "(" + c + ")L" + wrapper + ";", false);
  }

  static void unbox(MethodVisitor mv, String desc) {
    switch (firstChar(desc)) {
      case 'L':
      case '[':
        mv.visitTypeInsn(CHECKCAST, Type.getType(desc).getInternalName());
        break;
      case 'Z':
        mv.visitTypeInsn(CHECKCAST, BOOLEAN_INTERNAL);
        mv.visitMethodInsn(INVOKEVIRTUAL, BOOLEAN_INTERNAL, "booleanValue", "()Z", false);
        break;
      case 'C':
        mv.visitTypeInsn(CHECKCAST, CHARACTER_INTERNAL);
        mv.visitMethodInsn(INVOKEVIRTUAL, CHARACTER_INTERNAL, "charValue", "()C", false);
        break;
      case 'B':
        unboxNumber(mv, "byteValue", "()B");
        break;
      case 'S':
        unboxNumber(mv, "shortValue", "()S");
        break;
      case 'I':
        unboxNumber(mv, "intValue", "()I");
        break;
      case 'J':
        unboxNumber(mv, "longValue", "()J");
        break;
      case 'F':
        unboxNumber(mv, "floatValue", "()F");
        break;
      case 'D':
        unboxNumber(mv, "doubleValue", "()D");
        break;
      default:
        break;
    }
  }

  private static void unboxNumber(MethodVisitor mv, String name, String methodDesc) {
    mv.visitTypeInsn(CHECKCAST, NUMBER_INTERNAL);
    mv.visitMethodInsn(INVOKEVIRTUAL, NUMBER_INTERNAL, name, methodDesc, false);
  }

  static void defaultValue(MethodVisitor mv, String desc) {
    switch (firstChar(desc)) {
      case 'L':
      case '[':
        mv.visitInsn(ACONST_NULL);
        break;
      case 'Z':
      case 'C':
      case 'B':
      case 'S':
      case 'I':
        mv.visitInsn(ICONST_0);
        break;
      case 'J':
        mv.visitInsn(LCONST_0);
        break;
      case 'F':
        mv.visitInsn(FCONST_0);
        break;
      case 'D':
        mv.visitInsn(DCONST_0);
        break;
      default:
        break;
    }
  }

  static String arrayDescriptorFor(int typeCode) {
    switch (typeCode) {
      case T_BOOLEAN:
        return "[Z";
      case T_CHAR:
        return "[C";
      case T_FLOAT:
        return "[F";
      case T_DOUBLE:
        return "[D";
      case T_BYTE:
        return "[B";
      case T_SHORT:
        return "[S";
      case T_INT:
        return "[I";
      case T_LONG:
        return "[J";
      default:
        throw new IllegalArgumentException("Unknown NEWARRAY type code: " + typeCode);
    }
  }
}
