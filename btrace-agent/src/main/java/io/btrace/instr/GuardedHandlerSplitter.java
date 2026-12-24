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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Splits guarded handlers into a guarded entry and an unguarded body. The entry keeps the original
 * handler name, so invokedynamic dispatch and reflective handler lookup still enter through the
 * runtime guard. Same-class calls are rewritten to the body, which lets one handler call another
 * without hitting the callee's re-entrancy guard.
 *
 * <p>Recursion through handler bodies stays rejected: the call graph is built and checked against
 * the source-level bytecode before preprocessing, and the synthesized entry-to-body edge cannot
 * introduce a cycle that was not already present (the body carries exactly the handler's original
 * outgoing edges).
 *
 * <p>A guarded handler whose guard slice does not match the expected shape aborts preprocessing
 * with a verification error rather than silently staying unsplit: the silent fallback would keep
 * its callers pointing at the guarded entry, where the calls would do nothing.
 */
final class GuardedHandlerSplitter {
  private GuardedHandlerSplitter() {}

  static void split(BTraceProbeNode bpn, FieldNode rtField, Predicate<MethodNode> isGuarded) {
    ClassNode cn = bpn;
    Map<String, String> bodyNames = new LinkedHashMap<>();
    List<MethodNode> guardedHandlers = new ArrayList<>();
    for (MethodNode mn : cn.methods) {
      if (mn.name.startsWith("<") || mn.instructions == null || mn.instructions.size() == 0) {
        continue;
      }
      if (isGuarded.test(mn)) {
        guardedHandlers.add(mn);
      }
    }

    for (MethodNode mn : guardedHandlers) {
      String bodyName = bodyMethodName(cn, mn.name);
      if (!splitGuardedHandler(cn, rtField, mn, bodyName)) {
        // every guarded handler is emitted with the guard (GUARDED implies RT_AWARE), so a
        // missing guard slice means the emitted guard shape has changed. Leaving the handler
        // unsplit would keep its same-class call sites pointing at the guarded entry, where
        // they silently do nothing on the fresh-probe path now that HandlerCallVerifier no
        // longer runs there: fail the preprocessing instead
        Verifier.reportError("handler.split.failed", mn.name);
      }
      bodyNames.put(CallGraph.methodId(mn.name, mn.desc), bodyName);
    }
    if (bodyNames.isEmpty()) {
      return;
    }
    // rewrite only after the split has succeeded: a failed split aborts preprocessing with the
    // error above, so every rewritten call site has a body method to target
    rewriteHandlerCalls(cn, bodyNames);
  }

  private static String bodyMethodName(ClassNode cn, String handlerName) {
    String base = Constants.HANDLER_BODY_PREFIX + handlerName;
    String candidate = base;
    int i = 0;
    Set<String> existing = new HashSet<>();
    for (MethodNode mn : cn.methods) {
      existing.add(mn.name);
    }
    while (existing.contains(candidate)) {
      candidate = base + "_" + (++i);
    }
    return candidate;
  }

  /**
   * Rewrites same-class invocations targeting a guarded handler so they call its body instead. Runs
   * after the handlers have been split, and only for the handlers that were actually split; the
   * call sites inside a body travel with the code that moved there.
   */
  private static void rewriteHandlerCalls(ClassNode cn, Map<String, String> bodyNames) {
    for (MethodNode mn : cn.methods) {
      if (mn.instructions == null) {
        continue;
      }
      for (AbstractInsnNode n = mn.instructions.getFirst(); n != null; n = n.getNext()) {
        if (n.getType() != AbstractInsnNode.METHOD_INSN) {
          continue;
        }
        MethodInsnNode mi = (MethodInsnNode) n;
        if (mi.getOpcode() != Opcodes.INVOKESTATIC || !mi.owner.equals(cn.name)) {
          continue;
        }
        String bodyName = bodyNames.get(CallGraph.methodId(mi.name, mi.desc));
        if (bodyName != null) {
          mi.name = bodyName;
          // the body is emitted with Object in place of AnyType, mirroring the descriptor
          // transformation applied to handler methods in the data holder
          mi.desc = mi.desc.replace(Constants.ANYTYPE_DESC, Constants.OBJECT_DESC);
        }
      }
    }
  }

