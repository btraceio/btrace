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

import static io.btrace.instr.Constants.BTRACE_LEVEL_FLD;
import static io.btrace.instr.Constants.INT_DESC;
import static org.objectweb.asm.Opcodes.ACONST_NULL;
import static org.objectweb.asm.Opcodes.ANEWARRAY;
import static org.objectweb.asm.Opcodes.BIPUSH;
import static org.objectweb.asm.Opcodes.DSUB;
import static org.objectweb.asm.Opcodes.DUP;
import static org.objectweb.asm.Opcodes.DUP2;
import static org.objectweb.asm.Opcodes.DUP2_X1;
import static org.objectweb.asm.Opcodes.DUP2_X2;
import static org.objectweb.asm.Opcodes.DUP_X1;
import static org.objectweb.asm.Opcodes.DUP_X2;
import static org.objectweb.asm.Opcodes.FSUB;
import static org.objectweb.asm.Opcodes.GETFIELD;
import static org.objectweb.asm.Opcodes.GETSTATIC;
import static org.objectweb.asm.Opcodes.GOTO;
import static org.objectweb.asm.Opcodes.IALOAD;
import static org.objectweb.asm.Opcodes.IASTORE;
import static org.objectweb.asm.Opcodes.ICONST_0;
import static org.objectweb.asm.Opcodes.ICONST_1;
import static org.objectweb.asm.Opcodes.ICONST_2;
import static org.objectweb.asm.Opcodes.ICONST_3;
import static org.objectweb.asm.Opcodes.ICONST_4;
import static org.objectweb.asm.Opcodes.ICONST_5;
import static org.objectweb.asm.Opcodes.ICONST_M1;
import static org.objectweb.asm.Opcodes.IFNE;
import static org.objectweb.asm.Opcodes.IF_ICMPGT;
import static org.objectweb.asm.Opcodes.IF_ICMPLT;
import static org.objectweb.asm.Opcodes.ILOAD;
import static org.objectweb.asm.Opcodes.INVOKESPECIAL;
import static org.objectweb.asm.Opcodes.INVOKESTATIC;
import static org.objectweb.asm.Opcodes.INVOKEVIRTUAL;
import static org.objectweb.asm.Opcodes.ISTORE;
import static org.objectweb.asm.Opcodes.ISUB;
import static org.objectweb.asm.Opcodes.LCONST_0;
import static org.objectweb.asm.Opcodes.LCONST_1;
import static org.objectweb.asm.Opcodes.LSUB;
import static org.objectweb.asm.Opcodes.NEW;
import static org.objectweb.asm.Opcodes.POP;
import static org.objectweb.asm.Opcodes.PUTFIELD;
import static org.objectweb.asm.Opcodes.PUTSTATIC;
import static org.objectweb.asm.Opcodes.SIPUSH;
import static org.objectweb.asm.Opcodes.SWAP;

import io.btrace.runtime.Interval;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;

/**
 * Convenient fluent wrapper over the ASM method visitor
 *
 * @author Jaroslav Bachorik
 */
@SuppressWarnings("UnusedReturnValue")
public final class Assembler {
  private final MethodVisitor mv;
  private final MethodInstrumentorHelper mHelper;

  public Assembler(MethodVisitor mv, MethodInstrumentorHelper mHelper) {
    this.mv = mv;
    this.mHelper = mHelper;
  }

  public Assembler push(int value) {
    if (value >= -1 && value <= 5) {
      mv.visitInsn(ICONST_0 + value);
    } else if (value >= Byte.MIN_VALUE && value <= Byte.MAX_VALUE) {
      mv.visitIntInsn(BIPUSH, value);
    } else if (value >= Short.MIN_VALUE && value <= Short.MAX_VALUE) {
      mv.visitIntInsn(SIPUSH, value);
    } else {
      mv.visitLdcInsn(value);
    }
    return this;
  }

  public Assembler arrayLoad(Type type) {
    mv.visitInsn(type.getOpcode(IALOAD));
    return this;
  }

  public Assembler arrayStore(Type type) {
    mv.visitInsn(type.getOpcode(IASTORE));
    return this;
  }

  public Assembler jump(int opcode, Label l) {
    mv.visitJumpInsn(opcode, l);
    return this;
  }

