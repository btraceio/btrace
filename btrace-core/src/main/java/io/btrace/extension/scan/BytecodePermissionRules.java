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
package io.btrace.extension.scan;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * The rules that infer the permissions an extension implementation needs from the JDK APIs its
 * bytecode references.
 *
 * <p>This is the single copy of those rules. The Gradle extension plugin compiles this source file
 * into itself (see {@code btrace-gradle-plugin/build.gradle}) and applies it at build time to write
 * {@code BTrace-Extension-Permissions}; the agent applies it again before linking an implementation
 * and compares the result with that declaration. Because both sides run the same code, a manifest
 * the plugin wrote can never fall short of what the agent finds.
 *
 * <p>For that reason this class depends on nothing but the JDK and ASM, and reports permissions by
 * name: the plugin has no {@code io.btrace.core.extensions.Permission} on its class path.
 *
 * <p>The rules read references, not behavior. Code that reaches an API through reflection or a
 * method handle looked up by name is reported as needing {@code REFLECTION} or {@code CLASSLOADER},
 * not the permission of the API it eventually calls.
 */
public final class BytecodePermissionRules {
  /**
   * The version of these rules, written by the Gradle plugin as {@code BTrace-Permission-Rules}.
   * Raise it whenever a rule starts reporting a permission for code it did not report before, so
   * the agent can tell a manifest written by older rules. 2 is 3.1.0, which added {@code
   * ENVIRONMENT} and {@code JVM_CONTROL}; a manifest without the attribute was written by 1.
   */
  public static final int RULES_VERSION = 2;

  private static final String FILE_READ = "FILE_READ";
  private static final String FILE_WRITE = "FILE_WRITE";
  private static final String NETWORK = "NETWORK";
  private static final String THREADS = "THREADS";
  private static final String NATIVE = "NATIVE";
  private static final String EXEC = "EXEC";
  private static final String REFLECTION = "REFLECTION";
  private static final String CLASSLOADER = "CLASSLOADER";
  private static final String SYSTEM_PROPS = "SYSTEM_PROPS";
  private static final String THREAD_INFO = "THREAD_INFO";
  private static final String MEMORY_INFO = "MEMORY_INFO";
  private static final String JFR_EVENTS = "JFR_EVENTS";
  private static final String ENVIRONMENT = "ENVIRONMENT";
  private static final String JVM_CONTROL = "JVM_CONTROL";
  private static final String MESSAGING = "MESSAGING";

  private static final Set<String> PERMISSION_NAMES =
      Collections.unmodifiableSet(
          new HashSet<>(
              Arrays.asList(
                  FILE_READ,
                  FILE_WRITE,
                  NETWORK,
                  THREADS,
                  NATIVE,
                  EXEC,
                  REFLECTION,
                  CLASSLOADER,
                  SYSTEM_PROPS,
                  THREAD_INFO,
                  MEMORY_INFO,
                  JFR_EVENTS,
                  ENVIRONMENT,
                  JVM_CONTROL)));

  private static final Set<String> FILE_MUTATORS =
      new HashSet<>(
          Arrays.asList(
              "delete",
              "deleteOnExit",
              "renameTo",
              "mkdir",
              "mkdirs",
              "createNewFile",
              "setReadable",
              "setWritable",
              "setExecutable"));

  private static final Set<String> FILES_MUTATORS =
      new HashSet<>(
          Arrays.asList(
              "createFile",
              "createDirectory",
              "createDirectories",
              "delete",
              "deleteIfExists",
              "move",
              "setAttribute",
              "setPosixFilePermissions",
              "copy",
              "write"));

  private static final Set<String> WRITING_OPEN_OPTIONS =
      new HashSet<>(
          Arrays.asList(
              "WRITE", "APPEND", "CREATE", "CREATE_NEW", "TRUNCATE_EXISTING", "DELETE_ON_CLOSE"));

  private BytecodePermissionRules() {}

  /**
   * Returns the name of every permission these rules can report. Each is the name of an {@code
   * io.btrace.core.extensions.Permission} constant.
   */
  public static Set<String> permissionNames() {
    return PERMISSION_NAMES;
  }

