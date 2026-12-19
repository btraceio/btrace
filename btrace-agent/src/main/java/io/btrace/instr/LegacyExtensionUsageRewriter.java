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

import static io.btrace.instr.ExtensionCalls.JMX_SERVICE;
import static io.btrace.instr.ExtensionCalls.JVMSTAT_SERVICE;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Rewrites the ways a probe used jvmstat perf counters and the {@code @Property} MBean while they
 * were part of the BTrace core into calls to the extensions that now provide them, and disables the
 * DTrace support BTrace no longer has.
 *
 * <ul>
 *   <li>{@code BTraceUtils.perfInt/perfLong/perfString} (and {@code BTraceUtils.Counters}) become
 *       calls to {@code PerfCounters} in {@code btrace-jvmstat}.
 *   <li>The perf counter methods of the runtime ({@code newPerfCounter}, {@code getPerf*}, {@code
 *       putPerf*}), which preprocessed {@code @Export} fields of persisted probes call, become
 *       calls to {@code PerfCounters}; the runtime object stays on the stack and is discarded by
 *       the call site.
 *   <li>{@code BTraceUtils.dtraceProbe} (and {@code BTraceUtils.D.probe}) become a no-op that
 *       returns 0, so that a probe compiled with them still loads. {@code @DTrace} and
 *       {@code @DTraceRef} D-scripts are ignored.
 *   <li>A class with {@code @Property} fields, which the runtime used to expose as an MBean,
 *       registers itself with {@code PropertyMBeans} in {@code btrace-jmx} when the probe starts.
 * </ul>
 *
 * <p>The rewrite expects preprocessed bytecode: the start actions are inserted just before the
 * runtime is started in the static initializer. It runs at the end of preprocessing and again when
 * a persisted probe is loaded, so it is idempotent: a start action already present is not added
 * again, and the legacy calls it replaces are gone after the first pass.
 */
final class LegacyExtensionUsageRewriter {
  private static final Logger log = LoggerFactory.getLogger(LegacyExtensionUsageRewriter.class);

  private static final String BTRACE_UTILS = "io/btrace/core/BTraceUtils";
  private static final String BTRACE_UTILS_COUNTERS = BTRACE_UTILS + "$Counters";
  private static final String BTRACE_UTILS_D = BTRACE_UTILS + "$D";
  private static final String RUNTIME_BRIDGE = "io/btrace/core/BTraceRuntimeBridge";
  private static final String RUNTIME_BRIDGE_DESC = "L" + RUNTIME_BRIDGE + ";";

  private static final String ANNOTATIONS = "Lio/btrace/core/annotations/";
  private static final String PROPERTY_DESC = ANNOTATIONS + "Property;";
  private static final String DTRACE_DESC = ANNOTATIONS + "DTrace;";
  private static final String DTRACE_REF_DESC = ANNOTATIONS + "DTraceRef;";

  private static volatile boolean dtraceWarned;

  private static final Set<String> PERF_READS =
      new HashSet<>(Arrays.asList("perfInt", "perfLong", "perfString"));
  private static final Set<String> PERF_COUNTER_METHODS =
      new HashSet<>(
          Arrays.asList(
              "newPerfCounter",
              "getPerfInt",
              "putPerfInt",
              "getPerfFloat",
              "putPerfFloat",
              "getPerfLong",
              "putPerfLong",
              "getPerfString",
              "putPerfString"));

  private LegacyExtensionUsageRewriter() {}

  /**
   * Rewrites a probe class file.
   *
   * @return the rewritten class bytes, or {@code bytes} itself when nothing needed rewriting
   */
  static byte[] rewrite(byte[] bytes) {
    if (bytes == null || bytes.length == 0) {
      return bytes;
    }
    ClassNode cn = new ClassNode(Opcodes.ASM9);
    new ClassReader(bytes).accept(cn, 0);
    if (!rewrite(cn)) {
      return bytes;
    }
    // Every replacement keeps the stack shape at frame boundaries; only the maximum stack depth
    // can grow, by the start actions.
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cn.accept(cw);
    return cw.toByteArray();
  }

  /**
   * Rewrites a probe class in place.
   *
   * @return whether anything was changed
   */
  static boolean rewrite(ClassNode cn) {
    boolean changed = false;
    MethodNode clinit = null;
    for (MethodNode mn : cn.methods) {
      if ("<clinit>".equals(mn.name)) {
        clinit = mn;
      }
      changed |= rewriteCalls(cn, mn);
    }
    if (annotationValue(cn.visibleAnnotations, DTRACE_DESC) != null
        || annotationValue(cn.invisibleAnnotations, DTRACE_DESC) != null
        || annotationValue(cn.visibleAnnotations, DTRACE_REF_DESC) != null
        || annotationValue(cn.invisibleAnnotations, DTRACE_REF_DESC) != null) {
      warnDTrace(cn, "its @DTrace/@DTraceRef D-script is ignored");
    }
    if (clinit != null) {
      changed |= addStartActions(cn, clinit);
    }
    return changed;
  }