  public Assembler ldc(Object o) {
    if (o == null) {
      return loadNull();
    }
    if (o instanceof Integer) {
      int i = (int) o;
      if (i >= -1 && i <= 5) {
        int opcode = -1;
        switch (i) {
          case 0:
            {
              opcode = ICONST_0;
              break;
            }
          case 1:
            {
              opcode = ICONST_1;
              break;
            }
          case 2:
            {
              opcode = ICONST_2;
              break;
            }
          case 3:
            {
              opcode = ICONST_3;
              break;
            }
          case 4:
            {
              opcode = ICONST_4;
              break;
            }
          case 5:
            {
              opcode = ICONST_5;
              break;
            }
          case -1:
            {
              opcode = ICONST_M1;
              break;
            }
        }
        mv.visitInsn(opcode);
        return this;
      }
    }
    if (o instanceof Long) {
      long l = (long) o;
      if (l >= 0 && l <= 1) {
        int opcode = -1;
        switch ((int) l) {
          case 0:
            {
              opcode = LCONST_0;
              break;
            }
          case 1:
            {
              opcode = LCONST_1;
              break;
            }
        }
        mv.visitInsn(opcode);
        return this;
      }
    }
    mv.visitLdcInsn(o);
    return this;
  }

  public Assembler sub(Type t) {
    int opcode = -1;
    switch (t.getSort()) {
      case Type.SHORT:
      case Type.BYTE:
      case Type.INT:
        {
          opcode = ISUB;
          break;
        }
      case Type.LONG:
        {
          opcode = LSUB;
          break;
        }
      case Type.FLOAT:
        {
          opcode = FSUB;
          break;
        }
      case Type.DOUBLE:
        {
          opcode = DSUB;
          break;
        }
    }
    if (opcode != -1) {
      mv.visitInsn(opcode);
    }
    return this;
  }

  public Assembler loadNull() {
    mv.visitInsn(ACONST_NULL);
    return this;
  }

  public Assembler loadLocal(Type type, int index) {
    mv.visitVarInsn(type.getOpcode(ILOAD), index);
    return this;
  }

  public Assembler storeLocal(Type type, int index) {
    mv.visitVarInsn(type.getOpcode(ISTORE), index);
    return this;
  }

  public Assembler storeField(Type owner, String name, Type t) {
    mv.visitFieldInsn(PUTFIELD, owner.getInternalName(), name, t.getDescriptor());
    return this;
  }

  public Assembler storeStaticField(Type owner, String name, Type t) {
    mv.visitFieldInsn(PUTSTATIC, owner.getInternalName(), name, t.getDescriptor());
    return this;
  }

  public Assembler loadField(Type owner, String name, Type t) {
    mv.visitFieldInsn(GETFIELD, owner.getInternalName(), name, t.getDescriptor());
    return this;
  }

  public Assembler loadStaticField(Type owner, String name, Type t) {
    mv.visitFieldInsn(GETSTATIC, owner.getInternalName(), name, t.getDescriptor());
    return this;
  }

  public Assembler pop() {
    mv.visitInsn(POP);
    return this;
  }

  public Assembler dup() {
    mv.visitInsn(DUP);
    return this;
  }

  public Assembler dup_x1() {
    mv.visitInsn(DUP_X1);
    return this;
  }

  public Assembler dup_x2() {
    mv.visitInsn(DUP_X2);
    return this;
  }

  public Assembler dup2() {
    mv.visitInsn(DUP2);
    return this;
  }

  public Assembler dup2_x1() {
    mv.visitInsn(DUP2_X1);
    return this;
  }

  public Assembler dup2_x2() {
    mv.visitInsn(DUP2_X2);
    return this;
  }

  public Assembler swap() {
    mv.visitInsn(SWAP);
    return this;
  }

  public Assembler newInstance(Type t) {
    mv.visitTypeInsn(NEW, t.getInternalName());
    return this;
  }

  public Assembler newArray(Type t) {
    mv.visitTypeInsn(ANEWARRAY, t.getInternalName());
    return this;
  }

  public Assembler dupArrayValue(int arrayOpcode) {
    ValueInsns.dupArrayValue(mv, arrayOpcode);
    return this;
  }

  public Assembler dupReturnValue(int returnOpcode) {
    ValueInsns.dupReturnValue(mv, returnOpcode);
    return this;
  }

  public Assembler dupValue(Type type) {
    ValueInsns.dupValue(mv, type);
    return this;
  }

  public Assembler dupValue(String desc) {
    ValueInsns.dupValue(mv, desc);
    return this;
  }

  public Assembler box(Type type) {
    return box(type.getDescriptor());
  }

  public Assembler box(String desc) {
    ValueInsns.box(mv, desc);
    return this;
  }

  public Assembler unbox(Type type) {
    return unbox(type.getDescriptor());
  }

  public Assembler unbox(String desc) {
    ValueInsns.unbox(mv, desc);
    return this;
  }

  public Assembler defaultValue(String desc) {
    ValueInsns.defaultValue(mv, desc);
    return this;
  }

  public Assembler println(String msg) {
    mv.visitFieldInsn(GETSTATIC, "java/lang/System", "out", "Ljava/io/PrintStream;");
    mv.visitLdcInsn(msg);
    invokeVirtual("java/io/PrintStream", "println", "(Ljava/lang/String;)V");
    return this;
  }

