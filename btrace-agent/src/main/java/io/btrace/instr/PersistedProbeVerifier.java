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
import static org.objectweb.asm.Opcodes.ACC_ENUM;
import static org.objectweb.asm.Opcodes.ACC_INTERFACE;
import static org.objectweb.asm.Opcodes.ACC_PUBLIC;
import static org.objectweb.asm.Opcodes.ACC_STATIC;
import static org.objectweb.asm.Opcodes.ACC_SYNCHRONIZED;
import static org.objectweb.asm.Opcodes.ANEWARRAY;
import static org.objectweb.asm.Opcodes.ASM9;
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

import io.btrace.core.VerifierException;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;

/** Checks the bytecode of a probe class loaded from a probe pack against the safety rules. */
final class PersistedProbeVerifier {

  private static final String HANDLER_ANNOTATION_PREFIX = "Lio/btrace/core/annotations/";

  private PersistedProbeVerifier() {}

  static void verify(byte[] classData, Predicate<String> isServiceType) throws VerifierException {
    ClassReader reader = new ClassReader(classData);
    reader.accept(
        new ProbeClassChecker(isServiceType), ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    // Last, so a recursing handler is reported as the endless loop it is; this also keeps
    // rejecting packs written before the handler split, whose guarded-to-guarded calls would
    // silently do nothing again
    HandlerCallVerifier.check(reader);
  }

  /** Checks the class-level rules and hands each method to a {@link ProbeMethodChecker}. */
  private static final class ProbeClassChecker extends ClassVisitor {
    private final Predicate<String> isServiceType;
    private final CallGraph graph = new CallGraph();
    private String className;

    ProbeClassChecker(Predicate<String> isServiceType) {
      super(ASM9);
      this.isServiceType = isServiceType;
    }

    @Override
    public void visit(
        int version,
        int access,
        String name,
        String signature,
        String superName,
        String[] interfaces) {
      className = name;
      if ((access & ACC_INTERFACE) != 0 || (access & ACC_ENUM) != 0) {
        Verifier.reportError("btrace.program.should.be.class");
      }
      if ((access & ACC_PUBLIC) == 0) {
        Verifier.reportError("class.should.be.public", name);
      }
      if (!Constants.OBJECT_INTERNAL.equals(superName)) {
        Verifier.reportError("object.superclass.required", superName);
      }
      if (interfaces != null && interfaces.length > 0) {
        Verifier.reportError("no.interface.implementation");
      }
      super.visit(version, access, name, signature, superName, interfaces);
    }

    @Override
    public void visitInnerClass(String name, String outerName, String innerName, int access) {
      if (className.equals(outerName)) {
        Verifier.reportError("no.nested.class");
      }
      super.visitInnerClass(name, outerName, innerName, access);
    }

    @Override
    public void visitOuterClass(String owner, String name, String descriptor) {
      Verifier.reportError("no.outer.class");
    }

    @Override
    public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
      if (Constants.BTRACE_DESC.equals(descriptor)) {
        return new AnnotationVisitor(ASM9) {
          @Override
          public void visit(String name, Object value) {
            if (("unsafe".equals(name) || "trusted".equals(name)) && Boolean.TRUE.equals(value)) {
              Verifier.reportError("agent.unsafe.not.allowed");
            }
          }
        };
      }
      return null;
    }

    @Override
    public FieldVisitor visitField(
        int access, String name, String descriptor, String signature, Object value) {
      if ((access & ACC_STATIC) == 0) {
        Verifier.reportError("agent.no.instance.variables", name);
      }
      return null;
    }

    @Override
    public MethodVisitor visitMethod(
        int access, String name, String descriptor, String signature, String[] exceptions) {
      if ((access & ACC_SYNCHRONIZED) != 0) {
        Verifier.reportError(
            "no.synchronized.methods",
            TypeUtils.descriptorToSimplified(descriptor, className, name));
      }
      if ((access & ACC_STATIC) == 0 && !Constants.CONSTRUCTOR.equals(name)) {
        Verifier.reportError(
            "no.instance.method", TypeUtils.descriptorToSimplified(descriptor, className, name));
      }
      if (Constants.CLASS_INITIALIZER.equals(name)) {
        return null;
      }
      return new ProbeMethodChecker(className, name, descriptor, isServiceType, graph);
    }

    @Override
    public void visitEnd() {
      if (graph.hasCycle()) {
        Verifier.reportError("execution.loop.danger");
      }
      super.visitEnd();
    }
  }

