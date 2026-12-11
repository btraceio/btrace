/*
 * Copyright (c) 2008, 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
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

import java.lang.classfile.TypeKind;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.List;
import org.objectweb.asm.Type;

/**
 * Value holders {@link ClassFileApiBackend} passes between matching an instruction and emitting
 * its probe call: the matched handler, and the stack slots and types a probe kind's arguments are
 * loaded from.
 */
final class ClassFileApiContexts {
  private ClassFileApiContexts() {}

  static final class ProbeHandler {
    final BTraceProbe probe;
    final OnMethod om;

    ProbeHandler(BTraceProbe probe, OnMethod om) {
      this.probe = probe;
      this.om = om;
    }
  }

  static final class CallContext {
    final InvokeInstruction instruction;
    final Type[] argumentTypes;
    final boolean staticCall;
    final int[] argumentSlots;
    final int receiverSlot;

    CallContext(
        InvokeInstruction instruction,
        Type[] argumentTypes,
        boolean staticCall,
        int[] argumentSlots,
        int receiverSlot) {
      this.instruction = instruction;
      this.argumentTypes = argumentTypes;
      this.staticCall = staticCall;
      this.argumentSlots = argumentSlots;
      this.receiverSlot = receiverSlot;
    }
  }

  static final class FieldGetContext {
    final FieldInstruction instruction;
    final Type fieldType;
    final boolean staticAccess;
    final int ownerSlot;

    FieldGetContext(FieldInstruction instruction, Type fieldType, boolean staticAccess, int ownerSlot) {
      this.instruction = instruction;
      this.fieldType = fieldType;
      this.staticAccess = staticAccess;
      this.ownerSlot = ownerSlot;
    }
  }

  static final class FieldSetContext {
    final FieldInstruction instruction;
    final Type fieldType;
    final boolean staticAccess;
    final int ownerSlot;
    final int valueSlot;

    FieldSetContext(
        FieldInstruction instruction,
        Type fieldType,
        boolean staticAccess,
        int ownerSlot,
        int valueSlot) {
      this.instruction = instruction;
      this.fieldType = fieldType;
      this.staticAccess = staticAccess;
      this.ownerSlot = ownerSlot;
      this.valueSlot = valueSlot;
    }
  }

  static final class ArrayGetContext {
    final Type arrayType;
    final Type elementType;
    final TypeKind elementKind;
    final int arraySlot;
    final int indexSlot;

    ArrayGetContext(
        Type arrayType, Type elementType, TypeKind elementKind, int arraySlot, int indexSlot) {
      this.arrayType = arrayType;
      this.elementType = elementType;
      this.elementKind = elementKind;
      this.arraySlot = arraySlot;
      this.indexSlot = indexSlot;
    }
  }

  static final class ArraySetContext {
    final Type arrayType;
    final Type elementType;
    final TypeKind elementKind;
    final int arraySlot;
    final int indexSlot;
    final int valueSlot;

    ArraySetContext(
        Type arrayType,
        Type elementType,
        TypeKind elementKind,
        int arraySlot,
        int indexSlot,
        int valueSlot) {
      this.arrayType = arrayType;
      this.elementType = elementType;
      this.elementKind = elementKind;
      this.arraySlot = arraySlot;
      this.indexSlot = indexSlot;
      this.valueSlot = valueSlot;
    }
  }

  static final class TypeCheckContext {
    final String typeName;
    final int targetSlot;

    TypeCheckContext(String typeName, int targetSlot) {
      this.typeName = typeName;
      this.targetSlot = targetSlot;
    }
  }

  static final class ThrowContext {
    final int throwableSlot;

    ThrowContext(int throwableSlot) {
      this.throwableSlot = throwableSlot;
    }
  }

  static final class NewArrayContext {
    final String extName;
    final int dims;
    final Type arrayType;
    final int returnSlot;

    NewArrayContext(String extName, int dims, Type arrayType, int returnSlot) {
      this.extName = extName;
      this.dims = dims;
      this.arrayType = arrayType;
      this.returnSlot = returnSlot;
    }
  }

  static final class PendingNew {
    final String extName;
    final String internalName;
    final List<ProbeHandler> afterHandlers;

    PendingNew(String extName, String internalName, List<ProbeHandler> afterHandlers) {
      this.extName = extName;
      this.internalName = internalName;
      this.afterHandlers = afterHandlers;
    }
  }
}
