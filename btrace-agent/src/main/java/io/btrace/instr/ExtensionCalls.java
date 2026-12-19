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

import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;

/**
 * Emits call sites that call a method of an extension service directly, through {@code
 * ExtensionIndy.bootstrapServiceCall}. Used for features that moved out of the BTrace core into
 * extensions: perf counters ({@code btrace-jvmstat}) and the {@code @Property} MBean ({@code
 * btrace-jmx}).
 */
final class ExtensionCalls {
  /** Service of the {@code btrace-jvmstat} extension: perf counters and {@code @Export}. */
  static final String JVMSTAT_SERVICE = "io.btrace.jvmstat.PerfCounters";

  /** Service of the {@code btrace-jmx} extension: the {@code @Property} MBean. */
  static final String JMX_SERVICE = "io.btrace.jmx.PropertyMBeans";

  static final String INDY_OWNER = "io/btrace/runtime/ExtensionIndy";
  static final String SERVICE_CALL_BSM = "bootstrapServiceCall";

  private static final Handle SERVICE_CALL =
      new Handle(
          Opcodes.H_INVOKESTATIC,
          INDY_OWNER,
          SERVICE_CALL_BSM,
          "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
              + "Ljava/lang/String;Ljava/lang/Integer;)Ljava/lang/invoke/CallSite;",
          false);

  private ExtensionCalls() {}

  /**
   * A call to {@code service.method}, taking its arguments from the stack.
   *
   * @param method the service method name
   * @param desc the call site descriptor: {@code dropLeading} discarded parameters, then the
   *     service method's parameters and return type
   * @param service the service interface name
   * @param dropLeading how many leading arguments the call site discards
   */
  static InvokeDynamicInsnNode call(String method, String desc, String service, int dropLeading) {
    return new InvokeDynamicInsnNode(method, desc, SERVICE_CALL, service, dropLeading);
  }

  /** Whether {@code insn} is a call to {@code service.method} emitted by {@link #call}. */
  static boolean isCall(AbstractInsnNode insn, String service, String method) {
    if (!(insn instanceof InvokeDynamicInsnNode)) {
      return false;
    }
    InvokeDynamicInsnNode indy = (InvokeDynamicInsnNode) insn;
    return INDY_OWNER.equals(indy.bsm.getOwner())
        && SERVICE_CALL_BSM.equals(indy.bsm.getName())
        && method.equals(indy.name)
        && indy.bsmArgs.length > 0
        && service.equals(indy.bsmArgs[0]);
  }
}
