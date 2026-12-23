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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * One case per rule. Each fixture is a generated class whose only method holds the single reference
 * under test, so a rule that stops firing, or starts firing on a neighbouring API, fails here by
 * name. The rules look at the owner and the method name only, so the descriptors are placeholders.
 */
class BytecodePermissionRuleTableTest {

  @Test
  void networkRules() {
    assertCall("java/net/URL", "openConnection", "NETWORK");
    assertCall("javax/net/ssl/SSLContext", "getDefault", "NETWORK");
  }

  @Test
  void fileWritingTypesNeedReadAndWrite() {
    assertCall("java/io/FileOutputStream", "<init>", "FILE_WRITE", "FILE_READ");
    assertCall("java/io/FileWriter", "<init>", "FILE_WRITE", "FILE_READ");
    assertCall("java/io/PrintWriter", "<init>", "FILE_WRITE", "FILE_READ");
  }

  @Test
  void fileReadingTypesNeedRead() {
    assertCall("java/io/FileInputStream", "<init>", "FILE_READ");
    assertCall("java/io/BufferedInputStream", "<init>", "FILE_READ");
    assertCall("java/io/InputStreamReader", "<init>", "FILE_READ");
  }

  @Test
  void filesMethodsAreSplitByName() {
    assertCall("java/nio/file/Files", "newOutputStream", "FILE_WRITE");
    assertCall("java/nio/file/Files", "write", "FILE_WRITE");
    assertCall("java/nio/file/Files", "createTempFile", "FILE_WRITE");
    assertCall("java/nio/file/Files", "deleteIfExists", "FILE_WRITE");
    assertCall("java/nio/file/Files", "move", "FILE_WRITE");
    assertCall("java/nio/file/Files", "newInputStream", "FILE_READ");
    assertCall("java/nio/file/Files", "readAllBytes", "FILE_READ");
    assertCall("java/nio/file/Files", "exists");
  }

  @Test
  void fileMutatorsNeedWrite() {
    assertCall("java/io/File", "delete", "FILE_WRITE");
    assertCall("java/io/File", "mkdirs", "FILE_WRITE");
    assertCall("java/io/File", "renameTo", "FILE_WRITE");
    assertCall("java/io/File", "exists");
    assertCall("java/util/logging/FileHandler", "<init>", "FILE_WRITE");
  }

  @Test
  void randomAccessFileDependsOnTheMode() {
    assertEquals(set("FILE_READ"), scan(afterString("r", "java/io/RandomAccessFile", "<init>")));
    assertEquals(
        set("FILE_READ", "FILE_WRITE"),
        scan(afterString("rw", "java/io/RandomAccessFile", "<init>")));
    // A mode that is not a visible constant is not known to be read-only.
    assertCall("java/io/RandomAccessFile", "<init>", "FILE_READ", "FILE_WRITE");
  }

  @Test
  void channelOpenDependsOnTheOpenOptions() {
    for (String channel :
        new String[] {
          "java/nio/channels/FileChannel", "java/nio/channels/AsynchronousFileChannel"
        }) {
      assertCall(channel, "open", "FILE_READ");
      assertEquals(set("FILE_READ"), scan(afterOpenOption("READ", channel)), channel);
      for (String option :
          new String[] {
            "WRITE", "APPEND", "CREATE", "CREATE_NEW", "TRUNCATE_EXISTING", "DELETE_ON_CLOSE"
          }) {
        assertEquals(set("FILE_WRITE"), scan(afterOpenOption(option, channel)), option);
      }
      assertCall(channel, "size");
    }
  }

  @Test
  void messagingRules() {
    assertCall("io/btrace/core/extensions/ExtensionContext", "send", "MESSAGING");
    assertCall("io/btrace/core/extensions/ExtensionContext", "getArgs");
  }