  /** Checks the instructions and annotations of one probe method. */
  private static final class ProbeMethodChecker extends MethodVisitor {
    private final String className;
    private final String methodName;
    private final String methodDesc;
    private final String methodId;
    private final Predicate<String> isServiceType;
    private final CallGraph graph;
    private final Set<Label> visitedLabels = new HashSet<>();
    private boolean handler;

    ProbeMethodChecker(
        String className,
        String methodName,
        String methodDesc,
        Predicate<String> isServiceType,
        CallGraph graph) {
      super(ASM9);
      this.className = className;
      this.methodName = methodName;
      this.methodDesc = methodDesc;
      this.methodId = CallGraph.methodId(methodName, methodDesc);
      this.isServiceType = isServiceType;
      this.graph = graph;
    }

    @Override
    public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
      if (descriptor.startsWith(HANDLER_ANNOTATION_PREFIX)) {
        handler = true;
      }
      Verifier.verifyHandlerSignature(descriptor, methodName, methodDesc);
      return null;
    }

    @Override
    public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
      if (opcode == PUTFIELD || (opcode == PUTSTATIC && !className.equals(owner))) {
        Verifier.reportError("no.assignment");
      }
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
    }

    @Override
    public void visitIntInsn(int opcode, int operand) {
      if (opcode == NEWARRAY) {
        Verifier.reportError("no.array.creation");
      }
    }

    @Override
    public void visitMultiANewArrayInsn(String descriptor, int numDimensions) {
      Verifier.reportError("no.array.creation");
    }

    @Override
    public void visitTypeInsn(int opcode, String type) {
      if (opcode == ANEWARRAY) {
        Verifier.reportError("no.array.creation", type);
      } else if (opcode == NEW) {
        if (!"java/lang/StringBuilder".equals(type) && !isServiceType.test(type)) {
          Verifier.reportError("no.new.object", type);
        }
      }
    }

    @Override
    public void visitVarInsn(int opcode, int var) {
      if (opcode == RET) {
        Verifier.reportError("no.try");
      }
    }

    @Override
    public void visitLabel(Label label) {
      visitedLabels.add(label);
    }

    @Override
    public void visitJumpInsn(int opcode, Label label) {
      if (visitedLabels.contains(label)) {
        Verifier.reportError("no.loops");
      }
    }

    @Override
    public void visitMethodInsn(
        int opcode, String owner, String name, String descriptor, boolean isInterface) {
      boolean allowed;
      switch (opcode) {
        case INVOKEVIRTUAL:
          allowed =
              (MethodVerifier.isPrimitiveWrapper(owner) && MethodVerifier.isUnboxMethod(name))
                  || Constants.STRING_BUILDER_INTERNAL.equals(owner)
                  || Constants.THREAD_LOCAL_INTERNAL.equals(owner)
                  || Constants.BTRACERTACCESS_INTERNAL.equals(owner)
                  || Constants.BTRACERTBRIDGE_INTERNAL.equals(owner)
                  || isServiceType.test(owner);
          break;
        case INVOKEINTERFACE:
          allowed = Constants.BTRACERTBRIDGE_INTERNAL.equals(owner) || isServiceType.test(owner);
          break;
        case INVOKESPECIAL:
          allowed =
              (Constants.OBJECT_INTERNAL.equals(owner) && Constants.CONSTRUCTOR.equals(name))
                  || Constants.STRING_BUILDER_INTERNAL.equals(owner)
                  || Constants.THREAD_LOCAL_INTERNAL.equals(owner)
                  || isServiceType.test(owner);
          break;
        case INVOKESTATIC:
          if (className.equals(owner)) {
            graph.addEdge(methodId, CallGraph.methodId(name, descriptor));
          }
          allowed =
              owner.startsWith("io/btrace/")
                  || className.equals(owner)
                  || (MethodVerifier.isPrimitiveWrapper(owner) && "valueOf".equals(name));
          break;
        default:
          allowed = false;
          break;
      }
      if (!allowed) {
        Verifier.reportError("no.method.calls", owner + "." + name + descriptor);
      }
    }

    @Override
    public void visitEnd() {
      if (handler) {
        graph.addStarting(methodId);
      }
    }
  }
}
