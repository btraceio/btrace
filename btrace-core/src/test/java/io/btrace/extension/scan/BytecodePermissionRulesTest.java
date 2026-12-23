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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.extensions.Permission;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.lang.management.ManagementFactory;
import java.net.Socket;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/**
 * The rules shared by the Gradle plugin and the agent. The fixtures are nested classes compiled by
 * javac, so the shapes tested are the ones a real extension contains.
 */
class BytecodePermissionRulesTest {

  @Test
  void everyReportedNameIsAPermission() {
    // The agent converts the names with Permission.valueOf; a name without a constant would
    // make the load-time check fail for every extension the rule fires on.
    assertFalse(BytecodePermissionRules.permissionNames().isEmpty());
    for (String name : BytecodePermissionRules.permissionNames()) {
      Permission.valueOf(name);
    }
  }

  @Test
  void rulesReportOnlyNamesTheyAnnounce() throws IOException {
    Set<String> found = new HashSet<>();
    for (Class<?> fixture : BytecodePermissionRulesTest.class.getDeclaredClasses()) {
      found.addAll(scan(fixture));
    }
    assertFalse(found.isEmpty());
    assertTrue(BytecodePermissionRules.permissionNames().containsAll(found), found.toString());
  }

  @Test
  void directCallsAreReported() throws IOException {
    assertEquals(set("NETWORK", "THREADS"), scan(DirectCalls.class));
  }

  @Test
  void methodReferencesAreReported() throws IOException {
    // Socket::new and Files::delete compile to invokedynamic; there is no call instruction.
    assertEquals(set("NETWORK", "FILE_WRITE"), scan(MethodReferences.class));
  }

  @Test
  void readOnlyFileAccessIsNotPrivileged() throws IOException {
    assertEquals(set("FILE_READ"), scan(ReadOnlyFiles.class));
  }

  @Test
  void writingFileAccessIsReported() throws IOException {
    assertEquals(set("FILE_READ", "FILE_WRITE"), scan(WritingFiles.class));
  }

  @Test
  void environmentReadsAreReported() throws IOException {
    assertEquals(set("ENVIRONMENT"), scan(ReadsEnvironment.class));
  }

  @Test
  void gcAndFinalizationAreReported() throws IOException {
    assertEquals(set("JVM_CONTROL"), scan(ControlsJvm.class));
  }

  @Test
  void gcThroughTheMemoryMXBeanIsOnlyJvmControl() throws IOException {
    assertEquals(set("JVM_CONTROL"), scan(GcThroughMXBean.class));
  }

  @Test
  void managementBeansAreJudgedByWhatTheyRead() throws IOException {
    assertEquals(set("MEMORY_INFO"), scan(ReadsHeap.class));
    assertEquals(set("THREAD_INFO"), scan(ReadsOtherThreads.class));
    assertEquals(set("THREAD_INFO"), scan(DumpsAllThreads.class));
    assertEquals(set(), scan(ReadsCurrentThread.class));
    assertEquals(set("SYSTEM_PROPS"), scan(ReadsJvmArguments.class));
    assertEquals(Collections.emptySet(), scan(ReadsOwnProcessNumbers.class));
    assertEquals(set("THREAD_INFO", "MEMORY_INFO", "SYSTEM_PROPS"), scan(UsesMBeanServer.class));
  }

  @Test
  void plainCodeNeedsNothing() throws IOException {
    assertEquals(Collections.emptySet(), scan(Plain.class));
  }

  @Test
  void nonJdkOwnersAreHandedBackForTraversal() throws IOException {
    List<String> owners = new ArrayList<>();
    BytecodePermissionRules.scanClass(bytes(CallsHelper.class), new HashSet<>(), owners);
    assertTrue(owners.contains(Plain.class.getName().replace('.', '/')), owners.toString());
    for (String owner : owners) {
      assertFalse(owner.startsWith("java/"), owner);
    }
  }

