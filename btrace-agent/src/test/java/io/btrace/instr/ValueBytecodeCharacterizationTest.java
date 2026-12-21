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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.objectweb.asm.Opcodes.AALOAD;
import static org.objectweb.asm.Opcodes.ARETURN;
import static org.objectweb.asm.Opcodes.ASM9;
import static org.objectweb.asm.Opcodes.BASTORE;
import static org.objectweb.asm.Opcodes.DALOAD;
import static org.objectweb.asm.Opcodes.DRETURN;
import static org.objectweb.asm.Opcodes.FRETURN;
import static org.objectweb.asm.Opcodes.IALOAD;
import static org.objectweb.asm.Opcodes.IRETURN;
import static org.objectweb.asm.Opcodes.LASTORE;
import static org.objectweb.asm.Opcodes.LRETURN;
import static org.objectweb.asm.Opcodes.NOP;
import static org.objectweb.asm.Opcodes.RETURN;
import static org.objectweb.asm.Opcodes.T_BOOLEAN;
import static org.objectweb.asm.Opcodes.T_BYTE;
import static org.objectweb.asm.Opcodes.T_CHAR;
import static org.objectweb.asm.Opcodes.T_DOUBLE;
import static org.objectweb.asm.Opcodes.T_FLOAT;
import static org.objectweb.asm.Opcodes.T_INT;
import static org.objectweb.asm.Opcodes.T_LONG;
import static org.objectweb.asm.Opcodes.T_SHORT;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;
import org.objectweb.asm.util.Printer;

/**
 * Pins down the bytecode {@code Assembler} emits to duplicate, box, unbox and default values, and
 * {@code InstrumentUtils.arrayDescriptorFor} and the argument-list {@code isAssignable}. Written
 * against the original code before its clean-room rewrite (internal/cleanroom/instr-helpers), and
 * passed there first.
 */
class ValueBytecodeCharacterizationTest {
  @BeforeAll
  static void installRuntime() throws Throwable {
    // ClassCache asks the runtime which classes are bootstrap classes, as ClassInfoTest does
    Class<?> accessImpl = Class.forName("io.btrace.runtime.BTraceRuntimeAccessImpl");
    Method m = accessImpl.getDeclaredMethod("install");
    m.setAccessible(true);
    m.invoke(null);
  }

  /** Records each instruction as text: the opcode name and its operands. */
  private static final class Recorder extends MethodVisitor {
    final List<String> insns = new ArrayList<>();

    Recorder() {
      super(ASM9);
    }

    @Override
    public void visitInsn(int opcode) {
      insns.add(Printer.OPCODES[opcode]);
    }

    @Override
    public void visitTypeInsn(int opcode, String type) {
      insns.add(Printer.OPCODES[opcode] + " " + type);
    }

    @Override
    public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
      insns.add(Printer.OPCODES[opcode] + " " + owner + "." + name + desc);
    }

    @Override
    public void visitIntInsn(int opcode, int operand) {
      insns.add(Printer.OPCODES[opcode] + " " + operand);
    }