  @Test
  void threadRules() {
    assertCall("java/lang/Thread", "start", "THREADS");
    assertCall("java/lang/Thread", "<init>", "THREADS");
    assertCall("java/lang/Thread", "interrupt", "THREADS");
    assertCall("java/lang/Thread", "sleep", "THREADS");
    assertCall("java/lang/Thread", "setName", "THREADS");
    assertCall("java/lang/Thread", "currentThread");
    assertCall("java/lang/Thread", "getName");
    assertCall("java/lang/Thread", "getState");
    assertCall("java/lang/Thread", "getAllStackTraces", "THREAD_INFO");
    assertCall("java/lang/Thread", "getStackTrace", "THREAD_INFO");
    assertEquals(
        set(),
        scan(
            new Body() {
              @Override
              public void emit(MethodVisitor mv) {
                mv.visitMethodInsn(
                    Opcodes.INVOKESTATIC,
                    "java/lang/Thread",
                    "currentThread",
                    "()Ljava/lang/Thread;",
                    false);
                mv.visitMethodInsn(
                    Opcodes.INVOKEVIRTUAL,
                    "java/lang/Thread",
                    "getStackTrace",
                    "()[Ljava/lang/StackTraceElement;",
                    false);
              }
            }),
        "Thread.currentThread().getStackTrace()");
    assertCall("java/lang/Thread", "getContextClassLoader", "THREADS", "CLASSLOADER");
    assertCall("java/lang/Thread", "setContextClassLoader", "THREADS", "CLASSLOADER");
    assertCall("java/util/concurrent/Executors", "newCachedThreadPool", "THREADS");
    assertCall("java/util/concurrent/ThreadPoolExecutor", "execute", "THREADS");
    assertCall("java/util/concurrent/CompletableFuture", "supplyAsync", "THREADS");
    assertCall("java/util/concurrent/ForkJoinPool", "commonPool", "THREADS");
    assertCall("java/util/concurrent/atomic/AtomicInteger", "incrementAndGet");
    assertCall("java/util/concurrent/locks/ReentrantLock", "lock");
    assertCall("java/util/concurrent/ConcurrentHashMap", "put");
    assertCall("java/util/concurrent/ConcurrentHashMap$KeySetView", "iterator");
    assertCall("java/util/concurrent/CountDownLatch", "await");
    assertCall("java/util/concurrent/TimeUnit", "toNanos");
  }

  @Test
  void nativeRules() {
    assertCall("sun/misc/Unsafe", "allocateMemory", "NATIVE");
    assertCall("jdk/internal/misc/Unsafe", "allocateMemory", "NATIVE");
    assertCall("java/lang/System", "load", "NATIVE");
    assertCall("java/lang/System", "loadLibrary", "NATIVE");
  }

  @Test
  void execRules() {
    assertCall("java/lang/Runtime", "exec", "EXEC");
    assertCall("java/lang/ProcessBuilder", "<init>", "EXEC");
    assertCall("java/lang/Runtime", "availableProcessors");
  }

  @Test
  void reflectionAndClassLoaderRules() {
    assertCall("java/lang/reflect/Method", "invoke", "REFLECTION");
    assertCall("java/lang/ClassLoader", "loadClass", "CLASSLOADER");
    assertCall("java/lang/Class", "forName", "CLASSLOADER");
    assertCall("java/lang/Class", "getName");
  }

  @Test
  void systemPropertyRules() {
    assertCall("java/lang/System", "getProperty", "SYSTEM_PROPS");
    assertCall("java/lang/System", "nanoTime");
    assertEquals(
        set("SYSTEM_PROPS"),
        scan(
            new Body() {
              @Override
              public void emit(MethodVisitor mv) {
                mv.visitFieldInsn(
                    Opcodes.GETSTATIC, "java/lang/System", "props", "Ljava/util/Properties;");
                mv.visitInsn(Opcodes.POP);
              }
            }));
  }