  // print the object on the top of the stack
  public Assembler printObject() {
    mv.visitFieldInsn(GETSTATIC, "java/lang/System", "out", "Ljava/io/PrintStream;");
    mv.visitInsn(SWAP);
    mv.visitMethodInsn(
        INVOKEVIRTUAL, "java/io/PrintStream", "println", "(Ljava/lang/Object;)V", false);
    return this;
  }

  public Assembler invokeVirtual(String owner, String method, String desc) {
    mv.visitMethodInsn(INVOKEVIRTUAL, owner, method, desc, false);
    return this;
  }

  public Assembler invokeSpecial(String owner, String method, String desc) {
    mv.visitMethodInsn(INVOKESPECIAL, owner, method, desc, false);
    return this;
  }

  public Assembler invokeStatic(String owner, String method, String desc) {
    mv.visitMethodInsn(INVOKESTATIC, owner, method, desc, false);
    return this;
  }

  public Assembler invokeDynamic(
      String name, String descriptor, Handle bootstrap, Object... bootstrapArguments) {
    mv.visitInvokeDynamicInsn(name, descriptor, bootstrap, bootstrapArguments);
    return this;
  }

  public Assembler invokeInterface(String owner, String method, String desc) {
    mv.visitMethodInsn(INVOKEVIRTUAL, owner, method, desc, true);
    return this;
  }

  public Assembler getStatic(String owner, String name, String desc) {
    mv.visitFieldInsn(GETSTATIC, owner, name, desc);
    return this;
  }

  public Assembler putStatic(String owner, String name, String desc) {
    mv.visitFieldInsn(PUTSTATIC, owner, name, desc);
    return this;
  }

  public Assembler label(Label l) {
    mv.visitLabel(l);
    return this;
  }

  public Assembler addLevelCheck(String clsName, Level level, Label jmp) {
    return addLevelCheck(clsName, level.getValue(), jmp);
  }

  public Assembler addLevelCheck(String clsName, Interval itv, Label jmp) {
    getStatic(clsName, "$btrace$$level", INT_DESC);
    if (itv.getA() <= 0) {
      if (itv.getB() != Integer.MAX_VALUE) {
        ldc(itv.getB());
        jump(IF_ICMPGT, jmp);
      }
    } else if (itv.getA() < itv.getB()) {
      if (itv.getB() == Integer.MAX_VALUE) {
        ldc(itv.getA());
        jump(IF_ICMPLT, jmp);
      } else {
        ldc(itv.getA());
        jump(IF_ICMPLT, jmp);
        getStatic(clsName, "$btrace$$level", INT_DESC);
        ldc(itv.getB());
        jump(IF_ICMPGT, jmp);
      }
    }
    return this;
  }

  /**
   * Compares the instrumentation level interval against the runtime value.
   *
   * <p>If the runtime value is fitting the level interval there will be 0 on stack upon return from
   * this method. Otherwise there will be -1.
   *
   * @param clsName The probe class name
   * @param level The probe instrumentation level
   * @return itself
   */
  public Assembler compareLevel(String clsName, Level level) {
    Interval itv = level.getValue();
    if (itv.getA() <= 0) {
      if (itv.getB() != Integer.MAX_VALUE) {
        ldc(itv.getB());
        getStatic(clsName, BTRACE_LEVEL_FLD, INT_DESC);
        sub(Type.INT_TYPE);
      }
    } else if (itv.getA() < itv.getB()) {
      if (itv.getB() == Integer.MAX_VALUE) {
        getStatic(clsName, BTRACE_LEVEL_FLD, INT_DESC);
        ldc(itv.getA());
        sub(Type.INT_TYPE);
      } else {
        Label l1 = new Label();
        Label l2 = new Label();
        ldc(itv.getA());
        jump(IF_ICMPLT, l1);
        getStatic(clsName, BTRACE_LEVEL_FLD, INT_DESC);
        ldc(itv.getB());
        jump(IF_ICMPGT, l1);
        ldc(0);
        Label l3 = new Label();
        label(l3);
        mHelper.insertFrameSameStack(l3);
        jump(GOTO, l2);
        label(l1);
        mHelper.insertFrameSameStack(l1);
        ldc(-1);
        label(l2);
        mHelper.insertFrameSameStack(l2);
      }
    }
    return this;
  }

  public Label openLinkerCheck() {
    Label l = new Label();
    invokeStatic(Constants.LINKING_FLAG_INTERNAL, "get", "()I");
    // if the linking flag is 0, then we are not in a reentrant call
    jump(IFNE, l);
    return l;
  }

  public void closeLinkerCheck(Label l) {
    label(l);
    mHelper.insertFrameSameStack(l);
  }
}