    @Override
    public void visitLdcInsn(Object value) {
      insns.add("LDC " + value);
    }
  }

  private static String emit(Consumer<Assembler> code) {
    Recorder r = new Recorder();
    code.accept(new Assembler(r, null));
    return String.join("; ", r.insns);
  }

  @Test
  void dupValueByDescriptor() {
    for (String d : new String[] {"Z", "C", "B", "S", "I", "Ljava/lang/Object;", "[I"}) {
      assertEquals("DUP", emit(a -> a.dupValue(d)), d);
    }
    // the original leaves float out of the descriptor form (the Type form handles it)
    assertThrows(InstrumentationException.class, () -> emit(a -> a.dupValue("F")));
    assertEquals("DUP2", emit(a -> a.dupValue("J")));
    assertEquals("DUP2", emit(a -> a.dupValue("D")));
    assertThrows(InstrumentationException.class, () -> emit(a -> a.dupValue("V")));
    assertThrows(InstrumentationException.class, () -> emit(a -> a.dupValue("X")));
  }

  @Test
  void dupValueByType() {
    assertEquals("DUP", emit(a -> a.dupValue(Type.INT_TYPE)));
    assertEquals("DUP", emit(a -> a.dupValue(Type.getType(String.class))));
    assertEquals("DUP2", emit(a -> a.dupValue(Type.LONG_TYPE)));
    assertEquals("DUP2", emit(a -> a.dupValue(Type.DOUBLE_TYPE)));
    assertEquals("", emit(a -> a.dupValue(Type.VOID_TYPE)));
  }

  @Test
  void dupReturnValue() {
    assertEquals("DUP", emit(a -> a.dupReturnValue(IRETURN)));
    assertEquals("DUP", emit(a -> a.dupReturnValue(FRETURN)));
    assertEquals("DUP", emit(a -> a.dupReturnValue(ARETURN)));
    assertEquals("DUP2", emit(a -> a.dupReturnValue(LRETURN)));
    assertEquals("DUP2", emit(a -> a.dupReturnValue(DRETURN)));
    assertEquals("", emit(a -> a.dupReturnValue(RETURN)));
    assertThrows(IllegalArgumentException.class, () -> emit(a -> a.dupReturnValue(NOP)));
  }

  @Test
  void dupArrayValue() {
    assertEquals("DUP", emit(a -> a.dupArrayValue(IALOAD)));
    assertEquals("DUP", emit(a -> a.dupArrayValue(AALOAD)));
    assertEquals("DUP", emit(a -> a.dupArrayValue(BASTORE)));
    assertEquals("DUP2", emit(a -> a.dupArrayValue(DALOAD)));
    assertEquals("DUP2", emit(a -> a.dupArrayValue(LASTORE)));
    assertEquals("", emit(a -> a.dupArrayValue(NOP)));
  }

  @Test
  void boxPrimitivesWithValueOf() {
    assertEquals(
        "INVOKESTATIC java/lang/Boolean.valueOf(Z)Ljava/lang/Boolean;", emit(a -> a.box("Z")));
    assertEquals(
        "INVOKESTATIC java/lang/Character.valueOf(C)Ljava/lang/Character;", emit(a -> a.box("C")));
    assertEquals("INVOKESTATIC java/lang/Byte.valueOf(B)Ljava/lang/Byte;", emit(a -> a.box("B")));
    assertEquals("INVOKESTATIC java/lang/Short.valueOf(S)Ljava/lang/Short;", emit(a -> a.box("S")));
    assertEquals(
        "INVOKESTATIC java/lang/Integer.valueOf(I)Ljava/lang/Integer;", emit(a -> a.box("I")));
    assertEquals("INVOKESTATIC java/lang/Long.valueOf(J)Ljava/lang/Long;", emit(a -> a.box("J")));
    assertEquals("INVOKESTATIC java/lang/Float.valueOf(F)Ljava/lang/Float;", emit(a -> a.box("F")));
    assertEquals(
        "INVOKESTATIC java/lang/Double.valueOf(D)Ljava/lang/Double;", emit(a -> a.box("D")));
    assertEquals(
        "INVOKESTATIC java/lang/Integer.valueOf(I)Ljava/lang/Integer;",
        emit(a -> a.box(Type.INT_TYPE)));
  }

  @Test
  void boxLeavesReferencesAndVoidAlone() {
    assertEquals("", emit(a -> a.box("Ljava/lang/String;")));
    assertEquals("", emit(a -> a.box("[I")));
    assertEquals("", emit(a -> a.box("V")));
  }

  @Test
  void unboxCastsAndCallsTheValueMethod() {
    assertEquals(
        "CHECKCAST java/lang/Boolean; INVOKEVIRTUAL java/lang/Boolean.booleanValue()Z",
        emit(a -> a.unbox("Z")));
    assertEquals(
        "CHECKCAST java/lang/Character; INVOKEVIRTUAL java/lang/Character.charValue()C",
        emit(a -> a.unbox("C")));
    assertEquals(
        "CHECKCAST java/lang/Number; INVOKEVIRTUAL java/lang/Number.byteValue()B",
        emit(a -> a.unbox("B")));
    assertEquals(
        "CHECKCAST java/lang/Number; INVOKEVIRTUAL java/lang/Number.shortValue()S",
        emit(a -> a.unbox("S")));
    assertEquals(
        "CHECKCAST java/lang/Number; INVOKEVIRTUAL java/lang/Number.intValue()I",
        emit(a -> a.unbox("I")));
    assertEquals(
        "CHECKCAST java/lang/Number; INVOKEVIRTUAL java/lang/Number.longValue()J",
        emit(a -> a.unbox("J")));
    assertEquals(
        "CHECKCAST java/lang/Number; INVOKEVIRTUAL java/lang/Number.floatValue()F",
        emit(a -> a.unbox("F")));
    assertEquals(
        "CHECKCAST java/lang/Number; INVOKEVIRTUAL java/lang/Number.doubleValue()D",
        emit(a -> a.unbox("D")));
    assertEquals(
        "CHECKCAST java/lang/Number; INVOKEVIRTUAL java/lang/Number.intValue()I",
        emit(a -> a.unbox(Type.INT_TYPE)));
  }

  @Test
  void unboxOfReferencesOnlyCasts() {
    assertEquals("CHECKCAST java/lang/String", emit(a -> a.unbox("Ljava/lang/String;")));
    assertEquals("CHECKCAST [I", emit(a -> a.unbox("[I")));
    assertEquals("", emit(a -> a.unbox("V")));
  }

  @Test
  void defaultValues() {
    assertEquals("ACONST_NULL", emit(a -> a.defaultValue("Ljava/lang/String;")));
    assertEquals("ACONST_NULL", emit(a -> a.defaultValue("[J")));
    for (String d : new String[] {"Z", "C", "B", "S", "I"}) {
      assertEquals("ICONST_0", emit(a -> a.defaultValue(d)), d);
    }
    assertEquals("LCONST_0", emit(a -> a.defaultValue("J")));
    assertEquals("FCONST_0", emit(a -> a.defaultValue("F")));
    assertEquals("DCONST_0", emit(a -> a.defaultValue("D")));
    assertEquals("", emit(a -> a.defaultValue("V")));
  }

  @Test
  void arrayDescriptorForNewArrayOperands() {
    assertEquals("[Z", InstrumentUtils.arrayDescriptorFor(T_BOOLEAN));
    assertEquals("[C", InstrumentUtils.arrayDescriptorFor(T_CHAR));
    assertEquals("[F", InstrumentUtils.arrayDescriptorFor(T_FLOAT));
    assertEquals("[D", InstrumentUtils.arrayDescriptorFor(T_DOUBLE));
    assertEquals("[B", InstrumentUtils.arrayDescriptorFor(T_BYTE));
    assertEquals("[S", InstrumentUtils.arrayDescriptorFor(T_SHORT));
    assertEquals("[I", InstrumentUtils.arrayDescriptorFor(T_INT));
    assertEquals("[J", InstrumentUtils.arrayDescriptorFor(T_LONG));
    assertThrows(IllegalArgumentException.class, () -> InstrumentUtils.arrayDescriptorFor(3));
    assertThrows(IllegalArgumentException.class, () -> InstrumentUtils.arrayDescriptorFor(12));
  }

  private static Type t(Class<?> c) {
    return Type.getType(c);
  }

  private static boolean assignable(Type[] to, Type[] from, boolean exact) {
    return InstrumentUtils.isAssignable(to, from, loader(), exact);
  }

  private static ClassLoader loader() {
    return ValueBytecodeCharacterizationTest.class.getClassLoader();
  }

  @Test
  void argumentListsMustHaveTheSameLength() {
    assertFalse(assignable(new Type[] {Type.INT_TYPE}, new Type[] {}, false));
    assertTrue(assignable(new Type[] {}, new Type[] {}, true));
  }

  @Test
  void identicalArgumentsAreAssignable() {
    Type[] args = {Type.INT_TYPE, t(String.class)};
    assertTrue(assignable(args, args.clone(), true));
  }

  @Test
  void anyTypeAcceptsReferencesArraysAndPrimitivesEvenInExactMode() {
    Type[] any = {Constants.ANYTYPE_TYPE};
    assertTrue(assignable(any, new Type[] {t(String.class)}, true));
    assertTrue(assignable(any, new Type[] {Type.getType("[I")}, true));
    assertTrue(assignable(any, new Type[] {Type.LONG_TYPE}, true));
  }

  interface Marker {}

  static class Base {}

  static class Child extends Base implements Marker {}

  @Test
  void supertypesAreAssignableOnlyOutsideExactMode() {
    Type[] objectArg = {t(Object.class)};
    Type[] stringArg = {t(String.class)};
    Type[] baseArg = {t(Base.class)};
    Type[] markerArg = {t(Marker.class)};
    Type[] childArg = {t(Child.class)};
    assertTrue(assignable(objectArg, stringArg, false));
    assertFalse(assignable(objectArg, stringArg, true));
    assertTrue(assignable(baseArg, childArg, false));
    assertTrue(assignable(markerArg, childArg, false));
    assertFalse(assignable(baseArg, childArg, true));
    assertFalse(assignable(childArg, baseArg, false));
    assertFalse(assignable(stringArg, objectArg, false));
    assertFalse(assignable(new Type[] {Type.INT_TYPE}, new Type[] {Type.LONG_TYPE}, false));
  }

  @Test
  void everyArgumentMustBeAssignable() {
    assertFalse(
        assignable(
            new Type[] {t(Object.class), t(String.class)},
            new Type[] {t(String.class), t(Object.class)},
            false));
    assertTrue(
        assignable(
            new Type[] {t(Object.class), Constants.ANYTYPE_TYPE},
            new Type[] {t(String.class), Type.INT_TYPE},
            false));
  }
}
