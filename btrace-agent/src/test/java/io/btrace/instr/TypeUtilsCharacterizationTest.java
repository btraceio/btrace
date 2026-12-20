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
import static org.objectweb.asm.Opcodes.*;

import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Where;
import io.btrace.core.types.AnyType;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

/**
 * Pins the observable behaviour of {@link TypeUtils} and {@link Location}, which have no other
 * tests, so that the clean-room rewrite of both (internal/cleanroom/instr) can be checked against
 * the originals.
 */
class TypeUtilsCharacterizationTest {

  @Test
  void primitiveDescriptorsAreTheEightOneLetterCodesWithoutVoid() {
    for (String d : new String[] {"I", "J", "F", "D", "Z", "C", "B", "S"}) {
      assertTrue(TypeUtils.isPrimitive(d), d);
    }
    for (String d : new String[] {"V", "", "II", "L", "Ljava/lang/Object;", "[I"}) {
      assertFalse(TypeUtils.isPrimitive(d), d);
    }
  }

  @Test
  void primitiveTypesAreTheEightPrimitiveSortsWithoutVoid() {
    Type[] primitives = {
      Type.BOOLEAN_TYPE, Type.BYTE_TYPE, Type.CHAR_TYPE, Type.DOUBLE_TYPE,
      Type.FLOAT_TYPE, Type.INT_TYPE, Type.LONG_TYPE, Type.SHORT_TYPE
    };
    for (Type t : primitives) {
      assertTrue(TypeUtils.isPrimitive(t), t.toString());
      assertTrue(TypeUtils.isPrimitive(Type.getType(t.getDescriptor())), t.toString());
    }
    assertFalse(TypeUtils.isPrimitive(Type.VOID_TYPE));
    assertFalse(TypeUtils.isPrimitive(Type.getType(Integer.class)));
    assertFalse(TypeUtils.isPrimitive(Type.getType("[I")));
  }

  @Test
  void typePredicates() {
    assertTrue(TypeUtils.isAnyType(Type.getType(AnyType.class)));
    assertFalse(TypeUtils.isAnyType(Type.getType(Object.class)));
    assertTrue(TypeUtils.isAnyTypeArray(Type.getType(AnyType[].class)));
    assertFalse(TypeUtils.isAnyTypeArray(Type.getType(AnyType.class)));
    assertFalse(TypeUtils.isAnyTypeArray(Type.getType(Object[].class)));
    assertTrue(TypeUtils.isObject(Type.getType(Object.class)));
    assertFalse(TypeUtils.isObject(Type.getType(String.class)));
    assertFalse(TypeUtils.isObject(Type.getType(Object[].class)));
    assertTrue(TypeUtils.isVoid(Type.VOID_TYPE));
    assertTrue(TypeUtils.isVoid(Type.getType(Void.class)));
    assertFalse(TypeUtils.isVoid(Type.INT_TYPE));
    assertFalse(TypeUtils.isVoid(Type.getType(Object.class)));
  }

  @Test
  void arrayAndElementTypeForEveryArrayOpcode() {
    Object[][] cases = {
      {IALOAD, "[I", Type.INT_TYPE},
      {IASTORE, "[I", Type.INT_TYPE},
      {LALOAD, "[J", Type.LONG_TYPE},
      {LASTORE, "[J", Type.LONG_TYPE},
      {FALOAD, "[F", Type.FLOAT_TYPE},
      {FASTORE, "[F", Type.FLOAT_TYPE},
      {DALOAD, "[D", Type.DOUBLE_TYPE},
      {DASTORE, "[D", Type.DOUBLE_TYPE},
      {AALOAD, "[Ljava/lang/Object;", Type.getType(Object.class)},
      {AASTORE, "[Ljava/lang/Object;", Type.getType(Object.class)},
      {BALOAD, "[B", Type.BYTE_TYPE},
      {BASTORE, "[B", Type.BYTE_TYPE},
      {CALOAD, "[C", Type.CHAR_TYPE},
      {CASTORE, "[C", Type.CHAR_TYPE},
      {SALOAD, "[S", Type.SHORT_TYPE},
      {SASTORE, "[S", Type.SHORT_TYPE},
    };
    for (Object[] c : cases) {
      int opcode = (Integer) c[0];
      assertEquals(Type.getType((String) c[1]), TypeUtils.getArrayType(opcode), "array " + opcode);
      assertEquals(c[2], TypeUtils.getElementType(opcode), "element " + opcode);
    }
  }

  @Test
  void nonArrayOpcodeIsAnInstrumentationErrorNamingTheOpcodeInHex() {
    InstrumentationException a =
        assertThrows(InstrumentationException.class, () -> TypeUtils.getArrayType(IADD));
    assertTrue(a.getMessage().contains("0x60"), a.getMessage());
    InstrumentationException e =
        assertThrows(InstrumentationException.class, () -> TypeUtils.getElementType(NOP));
    assertTrue(e.getMessage().contains("0x00"), e.getMessage());
  }

