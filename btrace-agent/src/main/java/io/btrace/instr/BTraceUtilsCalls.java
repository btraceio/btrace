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

import io.btrace.extension.ExtensionDescriptorDTO;
import io.btrace.extension.ExtensionLoader;
import io.btrace.extension.PermissionPolicy;
import io.btrace.extension.RewrittenProbe;
import io.btrace.extension.impl.ExtensionBridgeImpl;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LocalVariableNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Rewrites the {@code BTraceUtils} calls of a probe into calls to the core DSL and to the extension
 * services that took over each method in 3.1.0, using {@link BTraceUtilsCallTable}.
 *
 * <p>A core DSL target becomes an {@code invokedynamic} call bound by {@code BTraceBootstrap}, like
 * the calls the compiler emits for {@code io.btrace.BTrace}. An extension target becomes a direct
 * service call ({@link ExtensionCalls}), linked and checked against the extension policy like an
 * {@code @Injected} service. {@code BTraceUtils} itself no longer exists at run time (the compiler
 * reads a stub of it), so in the agent a probe with a call whose extension is not installed is
 * refused, naming the extensions it needs. Outside the agent (the compiler writing a probe pack) no
 * extension is loaded; such calls stay, and the agent rewrites the pack again when it loads it.
 *
 * <p>In a probe that calls a {@code BTraceUtils} method taking or returning {@code
 * java.lang.reflect.Field}, every {@code Field} in the class (fields, descriptors, frames, local
 * variables) becomes {@code io.btrace.reflection.FieldRef}, the type the reflection service returns
 * in place of {@code Field}, when that extension is installed ({@link #remapsFieldType}). A probe
 * that does not call those methods keeps {@code Field}, so a trusted probe can still use {@code
 * java.lang.reflect} directly; one that does both is refused. A persisted probe makes the decision
 * once, from its full class, and applies it to its data holder class too, so the two agree on the
 * type of a field.
 */
final class BTraceUtilsCalls {
  private static final Logger log = LoggerFactory.getLogger(BTraceUtilsCalls.class);

  private static final String UTILS = "io/btrace/core/BTraceUtils";
  private static final String FIELD = "java/lang/reflect/Field";
  private static final String FIELD_DESC = "L" + FIELD + ";";
  private static final String FIELD_REF = "io/btrace/reflection/FieldRef";
  private static final String FIELD_REF_DESC = "L" + FIELD_REF + ";";
  private static final String CLASS_FOR_NAME_DESC = "(Ljava/lang/String;)Ljava/lang/Class;";

  private static final Handle CORE_BOOTSTRAP =
      new Handle(
          Opcodes.H_INVOKESTATIC,
          "io/btrace/runtime/BTraceBootstrap",
          "bootstrap",
          "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;"
              + "Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;",
          false);

  /** Whether the extension providing a service interface is installed; loads it if it is. */
  static final Predicate<String> INSTALLED = BTraceUtilsCalls::installed;

  /** Whether this runs in the agent, which loads extensions; the compiler does not. */
  static boolean inAgent() {
    return ExtensionLoader.instance() != null;
  }

  private static final String COMPAT_PREFIX = "compat=";

  private static final Map<String, String[]> SERVICES = new HashMap<>();
  // owner suffix + name + descriptor -> target
  private static final Map<String, Target> BY_OWNER = new HashMap<>();
  // name + descriptor -> target; 1.x probes call nested class methods on BTraceUtils itself
  private static final Map<String, Target> BY_SIGNATURE = new HashMap<>();

  static {
    for (String[] s : BTraceUtilsCallTable.SERVICES) {
      SERVICES.put(s[0], s);
    }
    for (String entry : BTraceUtilsCallTable.ENTRIES) {
      String[] parts = entry.split(" ");
      String owner = "-".equals(parts[0]) ? "" : parts[0];
      Target t = Target.parse(parts[1], parts[2]);
      if (parts.length > 3) {
        if (!parts[3].startsWith(COMPAT_PREFIX)) {
          throw new IllegalStateException("Unknown option in " + entry);
        }
        t.compat = Target.parse(parts[1], parts[3].substring(COMPAT_PREFIX.length()));
      }
      BY_OWNER.put(owner + "." + parts[1], t);
      BY_SIGNATURE.putIfAbsent(parts[1], t);
    }
  }

  /** A replacement for one {@code BTraceUtils} method. */
  static final class Target {
    final boolean core;
    final boolean removed;
    // service interface name and extension id; null for core and removed targets
    final String service;
    final String extension;
    final String name;
    final String desc;
    final String adapter;
    // the target under compat=btrace2, when its extension is installed; null for none
    Target compat;

    private Target(
        boolean core,
        boolean removed,
        String service,
        String extension,
        String name,
        String desc,
        String adapter) {
      this.core = core;
      this.removed = removed;
      this.service = service;
      this.extension = extension;
      this.name = name;
      this.desc = desc;
      this.adapter = adapter;
    }

    static Target parse(String signature, String spec) {
      int paren = signature.indexOf('(');
      String name = signature.substring(0, paren);
      String desc = signature.substring(paren).replace(FIELD_DESC, FIELD_REF_DESC);
      if ("removed".equals(spec)) {
        return new Target(false, true, null, null, name, desc, "");
      }
      String[] p = spec.split(":", 4);
      boolean core = "core".equals(p[0]);
      int at = core ? 1 : 2;
      String[] service = core ? null : SERVICES.get(p[1]);
      if (!core && service == null) {
        throw new IllegalStateException("Unknown service in " + signature + " " + spec);
      }
      String target = p.length > at ? p[at] : name;
      String adapter = p.length > at + 1 ? p[at + 1] : "";
      if (adapter.startsWith("(")) {
        desc = adapter;
        adapter = "";
      } else if ("push0".equals(adapter) || "pushM1".equals(adapter)) {
        desc = "(I)" + Type.getReturnType(desc).getDescriptor();
      } else if ("i2l".equals(adapter)) {
        desc = desc.substring(0, desc.indexOf(')') + 1) + "I";
      } else if ("classForName".equals(adapter)) {
        desc = "(Ljava/lang/Class;" + desc.substring("(Ljava/lang/String;".length());
      }
      return new Target(
          core, false, core ? null : service[1], core ? null : service[2], target, desc, adapter);
    }
  }

  private BTraceUtilsCalls() {}

  /**
   * The replacement for a call to {@code owner.name desc}, or {@code null} if it is not a {@code
   * BTraceUtils} method.
   */
  static Target targetFor(String owner, String name, String desc) {
    if (!owner.equals(UTILS) && !owner.startsWith(UTILS + "$")) {
      return null;
    }
    Target t = entryFor(owner, name, desc);
    return t != null ? t : BY_SIGNATURE.get(name + desc);
  }

  /**
   * Whether the policy lets the extension providing {@code service} link for a rewritten probe.
   * Replaced in tests, which have no extension loader.
   */
  static Predicate<String> compatLinkable = BTraceUtilsCalls::linksForRewrittenProbe;

  /**
   * The target a call is rewritten to: its {@code compat=} target when {@code compat=btrace2} is on
   * and that target's extension is installed and allowed to link, so that the probe gets the 2.x
   * results, otherwise {@code t} itself. A compat target the policy blocks, for example with {@code
   * deny=APPLICATION_ACCESS}, is not used: the call stays with the extension it goes to without the
   * switch, so turning the switch on never makes a probe fail that works without it.
   */
  static Target underPolicy(Target t, Predicate<String> installed) {
    if (t.compat != null
        && PermissionPolicy.get().isCompatBTrace2()
        && installed.test(t.compat.service)
        && compatLinkable.test(t.compat.service)) {
      return t.compat;
    }
    return t;
  }

  /** The table entry for {@code owner.name desc} exactly, or {@code null}. */
  static Target entryFor(String owner, String name, String desc) {
    return owner.startsWith(UTILS)
        ? BY_OWNER.get(owner.substring(UTILS.length()) + "." + name + desc)
        : null;
  }

  /**
   * Rewrites the {@code BTraceUtils} calls of a probe class in place. A class in which any call was
   * rewritten is marked with {@link RewrittenProbe}, the probes {@code compat=btrace2} applies to.
   *
   * @param installed whether the extension providing a service interface is installed
   * @param refuse whether a call that cannot be rewritten refuses the probe (in the agent) or stays
   *     (in the compiler, which writes probe packs the agent rewrites again)
   * @return whether anything was changed
   * @throws VerifierException if {@code refuse} is set and a call cannot be rewritten
   */
  static boolean rewrite(ClassNode cn, Predicate<String> installed, boolean refuse) {
    return rewrite(cn, installed, refuse, remapsFieldType(cn, installed));
  }

  /**
   * Rewrites the {@code BTraceUtils} calls of a probe class in place, as {@link #rewrite(ClassNode,
   * Predicate, boolean)} does, with the {@code Field} decision made by the caller: a persisted
   * probe makes it from its full class and applies it to its data holder class too.
   *
   * @param remapField whether {@code java.lang.reflect.Field} becomes {@code FieldRef}, from {@link
   *     #remapsFieldType}
   */
  static boolean rewrite(
      ClassNode cn, Predicate<String> installed, boolean refuse, boolean remapField) {
    if (remapField && refuse) {
      refuseDirectFieldUse(cn);
    }
    Map<String, Boolean> available = new HashMap<>();
    Predicate<String> isInstalled = service -> available.computeIfAbsent(service, installed::test);
    // extension id -> methods whose calls cannot be rewritten without it
    Map<String, TreeSet<String>> missing = new TreeMap<>();
    boolean changed = false;
    for (MethodNode mn : cn.methods) {
      changed |= rewriteCalls(mn, isInstalled, missing);
    }
    if (changed) {
      markRewritten(cn);
    }
    if (remapField) {
      changed |= remapFieldType(cn);
    }
    if (!refuse) {
      return changed;
    }
    if (!missing.isEmpty()) {
      StringBuilder needed = new StringBuilder(cn.name.replace('/', '.')).append(" needs");
      String sep = " ";
      for (Map.Entry<String, TreeSet<String>> e : missing.entrySet()) {
        needed.append(sep).append(e.getKey()).append(" (").append(String.join(", ", e.getValue()));
        needed.append(')');
        sep = ", ";
      }
      Verifier.reportError("btraceutils.extension.missing", needed.toString());
    }
    refuseRemainingCalls(cn);
    return changed;
  }

  /**
   * Whether {@code java.lang.reflect.Field} in the class becomes {@code FieldRef}: only when the
   * class calls a {@code BTraceUtils} method that takes or returns {@code Field} and the reflection
   * extension is installed. Call it before the class is rewritten; afterwards no such call is left.
   */
  static boolean remapsFieldType(ClassNode cn, Predicate<String> installed) {
    return usesFieldApi(cn) && installed.test(SERVICES.get("Reflection")[1]);
  }

  /** Whether the class calls a {@code BTraceUtils} method that takes or returns {@code Field}. */
  private static boolean usesFieldApi(ClassNode cn) {
    for (MethodNode mn : cn.methods) {
      for (AbstractInsnNode insn : mn.instructions) {
        if (insn.getOpcode() == Opcodes.INVOKESTATIC) {
          MethodInsnNode min = (MethodInsnNode) insn;
          if (min.desc.contains(FIELD_DESC) && targetFor(min.owner, min.name, min.desc) != null) {
            return true;
          }
        }
      }
    }
    return false;
  }

  /**
   * Refuses a probe whose {@code Field} becomes {@code FieldRef} but that also passes a {@code
   * Field} to, or takes one from, code other than its own and {@code BTraceUtils}: after the remap
   * that code would get a {@code FieldRef}.
   */
  private static void refuseDirectFieldUse(ClassNode cn) {
    for (MethodNode mn : cn.methods) {
      for (AbstractInsnNode insn : mn.instructions) {
        String owner;
        String name;
        String desc;
        if (insn instanceof MethodInsnNode) {
          MethodInsnNode min = (MethodInsnNode) insn;
          owner = min.owner;
          name = min.name;
          desc = min.desc;
        } else if (insn instanceof FieldInsnNode) {
          FieldInsnNode fin = (FieldInsnNode) insn;
          owner = fin.owner;
          name = fin.name;
          desc = fin.desc;
        } else {
          continue;
        }
        if (owner.equals(cn.name) || owner.startsWith(UTILS)) {
          continue;
        }
        if (owner.equals(FIELD) || desc.contains(FIELD_DESC)) {
          Verifier.reportError(
              "btraceutils.field.mixed",
              cn.name.replace('/', '.') + ": " + owner.replace('/', '.') + "." + name + desc);
        }
      }
    }
  }

  /** Refuses a probe that still names {@code BTraceUtils}, which the agent does not ship. */
  private static void refuseRemainingCalls(ClassNode cn) {
    for (MethodNode mn : cn.methods) {
      for (AbstractInsnNode insn : mn.instructions) {
        if (insn instanceof MethodInsnNode && ((MethodInsnNode) insn).owner.startsWith(UTILS)) {
          MethodInsnNode min = (MethodInsnNode) insn;
          Verifier.reportError(
              "btraceutils.call.unknown",
              cn.name.replace('/', '.')
                  + ": "
                  + min.owner.substring(min.owner.lastIndexOf('/') + 1).replace('$', '.')
                  + "."
                  + min.name
                  + min.desc);
        }
      }
    }
  }

  /** Adds {@link RewrittenProbe} to the class unless it is there already. */
  static void markRewritten(ClassNode cn) {
    if (isRewritten(cn)) {
      return;
    }
    if (cn.visibleAnnotations == null) {
      cn.visibleAnnotations = new ArrayList<>();
    }
    cn.visibleAnnotations.add(new AnnotationNode(RewrittenProbe.DESCRIPTOR));
  }

  /** Whether the class carries {@link RewrittenProbe}. */
  static boolean isRewritten(ClassNode cn) {
    if (cn.visibleAnnotations != null) {
      for (AnnotationNode an : cn.visibleAnnotations) {
        if (RewrittenProbe.DESCRIPTOR.equals(an.desc)) {
          return true;
        }
      }
    }
    return false;
  }

  private static boolean rewriteCalls(
      MethodNode mn, Predicate<String> installed, Map<String, TreeSet<String>> missing) {
    boolean changed = false;
    ListIterator<AbstractInsnNode> it = mn.instructions.iterator();
    while (it.hasNext()) {
      AbstractInsnNode insn = it.next();
      if (insn.getOpcode() != Opcodes.INVOKESTATIC) {
        continue;
      }
      MethodInsnNode min = (MethodInsnNode) insn;
      Target t = targetFor(min.owner, min.name, min.desc);
      if (t == null || t.removed) {
        continue;
      }
      t = underPolicy(t, installed);
      if (!t.core && !installed.test(t.service)) {
        missing.computeIfAbsent(t.extension, k -> new TreeSet<>()).add(min.name);
        continue;
      }
      it.remove();
      switch (t.adapter) {
        case "push0":
          it.add(new InsnNode(Opcodes.ICONST_0));
          break;
        case "pushM1":
          it.add(new InsnNode(Opcodes.ICONST_M1));
          break;
        case "swap":
          it.add(new InsnNode(Opcodes.SWAP));
          break;
        case "classForName":
          addClassForName(mn, it, t, installed, missing);
          break;
        default:
          break;
      }
      it.add(
          t.core
              ? new InvokeDynamicInsnNode(t.name, t.desc, CORE_BOOTSTRAP)
              : ExtensionCalls.call(t.name, t.desc, t.service, 0));
      if ("i2l".equals(t.adapter)) {
        it.add(new InsnNode(Opcodes.I2L));
      }
      changed = true;
    }
    return changed;
  }

  /**
   * Turns the class name below the field name (and the {@code boolean} flag, if the target takes
   * one) into the {@code Class} it names, through the class loader extension, which resolves the
   * name with the probe's caller class loader as {@code BTraceUtils.field(String, ...)} did.
   * Without that extension the call is recorded as missing and the probe is refused.
   */
  private static void addClassForName(
      MethodNode mn,
      ListIterator<AbstractInsnNode> it,
      Target t,
      Predicate<String> installed,
      Map<String, TreeSet<String>> missing) {
    boolean flag = Type.getArgumentTypes(t.desc).length == 3;
    int flagVar = mn.maxLocals;
    if (flag) {
      mn.maxLocals++;
      it.add(new VarInsnNode(Opcodes.ISTORE, flagVar));
    }
    it.add(new InsnNode(Opcodes.SWAP));
    String[] loaderService = SERVICES.get("ClassLoader");
    if (installed.test(loaderService[1])) {
      it.add(ExtensionCalls.call("classForName", CLASS_FOR_NAME_DESC, loaderService[1], 0));
    } else {
      // the probe is refused; the name is reported under the extension that resolves it
      missing.computeIfAbsent(loaderService[2], k -> new TreeSet<>()).add(t.name);
    }
    it.add(new InsnNode(Opcodes.SWAP));
    if (flag) {
      it.add(new VarInsnNode(Opcodes.ILOAD, flagVar));
    }
  }

  /** Replaces {@code java.lang.reflect.Field} with {@code FieldRef} throughout the class. */
  private static boolean remapFieldType(ClassNode cn) {
    boolean[] changed = {false};
    UnaryOperator<String> desc =
        s -> {
          if (s == null || !s.contains(FIELD_DESC)) {
            return s;
          }
          changed[0] = true;
          return s.replace(FIELD_DESC, FIELD_REF_DESC);
        };
    UnaryOperator<String> internal =
        s -> {
          if (FIELD.equals(s)) {
            changed[0] = true;
            return FIELD_REF;
          }
          return s != null && s.startsWith("[") ? desc.apply(s) : s;
        };
    for (FieldNode fn : cn.fields) {
      fn.desc = desc.apply(fn.desc);
      fn.signature = desc.apply(fn.signature);
    }
    for (MethodNode mn : cn.methods) {
      mn.desc = desc.apply(mn.desc);
      mn.signature = desc.apply(mn.signature);
      if (mn.localVariables != null) {
        for (LocalVariableNode lv : mn.localVariables) {
          lv.desc = desc.apply(lv.desc);
          lv.signature = desc.apply(lv.signature);
        }
      }
      for (AbstractInsnNode insn : mn.instructions) {
        if (insn instanceof FieldInsnNode) {
          FieldInsnNode f = (FieldInsnNode) insn;
          f.desc = desc.apply(f.desc);
        } else if (insn instanceof MethodInsnNode) {
          MethodInsnNode m = (MethodInsnNode) insn;
          m.desc = desc.apply(m.desc);
        } else if (insn instanceof InvokeDynamicInsnNode) {
          InvokeDynamicInsnNode d = (InvokeDynamicInsnNode) insn;
          d.desc = desc.apply(d.desc);
        } else if (insn instanceof TypeInsnNode) {
          TypeInsnNode ti = (TypeInsnNode) insn;
          ti.desc = internal.apply(ti.desc);
        } else if (insn instanceof MultiANewArrayInsnNode) {
          MultiANewArrayInsnNode ma = (MultiANewArrayInsnNode) insn;
          ma.desc = desc.apply(ma.desc);
        } else if (insn instanceof LdcInsnNode && ((LdcInsnNode) insn).cst instanceof Type) {
          LdcInsnNode ldc = (LdcInsnNode) insn;
          ldc.cst = Type.getType(desc.apply(internal.apply(((Type) ldc.cst).getDescriptor())));
        } else if (insn instanceof FrameNode) {
          FrameNode fr = (FrameNode) insn;
          remapFrameTypes(fr.local, internal);
          remapFrameTypes(fr.stack, internal);
        }
      }
    }
    return changed[0];
  }

  private static void remapFrameTypes(List<Object> types, UnaryOperator<String> internal) {
    if (types == null) {
      return;
    }
    for (int i = 0; i < types.size(); i++) {
      Object o = types.get(i);
      if (o instanceof String) {
        types.set(i, internal.apply((String) o));
      }
    }
  }

  private static boolean linksForRewrittenProbe(String service) {
    ExtensionLoader loader = ExtensionLoader.instance();
    if (loader == null) {
      return true; // no loader, no policy to apply: installed() decides
    }
    ExtensionDescriptorDTO descriptor = loader.findExtensionForService(service);
    if (descriptor == null) {
      return false;
    }
    try {
      return ExtensionBridgeImpl.linkBlockReason(loader, descriptor, true) == null;
    } catch (RuntimeException e) { // swallow: treated as blocked, so the call keeps its own target
      log.debug("Unable to check whether the extension providing {} may link", service, e);
      return false;
    }
  }

  private static boolean installed(String service) {
    ExtensionLoader loader = ExtensionLoader.instance();
    if (loader == null) {
      return false;
    }
    ExtensionDescriptorDTO descriptor = loader.findExtensionForService(service);
    if (descriptor == null) {
      return false;
    }
    try {
      // the probe's call sites name the service's types, so its API must be visible to the probe
      loader.ensureApiOnBootstrap(descriptor);
      loader.load(descriptor);
    } catch (Exception | LinkageError e) { // swallow: linking the call reports the failure
      log.debug("Unable to load the extension providing {}", service, e);
    }
    return true;
  }
}