  /**
   * Moves the handler code (everything after the injected runtime-guard slice, including its error
   * handler and the return-specific runtime exits) into a fresh unguarded body method and reduces
   * the handler to a guarded entry: guard slice, argument load, body call, runtime exit, return.
   * The guard slice stays byte-identical, so the entry behaves exactly like the handler did before
   * the split.
   *
   * @return {@code true} if the handler was split; {@code false} if it did not have the expected
   *     guard shape, which the caller reports as a verification error
   */
  private static boolean splitGuardedHandler(
      ClassNode cn, FieldNode rtField, MethodNode mn, String bodyName) {
    InsnList il = mn.instructions;
    AbstractInsnNode sliceEnd = null;
    for (AbstractInsnNode n = il.getFirst(); n != null; n = n.getNext()) {
      if (n.getType() == AbstractInsnNode.FRAME) {
        sliceEnd = n;
        break;
      }
    }
    if (sliceEnd == null || !isGuardSlice(il, sliceEnd)) {
      return false;
    }

    String bodyDesc = mn.desc.replace(Constants.ANYTYPE_DESC, Constants.OBJECT_DESC);
    MethodNode body =
        new MethodNode(
            Opcodes.ASM9,
            mn.access,
            bodyName,
            bodyDesc,
            mn.signature != null
                ? mn.signature.replace(Constants.ANYTYPE_DESC, Constants.OBJECT_DESC)
                : null,
            mn.exceptions != null ? mn.exceptions.toArray(new String[0]) : null);
    AbstractInsnNode n = sliceEnd.getNext();
    while (n != null) {
      AbstractInsnNode next = n.getNext();
      il.remove(n);
      body.instructions.add(n);
      n = next;
    }
    // the entry now owns the enter/leave pair; the body must not clear the re-entrancy guard
    // when it is invoked from another handler that is still running
    stripRuntimeExits(cn, rtField, body);
    body.tryCatchBlocks = mn.tryCatchBlocks;
    mn.tryCatchBlocks = new ArrayList<>();
    body.localVariables = mn.localVariables;
    mn.localVariables = null;
    body.maxStack = mn.maxStack;
    body.maxLocals = mn.maxLocals;
    body.access |= Opcodes.ACC_SYNTHETIC;
    // the body is an internal implementation detail: it must not classify as a handler again
    body.visibleAnnotations = null;
    body.invisibleAnnotations = null;
    body.visibleParameterAnnotations = null;
    body.invisibleParameterAnnotations = null;
    cn.methods.add(body);

    // the leading slice is the guard emitted by addBTraceRuntimeEnter; keep it byte-identical
    InsnList guardSlice = new InsnList();
    n = il.getFirst();
    while (n != null) {
      AbstractInsnNode next = n.getNext();
      il.remove(n);
      guardSlice.add(n);
      n = next;
    }

    InsnList entryIl = new InsnList();
    entryIl.add(guardSlice);
    int slot = 0;
    for (Type t : Type.getArgumentTypes(bodyDesc)) {
      entryIl.add(new VarInsnNode(t.getOpcode(Opcodes.ILOAD), slot));
      slot += t.getSize();
    }
    entryIl.add(new MethodInsnNode(Opcodes.INVOKESTATIC, cn.name, bodyName, bodyDesc, false));
    entryIl.add(runtimeExit(cn, rtField));
    entryIl.add(new InsnNode(Type.getReturnType(bodyDesc).getOpcode(Opcodes.IRETURN)));
    mn.instructions = entryIl;
    // the entry loads every argument to pass it on, so account for the widest stack shape
    int argsSize = 0;
    for (Type t : Type.getArgumentTypes(bodyDesc)) {
      argsSize += t.getSize();
    }
    mn.maxStack = Math.max(mn.maxStack, Math.max(argsSize, 2));
    return true;
  }

