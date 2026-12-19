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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** What the preprocessor makes of {@code @Export} fields: calls to the btrace-jvmstat service. */
class ExportPreprocessingTest extends InstrumentorTestBase {
  private static final String PREFIX = "btrace.traces/ExportTest.";

  @Test
  void exportFieldsBecomeJvmstatCounters() throws Exception {
    loadTrace("ExportTest");
    ClassNode cn = new ClassNode();
    new ClassReader(traceCode).accept(cn, 0);

    List<String> created = new ArrayList<>();
    for (AbstractInsnNode n : method(cn, "<clinit>").instructions) {
      if (ExtensionCalls.isCall(n, ExtensionCalls.JVMSTAT_SERVICE, "newPerfCounter")) {
        // newPerfCounter(value, name, desc): the name is pushed just before the descriptor
        created.add(
            ((LdcInsnNode) n.getPrevious().getPrevious()).cst
                + " "
                + ((LdcInsnNode) n.getPrevious()).cst);
      }
    }
    // the counters are named after the declared probe class, not the renamed one the agent loads
    assertTrue(created.contains(PREFIX + "x I"), created.toString());
    assertTrue(created.contains(PREFIX + "y D"), created.toString());
    assertTrue(created.contains(PREFIX + "name Ljava/lang/String;"), created.toString());
    assertTrue(created.contains(PREFIX + "z J"), created.toString());

    // the field write in the handler becomes a counter write; no field access is left
    MethodNode handler = null;
    for (MethodNode mn : cn.methods) {
      if (mn.name.endsWith("testArgs")) {
        handler = mn;
      }
    }
    assertNotNull(handler, "no testArgs handler");
    List<String> handlerCalls = new ArrayList<>();
    for (AbstractInsnNode n : handler.instructions) {
      if (n instanceof InvokeDynamicInsnNode
          && ExtensionCalls.isCall(
              n, ExtensionCalls.JVMSTAT_SERVICE, ((InvokeDynamicInsnNode) n).name)) {
        handlerCalls.add(((InvokeDynamicInsnNode) n).name + ((InvokeDynamicInsnNode) n).desc);
      }
      if (n instanceof FieldInsnNode) {
        assertTrue(!((FieldInsnNode) n).name.equals("name"), "the @Export field is still accessed");
      }
    }
    assertTrue(
        handlerCalls.contains("putPerfString(Ljava/lang/String;Ljava/lang/String;)V"),
        handlerCalls.toString());
    assertEquals(1, count(handlerCalls, "putPerfString"));
  }

  private static MethodNode method(ClassNode cn, String name) {
    for (MethodNode mn : cn.methods) {
      if (mn.name.equals(name)) {
        return mn;
      }
    }
    throw new AssertionError("no method " + name);
  }

  private static int count(List<String> calls, String prefix) {
    int n = 0;
    for (String c : calls) {
      if (c.startsWith(prefix)) {
        n++;
      }
    }
    return n;
  }
}
