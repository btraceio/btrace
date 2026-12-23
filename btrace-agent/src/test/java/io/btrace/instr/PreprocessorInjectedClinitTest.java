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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * An injected service read in the static initializer (a script that does its work once, like the
 * JStack and JInfo samples) must become the service lookup, as it does in handlers. The field
 * itself is removed from the probe class, so a read left as GETSTATIC fails with NoSuchFieldError.
 */
class PreprocessorInjectedClinitTest {
  private static final String PROBE = "TestClinitProbe";
  private static final String SERVICE_DESC = "Lio/btrace/utils/TextService;";

  @Test
  void injectedReadsInStaticInitializerBecomeServiceLookups() {
    assertServiceLookupsInClinit("text");
  }

  /**
   * The agent adds its own static field {@code runtime} and sets it up in {@code <clinit>}; an
   * injected field with the same name (the Timers sample has one) must not capture those accesses.
   */
  @Test
  void injectedFieldNamedRuntimeLeavesGeneratedRuntimeFieldAlone() {
    MethodNode clinit = assertServiceLookupsInClinit("runtime");
    boolean runtimeFieldUsed = false;
    for (AbstractInsnNode n = clinit.instructions.getFirst(); n != null; n = n.getNext()) {
      if (n instanceof FieldInsnNode && ((FieldInsnNode) n).name.equals("runtime")) {
        assertEquals(Constants.BTRACERTBRIDGE_DESC, ((FieldInsnNode) n).desc);
        runtimeFieldUsed = true;
      }
    }
    assertTrue(runtimeFieldUsed, "the generated runtime field is set up in <clinit>");
  }

  private static MethodNode assertServiceLookupsInClinit(String field) {
    ClassNode cn = probeReadingServiceInClinit(field);
    new Preprocessor().process(cn);

    MethodNode clinit = method(cn, "<clinit>");
    List<InvokeDynamicInsnNode> lookups = new ArrayList<>();
    for (AbstractInsnNode n = clinit.instructions.getFirst(); n != null; n = n.getNext()) {
      if (n instanceof FieldInsnNode) {
        FieldInsnNode fin = (FieldInsnNode) n;
        assertTrue(
            !(fin.owner.equals(PROBE) && fin.name.equals(field) && fin.desc.equals(SERVICE_DESC)),
            "injected field still read directly in <clinit>");
      }
      if (n instanceof InvokeDynamicInsnNode) {
        InvokeDynamicInsnNode indy = (InvokeDynamicInsnNode) n;
        if (indy.bsm.getName().equals("bootstrapFieldGet")) {
          lookups.add(indy);
        }
      }
      // no cached local: a branch could skip the store and leave the local unset
      if (n instanceof VarInsnNode) {
        assertTrue(n.getOpcode() != Opcodes.ASTORE || !isAfterLookup(n), "service cached");
      }
    }
    assertEquals(2, lookups.size(), "one lookup per read");
    for (InvokeDynamicInsnNode indy : lookups) {
      assertEquals(field, indy.name);
      assertEquals("()" + SERVICE_DESC, indy.desc);
    }
    return clinit;
  }

  private static boolean isAfterLookup(AbstractInsnNode store) {
    AbstractInsnNode prev = store.getPrevious();
    return prev != null
        && prev.getOpcode() == Opcodes.DUP
        && prev.getPrevious() instanceof InvokeDynamicInsnNode;
  }

  private static MethodNode method(ClassNode cn, String name) {
    for (MethodNode mn : cn.methods) {
      if (mn.name.equals(name)) {
        return mn;
      }
    }
    throw new AssertionError("no method " + name);
  }

  /** {@code static { f.toHexString(1); f.toHexString(2); }} with an injected {@code f}. */
  private static ClassNode probeReadingServiceInClinit(String field) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, PROBE, null, "java/lang/Object", null);
    cw.visitAnnotation("Lio/btrace/core/annotations/BTrace;", true).visitEnd();
    FieldVisitor fv =
        cw.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC, field, SERVICE_DESC, null, null);
    fv.visitAnnotation("Lio/btrace/core/annotations/Injected;", true).visitEnd();
    fv.visitEnd();
    MethodVisitor mv = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
    mv.visitCode();
    for (int i = 1; i <= 2; i++) {
      mv.visitFieldInsn(Opcodes.GETSTATIC, PROBE, field, SERVICE_DESC);
      mv.visitInsn(Opcodes.ICONST_0 + i);
      mv.visitMethodInsn(
          Opcodes.INVOKEINTERFACE,
          "io/btrace/utils/TextService",
          "toHexString",
          "(I)Ljava/lang/String;",
          true);
      mv.visitInsn(Opcodes.POP);
    }
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
    cw.visitEnd();
    ClassNode cn = new ClassNode(Opcodes.ASM9);
    new ClassReader(cw.toByteArray()).accept(cn, 0);
    return cn;
  }
}