  /**
   * Removes the {@code runtime.leave()} pairs the preprocessor emits before every handler return.
   * After the split those returns live in the body: leaving them there would clear the thread-local
   * runtime state while the calling handler is still on the stack (breaking the re-entrancy guard
   * and {@code BTraceRuntimeAccess.currentContext()}); the guarded entry performs the single exit
   * instead. The body's error handler catches every {@code Throwable}, so the entry's exit runs
   * whenever the body completes normally or through that handler. The one hole is {@code
   * handleException} itself rethrowing, which skips the entry's exit exactly as it skipped the exit
   * inside the pre-split handler's catch block.
   */
  private static void stripRuntimeExits(ClassNode cn, FieldNode rtField, MethodNode mn) {
    for (AbstractInsnNode n = mn.instructions.getFirst(); n != null; ) {
      AbstractInsnNode next = n.getNext();
      if (n.getType() == AbstractInsnNode.FIELD_INSN) {
        FieldInsnNode fi = (FieldInsnNode) n;
        if (fi.getOpcode() == Opcodes.GETSTATIC
            && fi.owner.equals(cn.name)
            && fi.name.equals(rtField.name)
            && next != null
            && next.getType() == AbstractInsnNode.METHOD_INSN) {
          MethodInsnNode mi = (MethodInsnNode) next;
          if (mi.getOpcode() == Opcodes.INVOKEINTERFACE
              && mi.owner.equals(Constants.BTRACERTBRIDGE_INTERNAL)
              && mi.name.equals("leave")
              && mi.desc.equals("()V")) {
            AbstractInsnNode after = mi.getNext();
            mn.instructions.remove(fi);
            mn.instructions.remove(mi);
            n = after;
            continue;
          }
        }
      }
      n = next;
    }
  }

  /**
   * Validates that the leading slice (up to {@code sliceEnd}, inclusive) is the runtime guard
   * emitted by {@code Preprocessor#addRuntimeCheck}: a runtime load, {@code
   * BTraceRuntimeAccess.enter()}, a conditional jump over a return sequence, and the
   * guarded-entry-point label followed by its stack frame. A handler that does not match this shape
   * is not split rather than corrupted; the caller reports the mismatch as a verification error.
   */
  private static boolean isGuardSlice(InsnList il, AbstractInsnNode sliceEnd) {
    boolean sawEnter = false;
    boolean sawJump = false;
    AbstractInsnNode prev = sliceEnd.getPrevious();
    if (prev == null || prev.getType() != AbstractInsnNode.LABEL) {
      return false;
    }
    for (AbstractInsnNode n = il.getFirst(); n != null && n != sliceEnd; n = n.getNext()) {
      if (n.getType() == AbstractInsnNode.METHOD_INSN) {
        MethodInsnNode mi = (MethodInsnNode) n;
        if (mi.getOpcode() == Opcodes.INVOKESTATIC
            && mi.owner.equals(Constants.BTRACERTACCESS_INTERNAL)
            && mi.name.equals("enter")) {
          sawEnter = true;
        }
      } else if (n.getType() == AbstractInsnNode.JUMP_INSN && n.getOpcode() == Opcodes.IFNE) {
        sawJump = true;
      }
    }
    return sawEnter && sawJump;
  }

  static InsnList runtimeExit(ClassNode cn, FieldNode rtField) {
    InsnList il = new InsnList();
    il.add(new FieldInsnNode(Opcodes.GETSTATIC, cn.name, rtField.name, rtField.desc));
    il.add(
        new MethodInsnNode(
            Opcodes.INVOKEINTERFACE, Constants.BTRACERTBRIDGE_INTERNAL, "leave", "()V", true));
    return il;
  }
}