  @Test
  void managementAndJfrRules() {
    assertCall("java/lang/management/ManagementFactory", "getThreadMXBean");
    assertCall(
        "java/lang/management/ManagementFactory",
        "getPlatformMBeanServer",
        "THREAD_INFO",
        "MEMORY_INFO",
        "SYSTEM_PROPS");
    assertCall("java/lang/management/ThreadMXBean", "getThreadInfo", "THREAD_INFO");
    assertCall("java/lang/management/ThreadMXBean", "getCurrentThreadCpuTime");
    assertCall("com/sun/management/ThreadMXBean", "getThreadAllocatedBytes", "THREAD_INFO");
    assertCall("java/lang/management/MemoryMXBean", "getHeapMemoryUsage", "MEMORY_INFO");
    assertCall("java/lang/management/MemoryPoolMXBean", "getUsage", "MEMORY_INFO");
    assertCall("java/lang/management/GarbageCollectorMXBean", "getCollectionTime", "MEMORY_INFO");
    assertCall("java/lang/management/RuntimeMXBean", "getInputArguments", "SYSTEM_PROPS");
    assertCall("java/lang/management/RuntimeMXBean", "getUptime");
    assertCall(
        "com/sun/management/HotSpotDiagnosticMXBean", "dumpHeap", "MEMORY_INFO", "FILE_WRITE");
    assertCall("jdk/jfr/Event", "commit", "JFR_EVENTS");
    assertCall("io/btrace/core/jfr/JfrEvent", "commit", "JFR_EVENTS");
  }

  @Test
  void methodHandleConstantsCountLikeCalls() {
    assertEquals(
        set("EXEC"),
        scan(ldc(new Handle(Opcodes.H_INVOKEVIRTUAL, "java/lang/Runtime", "exec", "()V", false))));
    assertEquals(
        set("SYSTEM_PROPS"),
        scan(
            ldc(
                new Handle(
                    Opcodes.H_GETSTATIC,
                    "java/lang/System",
                    "props",
                    "Ljava/util/Properties;",
                    false))));
  }

  @Test
  void ownersOutsideTheJdkAreHandedBack() {
    List<String> owners = new ArrayList<>();
    Set<String> permissions = new HashSet<>();
    BytecodePermissionRules.scanClass(
        classWith(call("com/acme/shaded/Http", "get")), permissions, owners);
    assertEquals(Collections.singletonList("com/acme/shaded/Http"), owners);
    assertEquals(set(), permissions);

    owners.clear();
    BytecodePermissionRules.scanClass(
        classWith(call("java/net/Socket", "<init>")), permissions, owners);
    assertEquals(Collections.emptyList(), owners);
  }

  private interface Body {
    void emit(MethodVisitor mv);
  }

  private static void assertCall(String owner, String name, String... expected) {
    assertEquals(set(expected), scan(call(owner, name)), owner + "." + name);
  }

  private static Body call(String owner, String name) {
    return new Body() {
      @Override
      public void emit(MethodVisitor mv) {
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, owner, name, "()V", false);
      }
    };
  }

  private static Body afterString(String constant, String owner, String name) {
    return new Body() {
      @Override
      public void emit(MethodVisitor mv) {
        mv.visitLdcInsn(constant);
        mv.visitInsn(Opcodes.POP);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, owner, name, "()V", false);
      }
    };
  }

  private static Body afterOpenOption(String option, String channel) {
    return new Body() {
      @Override
      public void emit(MethodVisitor mv) {
        mv.visitFieldInsn(
            Opcodes.GETSTATIC,
            "java/nio/file/StandardOpenOption",
            option,
            "Ljava/nio/file/StandardOpenOption;");
        mv.visitInsn(Opcodes.POP);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, channel, "open", "()V", false);
      }
    };
  }

  private static Body ldc(Handle handle) {
    return new Body() {
      @Override
      public void emit(MethodVisitor mv) {
        mv.visitLdcInsn(handle);
        mv.visitInsn(Opcodes.POP);
      }
    };
  }

  private static Set<String> scan(Body body) {
    Set<String> permissions = new HashSet<>();
    BytecodePermissionRules.scanClass(classWith(body), permissions, null);
    return permissions;
  }

  private static byte[] classWith(Body body) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "fixture/Rule", null, "java/lang/Object", null);
    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "run", "()V", null, null);
    mv.visitCode();
    body.emit(mv);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  private static Set<String> set(String... names) {
    Set<String> result = new HashSet<>();
    Collections.addAll(result, names);
    return result;
  }
}