  private static boolean rewriteCalls(ClassNode cn, MethodNode mn) {
    boolean changed = false;
    ListIterator<AbstractInsnNode> it = mn.instructions.iterator();
    while (it.hasNext()) {
      AbstractInsnNode insn = it.next();
      if (!(insn instanceof MethodInsnNode)) {
        continue;
      }
      MethodInsnNode min = (MethodInsnNode) insn;
      if (isDTraceProbe(min)) {
        // BTrace has no DTrace support any more: drop the arguments, return 0
        warnDTrace(cn, "its dtraceProbe calls do nothing");
        it.remove();
        for (Type arg : Type.getArgumentTypes(min.desc)) {
          it.add(new InsnNode(arg.getSize() == 2 ? Opcodes.POP2 : Opcodes.POP));
        }
        it.add(new InsnNode(Opcodes.ICONST_0));
        changed = true;
        continue;
      }
      AbstractInsnNode replacement = replacementFor(min);
      if (replacement != null) {
        it.set(replacement);
        changed = true;
      }
    }
    return changed;
  }

  private static boolean isDTraceProbe(MethodInsnNode min) {
    return min.getOpcode() == Opcodes.INVOKESTATIC
        && ((BTRACE_UTILS.equals(min.owner) && "dtraceProbe".equals(min.name))
            || (BTRACE_UTILS_D.equals(min.owner) && "probe".equals(min.name)));
  }

  private static void warnDTrace(ClassNode cn, String what) {
    if (!dtraceWarned) {
      dtraceWarned = true;
      log.warn("Probe {} uses DTrace, which BTrace no longer supports; {}", cn.name, what);
    } else {
      log.debug("Probe {} uses DTrace; {}", cn.name, what);
    }
  }

  private static AbstractInsnNode replacementFor(MethodInsnNode min) {
    if (min.getOpcode() == Opcodes.INVOKESTATIC) {
      if ((BTRACE_UTILS.equals(min.owner) || BTRACE_UTILS_COUNTERS.equals(min.owner))
          && PERF_READS.contains(min.name)) {
        return ExtensionCalls.call(min.name, min.desc, JVMSTAT_SERVICE, 0);
      }
      return null;
    }
    if (RUNTIME_BRIDGE.equals(min.owner) && PERF_COUNTER_METHODS.contains(min.name)) {
      // the receiver (the runtime) is on the stack below the arguments; the call site drops it
      String desc = "(" + RUNTIME_BRIDGE_DESC + min.desc.substring(1);
      return ExtensionCalls.call(min.name, desc, JVMSTAT_SERVICE, 1);
    }
    return null;
  }

  private static boolean addStartActions(ClassNode cn, MethodNode clinit) {
    InsnList actions = new InsnList();
    if (hasPropertyFields(cn) && !contains(clinit, JMX_SERVICE, "register")) {
      actions.add(new LdcInsnNode(Type.getObjectType(cn.name)));
      actions.add(ExtensionCalls.call("register", "(Ljava/lang/Class;)V", JMX_SERVICE, 0));
    }
    if (actions.size() == 0) {
      return false;
    }
    AbstractInsnNode start = findRuntimeStart(clinit);
    if (start == null) {
      log.warn(
          "Probe {} has @Property fields but no runtime start; not exposing them as an MBean",
          cn.name);
      return false;
    }
    clinit.instructions.insertBefore(start, actions);
    return true;
  }

  private static AbstractInsnNode findRuntimeStart(MethodNode clinit) {
    for (AbstractInsnNode n = clinit.instructions.getFirst(); n != null; n = n.getNext()) {
      if (n instanceof MethodInsnNode) {
        MethodInsnNode min = (MethodInsnNode) n;
        if (RUNTIME_BRIDGE.equals(min.owner) && "start".equals(min.name)) {
          return min;
        }
      }
    }
    return null;
  }

  private static boolean contains(MethodNode mn, String service, String method) {
    for (AbstractInsnNode n = mn.instructions.getFirst(); n != null; n = n.getNext()) {
      if (ExtensionCalls.isCall(n, service, method)) {
        return true;
      }
    }
    return false;
  }

  private static boolean hasPropertyFields(ClassNode cn) {
    for (FieldNode fn : cn.fields) {
      if (annotated(fn.visibleAnnotations, PROPERTY_DESC)
          || annotated(fn.invisibleAnnotations, PROPERTY_DESC)) {
        return true;
      }
    }
    return false;
  }

  private static boolean annotated(List<AnnotationNode> annotations, String desc) {
    if (annotations != null) {
      for (AnnotationNode an : annotations) {
        if (desc.equals(an.desc)) {
          return true;
        }
      }
    }
    return false;
  }

  private static String annotationValue(List<AnnotationNode> annotations, String desc) {
    if (annotations == null) {
      return null;
    }
    for (AnnotationNode an : annotations) {
      if (desc.equals(an.desc) && an.values != null) {
        for (int i = 0; i + 1 < an.values.size(); i += 2) {
          if ("value".equals(an.values.get(i))) {
            return String.valueOf(an.values.get(i + 1));
          }
        }
      }
    }
    return null;
  }
}