  /**
   * Applies the rules to one class.
   *
   * @param classBytes the class file
   * @param permissions receives the name of each permission the class needs
   * @param referencedOwners receives the internal name of every class outside {@code java/} and
   *     {@code javax/} that the class calls a method of, so that a caller can follow the reference;
   *     may be {@code null}
   * @throws RuntimeException if the bytes are not a class file this ASM version can read. A caller
   *     that enforces a policy must treat that as "unknown", never as "needs nothing".
   */
  public static void scanClass(
      byte[] classBytes, Set<String> permissions, Collection<String> referencedOwners) {
    ClassNode node = new ClassNode();
    new ClassReader(classBytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    for (MethodNode method : node.methods) {
      for (AbstractInsnNode insn = method.instructions.getFirst();
          insn != null;
          insn = insn.getNext()) {
        if (insn instanceof MethodInsnNode) {
          MethodInsnNode call = (MethodInsnNode) insn;
          onMethod(call.owner, call.name, insn, permissions, referencedOwners);
        } else if (insn instanceof FieldInsnNode) {
          FieldInsnNode access = (FieldInsnNode) insn;
          onField(access.owner, access.name, permissions);
        } else if (insn instanceof InvokeDynamicInsnNode) {
          // A method reference such as Socket::new or Files::delete compiles to an invokedynamic
          // whose bootstrap arguments name the target; there is no call instruction to see.
          InvokeDynamicInsnNode indy = (InvokeDynamicInsnNode) insn;
          onHandle(indy.bsm, insn, permissions, referencedOwners);
          if (indy.bsmArgs != null) {
            for (Object arg : indy.bsmArgs) {
              if (arg instanceof Handle) {
                onHandle((Handle) arg, insn, permissions, referencedOwners);
              }
            }
          }
        } else if (insn instanceof LdcInsnNode && ((LdcInsnNode) insn).cst instanceof Handle) {
          onHandle((Handle) ((LdcInsnNode) insn).cst, insn, permissions, referencedOwners);
        }
      }
    }
  }

  private static void onHandle(
      Handle handle, AbstractInsnNode at, Set<String> permissions, Collection<String> owners) {
    if (handle == null) {
      return;
    }
    if (handle.getTag() <= Opcodes.H_PUTSTATIC) {
      onField(handle.getOwner(), handle.getName(), permissions);
    } else {
      onMethod(handle.getOwner(), handle.getName(), at, permissions, owners);
    }
  }

  private static void onMethod(
      String owner,
      String name,
      AbstractInsnNode at,
      Set<String> permissions,
      Collection<String> owners) {
    if (owner == null) {
      return;
    }
    if (owners != null && !owner.startsWith("java/") && !owner.startsWith("javax/")) {
      owners.add(owner);
    }

    if (owner.startsWith("java/net/") || owner.startsWith("javax/net/")) {
      permissions.add(NETWORK);
    }
    if (owner.startsWith("java/io/") || owner.startsWith("java/nio/file/")) {
      if (owner.equals("java/io/FileOutputStream")
          || owner.equals("java/io/FileWriter")
          || owner.equals("java/io/PrintWriter")) {
        permissions.add(FILE_WRITE);
        permissions.add(FILE_READ);
      } else if (owner.equals("java/io/RandomAccessFile")) {
        if ("r".equals(previousStringConstant(at, 8))) {
          permissions.add(FILE_READ);
        } else {
          permissions.add(FILE_WRITE);
          permissions.add(FILE_READ);
        }
      } else if (owner.startsWith("java/nio/file/Files")) {
        if (name.startsWith("newOutputStream")
            || name.startsWith("write")
            || name.startsWith("create")
            || name.startsWith("delete")) {
          permissions.add(FILE_WRITE);
        } else if (name.startsWith("newInputStream") || name.startsWith("read")) {
          permissions.add(FILE_READ);
        }
      } else if (owner.equals("java/io/FileInputStream")
          || owner.equals("java/io/BufferedInputStream")
          || owner.equals("java/io/InputStreamReader")) {
        permissions.add(FILE_READ);
      }
    }
    if (owner.equals("java/io/File") && FILE_MUTATORS.contains(name)) {
      permissions.add(FILE_WRITE);
    }
    if (owner.equals("java/nio/file/Files") && FILES_MUTATORS.contains(name)) {
      permissions.add(FILE_WRITE);
    }
    if ((owner.equals("java/nio/channels/FileChannel")
            || owner.equals("java/nio/channels/AsynchronousFileChannel"))
        && name.equals("open")) {
      permissions.add(opensForWriting(at, 20) ? FILE_WRITE : FILE_READ);
    }
    if (owner.equals("java/util/logging/FileHandler") && name.equals("<init>")) {
      permissions.add(FILE_WRITE);
    }
    if (owner.equals("java/lang/Thread")) {
      onThreadCall(name, ownThread(at), permissions);
    }
    if (owner.startsWith("java/util/concurrent/") && !isPassiveConcurrency(owner)) {
      permissions.add(THREADS);
    }
    if (owner.equals("sun/misc/Unsafe") || owner.equals("jdk/internal/misc/Unsafe")) {
      permissions.add(NATIVE);
    }
    if (owner.equals("java/lang/System") && (name.equals("load") || name.equals("loadLibrary"))) {
      permissions.add(NATIVE);
    }
    if (owner.equals("java/lang/Runtime") && name.equals("exec")) {
      permissions.add(EXEC);
    }
    if (owner.equals("java/lang/ProcessBuilder") && name.equals("<init>")) {
      permissions.add(EXEC);
    }
    if (owner.startsWith("java/lang/reflect/")) {
      permissions.add(REFLECTION);
    }
    if (owner.equals("java/lang/ClassLoader")
        || (owner.equals("java/lang/Class") && name.startsWith("forName"))) {
      permissions.add(CLASSLOADER);
    }
    if (owner.equals("java/lang/System") && name.equals("getProperty")) {
      permissions.add(SYSTEM_PROPS);
    }
    if ((owner.equals("java/lang/System") && name.equals("getenv"))
        || (owner.equals("java/lang/ProcessBuilder") && name.equals("environment"))) {
      permissions.add(ENVIRONMENT);
    }
    if ((owner.equals("java/lang/System") || owner.equals("java/lang/Runtime"))
        && (name.equals("gc") || name.equals("runFinalization"))) {
      permissions.add(JVM_CONTROL);
    }
    if (owner.equals("java/lang/management/MemoryMXBean") && name.equals("gc")) {
      permissions.add(JVM_CONTROL);
    }
    if (owner.equals("io/btrace/core/extensions/ExtensionContext") && name.equals("send")) {
      permissions.add(MESSAGING);
    }
    onManagementCall(owner, name, permissions);
    if (owner.startsWith("jdk/jfr/") || owner.startsWith("io/btrace/core/jfr/")) {
      permissions.add(JFR_EVENTS);
    }
  }

  /**
   * Getting a platform MXBean reads nothing; what a call on the bean reads decides the permission.
   * The MBean server is the exception: through it any attribute of any bean can be read.
   */
  /**
   * Methods of {@code java.lang.Thread} that only read a thread's own description. Anything not
   * named here or below changes threads (creates, starts, interrupts, sleeps, renames) and needs
   * {@code THREADS}.
   */
  private static final Set<String> THREAD_READS =
      new HashSet<>(
          Arrays.asList(
              "currentThread",
              "getName",
              "getId",
              "threadId",
              "getState",
              "isAlive",
              "isDaemon",
              "isInterrupted",
              "isVirtual",
              "getPriority",
              "holdsLock",
              "getThreadGroup",
              "getUncaughtExceptionHandler",
              "getDefaultUncaughtExceptionHandler",
              "toString",
              "hashCode",
              "equals"));

  /** Methods of {@code java.lang.Thread} that read other threads' stacks or list threads. */
  private static final Set<String> THREAD_INSPECTION =
      new HashSet<>(
          Arrays.asList("getAllStackTraces", "getStackTrace", "activeCount", "enumerate"));

  /**
   * {@code java.util.concurrent} types that never run code on another thread: atomics, locks,
   * concurrent collections, synchronizers and the exceptions and units they use. Every other type
   * there (executors, {@code ForkJoinPool}, {@code CompletableFuture}, {@code ThreadFactory}, and
   * anything added later) is treated as starting threads.
   */
  private static final Set<String> PASSIVE_CONCURRENCY =
      new HashSet<>(
          Arrays.asList(
              "ArrayBlockingQueue",
              "BlockingDeque",
              "BlockingQueue",
              "BrokenBarrierException",
              "CancellationException",
              "ConcurrentHashMap",
              "ConcurrentLinkedDeque",
              "ConcurrentLinkedQueue",
              "ConcurrentMap",
              "ConcurrentNavigableMap",
              "ConcurrentSkipListMap",
              "ConcurrentSkipListSet",
              "CopyOnWriteArrayList",
              "CopyOnWriteArraySet",
              "CountDownLatch",
              "CyclicBarrier",
              "DelayQueue",
              "Delayed",
              "ExecutionException",
              "Exchanger",
              "LinkedBlockingDeque",
              "LinkedBlockingQueue",
              "LinkedTransferQueue",
              "Phaser",
              "PriorityBlockingQueue",
              "Semaphore",
              "SynchronousQueue",
              "ThreadLocalRandom",
              "TimeUnit",
              "TimeoutException",
              "TransferQueue"));

  private static boolean isPassiveConcurrency(String owner) {
    String rest = owner.substring("java/util/concurrent/".length());
    if (rest.startsWith("atomic/") || rest.startsWith("locks/")) {
      return true;
    }
    // nested types (ConcurrentHashMap$KeySetView and the like) follow their outer type
    int nested = rest.indexOf('$');
    return PASSIVE_CONCURRENCY.contains(nested < 0 ? rest : rest.substring(0, nested));
  }

  private static void onThreadCall(String name, boolean ownThread, Set<String> permissions) {
    if (THREAD_READS.contains(name)) {
      return;
    }
    if (ownThread && name.equals("getStackTrace")) {
      // Thread.currentThread().getStackTrace(): the calling thread's own stack, as a Throwable
      // would give it; no other thread's information
      return;
    }
    if (THREAD_INSPECTION.contains(name)) {
      permissions.add(THREAD_INFO);
    } else if (name.equals("getContextClassLoader") || name.equals("setContextClassLoader")) {
      // a thread's context class loader: both a property of the thread and a class loader
      permissions.add(THREADS);
      permissions.add(CLASSLOADER);
    } else {
      permissions.add(THREADS);
    }
  }

  private static void onManagementCall(String owner, String name, Set<String> permissions) {
    if (owner.equals("java/lang/management/ManagementFactory")) {
      if (name.equals("getPlatformMBeanServer")) {
        permissions.add(THREAD_INFO);
        permissions.add(MEMORY_INFO);
        permissions.add(SYSTEM_PROPS);
      }
      return;
    }
    if (owner.equals("java/lang/management/ThreadMXBean")
        || owner.equals("com/sun/management/ThreadMXBean")) {
      // the calling thread's own CPU time and allocation are not other threads' information
      if (!name.startsWith("getCurrentThread") && !name.startsWith("isCurrentThread")) {
        permissions.add(THREAD_INFO);
      }
      return;
    }
    if (owner.equals("java/lang/management/MemoryMXBean")) {
      if (!name.equals("gc")) {
        permissions.add(MEMORY_INFO);
      }
      return;
    }
    if (owner.equals("java/lang/management/MemoryPoolMXBean")
        || owner.equals("java/lang/management/MemoryManagerMXBean")
        || owner.equals("java/lang/management/GarbageCollectorMXBean")
        || owner.equals("com/sun/management/GarbageCollectorMXBean")
        || owner.equals("com/sun/management/GcInfo")) {
      permissions.add(MEMORY_INFO);
      return;
    }
    if (owner.equals("java/lang/management/RuntimeMXBean")) {
      // uptime, start time, process name and spec versions are not system properties
      if (name.equals("getSystemProperties")
          || name.equals("getInputArguments")
          || name.equals("getClassPath")
          || name.equals("getLibraryPath")
          || name.equals("getBootClassPath")
          || name.startsWith("getVm")) {
        permissions.add(SYSTEM_PROPS);
      }
      return;
    }
    if (owner.equals("com/sun/management/HotSpotDiagnosticMXBean")) {
      permissions.add(MEMORY_INFO);
      if (name.equals("dumpHeap")) {
        permissions.add(FILE_WRITE);
      }
    }
  }

  private static void onField(String owner, String name, Set<String> permissions) {
    if ("java/lang/System".equals(owner) && "props".equals(name)) {
      permissions.add(SYSTEM_PROPS);
    }
  }

  /** The nearest string constant loaded within {@code window} instructions before {@code from}. */
  /** Whether the call at {@code at} is made directly on {@code Thread.currentThread()}. */
  private static boolean ownThread(AbstractInsnNode at) {
    AbstractInsnNode p = at == null ? null : at.getPrevious();
    while (p != null && p.getOpcode() < 0) {
      // labels, line numbers and frames are not instructions
      p = p.getPrevious();
    }
    if (!(p instanceof MethodInsnNode)) {
      return false;
    }
    MethodInsnNode m = (MethodInsnNode) p;
    return m.getOpcode() == Opcodes.INVOKESTATIC
        && m.owner.equals("java/lang/Thread")
        && m.name.equals("currentThread");
  }

  private static String previousStringConstant(AbstractInsnNode from, int window) {
    int count = 0;
    for (AbstractInsnNode p = from.getPrevious();
        p != null && count < window;
        p = p.getPrevious(), count++) {
      if (p instanceof LdcInsnNode && ((LdcInsnNode) p).cst instanceof String) {
        return (String) ((LdcInsnNode) p).cst;
      }
    }
    return null;
  }

  /** Whether a writing {@code StandardOpenOption} is read shortly before {@code from}. */
  private static boolean opensForWriting(AbstractInsnNode from, int window) {
    int count = 0;
    for (AbstractInsnNode p = from.getPrevious();
        p != null && count < window;
        p = p.getPrevious(), count++) {
      if (p instanceof FieldInsnNode) {
        FieldInsnNode field = (FieldInsnNode) p;
        if (field.owner.equals("java/nio/file/StandardOpenOption")
            && WRITING_OPEN_OPTIONS.contains(field.name)) {
          return true;
        }
      }
    }
    return false;
  }
}
