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

import java.util.ArrayList;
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
 *       calls to {@code PerfCounters}. On the 2.x and 3.0 runtime object the call site discards the
 *       receiver; 1.x probes called them as static methods of {@code BTraceRuntime}.
 *   <li>{@code BTraceUtils.dtraceProbe} (and {@code BTraceUtils.D.probe}) become a no-op that
 *       returns 0, so that a probe compiled with them still loads. {@code @DTrace} and
 *       {@code @DTraceRef} D-scripts are ignored.
 *   <li>A class with {@code @Property} fields, which the runtime used to expose as an MBean,
 *       registers itself with {@code PropertyMBeans} in {@code btrace-jmx} when the probe starts.
 *   <li>Every other {@code BTraceUtils} call becomes a call to the core DSL or to the extension
 *       service that replaced it ({@link BTraceUtilsCalls}).
 * </ul>
 *
 * <p>A probe that uses the method profiler ({@code BTraceUtils.Profiling} or a {@code Profiler}
 * field), which was removed in 3.1.0, is refused with a {@link io.btrace.core.VerifierException}.
 * Every probe passes through here, trusted or not, so the check cannot be skipped.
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
  private static final String BTRACE_UTILS_PROFILING = BTRACE_UTILS + "$Profiling";
  private static final String PROFILER_DESC = "Lio/btrace/core/Profiler;";
  private static final String RUNTIME_BRIDGE = "io/btrace/core/BTraceRuntimeBridge";
  private static final String RUNTIME_BRIDGE_DESC = "L" + RUNTIME_BRIDGE + ";";
  // where ProbeUpgradeVisitor_1_2 points the static runtime calls of 1.x probes
  private static final String RUNTIME_STATIC = Constants.BTRACERT_INTERNAL;

  private static final String ANNOTATIONS = "Lio/btrace/core/annotations/";
  private static final String PROPERTY_DESC = ANNOTATIONS + "Property;";
  private static final String DTRACE_DESC = ANNOTATIONS + "DTrace;";
  private static final String DTRACE_REF_DESC = ANNOTATIONS + "DTraceRef;";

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
              "putPerfString",
              "getPerfDouble",
              "putPerfDouble"));

  private LegacyExtensionUsageRewriter() {}

  /**
   * Rewrites a probe class file, logging what it drops.
   *
   * @return the rewritten class bytes, or {@code bytes} itself when nothing needed rewriting
   */
  static byte[] rewrite(byte[] bytes) {
    return rewrite(bytes, true);
  }

  /**
   * Rewrites a probe class file.
   *
   * @param report whether to log what is dropped; off for a second copy of a probe already
   *     reported, such as the data holder class of a persisted probe
   * @return the rewritten class bytes, or {@code bytes} itself when nothing needed rewriting
   */
  static byte[] rewrite(byte[] bytes, boolean report) {
    if (bytes == null || bytes.length == 0) {
      return bytes;
    }
    return rewrite(bytes, report, remapsFieldType(bytes));
  }

  /**
   * Whether rewriting this probe class turns its {@code java.lang.reflect.Field} into {@code
   * FieldRef} (see {@link BTraceUtilsCalls}). A persisted probe asks this of its full class and
   * passes the answer to {@link #rewrite(byte[], boolean, boolean)} for both of its classes.
   */
  static boolean remapsFieldType(byte[] bytes) {
    if (bytes == null || bytes.length == 0) {
      return false;
    }
    ClassNode cn = new ClassNode(Opcodes.ASM9);
    new ClassReader(bytes).accept(cn, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    return BTraceUtilsCalls.remapsFieldType(cn, BTraceUtilsCalls.INSTALLED);
  }

  /**
   * Rewrites a probe class file with the {@code Field} decision made by the caller.
   *
   * @param report whether to log what is dropped
   * @param remapField whether {@code java.lang.reflect.Field} becomes {@code FieldRef}, from {@link
   *     #remapsFieldType}
   * @return the rewritten class bytes, or {@code bytes} itself when nothing needed rewriting
   */
  static byte[] rewrite(byte[] bytes, boolean report, boolean remapField) {
    if (bytes == null || bytes.length == 0) {
      return bytes;
    }
    ClassNode cn = new ClassNode(Opcodes.ASM9);
    new ClassReader(bytes).accept(cn, 0);
    if (!rewrite(cn, report, remapField)) {
      return bytes;
    }
    ClassWriter cw;
    if ((cn.version & 0xFFFF) < Opcodes.V1_7) {
      // invokedynamic needs class file version 51; such classes also need stack map frames
      cn.version = Opcodes.V1_7;
      cw = InstrumentUtils.newClassWriter(true, true);
    } else {
      // Every replacement keeps the stack shape at frame boundaries; only the maximum stack depth
      // can grow, by the start actions.
      cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    }
    cn.accept(cw);
    return cw.toByteArray();
  }

  /**
   * Rewrites a probe class in place, logging what it drops.
   *
   * @return whether anything was changed
   */
  static boolean rewrite(ClassNode cn) {
    return rewrite(cn, true, BTraceUtilsCalls.remapsFieldType(cn, BTraceUtilsCalls.INSTALLED));
  }

  private static boolean rewrite(ClassNode cn, boolean report, boolean remapField) {
    refuseProfiler(cn);
    boolean changed = false;
    boolean dtraceCalls = false;
    MethodNode clinit = null;
    for (MethodNode mn : cn.methods) {
      if ("<clinit>".equals(mn.name)) {
        clinit = mn;
      }
      int result = rewriteCalls(mn);
      changed |= (result & CHANGED) != 0;
      dtraceCalls |= (result & DTRACE) != 0;
    }
    boolean dtraceScript =
        annotationValue(cn.visibleAnnotations, DTRACE_DESC) != null
            || annotationValue(cn.invisibleAnnotations, DTRACE_DESC) != null
            || annotationValue(cn.visibleAnnotations, DTRACE_REF_DESC) != null
            || annotationValue(cn.invisibleAnnotations, DTRACE_REF_DESC) != null;
    if (report && (dtraceCalls || dtraceScript)) {
      String what =
          dtraceCalls && dtraceScript
              ? "its dtraceProbe calls do nothing and return 0, and its @DTrace/@DTraceRef"
                  + " D-script is ignored"
              : dtraceCalls
                  ? "its dtraceProbe calls do nothing and return 0"
                  : "its @DTrace/@DTraceRef D-script is ignored";
      log.warn("Probe {} uses DTrace, which BTrace no longer supports; {}", cn.name, what);
    }
    if (clinit != null) {
      changed |= addStartActions(cn, clinit, report);
    }
    // the remaining BTraceUtils calls go to the core DSL and the extensions that replaced them
    changed |=
        BTraceUtilsCalls.rewrite(
            cn, BTraceUtilsCalls.INSTALLED, BTraceUtilsCalls.inAgent(), remapField);
    return changed;
  }

  private static final int CHANGED = 1;
  private static final int DTRACE = 2;

  /** Refuses a probe that uses the method profiler, which was removed in 3.1.0. */
  private static void refuseProfiler(ClassNode cn) {
    for (FieldNode fn : cn.fields) {
      if (fn.desc.contains(PROFILER_DESC)) {
        Verifier.reportError("profiler.removed", cn.name + "." + fn.name);
      }
    }
    for (MethodNode mn : cn.methods) {
      if (mn.desc.contains(PROFILER_DESC)) {
        Verifier.reportError("profiler.removed", cn.name + "." + mn.name + mn.desc);
      }
      for (AbstractInsnNode insn : mn.instructions) {
        if (insn instanceof MethodInsnNode
            && BTRACE_UTILS_PROFILING.equals(((MethodInsnNode) insn).owner)) {
          MethodInsnNode min = (MethodInsnNode) insn;
          Verifier.reportError("profiler.removed", "Profiling." + min.name + min.desc);
        }
      }
    }
  }

  private static int rewriteCalls(MethodNode mn) {
    int result = 0;
    ListIterator<AbstractInsnNode> it = mn.instructions.iterator();
    while (it.hasNext()) {
      AbstractInsnNode insn = it.next();
      if (!(insn instanceof MethodInsnNode)) {
        continue;
      }
      MethodInsnNode min = (MethodInsnNode) insn;
      if (isDTraceProbe(min)) {
        // BTrace has no DTrace support any more: drop the arguments, last one (top of stack)
        // first, and return 0
        it.remove();
        Type[] args = Type.getArgumentTypes(min.desc);
        for (int i = args.length - 1; i >= 0; i--) {
          it.add(new InsnNode(args[i].getSize() == 2 ? Opcodes.POP2 : Opcodes.POP));
        }
        it.add(new InsnNode(Opcodes.ICONST_0));
        result |= CHANGED | DTRACE;
        continue;
      }
      AbstractInsnNode replacement = replacementFor(min);
      if (replacement != null) {
        it.set(replacement);
        result |= CHANGED;
      }
    }
    return result;
  }

  private static boolean isDTraceProbe(MethodInsnNode min) {
    return min.getOpcode() == Opcodes.INVOKESTATIC
        && ((BTRACE_UTILS.equals(min.owner) && "dtraceProbe".equals(min.name))
            || (BTRACE_UTILS_D.equals(min.owner) && "probe".equals(min.name))
            // 1.x D.probe, after ProbeUpgradeVisitor_1_2 folded the nested classes into BTraceUtils
            || (BTRACE_UTILS.equals(min.owner) && "probe".equals(min.name)));
  }

  private static AbstractInsnNode replacementFor(MethodInsnNode min) {
    if (min.getOpcode() == Opcodes.INVOKESTATIC) {
      if ((BTRACE_UTILS.equals(min.owner) || BTRACE_UTILS_COUNTERS.equals(min.owner))
          && PERF_READS.contains(min.name)) {
        return ExtensionCalls.call(min.name, min.desc, JVMSTAT_SERVICE, 0);
      }
      if (RUNTIME_STATIC.equals(min.owner) && PERF_COUNTER_METHODS.contains(min.name)) {
        // 1.x: static methods with the service's own parameters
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

  private static boolean addStartActions(ClassNode cn, MethodNode clinit, boolean report) {
    if (!hasPropertyFields(cn) || contains(clinit, JMX_SERVICE, "register")) {
      return false;
    }
    // the preprocessor starts the runtime before every return of the static initializer, so
    // register on each of those paths
    List<AbstractInsnNode> starts = runtimeStarts(clinit);
    if (starts.isEmpty()) {
      if (report) {
        log.warn(
            "Probe {} has @Property fields but no runtime start; not exposing them as an MBean",
            cn.name);
      }
      return false;
    }
    for (AbstractInsnNode start : starts) {
      InsnList actions = new InsnList();
      actions.add(new LdcInsnNode(Type.getObjectType(cn.name)));
      actions.add(ExtensionCalls.call("register", "(Ljava/lang/Class;)V", JMX_SERVICE, 0));
      clinit.instructions.insertBefore(start, actions);
    }
    return true;
  }

  private static List<AbstractInsnNode> runtimeStarts(MethodNode clinit) {
    List<AbstractInsnNode> starts = new ArrayList<>();
    for (AbstractInsnNode n = clinit.instructions.getFirst(); n != null; n = n.getNext()) {
      if (n instanceof MethodInsnNode) {
        MethodInsnNode min = (MethodInsnNode) n;
        if ("start".equals(min.name)
            && (RUNTIME_BRIDGE.equals(min.owner) || RUNTIME_STATIC.equals(min.owner))) {
          starts.add(min);
        }
      }
    }
    return starts;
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
