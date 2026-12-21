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

import static org.objectweb.asm.Opcodes.AASTORE;
import static org.objectweb.asm.Opcodes.ACC_PUBLIC;
import static org.objectweb.asm.Opcodes.ACC_STATIC;
import static org.objectweb.asm.Opcodes.ANEWARRAY;
import static org.objectweb.asm.Opcodes.ATHROW;
import static org.objectweb.asm.Opcodes.BASTORE;
import static org.objectweb.asm.Opcodes.CASTORE;
import static org.objectweb.asm.Opcodes.DASTORE;
import static org.objectweb.asm.Opcodes.FASTORE;
import static org.objectweb.asm.Opcodes.IASTORE;
import static org.objectweb.asm.Opcodes.INVOKEINTERFACE;
import static org.objectweb.asm.Opcodes.INVOKESPECIAL;
import static org.objectweb.asm.Opcodes.INVOKESTATIC;
import static org.objectweb.asm.Opcodes.INVOKEVIRTUAL;
import static org.objectweb.asm.Opcodes.LASTORE;
import static org.objectweb.asm.Opcodes.MONITORENTER;
import static org.objectweb.asm.Opcodes.MONITOREXIT;
import static org.objectweb.asm.Opcodes.NEW;
import static org.objectweb.asm.Opcodes.NEWARRAY;
import static org.objectweb.asm.Opcodes.PUTFIELD;
import static org.objectweb.asm.Opcodes.PUTSTATIC;
import static org.objectweb.asm.Opcodes.RET;
import static org.objectweb.asm.Opcodes.SASTORE;

import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Sampled;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.Type;

/** Verifies that a single probe method obeys the safety rules imposed on BTrace probes. */
final class MethodVerifier extends StackTrackingMethodVisitor {
  private static final String JFR_EVENT_INTERNAL = "io/btrace/core/jfr/JfrEvent";

  private final BTraceMethodNode node;
  private final int access;
  private final String className;
  private final String methodName;
  private final String desc;
  private final Set<Label> labels = new HashSet<>();
  private Object classConstant;

  public MethodVerifier(
      BTraceMethodNode node,
      int access,
      String className,
      String methodName,
      String desc,
      ClassLoader ctxClassLoader) {
    super(node, className, desc, (access & ACC_STATIC) != 0);
    this.node = node;
    this.access = access;
    this.className = className;
    this.methodName = methodName;
    this.desc = desc;
  }

  static boolean isPrimitiveWrapper(String internalName) {
    if (internalName == null) {
      return false;
    }
    switch (internalName) {
      case "java/lang/Boolean":
      case "java/lang/Byte":
      case "java/lang/Character":
      case "java/lang/Short":
      case "java/lang/Integer":
      case "java/lang/Long":
      case "java/lang/Float":
      case "java/lang/Double":
        return true;
      default:
        return false;
    }
  }

  static boolean isUnboxMethod(String name) {
    if (name == null) {
      return false;
    }
    switch (name) {
      case "booleanValue":
      case "byteValue":
      case "charValue":
      case "shortValue":
      case "intValue":
      case "longValue":
      case "floatValue":
      case "doubleValue":
        return true;
      default:
        return false;
    }
  }

  @Override
  public AnnotationVisitor visitAnnotation(String annotationDesc, boolean visible) {
    Verifier.verifyHandlerSignature(annotationDesc, methodName, desc);
    return super.visitAnnotation(annotationDesc, visible);
  }

  @Override
  public void visitFieldInsn(int opcode, String owner, String name, String fieldDesc) {
    if (opcode == PUTFIELD) {
      Verifier.reportError("no.assignment");
    } else if (opcode == PUTSTATIC && !className.equals(owner)) {
      Verifier.reportError("no.assignment");
    }
    super.visitFieldInsn(opcode, owner, name, fieldDesc);
  }

  @Override
  public void visitInsn(int opcode) {
    switch (opcode) {
      case IASTORE:
      case LASTORE:
      case FASTORE:
      case DASTORE:
      case AASTORE:
      case BASTORE:
      case CASTORE:
      case SASTORE:
        Verifier.reportError("no.assignment");
        break;
      case ATHROW:
        Verifier.reportError("no.throw");
        break;
      case MONITORENTER:
      case MONITOREXIT:
        Verifier.reportError("no.synchronized.blocks");
        break;
      default:
        break;
    }
    super.visitInsn(opcode);
  }

  @Override
  public void visitIntInsn(int opcode, int operand) {
    if (opcode == NEWARRAY) {
      Verifier.reportError("no.array.creation");
    }
    super.visitIntInsn(opcode, operand);
  }

  @Override
  public void visitTypeInsn(int opcode, String type) {
    if (opcode == ANEWARRAY) {
      Verifier.reportError("no.array.creation", type);
    } else if (opcode == NEW && !Constants.STRING_BUILDER_INTERNAL.equals(type)) {
      Verifier.reportError("no.new.object", type);
    }
    super.visitTypeInsn(opcode, type);
  }

  @Override
  public void visitMultiANewArrayInsn(String arrayDesc, int dims) {
    Verifier.reportError("no.array.creation");
    super.visitMultiANewArrayInsn(arrayDesc, dims);
  }

  @Override
  public void visitLabel(Label label) {
    labels.add(label);
    super.visitLabel(label);
  }

