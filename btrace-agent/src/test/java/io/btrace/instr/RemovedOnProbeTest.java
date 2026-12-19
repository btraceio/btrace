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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.objectweb.asm.Opcodes.ACC_PUBLIC;
import static org.objectweb.asm.Opcodes.ACC_STATIC;
import static org.objectweb.asm.Opcodes.RETURN;
import static org.objectweb.asm.Opcodes.V1_8;

import io.btrace.core.SharedSettings;
import io.btrace.core.VerifierException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;

/**
 * {@code @OnProbe} was removed in 3.1.0. A probe compiled against an earlier version that still
 * uses it is refused, instead of loading with its handlers silently ignored.
 */
class RemovedOnProbeTest {
  private final BTraceProbeFactory factory = new BTraceProbeFactory(new SharedSettings());

  private static byte[] probeWith(String annotationPackage) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
    cw.visit(V1_8, ACC_PUBLIC, "test/Probe", null, "java/lang/Object", null);
    cw.visitAnnotation("L" + annotationPackage + "/BTrace;", true).visitEnd();
    MethodVisitor mv = cw.visitMethod(ACC_PUBLIC | ACC_STATIC, "handler", "()V", null, null);
    AnnotationVisitor av = mv.visitAnnotation("L" + annotationPackage + "/OnProbe;", true);
    av.visit("namespace", "java.net.socket");
    av.visit("name", "bind");
    av.visitEnd();
    mv.visitCode();
    mv.visitInsn(RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  private void assertRefused(byte[] code) {
    BTraceProbe probe = factory.createProbe(code);
    VerifierException e = assertThrows(VerifierException.class, probe::checkVerified);
    assertTrue(e.getMessage().contains("@OnProbe is no longer supported"), e.getMessage());
  }

  @Test
  void plainProbeUsingOnProbeIsRefused() {
    assertRefused(probeWith("io/btrace/core/annotations"));
  }

  @Test
  void plainProbeCompiledBy2xUsingOnProbeIsRefused() {
    assertRefused(probeWith("org/openjdk/btrace/core/annotations"));
  }

  /** Writes the start of a version 3 pack, up to and including the {@code @OnProbe} count. */
  private static byte[] packHeader(int onProbes) throws IOException {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    DataOutputStream out = new DataOutputStream(bos);
    out.writeInt(3); // version
    out.writeUTF("test.Probe");
    out.writeInt(0); // services
    out.writeInt(0); // @OnMethod handlers
    out.writeInt(onProbes);
    return bos.toByteArray();
  }

  @Test
  void packWithOnProbeHandlersIsRefused() throws IOException {
    BTraceProbePersisted pack = new BTraceProbePersisted(factory);
    IOException e =
        assertThrows(
            IOException.class,
            () -> pack.read(new DataInputStream(new ByteArrayInputStream(packHeader(1)))));
    assertTrue(e.getMessage().contains("@OnProbe is no longer supported"), e.getMessage());
  }

  @Test
  void packsAreWrittenWithAnEmptyOnProbeSlot() throws IOException {
    BTraceProbePersisted written = BTraceProbePersisted.from(factory.createProbe(emptyProbe()));
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    written.write(new DataOutputStream(bos));
    DataInputStream in = new DataInputStream(new ByteArrayInputStream(bos.toByteArray()));
    assertEquals(BTraceProbePersisted.MAGIC, in.readInt());
    assertEquals(3, in.readInt());
    in.readUTF(); // class name
    assertEquals(0, in.readInt()); // services
    assertEquals(0, in.readInt()); // @OnMethod handlers
    assertEquals(0, in.readInt()); // @OnProbe slot
  }

  /** A valid probe with no handlers at all. */
  private static byte[] emptyProbe() {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
    cw.visit(V1_8, ACC_PUBLIC, "test/Probe", null, "java/lang/Object", null);
    cw.visitAnnotation(Constants.BTRACE_DESC, true).visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }
}