  @Test
  void declarationToDescriptor() {
    assertEquals("()V", TypeUtils.declarationToDescriptor("void ()"));
    assertEquals("(IJ)I", TypeUtils.declarationToDescriptor("int (int, long)"));
    assertEquals(
        "(ZBCSFD)V",
        TypeUtils.declarationToDescriptor("void(boolean,byte,char,short,float,double)"));
    assertEquals(
        "([Ljava/lang/Object;[[I)Ljava/lang/String;",
        TypeUtils.declarationToDescriptor("java.lang.String (java.lang.Object[], int[][])"));
    assertEquals("(LBar;)LFoo;", TypeUtils.declarationToDescriptor("Foo (Bar)"));
    assertEquals(
        "()[[Ljava/util/List;", TypeUtils.declarationToDescriptor("java.util.List[][] ()"));
    // empty list entries between commas are skipped
    assertEquals("(IJ)V", TypeUtils.declarationToDescriptor("void (int,,long)"));
    // text after the closing parenthesis is ignored
    assertEquals("(I)V", TypeUtils.declarationToDescriptor("void (int) throws Exception"));
  }

  @Test
  void malformedDeclarationIsRejected() {
    assertThrows(IllegalArgumentException.class, () -> TypeUtils.declarationToDescriptor("void"));
    assertThrows(
        IllegalArgumentException.class, () -> TypeUtils.declarationToDescriptor("void (int"));
    assertThrows(
        IllegalArgumentException.class, () -> TypeUtils.declarationToDescriptor("void int)"));
    assertThrows(IllegalArgumentException.class, () -> TypeUtils.declarationToDescriptor("(int)"));
    assertThrows(
        IllegalArgumentException.class, () -> TypeUtils.declarationToDescriptor("  (int)"));
    assertThrows(
        IllegalArgumentException.class, () -> TypeUtils.declarationToDescriptor("void (int, )"));
  }

  @Test
  void descriptorToSimplified() {
    assertEquals(
        "void a.b.C#m(int, java.lang.String)",
        TypeUtils.descriptorToSimplified("(ILjava/lang/String;)V", "a/b/C", "m"));
    assertEquals(
        "java.lang.Object[][] a.B#m(long[])",
        TypeUtils.descriptorToSimplified("([J)[[Ljava/lang/Object;", "a/B", "m"));
    // a method without parameters gets no parentheses
    assertEquals("int a.B#m", TypeUtils.descriptorToSimplified("()I", "a/B", "m"));
    // field descriptors
    assertEquals("int a.B#f", TypeUtils.descriptorToSimplified("I", "a/B", "f"));
    assertEquals(
        "java.lang.String[] a.B#f",
        TypeUtils.descriptorToSimplified("[Ljava/lang/String;", "a/B", "f"));
    assertEquals(
        "java.util.List a.B#f", TypeUtils.descriptorToSimplified("Ljava/util/List;", "a/B", "f"));
    // an owner already in dotted form is kept
    assertEquals("int a.B#f", TypeUtils.descriptorToSimplified("I", "a.B", "f"));
  }

  @Test
  void getJavaType() {
    assertEquals("int", TypeUtils.getJavaType("I"));
    assertEquals("void", TypeUtils.getJavaType("V"));
    assertEquals("boolean", TypeUtils.getJavaType("Z"));
    assertEquals("long[][]", TypeUtils.getJavaType("[[J"));
    assertEquals("java.lang.String", TypeUtils.getJavaType("Ljava/lang/String;"));
    assertEquals("x.Y[]", TypeUtils.getJavaType("[Lx/Y;"));
    // an unknown one-letter code is returned unchanged
    assertEquals("Q", TypeUtils.getJavaType("Q"));
  }

  @Test
  void locationDefaultsAndProperties() {
    Location loc = new Location();
    assertEquals("", loc.getClazz());
    assertEquals("", loc.getMethod());
    assertEquals("", loc.getType());
    assertEquals("", loc.getField());
    assertEquals(0, loc.getLine());
    assertEquals(Kind.ENTRY, loc.getValue());
    assertEquals(Where.BEFORE, loc.getWhere());

    loc.setClazz("a.B");
    loc.setMethod("m");
    loc.setType("int[]");
    loc.setField("f");
    loc.setLine(42);
    loc.setValue(Kind.CALL);
    loc.setWhere(Where.AFTER);
    assertEquals("a.B", loc.getClazz());
    assertEquals("m", loc.getMethod());
    assertEquals("int[]", loc.getType());
    assertEquals("f", loc.getField());
    assertEquals(42, loc.getLine());
    assertEquals(Kind.CALL, loc.getValue());
    assertEquals(Where.AFTER, loc.getWhere());
    String s = loc.toString();
    for (String part : new String[] {"a.B", "m", "int[]", "f", "42", "CALL", "AFTER"}) {
      assertTrue(s.contains(part), s);
    }
  }
}