  @Override
  public void visitJumpInsn(int opcode, Label label) {
    if (labels.contains(label)) {
      Verifier.reportError("no.loops");
    }
    super.visitJumpInsn(opcode, label);
  }

  @Override
  public void visitTryCatchBlock(Label start, Label end, Label handler, String type) {
    Verifier.reportError("no.catch");
    super.visitTryCatchBlock(start, end, handler, type);
  }

  @Override
  public void visitVarInsn(int opcode, int var) {
    if (opcode == RET) {
      Verifier.reportError("no.try");
    }
    super.visitVarInsn(opcode, var);
  }

  @Override
  public void visitLdcInsn(Object value) {
    if (value instanceof Type) {
      classConstant = value;
    }
    super.visitLdcInsn(value);
  }

  @Override
  public void visitMethodInsn(
      int opcode, String owner, String name, String methodDesc, boolean isInterface) {
    if (!JFR_EVENT_INTERNAL.equals(owner)) {
      String detail = owner + "." + name + methodDesc;
      switch (opcode) {
        case INVOKEVIRTUAL:
          if (!isAllowedVirtualCall(owner, name, methodDesc)) {
            Verifier.reportError("no.method.calls", detail);
          }
          break;
        case INVOKEINTERFACE:
          if (!node.isServiceType(owner)) {
            Verifier.reportError("no.method.calls", detail);
          }
          break;
        case INVOKESPECIAL:
          boolean objectInit =
              Constants.OBJECT_INTERNAL.equals(owner) && Constants.CONSTRUCTOR.equals(name);
          if (!objectInit && !Constants.STRING_BUILDER_INTERNAL.equals(owner)) {
            Verifier.reportError("no.method.calls", detail);
          }
          break;
        case INVOKESTATIC:
          if (!isAllowedStaticCall(owner, name)) {
            Verifier.reportError("no.method.calls", detail);
          }
          break;
        default:
          break;
      }
    }
    if (classConstant != null) {
      Verifier.reportError("no.class.literals", classConstant.toString());
    }
    super.visitMethodInsn(opcode, owner, name, methodDesc, isInterface);
  }

  private boolean isAllowedVirtualCall(String owner, String name, String methodDesc) {
    if (isPrimitiveWrapper(owner) && isUnboxMethod(name)) {
      return true;
    }
    if (Constants.STRING_BUILDER_INTERNAL.equals(owner)) {
      return true;
    }
    List<StackItem> params = getMethodParams(methodDesc, false);
    if (params != null && !params.isEmpty()) {
      if (isInjectedService(params.get(0), new HashSet<StackItem>())) {
        return true;
      }
    }
    return node.isServiceType(owner);
  }

  private boolean isAllowedStaticCall(String owner, String name) {
    if (Constants.BTRACE_UTILS.equals(owner)
        || owner.startsWith(Constants.BTRACE_UTILS + "$")
        || Constants.BTRACE_DSL.equals(owner)
        || className.equals(owner)) {
      return true;
    }
    return isPrimitiveWrapper(owner) && "valueOf".equals(name);
  }

  private boolean isInjectedService(StackItem item, Set<StackItem> visited) {
    if (item == null || !visited.add(item)) {
      return false;
    }
    if (item instanceof ResultItem) {
      ResultItem ri = (ResultItem) item;
      if (className.equals(ri.getOwner()) && node.isFieldInjected(ri.getName())) {
        return true;
      }
    }
    Set<StackItem> parents = item.getParents();
    if (parents != null) {
      for (StackItem parent : parents) {
        if (isInjectedService(parent, visited)) {
          return true;
        }
      }
    }
    return false;
  }

  @Override
  public void visitInvokeDynamicInsn(String name, String indyDesc, Handle bsm, Object... bsmArgs) {
    String bsmOwner = bsm.getOwner();
    if (!Constants.BTRACE_BOOTSTRAP.equals(bsmOwner)
        && !Constants.INDY_DISPATCHER.equals(bsmOwner)) {
      Verifier.reportError("no.method.calls", name + indyDesc + " [bootstrap: " + bsmOwner + "]");
    }
    super.visitInvokeDynamicInsn(name, indyDesc, bsm, bsmArgs);
  }

  @Override
  public void visitEnd() {
    super.visitEnd();
    if (node.isBTraceHandler()) {
      if ((access & ACC_PUBLIC) == 0 && !Constants.CLASS_INITIALIZER.equals(methodName)) {
        Verifier.reportError("method.should.be.public", methodName + desc);
      }
      if (!Type.VOID_TYPE.equals(Type.getReturnType(desc))) {
        Verifier.reportError("return.type.should.be.void", methodName + desc);
      }
    }
    if (node.isSampled()) {
      OnMethod om = node.getOnMethod();
      if (om == null) {
        Verifier.reportError("sampler.invalid.location", methodName + desc);
      } else if (om.getSamplerKind() != Sampled.Sampler.None) {
        Location loc = om.getLocation();
        Kind kind = loc != null ? loc.getValue() : null;
        if (kind != Kind.ENTRY && kind != Kind.RETURN && kind != Kind.ERROR && kind != Kind.CALL) {
          Verifier.reportError("sampler.invalid.location", methodName + desc);
        }
      }
    }
    labels.clear();
  }
}
