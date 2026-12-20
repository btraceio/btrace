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
package io.btrace.agent;

import io.btrace.extension.RewrittenProbe;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * An extension service a probe uses, as linked by the invokedynamic call sites in the probe's
 * processed bytecode: an {@code @Injected} field read through {@code
 * ExtensionIndy.bootstrapFieldGet}, or a direct service call through {@code
 * ExtensionIndy.bootstrapServiceCall}, which BTrace emits for features that moved into extensions
 * (perf counters, the {@code @Property} MBean). A direct call is always required.
 */
final class InjectedServiceUse {
  private static final String INDY_OWNER = "io/btrace/runtime/ExtensionIndy";
  private static final String INDY_NAME = "bootstrapFieldGet";
  private static final String SERVICE_CALL_NAME = "bootstrapServiceCall";

  final String fieldName;
  final String serviceClassName;
  final int optionalFlag;
  final String injectMode;
  // a direct service call rather than an @Injected field; fieldName is then the called method
  final boolean directCall;

  InjectedServiceUse(
      String fieldName, String serviceClassName, int optionalFlag, String injectMode) {
    this(fieldName, serviceClassName, optionalFlag, injectMode, false);
  }

  InjectedServiceUse(
      String fieldName,
      String serviceClassName,
      int optionalFlag,
      String injectMode,
      boolean directCall) {
    this.fieldName = fieldName;
    this.serviceClassName = serviceClassName;
    this.optionalFlag = optionalFlag;
    this.injectMode = injectMode;
    this.directCall = directCall;
  }

  /**
   * Lists the services the probe class uses: one entry per injected field, and one per service it
   * calls directly.
   */
  static List<InjectedServiceUse> scan(byte[] classBytes) {
    Map<String, InjectedServiceUse> uses = new LinkedHashMap<>();
    if (classBytes == null) {
      return new ArrayList<>();
    }
    new ClassReader(classBytes)
        .accept(
            new ClassVisitor(Opcodes.ASM9) {
              @Override
              public MethodVisitor visitMethod(
                  int access, String name, String desc, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                  @Override
                  public void visitInvokeDynamicInsn(
                      String name, String desc, Handle bsm, Object... bsmArgs) {
                    if (INDY_OWNER.equals(bsm.getOwner())
                        && INDY_NAME.equals(bsm.getName())
                        && bsmArgs.length >= 5) {
                      uses.putIfAbsent(
                          name,
                          new InjectedServiceUse(
                              name,
                              String.valueOf(bsmArgs[0]),
                              bsmArgs[3] instanceof Integer ? (Integer) bsmArgs[3] : 0,
                              String.valueOf(bsmArgs[4])));
                    } else if (INDY_OWNER.equals(bsm.getOwner())
                        && SERVICE_CALL_NAME.equals(bsm.getName())
                        && bsmArgs.length >= 1) {
                      String service = String.valueOf(bsmArgs[0]);
                      uses.putIfAbsent(
                          "call:" + service,
                          new InjectedServiceUse(name, service, 0, "THROW", true));
                    }
                  }
                };
              }
            },
            ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    return new ArrayList<>(uses.values());
  }

  /**
   * Whether the probe class carries {@link RewrittenProbe}: the agent rewrote its {@code
   * BTraceUtils} calls, so {@code compat=btrace2} applies to it.
   */
  static boolean isRewrittenProbe(byte[] classBytes) {
    if (classBytes == null) {
      return false;
    }
    boolean[] found = {false};
    new ClassReader(classBytes)
        .accept(
            new ClassVisitor(Opcodes.ASM9) {
              @Override
              public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                if (RewrittenProbe.DESCRIPTOR.equals(desc)) {
                  found[0] = true;
                }
                return null;
              }
            },
            ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    return found[0];
  }
}