  @Test
  void unreadableClassIsAnErrorNotAnEmptyResult() {
    byte[] garbage = "not a class".getBytes(StandardCharsets.ISO_8859_1);
    assertThrows(
        RuntimeException.class,
        () -> BytecodePermissionRules.scanClass(garbage, new HashSet<>(), null));
  }

  // ---- fixtures: never executed, only read ----

  static final class DirectCalls {
    Object run() throws IOException {
      new Thread().start();
      return new Socket();
    }
  }

  static final class ReadsEnvironment {
    Object run() {
      return System.getenv("HOME") + System.getenv().size();
    }
  }

  static final class ControlsJvm {
    @SuppressWarnings("deprecation")
    void run() {
      System.gc();
      Runtime.getRuntime().gc();
      System.runFinalization();
    }
  }

  static final class ReadsHeap {
    Object run() {
      return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
    }
  }

  static final class ReadsOtherThreads {
    Object run() {
      return ManagementFactory.getThreadMXBean().findDeadlockedThreads();
    }
  }

  static final class DumpsAllThreads {
    Object run() {
      return Thread.getAllStackTraces();
    }
  }

  static final class ReadsCurrentThread {
    Object run() {
      Thread t = Thread.currentThread();
      return t.getName() + t.getState();
    }
  }

  static final class ReadsJvmArguments {
    Object run() {
      return ManagementFactory.getRuntimeMXBean().getInputArguments();
    }
  }

  static final class ReadsOwnProcessNumbers {
    long run() {
      return ManagementFactory.getRuntimeMXBean().getUptime()
          + ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime()
          + ManagementFactory.getOperatingSystemMXBean().getAvailableProcessors();
    }
  }

  static final class UsesMBeanServer {
    Object run() {
      return ManagementFactory.getPlatformMBeanServer();
    }
  }

  static final class GcThroughMXBean {
    void run() {
      ManagementFactory.getMemoryMXBean().gc();
    }
  }

  static final class MethodReferences {
    Supplier<Socket> sockets() {
      return Socket::new;
    }

    PathAction deleter() {
      return Files::delete;
    }

    interface PathAction {
      void apply(Path path) throws IOException;
    }
  }

  static final class ReadOnlyFiles {
    // Only the constructor: any other RandomAccessFile call counts as writing unless a "r"
    // constant is loaded just before it.
    Object open(Path path) throws IOException {
      return new RandomAccessFile(path.toFile(), "r");
    }

    long run(Path path) throws IOException {
      try (FileChannel channel = FileChannel.open(path, StandardOpenOption.READ);
          InputStream in = Files.newInputStream(path)) {
        return channel.size() + in.read();
      }
    }
  }

  static final class WritingFiles {
    long run(Path path) throws IOException {
      try (RandomAccessFile file = new RandomAccessFile(path.toFile(), "rw");
          FileChannel channel = FileChannel.open(path, StandardOpenOption.APPEND)) {
        return file.length() + channel.size();
      }
    }
  }

  static final class Plain {
    static int twice(int value) {
      return value * 2;
    }
  }

  static final class CallsHelper {
    int run() {
      return Plain.twice("x".length());
    }
  }

  private static Set<String> scan(Class<?> fixture) throws IOException {
    Set<String> permissions = new HashSet<>();
    BytecodePermissionRules.scanClass(bytes(fixture), permissions, null);
    return permissions;
  }

  private static byte[] bytes(Class<?> type) throws IOException {
    String resource = type.getName().replace('.', '/') + ".class";
    try (InputStream in = type.getClassLoader().getResourceAsStream(resource)) {
      byte[] buffer = new byte[in.available() + 1];
      int length = 0;
      int read;
      while ((read = in.read(buffer, length, buffer.length - length)) != -1) {
        length += read;
        if (length == buffer.length) {
          buffer = Arrays.copyOf(buffer, buffer.length * 2);
        }
      }
      return Arrays.copyOf(buffer, length);
    }
  }

  private static Set<String> set(String... names) {
    Set<String> result = new HashSet<>();
    Collections.addAll(result, names);
    return result;
  }
}
