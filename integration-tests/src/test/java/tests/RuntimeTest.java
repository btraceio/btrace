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
package tests;

import io.btrace.client.Client;
import io.btrace.core.comm.BinaryWireProtocol;
import io.btrace.core.comm.Command;
import io.btrace.core.comm.JavaSerializationProtocol;
import io.btrace.core.comm.ListProbesCommand;
import io.btrace.core.comm.ProtocolConfig;
import io.btrace.core.comm.ProtocolNegotiator;
import io.btrace.core.comm.ProtocolVersion;
import io.btrace.core.comm.WireProtocol;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.Writer;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.FileVisitor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.extension.ExtendWith;
import tests.harness.Completion;
import tests.harness.OutputPump;
import tests.harness.OutputTail;
import tests.harness.StallCapture;
import tests.harness.StallWatchdog;
import tests.harness.TargetRegistry;

/**
 * @author Jaroslav Bachorik
 */
@SuppressWarnings("ConstantConditions")
@ExtendWith(StallWatchdog.class)
public abstract class RuntimeTest {
  private static String cp = null;
  private static String targetAppCp = null;
  protected static String javaHome = null;
  private static String clientClassPath = null;
  private static String eventsClassPath = null;
  private static Path projectRoot = null;
  private static boolean forceDebug = false;
  private static String permissionsFile = null;

  /** Policy file for the target JVM of the next test, instead of the permissive default. */
  protected String permissionsOverride = null;

  private static long defaultTimeoutMs = Long.getLong("btrace.test.timeoutMs", 60000L);
  private static final ProtocolSettings FORCED_V2_PROTOCOL = new ProtocolSettings(2, false, true);

  /** How many of a dynamic-attach target's last output lines a failing test reports. */
  private static final int TARGET_OUTPUT_TAIL_LINES = 400;

  /** Try starting JFR recording if available */
  private boolean startJfr = false;

  /** Display the otput from the test application */
  protected boolean debugTestApp = false;

  /** Run BTrace in debug mode */
  protected boolean debugBTrace = false;

  /** Run BTrace in unsafe mode */
  protected boolean isUnsafe = false;

  /** Timeout in ms to wait for the expected BTrace output */
  protected long timeout = 10000L;

  /** Track retransforming progress */
  protected boolean trackRetransforms = false;

  /** Disconnect after status OK (client -x) */
  protected boolean unattended = false;

  /** Delay before client attach (ms) */
  protected long attachDelayMs = 0;

  /** Dump generated oneliner source */
  protected boolean dumpOneliner = false;

  /** Dump verifier errors in target JVM */
  protected boolean dumpVerifierErrors = false;

  /** Override the BTrace agent/client port (0 = use default 2020) */
  protected int btracePort = 0;

  /** Retransform already-loaded classes for startup-agent tests */
  protected boolean startupRetransform = true;

  /** Provide extra JVM args */
  private static final List<String> extraJvmArgs = new ArrayList<>();

  /**
   * The JaCoCo agent argument for every target and client JVM this harness starts, from the {@code
   * btraceit.coverageAgent} system property that integration-tests/build.gradle sets when Gradle
   * runs with -Pcoverage; empty otherwise. Inserted right after the {@code java} executable. The
   * property name deliberately lacks the {@code btrace.} prefix, which would forward it to targets
   * as a plain system property.
   */
  static List<String> coverageJvmArgs() {
    String agent = System.getProperty("btraceit.coverageAgent", "");
    return agent.isEmpty() ? Collections.emptyList() : Collections.singletonList(agent);
  }

  /** Every target and client JVM the current test started; a timed-out test may still add to it. */
  private final Queue<Process> startedProcesses = new ConcurrentLinkedQueue<>();

  protected boolean attachDebugger = false;
  protected String targetExtensionPath;
  protected String clientBtraceLibs;
  private ProtocolSettings clientProtocolSettings = FORCED_V2_PROTOCOL;
  private ProtocolSettings agentProtocolSettings = FORCED_V2_PROTOCOL;

  /**
   * Resolves the JDK that the target application and the BTrace client run under.
   *
   * <p>{@code TEST_JAVA_HOME} wins, then its {@code JAVA_TEST_HOME} alias, then {@code JAVA_HOME},
   * and finally the JVM running the tests. Every call site used to inline this chain with a
   * different tail - most omitted {@code java.home}, one also omitted the alias - so a bare
   * environment failed in some code paths while succeeding in others.
   *
   * @return the resolved JDK home
   */
  /**
   * Major version of the JDK the integration tests launch targets with (from its {@code release}
   * file; the running JVM's version when the file is missing).
   */
  protected static int testJavaMajor() {
    java.nio.file.Path releaseFile = java.nio.file.Paths.get(resolveTestJavaHome(), "release");
    if (!java.nio.file.Files.isRegularFile(releaseFile)) {
      return Runtime.version().feature();
    }
    java.util.Properties release = new java.util.Properties();
    try (java.io.InputStream in = java.nio.file.Files.newInputStream(releaseFile)) {
      release.load(in);
    } catch (java.io.IOException e) {
      throw new IllegalStateException("Failed to read " + releaseFile, e);
    }
    String version = release.getProperty("JAVA_VERSION", "").replace("\"", "");
    if (version.startsWith("1.")) {
      version = version.substring(2);
    }
    int end = 0;
    while (end < version.length() && Character.isDigit(version.charAt(end))) {
      end++;
    }
    return end == 0 ? 0 : Integer.parseInt(version.substring(0, end));
  }

  protected static String resolveTestJavaHome() {
    String[] candidates = {
      System.getenv("TEST_JAVA_HOME"),
      System.getenv("JAVA_TEST_HOME"),
      System.getenv("JAVA_HOME"),
      System.getProperty("java.home")
    };
    for (String candidate : candidates) {
      if (candidate != null && !candidate.trim().isEmpty()) {
        return candidate;
      }
    }
    throw new IllegalStateException(
        "Cannot resolve a JDK for the integration tests: none of TEST_JAVA_HOME, JAVA_TEST_HOME,"
            + " JAVA_HOME or the java.home system property is set");
  }

  /**
   * Creates a single-threaded executor whose thread is a daemon.
   *
   * <p>Tests submit probe work to a worker thread and tear it down with {@code shutdownNow}, which
   * interrupts. A thread blocked in socket I/O does not answer an interrupt, and a non-daemon
   * worker in that state keeps the test JVM alive after the class finishes, so the build stalls
   * with nothing to report. A daemon thread cannot hold the JVM open.
   *
   * @param name thread name, to make a stuck worker identifiable in a dump
   */
  protected static ExecutorService newDaemonExecutor(String name) {
    return Executors.newSingleThreadExecutor(
        runnable -> {
          Thread t = new Thread(runnable, name);
          t.setDaemon(true);
          return t;
        });
  }

  /**
   * The {@code jcmd} able to attach to a target launched from {@code javaHome}.
   *
   * <p>Resolved per launch site rather than once: targets do not all come from the same JDK, and a
   * mismatched-major {@code jcmd} cannot attach to one.
   */
  protected static String jcmdFor(String javaHome) {
    return javaHome != null ? Paths.get(javaHome, "bin", "jcmd").toString() : "jcmd";
  }

  public static void classSetup() {
    if (System.getProperty("btrace.comm.protocol") == null) {
      System.setProperty("btrace.comm.protocol", "2");
    }
    if (System.getProperty("btrace.comm.autoNegotiate") == null) {
      System.setProperty("btrace.comm.autoNegotiate", "false");
    }
    if (System.getProperty("btrace.comm.forceVersion") == null) {
      System.setProperty("btrace.comm.forceVersion", "true");
    }
    String forceDebugVal = System.getProperty("btrace.test.debug");
    if (forceDebugVal == null) {
      forceDebugVal = System.getenv("BTRACE_TEST_DEBUG");
    }
    forceDebug = Boolean.parseBoolean(forceDebugVal);
    Path libsPath = Paths.get(System.getProperty("btrace.libs"));
    projectRoot = Paths.get(System.getProperty("project.dir"));
    Path btraceJarPath = libsPath.resolve("btrace.jar");

    Assertions.assertTrue(
        Files.isRegularFile(btraceJarPath), "btrace.jar missing in libs directory");
    Path eventsJarPath = projectRoot.resolve("build/libs/events.jar");
    clientClassPath = btraceJarPath.toString();
    eventsClassPath = eventsJarPath.toString();

    cp =
        btraceJarPath
            + File.pathSeparator
            + projectRoot.resolve("build/classes/java/test")
            + File.pathSeparator
            + projectRoot.resolve("build/resources/test")
            + File.pathSeparator
            + eventsClassPath;

    // Target app classpath without btrace.jar - btrace is attached as agent
    targetAppCp =
        projectRoot.resolve("build/classes/java/test")
            + File.pathSeparator
            + projectRoot.resolve("build/resources/test")
            + File.pathSeparator
            + eventsClassPath;

    Assertions.assertNotNull(projectRoot);
    Assertions.assertNotNull(clientClassPath);

    String toolsjar = null;
    javaHome = resolveTestJavaHome().replace("/jre", "");

    Path toolsJarPath = Paths.get(javaHome, "lib", "tools.jar");
    if (Files.exists(toolsJarPath)) {
      toolsjar = toolsJarPath.toString();
    }
    cp = toolsjar != null ? cp + File.pathSeparator + toolsjar : cp;
    System.out.println("=== Using Java: " + javaHome + ", cp: " + cp);

    // Forward any btrace.* system properties to the traced app via JVM args
    // so the agent/client can pick them up (e.g., btrace.verify.transformed, debug flags).
    try {
      System.getProperties().stringPropertyNames().stream()
          .filter(n -> n.startsWith("btrace."))
          .forEach(n -> extraJvmArgs.add("-D" + n + "=" + System.getProperty(n)));
    } catch (Throwable ignore) {
      // best effort; if this fails, tests still run with defaults
    }

    // Prepare permissions policy to allow privileged extensions for tests
    try {
      Path permsDir = projectRoot.resolve("build");
      Files.createDirectories(permsDir);
      Path perms = permsDir.resolve("permissions.properties");
      String content =
          "allowPrivileged=true\n"
              + "allowExtensions=btrace-metrics,btrace-utils,btrace-statsd,btrace-otel,btrace-ext-test,"
              + "btrace-jvmstat,btrace-jmx\n";
      Files.write(perms, content.getBytes(StandardCharsets.UTF_8));
      permissionsFile = perms.toAbsolutePath().toString();
    } catch (IOException ioe) {
      // best effort; leave permissionsFile null if we can't create it
      permissionsFile = null;
    }
  }

  /** Registers a JVM this test started, for stall dumps and for {@link #destroyLeftovers()}. */
  private TargetRegistry.Handle registerProcess(Process process, String label, String jcmdPath) {
    startedProcesses.add(process);
    return TargetRegistry.register(process, label, jcmdPath);
  }

  /**
   * Destroys the target and client JVMs that a test left running, usually because it threw before
   * its own shutdown code. They would otherwise wait on stdin until the whole test JVM exits, and
   * disturb the tests that follow.
   */
  @AfterEach
  final void destroyLeftovers() throws InterruptedException {
    List<Process> leftovers = new ArrayList<>();
    for (Process process : startedProcesses) {
      if (process.isAlive()) {
        leftovers.add(process);
        process.destroyForcibly();
      }
    }
    startedProcesses.clear();
    for (Process process : leftovers) {
      boolean exited = process.waitFor(10, TimeUnit.SECONDS);
      System.out.println(
          "[harness] destroyed a JVM the test left running" + (exited ? "" : "; still alive"));
    }
  }

  protected void reset() {
    permissionsOverride = null;
    debugTestApp = false;
    debugBTrace = false;
    isUnsafe = false;
    unattended = false;
    attachDelayMs = 0;
    dumpOneliner = false;
    dumpVerifierErrors = false;
    btracePort = 0;
    startupRetransform = true;
    timeout = defaultTimeoutMs;
    targetExtensionPath = null;
    clientBtraceLibs = null;
    clientProtocolSettings = FORCED_V2_PROTOCOL;
    agentProtocolSettings = FORCED_V2_PROTOCOL;
  }

  protected void setClientProtocolSettings(
      int protocol, boolean autoNegotiate, boolean forceVersion) {
    clientProtocolSettings = new ProtocolSettings(protocol, autoNegotiate, forceVersion);
  }

  protected void setAgentProtocolSettings(
      int protocol, boolean autoNegotiate, boolean forceVersion) {
    agentProtocolSettings = new ProtocolSettings(protocol, autoNegotiate, forceVersion);
  }

  @SuppressWarnings("DefaultCharset")
  public void testWithJfr(
      String testApp,
      String testScript,
      Completion completion,
      Completion startupCompletion,
      ResultValidator v)
      throws Exception {
    startJfr = true;
    testDynamic(testApp, testScript, completion, v);
    testStartup(testApp, testScript.replace(".java", ".class"), null, startupCompletion, v);
  }

  @SuppressWarnings("DefaultCharset")
  public void test(String testApp, String testScript, Completion completion, ResultValidator v)
      throws Exception {
    test(testApp, testScript, null, completion, v);
  }

  @SuppressWarnings("DefaultCharset")
  public void test(
      String testApp, String testScript, String[] cmdArgs, Completion completion, ResultValidator v)
      throws Exception {
    testDynamic(testApp, testScript, cmdArgs, completion, v);
    testStartup(testApp, testScript.replace(".java", ".class"), cmdArgs, completion, v);
  }

  @SuppressWarnings("DefaultCharset")
  public void testDynamic(
      String testApp, String testScript, Completion completion, ResultValidator v)
      throws Exception {
    testDynamic(testApp, testScript, null, completion, v);
  }

  @SuppressWarnings("DefaultCharset")
  public void testDynamicOneliner(
      String testApp, String oneliner, Completion completion, ResultValidator v) throws Exception {
    testDynamicOneliner(testApp, oneliner, null, completion, v);
  }

  @SuppressWarnings("DefaultCharset")
  public void testDynamicOneliner(
      String testApp, String oneliner, String[] cmdArgs, Completion completion, ResultValidator v)
      throws Exception {
    System.out.println("=== Dynamic attach (oneliner)");
    if (forceDebug) {
      // force debug flags
      debugBTrace = true;
      debugTestApp = true;
    }
    String testJavaHome = resolveTestJavaHome();
    System.out.println("===> test java: " + testJavaHome);
    String jfrFile = null;
    List<String> args = new ArrayList<>(Arrays.asList(testJavaHome + "/bin/java", "-cp", cp));
    if (permissionsOverride != null) {
      args.add("-Dbtrace.permissions=" + permissionsOverride);
    } else if (permissionsFile != null) {
      args.add("-Dbtrace.permissions=" + permissionsFile);
    }
    if (attachDebugger) {
      args.add("-agentlib:jdwp=transport=dt_socket,server=y,address=8000");
    }
    args.add("-XX:+AllowRedefinitionToAddDeleteMethods");
    args.add("-XX:+IgnoreUnrecognizedVMOptions");
    args.add("-XX:+EnableDynamicAgentLoading");
    args.add("-XX:+UnlockDiagnosticVMOptions");
    args.add("-XX:-OmitStackTraceInFastThrow");
    if (dumpVerifierErrors) {
      args.add("-Dbtrace.verifier.dump=true");
    }
    args.addAll(extraJvmArgs);
    if (startJfr) {
      jfrFile = Files.createTempFile("btrace-", ".jfr").toString();
      args.add("-XX:StartFlightRecording=settings=default,dumponexit=true,filename=" + jfrFile);
    }
    args.add("-Dbtrace.test=test");
    args.add(testApp);

    args.addAll(1, coverageJvmArgs());
    ProcessBuilder pb = new ProcessBuilder(args);
    configureTargetEnvironment(pb);

    Process p = pb.start();
    TargetRegistry.Handle stallHandle =
        registerProcess(p, "testDynamicOneliner target", jcmdFor(testJavaHome));
    PrintWriter pw = new PrintWriter(p.getOutputStream());

    StringBuffer stdout = new StringBuffer();
    StringBuffer stderr = new StringBuffer();
    AtomicInteger ret = new AtomicInteger(-1);

    BufferedReader stdoutReader = new BufferedReader(new InputStreamReader(p.getInputStream()));

    CountDownLatch testAppLatch = new CountDownLatch(1);
    AtomicReference<String> pidStringRef = new AtomicReference<>();
    OutputTail targetTail = new OutputTail(TARGET_OUTPUT_TAIL_LINES);

    Thread outT =
        new Thread(
            () -> {
              try {
                String l;
                while ((l = stdoutReader.readLine()) != null) {
                  targetTail.add("out", l);
                  if (l.startsWith("ready:")) {
                    pidStringRef.set(l.split(":")[1]);
                    stallHandle.setPid(pidStringRef.get());
                    testAppLatch.countDown();
                  }
                  if (debugTestApp) {
                    System.out.println("[traced app] " + l);
                  }
                }

              } catch (Exception e) {
                e.printStackTrace(System.err);
              } finally {
                // Only "ready:" or the end of the target's stdout ends the wait. A JVM note on
                // stderr, such as "Picked up JDK_JAVA_OPTIONS", comes before "ready:" and must not
                // start the attach without a pid. Releasing here, after any "ready:" line was
                // recorded, cannot lose that line the way a separate exit waiter could.
                testAppLatch.countDown();
              }
            },
            "STDOUT Reader");
    outT.setDaemon(true);

    BufferedReader stderrReader = new BufferedReader(new InputStreamReader(p.getErrorStream()));

    Thread errT =
        new Thread(
            () -> {
              try {
                String l = null;
                while ((l = stderrReader.readLine()) != null) {
                  targetTail.add("err", l);
                  if (OutputPump.isLauncherNote(l)
                      || l.contains("Server VM warning")
                      || l.contains("XML libraries not available")
                      || l.contains("terminally deprecated method in sun.misc.Unsafe")
                      || l.contains("sun.misc.Unsafe::objectFieldOffset")
                      || l.contains("sun.misc.Unsafe::arrayBaseOffset")
                      || l.contains("Please consider reporting this to the maintainers of class")
                      || l.contains("org.jctools.util.UnsafeAccess")
                      || l.contains("ASM verification requested for ")
                      || l.contains("ASM verification OK for ")) {
                    continue;
                  }
                  if (debugTestApp) {
                    System.err.println("[traced app] " + l);
                  }
                }
              } catch (Exception e) {
                e.printStackTrace(System.err);
              }
            },
            "STDERR Reader");
    errT.setDaemon(true);

    outT.start();
    errT.start();

    testAppLatch.await();
    String pid = pidStringRef.get();
    if (pid == null) {
      throw notReady(p, targetTail, outT, errT);
    }
    System.out.println("Target process ready: " + pid);
    ensureBTracePort();
    if (attachDelayMs > 0) {
      try {
        Thread.sleep(attachDelayMs);
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt();
      }
    }

    Process client = attachOneliner(pid, oneliner, cmdArgs, completion, stdout, stderr);

    System.out.println("Detached.");

    // If JFR was enabled, dump the recording while the target is still guaranteed alive.
    // This MUST happen before the process is signaled to shut down and potentially
    // force-killed below -- destroyForcibly() bypasses JVM shutdown hooks entirely, so
    // dumponexit=true never fires, and dumping against an already-dead PID silently does
    // nothing, leaving a 0-byte JFR file (see the investigation doc for the observed failure).
    if (startJfr && pidStringRef.get() != null) {
      try {
        Thread.sleep(1500L);
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt();
      }
      try {
        ProcessBuilder jcmdPb;
        String jcmdExe = Paths.get(testJavaHome, "bin", "jcmd").toString();
        if (jfrFile != null) {
          jcmdPb =
              new ProcessBuilder(
                  jcmdExe, pidStringRef.get(), "JFR.dump", "name=1", "filename=" + jfrFile);
        } else {
          jcmdPb = new ProcessBuilder(jcmdExe, pidStringRef.get(), "JFR.dump", "name=1");
        }
        Process jcmdProcess = jcmdPb.start();
        // jcmd attaches to the target JVM's own Attach Listener thread, which BTrace's own
        // attach may have left stuck -- bound the wait so a jammed attach mechanism can never
        // hang the whole test run indefinitely.
        if (!jcmdProcess.waitFor(10, TimeUnit.SECONDS)) {
          jcmdProcess.destroyForcibly();
        }
      } catch (Exception e) {
        e.printStackTrace(System.err);
      }
    }

    // Signal the target app to shut down
    pw.println("done");
    pw.flush();

    // Wait for the target process to exit gracefully
    if (!p.waitFor(10, TimeUnit.SECONDS)) {
      System.out.println("Target process did not exit in time, destroying.");
      p.destroyForcibly();
    }

    // Now wait for the client process (should exit quickly once target is gone)
    if (!client.waitFor(10, TimeUnit.SECONDS)) {
      System.out.println("Client process did not exit in time, destroying.");
      client.destroyForcibly();
    }

    ret.set(client.isAlive() ? -1 : client.exitValue());

    outT.join(5000);
    errT.join(5000);

    // Allow a brief grace period for any final output to flush before validation
    try {
      Thread.sleep(500L);
    } catch (InterruptedException ie) {
      Thread.currentThread().interrupt();
    }

    // The target's own output (the agent's log) is otherwise lost; show it with a failure.
    try {
      v.validate(stdout.toString(), stderr.toString(), ret.get(), jfrFile);
    } catch (AssertionError | RuntimeException failure) {
      targetTail.attachTo(failure);
      throw failure;
    }
  }

  @SuppressWarnings("DefaultCharset")
  public void testDynamic(
      String testApp, String testScript, String[] cmdArgs, Completion completion, ResultValidator v)
      throws Exception {
    System.out.println("=== Dynamic attach");
    if (forceDebug) {
      // force debug flags
      debugBTrace = true;
      debugTestApp = true;
    }
    String testJavaHome = resolveTestJavaHome();
    System.out.println("===> test java: " + testJavaHome);
    String jfrFile = null;
    List<String> args =
        new ArrayList<>(Arrays.asList(testJavaHome + "/bin/java", "-cp", targetAppCp));
    if (permissionsOverride != null) {
      args.add("-Dbtrace.permissions=" + permissionsOverride);
    } else if (permissionsFile != null) {
      args.add("-Dbtrace.permissions=" + permissionsFile);
    }
    if (attachDebugger) {
      args.add("-agentlib:jdwp=transport=dt_socket,server=y,address=8000");
    }
    args.add("-XX:+AllowRedefinitionToAddDeleteMethods");
    args.add("-XX:+IgnoreUnrecognizedVMOptions");
    args.add("-XX:+EnableDynamicAgentLoading");
    args.add("-XX:+UnlockDiagnosticVMOptions");
    args.add("-XX:-OmitStackTraceInFastThrow");
    //    args.add("-Xlog");

    // uncomment the following line to get extra JFR logs
    //    args.add("-Xlog:jfr*=trace");
    args.addAll(extraJvmArgs);
    args.addAll(agentProtocolSettings.arguments());
    if (startJfr) {
      jfrFile = Files.createTempFile("btrace-", ".jfr").toString();
      args.add("-XX:StartFlightRecording=settings=default,dumponexit=true,filename=" + jfrFile);
    }
    args.add("-Dbtrace.test=test");
    args.add(testApp);

    args.addAll(1, coverageJvmArgs());
    ProcessBuilder pb = new ProcessBuilder(args);
    configureTargetEnvironment(pb);

    Process p = pb.start();
    TargetRegistry.Handle stallHandle =
        registerProcess(p, "testDynamic target", jcmdFor(testJavaHome));
    PrintWriter pw = new PrintWriter(p.getOutputStream());

    StringBuffer stdout = new StringBuffer();
    StringBuffer stderr = new StringBuffer();
    AtomicInteger ret = new AtomicInteger(-1);

    BufferedReader stdoutReader = new BufferedReader(new InputStreamReader(p.getInputStream()));

    CountDownLatch testAppLatch = new CountDownLatch(1);
    AtomicReference<String> pidStringRef = new AtomicReference<>();
    OutputTail targetTail = new OutputTail(TARGET_OUTPUT_TAIL_LINES);

    Thread outT =
        new Thread(
            () -> {
              try {
                String l;
                while ((l = stdoutReader.readLine()) != null) {
                  targetTail.add("out", l);
                  if (l.startsWith("ready:")) {
                    pidStringRef.set(l.split(":")[1]);
                    stallHandle.setPid(pidStringRef.get());
                    testAppLatch.countDown();
                  }
                  if (debugTestApp) {
                    System.out.println("[traced app] " + l);
                  }
                }

              } catch (Exception e) {
                e.printStackTrace(System.err);
              } finally {
                // Only "ready:" or the end of the target's stdout ends the wait. A JVM note on
                // stderr, such as "Picked up JDK_JAVA_OPTIONS", comes before "ready:" and must not
                // start the attach without a pid. Releasing here, after any "ready:" line was
                // recorded, cannot lose that line the way a separate exit waiter could.
                testAppLatch.countDown();
              }
            },
            "STDOUT Reader");
    outT.setDaemon(true);

    BufferedReader stderrReader = new BufferedReader(new InputStreamReader(p.getErrorStream()));

    Thread errT =
        new Thread(
            () -> {
              try {
                String l = null;
                while ((l = stderrReader.readLine()) != null) {
                  targetTail.add("err", l);
                  if (OutputPump.isLauncherNote(l)
                      || l.contains("Server VM warning")
                      || l.contains("XML libraries not available")
                      || l.contains("terminally deprecated method in sun.misc.Unsafe")
                      || l.contains("sun.misc.Unsafe::objectFieldOffset")
                      || l.contains("sun.misc.Unsafe::arrayBaseOffset")
                      || l.contains("Please consider reporting this to the maintainers of class")
                      || l.contains("org.jctools.util.UnsafeAccess")
                      || l.contains("ASM verification requested for ")
                      || l.contains("ASM verification OK for ")) {
                    continue;
                  }
                  if (debugTestApp) {
                    System.err.println("[traced app] " + l);
                  }
                }
              } catch (Exception e) {
                e.printStackTrace(System.err);
              }
            },
            "STDERR Reader");
    errT.setDaemon(true);

    outT.start();
    errT.start();

    testAppLatch.await();
    String pid = pidStringRef.get();
    if (pid == null) {
      throw notReady(p, targetTail, outT, errT);
    }
    System.out.println("Target process ready: " + pid);
    ensureBTracePort();
    if (attachDelayMs > 0) {
      try {
        Thread.sleep(attachDelayMs);
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt();
      }
    }

    Process client = attach(pid, testScript, cmdArgs, completion, stdout, stderr);

    System.out.println("Detached.");

    // If JFR was enabled, dump the recording while the target is still guaranteed alive.
    // This MUST happen before the process is signaled to shut down and potentially
    // force-killed below -- destroyForcibly() bypasses JVM shutdown hooks entirely, so
    // dumponexit=true never fires, and dumping against an already-dead PID silently does
    // nothing, leaving a 0-byte JFR file (see the investigation doc for the observed failure).
    if (startJfr && pidStringRef.get() != null) {
      try {
        Thread.sleep(1500L);
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt();
      }
      try {
        ProcessBuilder jcmdPb;
        String jcmdExe = Paths.get(testJavaHome, "bin", "jcmd").toString();
        if (jfrFile != null) {
          jcmdPb =
              new ProcessBuilder(
                  jcmdExe, pidStringRef.get(), "JFR.dump", "name=1", "filename=" + jfrFile);
        } else {
          jcmdPb = new ProcessBuilder(jcmdExe, pidStringRef.get(), "JFR.dump", "name=1");
        }
        Process jcmdProcess = jcmdPb.start();
        // jcmd attaches to the target JVM's own Attach Listener thread, which BTrace's own
        // attach may have left stuck -- bound the wait so a jammed attach mechanism can never
        // hang the whole test run indefinitely.
        if (!jcmdProcess.waitFor(10, TimeUnit.SECONDS)) {
          jcmdProcess.destroyForcibly();
        }
      } catch (Exception ignore) {
        // best effort
      }
    }

    // Signal the target app to shut down
    pw.println("done");
    pw.flush();

    // Wait for the target process to exit gracefully
    if (!p.waitFor(10, TimeUnit.SECONDS)) {
      System.out.println("Target process did not exit in time, destroying.");
      p.destroyForcibly();
    }

    // Now wait for the client process (should exit quickly once target is gone)
    if (!client.waitFor(10, TimeUnit.SECONDS)) {
      System.out.println("Client process did not exit in time, destroying.");
      client.destroyForcibly();
    }

    ret.set(client.isAlive() ? -1 : client.exitValue());

    outT.join(5000);
    errT.join(5000);

    // Allow a brief grace period for any final output to flush before validation
    try {
      Thread.sleep(500L);
    } catch (InterruptedException ie) {
      Thread.currentThread().interrupt();
    }

    // The target's own output (the agent's log) is otherwise lost; show it with a failure.
    try {
      v.validate(stdout.toString(), stderr.toString(), ret.get(), jfrFile);
    } catch (AssertionError | RuntimeException failure) {
      targetTail.attachTo(failure);
      throw failure;
    }
  }

  public void testStartup(
      String testApp, String testScript, String[] cmdArgs, Completion completion, ResultValidator v)
      throws Exception {
    System.out.println("=== On-Startup");
    Path agentPath = locateAgent();
    if (agentPath == null) {
      throw new RuntimeException("Missing btrace.jar or btrace-agent.jar");
    }
    if (forceDebug) {
      // force debug flags
      debugBTrace = true;
      debugTestApp = true;
    }
    String testJavaHome = resolveTestJavaHome();
    String jfrFile = null;
    List<String> args =
        new ArrayList<>(Arrays.asList(testJavaHome + "/bin/java", "-cp", targetAppCp));
    if (cmdArgs != null && cmdArgs.length > 0) {
      args.addAll(Arrays.asList(cmdArgs));
    }
    if (permissionsOverride != null) {
      args.add("-Dbtrace.permissions=" + permissionsOverride);
    } else if (permissionsFile != null) {
      args.add("-Dbtrace.permissions=" + permissionsFile);
    }
    if (attachDebugger) {
      args.add("-agentlib:jdwp=transport=dt_socket,server=y,address=8000");
    }
    args.add("-XX:+AllowRedefinitionToAddDeleteMethods");
    args.add("-XX:+IgnoreUnrecognizedVMOptions");
    args.add("-XX:+UnlockDiagnosticVMOptions");
    //    args.add("-Xlog:exceptions");
    // uncomment the following line to get extra JFR logs
    //    args.add("-Xlog:jfr*=trace");
    args.add("-Dbtrace.suppressJavaDeprecationWarning=true");
    args.addAll(extraJvmArgs);
    if (startJfr) {
      jfrFile = Files.createTempFile("btrace-", ".jfr").toString();
      args.add("-XX:StartFlightRecording=settings=default,dumponexit=true,filename=" + jfrFile);
    }

    String agentSetup =
        "-javaagent:"
            + agentPath
            + "=script="
            + locateTrace(testScript)
            + ",scriptOutputFile=::stdout,startupRetransform="
            + startupRetransform;
    if (debugBTrace) {
      agentSetup += ",debug=true,dumpClasses=true,dumpDir=/tmp/btrace";
    }
    args.add(agentSetup);
    args.add(testApp);

    args.addAll(1, coverageJvmArgs());
    ProcessBuilder pb = new ProcessBuilder(args);
    configureTargetEnvironment(pb);

    Process p = pb.start();
    TargetRegistry.Handle stallHandle =
        registerProcess(p, "testStartup target", jcmdFor(testJavaHome));
    PrintWriter pw = new PrintWriter(p.getOutputStream());

    StringBuffer stdout = new StringBuffer();
    StringBuffer stderr = new StringBuffer();
    AtomicInteger ret = new AtomicInteger(-1);

    AtomicReference<String> pidStringRef = new AtomicReference<>();

    // The target app prints "ready:<pid>" as its very first stdout line, unconditionally (see
    // resources.TestApp#start) -- on-startup mode has no separate client process to synchronize
    // with, so this is purely a side channel to recover the target's PID for the JFR-dump step
    // below. Intercept it ahead of the real completion so that bootstrap line never counts toward
    // the caller's completion condition, matching the previous hand-rolled reader's behavior of
    // excluding "ready:" lines from checkLines.
    Completion readyAwareCompletion =
        new Completion() {
          @Override
          public boolean onStdout(String line) {
            if (line.startsWith("ready:")) {
              pidStringRef.set(line.split(":")[1]);
              stallHandle.setPid(pidStringRef.get());
              return false;
            }
            return completion.onStdout(line);
          }

          @Override
          public boolean onStderr(String line) {
            return completion.onStderr(line);
          }

          @Override
          public String describe() {
            return completion.describe();
          }
        };

    // Startup tests need extra time: the target JVM must start, load the agent, instrument all
    // matching classes, and then print output. Use 4× the dynamic-attach timeout.
    long startupTimeoutMs = timeout * 4;
    boolean completed =
        OutputPump.run(
            p,
            readyAwareCompletion,
            startupTimeoutMs,
            debugBTrace,
            Arrays.asList(
                "SLF4J",
                "Server VM warning",
                "XML",
                "Successfully started BTrace probe",
                "terminally deprecated method in sun.misc.Unsafe",
                "sun.misc.Unsafe::objectFieldOffset",
                "sun.misc.Unsafe::arrayBaseOffset",
                "Please consider reporting this to the maintainers of class",
                "org.jctools.util.UnsafeAccess",
                "ASM verification requested for ",
                "ASM verification OK for ",
                "A restricted method",
                "has been called by",
                "enable-native-access",
                "Restricted methods will be blocked"),
            Collections.emptyList(),
            stdout,
            stderr);
    if (!completed) {
      System.out.println(
          "[harness] timed out after "
              + startupTimeoutMs
              + "ms waiting for "
              + completion.describe()
              + "; stdout so far:\n"
              + stdout);
    }
    // Allow some time for late BTrace output to flush in on-startup mode.
    try {
      Thread.sleep(1000L);
    } catch (InterruptedException ie) {
      Thread.currentThread().interrupt();
    }

    if (startJfr && pidStringRef.get() != null) {
      // Give the periodic event at least one interval to fire before dumping
      try {
        Thread.sleep(1500L);
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt();
      }
      // Dump the current recording into the configured file to ensure events are flushed
      ProcessBuilder jcmdPb;
      String jcmdExe =
          testJavaHome != null ? Paths.get(testJavaHome, "bin", "jcmd").toString() : "jcmd";
      if (jfrFile != null) {
        jcmdPb =
            new ProcessBuilder(
                jcmdExe, pidStringRef.get(), "JFR.dump", "name=1", "filename=" + jfrFile);
      } else {
        jcmdPb = new ProcessBuilder(jcmdExe, pidStringRef.get(), "JFR.dump", "name=1");
      }
      try {
        Process jcmdProcess = jcmdPb.start();
        // jcmd attaches to the target JVM's own Attach Listener thread, which the on-startup
        // agent's attach may have left stuck -- bound the wait so a jammed attach mechanism can
        // never hang the whole test run indefinitely.
        if (!jcmdProcess.waitFor(10, TimeUnit.SECONDS)) {
          jcmdProcess.destroyForcibly();
        }
      } catch (Exception e) {
        e.printStackTrace(System.err);
      }
    }

    try {
      v.validate(stdout.toString(), stderr.toString(), ret.get(), jfrFile);
    } finally {
      // Clean up the target process even when validation fails, otherwise later tests can inherit
      // a still-running startup target and fail for the wrong reason.
      pw.println("done");
      pw.flush();
      if (!p.waitFor(10, TimeUnit.SECONDS)) {
        p.destroyForcibly();
      }
    }
  }

  protected Path locateAgent() {
    Path start = projectRoot.resolve("../btrace-dist/build/resources/main");
    // [0] = masked btrace.jar, [1] = old btrace-agent.jar
    Path[] tracePath = new Path[2];
    try {
      Files.walkFileTree(
          start,
          new FileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs)
                throws IOException {
              return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
                throws IOException {
              String fileName = file.getFileName().toString();
              if (fileName.equals("btrace.jar")) {
                // Prefer the new masked btrace.jar
                tracePath[0] = file;
                return FileVisitResult.TERMINATE;
              }
              if (fileName.equals("btrace-agent.jar") && tracePath[1] == null) {
                // Fall back to old btrace-agent.jar
                tracePath[1] = file;
              }
              return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) throws IOException {
              return FileVisitResult.TERMINATE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc)
                throws IOException {
              return FileVisitResult.CONTINUE;
            }
          });
    } catch (IOException e) {
      e.printStackTrace();
    }
    // Prefer masked btrace.jar, fall back to btrace-agent.jar
    return tracePath[0] != null ? tracePath[0] : tracePath[1];
  }

  public static final class TestApp {
    /** How long a target gets to exit on its own after being told to stop. */
    private static final int SHUTDOWN_TIMEOUT_SECONDS = 30;

    /** How long it then gets after being destroyed forcibly. */
    private static final int FORCED_SHUTDOWN_TIMEOUT_SECONDS = 10;

    private int pid;
    private final CountDownLatch testAppLatch = new CountDownLatch(1);
    private final Process process;
    private final Thread stderrThread;
    private final StringBuilder startupStderr = new StringBuilder();
    private final StringBuilder stdout = new StringBuilder();

    /** The per-run grace period a target gets to exit on its own after being told to stop. */
    private static volatile int shutdownTimeoutSeconds = SHUTDOWN_TIMEOUT_SECONDS;

    public TestApp(Process process, boolean debug, TargetRegistry.Handle stallHandle) {
      this.process = process;

      BufferedReader stdoutReader =
          new BufferedReader(new InputStreamReader(process.getInputStream()));

      Thread outT =
          new Thread(
              () -> {
                try {
                  String l;
                  while ((l = stdoutReader.readLine()) != null) {
                    synchronized (stdout) {
                      stdout.append(l).append('\n');
                    }
                    if (l.startsWith("ready:")) {
                      pid = Integer.parseInt(l.split(":")[1]);
                      stallHandle.setPid(String.valueOf(pid));
                      testAppLatch.countDown();
                    }
                    if (debug) {
                      System.out.println("[traced app] " + l);
                    }
                  }

                } catch (Exception e) {
                  e.printStackTrace(System.err);
                } finally {
                  // Released after any "ready:" line was recorded, when stdout ends with the
                  // target or the reader fails; see testDynamic.
                  testAppLatch.countDown();
                }
              },
              "STDOUT Reader");
      outT.setDaemon(true);

      BufferedReader stderrReader =
          new BufferedReader(new InputStreamReader(process.getErrorStream()));

      Thread errT =
          new Thread(
              () -> {
                try {
                  String l = null;
                  while ((l = stderrReader.readLine()) != null) {
                    if (OutputPump.isLauncherNote(l)
                        || l.contains("Server VM warning")
                        || l.contains("XML libraries not available")) {
                      continue;
                    }
                    synchronized (startupStderr) {
                      startupStderr.append(l).append('\n');
                    }
                    if (debug) {
                      System.err.println("[traced app] " + l);
                    }
                  }
                } catch (Exception e) {
                  e.printStackTrace(System.err);
                }
              },
              "STDERR Reader");
      errT.setDaemon(true);
      stderrThread = errT;

      outT.start();
      errT.start();
    }

    /**
     * Shortens the grace period before {@link #stop()} treats a target as wedged, for the
     * sentinel's own test.
     *
     * <p>Restore the previous value in a {@code finally}: the field is shared by every test in this
     * JVM and a leaked short period would force-kill healthy targets.
     */
    static void setShutdownTimeoutSecondsForTesting(int seconds) {
      shutdownTimeoutSeconds = seconds;
    }

    /** The current grace period, so the sentinel test can save and restore it. */
    static int shutdownTimeoutSeconds() {
      return shutdownTimeoutSeconds;
    }

    public void stop() throws InterruptedException {
      if (process.isAlive()) {
        PrintWriter pw = new PrintWriter(process.getOutputStream());
        pw.println("done");
        pw.flush();
        // Bounded: a target that ignores "done" -- because the agent still holds it, or a probe
        // never detached -- used to block the test here indefinitely, which surfaces as a job that
        // burns its entire timeout with no failing assertion and leaves the JVM behind.
        if (!process.waitFor(shutdownTimeoutSeconds, TimeUnit.SECONDS)) {
          // Issue #932: the force-kill bounds the test but also masks the wedge it kills. A
          // target stuck in its exit path (e.g. an agent shutdown hook inside retransform)
          // still lets the test method finish, so neither the watchdog nor the JUnit timeout
          // fire -- the wedge disappears without a trace. Capture the target's threads while
          // it is still wedged: this is the one observable moment it leaves behind.
          captureExitWedge();
          process.destroyForcibly();
          process.waitFor(FORCED_SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        }
      }
    }

    /** Everything the target has written to stdout and stderr so far. */
    public String capturedOutput() {
      StringBuilder all = new StringBuilder();
      synchronized (stdout) {
        all.append(stdout);
      }
      synchronized (startupStderr) {
        all.append(startupStderr);
      }
      return all.toString();
    }

    /**
     * Writes the wedged target's thread dump to the stall-dumps directory before the force-kill.
     *
     * <p>Best effort by contract: a capture that fails degrades to a marker line, never to an
     * exception or an unbounded wait, because the caller is a teardown that must stay bounded.
     */
    private void captureExitWedge() {
      long waitedMs = TimeUnit.SECONDS.toMillis(shutdownTimeoutSeconds);
      try {
        Path dumpFile =
            StallWatchdog.dumpDir()
                .resolve("exit-wedge-" + wedgeLabel() + "-" + System.currentTimeMillis() + ".txt");
        Files.createDirectories(dumpFile.getParent());
        try (Writer sink =
            Files.newBufferedWriter(
                dumpFile,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND)) {
          StallCapture.captureExitWedge(sink, exitWedgeTarget(), waitedMs);
        }
        System.out.println(
            "[exit-wedge] target "
                + wedgeLabel()
                + " ignored 'done' for "
                + waitedMs / 1000
                + "s; thread dump preserved at "
                + dumpFile.toAbsolutePath()
                + " before forced destroy");
      } catch (Throwable t) {
        System.out.println("[exit-wedge] capture failed for target " + wedgeLabel() + ": " + t);
      }
    }

    private String wedgeLabel() {
      return pid > 0 ? "pid-" + pid : "unready";
    }

    /** This target's registry snapshot, or {@code null} if it was never registered. */
    private TargetRegistry.Snapshot exitWedgeTarget() {
      for (TargetRegistry.Snapshot snapshot : TargetRegistry.liveTargets()) {
        if (snapshot.getProcess() == process) {
          return snapshot;
        }
      }
      return null;
    }

    public int getPid() throws InterruptedException {
      if (!testAppLatch.await(30, TimeUnit.SECONDS)) {
        throw new IllegalStateException(
            "Target process did not become ready within 30 seconds: " + capturedOutput());
      }
      if (pid <= 0) {
        // The end of stdout released the latch; the last stderr lines may still be unread.
        stderrThread.join(5000);
        throw new IllegalStateException(
            "Target process exited before becoming ready: " + capturedOutput());
      }
      return pid;
    }
  }

  public TestApp launchTestApp(String testApp, String... cmdArgs) throws Exception {
    return launchTestAppInternal(testApp, null, Collections.emptyList(), cmdArgs);
  }

  protected TestApp launchTestAppWithAgent(
      String testApp, String agentArguments, String... jvmArguments) throws Exception {
    return launchTestAppInternal(
        testApp, agentArguments, Arrays.asList(jvmArguments), new String[0]);
  }

  private TestApp launchTestAppInternal(
      String testApp, String agentArguments, List<String> additionalJvmArguments, String... cmdArgs)
      throws Exception {
    if (forceDebug) {
      // force debug flags
      debugBTrace = true;
      debugTestApp = true;
    }
    String testJavaHome = resolveTestJavaHome();
    String jfrFile = null;
    List<String> args = new ArrayList<>(Arrays.asList(testJavaHome + "/bin/java", "-cp", cp));
    if (attachDebugger) {
      args.add("-agentlib:jdwp=transport=dt_socket,server=y,address=8000");
    }
    args.add("-XX:+AllowRedefinitionToAddDeleteMethods");
    args.add("-XX:+IgnoreUnrecognizedVMOptions");
    args.add("-Dbtrace.suppressJavaDeprecationWarning=true");
    // uncomment the following line to get extra JFR logs
    //    args.add("-Xlog:jfr*=trace");
    args.addAll(extraJvmArgs);
    args.addAll(additionalJvmArguments);
    if (startJfr) {
      jfrFile = Files.createTempFile("btrace-", ".jfr").toString();
      args.add("-XX:StartFlightRecording=settings=default,dumponexit=true,filename=" + jfrFile);
    }
    if (agentArguments != null) {
      Path agentPath = locateAgent();
      if (agentPath == null) {
        throw new IllegalStateException("Missing btrace.jar or btrace-agent.jar");
      }
      args.add("-javaagent:" + agentPath + "=" + agentArguments);
    }
    args.add(testApp);
    args.addAll(Arrays.asList(cmdArgs));

    args.addAll(1, coverageJvmArgs());
    ProcessBuilder pb = new ProcessBuilder(args);
    configureTargetEnvironment(pb);

    Process target = pb.start();
    TargetRegistry.Handle stallHandle =
        registerProcess(target, "TestApp target", jcmdFor(testJavaHome));
    return new TestApp(target, debugTestApp, stallHandle);
  }

  public interface ProcessOutputProcessor {
    boolean onStdout(int lineno, String line);

    boolean onStderr(int lineno, String line);
  }

  public void runBTrace(String[] args, ProcessOutputProcessor outputProcessor) throws Exception {
    List<String> argVals =
        new ArrayList<>(
            Arrays.asList(
                javaHome + "/bin/java",
                "-Dbtrace.suppressJavaDeprecationWarning=true",
                "-cp",
                cp,
                "io.btrace.boot.Loader",
                "-cp",
                eventsClassPath,
                "-d",
                Paths.get(System.getProperty("java.io.tmpdir"), "btrace-test").toString()));
    if (debugBTrace) {
      int mainClassIdx = argVals.indexOf("io.btrace.boot.Loader");
      argVals.add(mainClassIdx + 1, "-v");
    }
    argVals.addAll(Arrays.asList(args));
    if (Files.exists(Paths.get(javaHome, "lib", "modules"))) {
      argVals.addAll(
          1,
          Arrays.asList(
              "--add-exports",
              "jdk.internal.jvmstat/sun.jvmstat.monitor=ALL-UNNAMED",
              "--add-modules",
              "jdk.attach",
              "--add-exports",
              "jdk.attach/sun.tools.attach=ALL-UNNAMED"));
    }

    argVals.addAll(1, coverageJvmArgs());
    ProcessBuilder pb = new ProcessBuilder(argVals);

    pb.environment().remove("JAVA_TOOL_OPTIONS");
    Process p = pb.start();
    // The btrace client runs in its own JVM; a stall on the client side is the shape this
    // watchdog exists for, so its threads must be dumpable too. No ready: line to parse --
    // TargetRegistry falls back to Process.pid().
    registerProcess(p, "runBTrace client", jcmdFor(javaHome));

    AtomicBoolean done = new AtomicBoolean(false);

    Thread stderrThread =
        new Thread(
            () -> {
              try {
                BufferedReader br =
                    new BufferedReader(
                        new InputStreamReader(p.getErrorStream(), StandardCharsets.UTF_8));

                int lineno = 0;
                String line = null;
                boolean callbackActive = true;
                while ((line = br.readLine()) != null) {
                  System.out.println("[btrace err] " + line);
                  if (OutputPump.isLauncherNote(line)
                      || line.contains("Server VM warning")
                      || line.contains("XML libraries not available")
                      || line.contains("Successfully started BTrace probe")
                      || line.contains("Connection reset")) {
                    // skip JVM generated warnings
                    continue;
                  }
                  if (line.startsWith("[traced app]") || line.startsWith("[btrace out]")) {
                    // skip test debug lines
                    continue;
                  }
                  if (line.contains(" uses BTraceUtils, ")) {
                    // old-style test probes on purpose: the compiler names the extensions they need
                    continue;
                  }
                  if (callbackActive && !outputProcessor.onStderr(++lineno, line)) {
                    callbackActive = false;
                    // Continue draining output to prevent buffer fill-up and deadlock,
                    // but stop calling the callback
                    done.set(true);
                  }
                  ;
                }
              } catch (Exception e) {
                throw new Error(e);
              }
            },
            "Stderr Reader");

    Thread stdoutThread =
        new Thread(
            () -> {
              try {
                BufferedReader br =
                    new BufferedReader(
                        new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
                int lineno = 1;
                String line = null;
                boolean callbackActive = true;
                while ((line = br.readLine()) != null) {
                  if (callbackActive && !outputProcessor.onStdout(lineno, line)) {
                    callbackActive = false;
                    // Continue draining output to prevent buffer fill-up and deadlock,
                    // but stop calling the callback
                    done.set(true);
                  }
                  if (!(debugBTrace && line.contains("DEBUG"))) {
                    lineno++;
                  }
                }
              } catch (Exception e) {
                throw new Error(e);
              }
            },
            "Stdout Reader");

    stderrThread.setDaemon(true);
    stdoutThread.setDaemon(true);

    stderrThread.start();
    stdoutThread.start();

    // Wait adaptively: if callbacks indicate completion (done=true), shorten wait and terminate
    long deadline = System.currentTimeMillis() + 30000; // 30s max
    while ((stderrThread.isAlive() || stdoutThread.isAlive())
        && System.currentTimeMillis() < deadline) {
      if (done.get()) {
        // Give the client a brief grace period to exit on its own
        try {
          Thread.sleep(200);
        } catch (InterruptedException ie) {
          Thread.currentThread().interrupt();
        }
        if (p.isAlive()) {
          p.destroy();
          try {
            Thread.sleep(200);
          } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
          }
          if (p.isAlive()) {
            p.destroyForcibly();
          }
        }
        // After short-circuiting, only wait up to 1s more for threads to drain
        deadline = System.currentTimeMillis() + 1000;
      }
      try {
        Thread.sleep(100);
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt();
      }
    }

    // If threads are still alive, process likely hung - destroy it
    if (stderrThread.isAlive() || stdoutThread.isAlive()) {
      System.err.println(
          "WARNING: BTrace process output threads still alive after timeout, destroying process");
      p.destroyForcibly();
      // Give threads a moment to notice process died
      stderrThread.join(1000);
      stdoutThread.join(1000);
    }
  }

  public Process runBTrace(
      String[] args, Completion completion, StringBuffer stdout, StringBuffer stderr)
      throws Exception {
    List<String> argVals =
        new ArrayList<>(
            Arrays.asList(
                javaHome + "/bin/java",
                "-Dbtrace.suppressJavaDeprecationWarning=true",
                "-cp",
                cp,
                "io.btrace.boot.Loader",
                "-cp",
                eventsClassPath,
                "-d",
                Paths.get(System.getProperty("java.io.tmpdir"), "btrace-test").toString()));
    if (debugBTrace) {
      int mainClassIdx = argVals.indexOf("io.btrace.boot.Loader");
      argVals.add(mainClassIdx + 1, "-v");
    }
    argVals.addAll(Arrays.asList(args));
    if (Files.exists(Paths.get(javaHome, "lib", "modules"))) {
      argVals.addAll(
          1,
          Arrays.asList("--add-exports", "jdk.internal.jvmstat/sun.jvmstat.monitor=ALL-UNNAMED"));
    }
    argVals.addAll(1, coverageJvmArgs());
    ProcessBuilder pb = new ProcessBuilder(argVals);

    pb.environment().remove("JAVA_TOOL_OPTIONS");
    Process p = pb.start();
    // The btrace client runs in its own JVM; a stall on the client side is the shape this
    // watchdog exists for, so its threads must be dumpable too. No ready: line to parse --
    // TargetRegistry falls back to Process.pid().
    registerProcess(p, "runBTrace client", jcmdFor(javaHome));

    OutputPump.run(
        p,
        completion,
        timeout,
        debugBTrace,
        Arrays.asList(
            "Server VM warning",
            "XML libraries not available",
            "Connection reset",
            " uses BTraceUtils, "),
        Arrays.asList("[traced app]", "[btrace out]"),
        stdout,
        stderr);

    return p;
  }

  public File locateTrace(String trace) {
    //    Path start = projectRoot.resolve("src");
    List<Path> roots = new ArrayList<>();
    if (trace.toLowerCase().endsWith(".java")) {
      roots.add(projectRoot.resolve("src"));
    } else {
      roots.add(projectRoot.resolve("build/classes"));
      roots.add(projectRoot.resolve("build/resources/test"));
      roots.add(projectRoot.resolve("../btrace-instr/build/classes"));
    }
    Path[] tracePath = new Path[1];
    for (Path start : roots) {
      try {
        Files.walkFileTree(
            start,
            new FileVisitor<Path>() {
              @Override
              public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs)
                  throws IOException {
                return FileVisitResult.CONTINUE;
              }

              @Override
              public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
                  throws IOException {
                if (file.toString().replace('\\', '/').endsWith(trace)) {
                  tracePath[0] = file;
                  return FileVisitResult.TERMINATE;
                }
                return FileVisitResult.CONTINUE;
              }

              @Override
              public FileVisitResult visitFileFailed(Path file, IOException exc)
                  throws IOException {
                return FileVisitResult.TERMINATE;
              }

              @Override
              public FileVisitResult postVisitDirectory(Path dir, IOException exc)
                  throws IOException {
                return FileVisitResult.CONTINUE;
              }
            });
      } catch (IOException e) {
        e.printStackTrace();
      }
      if (tracePath[0] != null) {
        return tracePath[0].toFile();
      }
    }
    return null;
  }

  /**
   * The failure for a target whose stdout ended, or whose stdout reader failed, before "ready:".
   * Validating instead would see empty output, which passes any check that only looks for the
   * absence of errors.
   */
  private static AssertionError notReady(Process target, OutputTail targetTail, Thread... readers)
      throws InterruptedException {
    String state;
    if (target.waitFor(5, TimeUnit.SECONDS)) {
      state = "it exited with code " + target.exitValue();
    } else {
      state = "its output could not be read; it was destroyed";
      target.destroyForcibly();
    }
    for (Thread reader : readers) {
      reader.join(5000); // the last lines, such as a launcher error, may still be unread
    }
    AssertionError failure = new AssertionError("The target did not report ready: " + state);
    targetTail.attachTo(failure);
    return failure;
  }

  private Process attach(
      String pid,
      String trace,
      String[] cmdArgs,
      Completion completion,
      StringBuffer stdout,
      StringBuffer stderr)
      throws Exception {
    File traceFile = locateTrace(trace);
    String clientClasspath = clientClasspath();
    List<String> argVals =
        new ArrayList<>(
            Arrays.asList(
                javaHome + "/bin/java",
                "-Dcom.sun.btrace.unsafe=" + isUnsafe,
                "-Dcom.sun.btrace.debug=" + debugBTrace,
                "-Dcom.sun.btrace.trackRetransforms=" + trackRetransforms,
                "-Dbtrace.port=" + getBTracePort(),
                "-Dbtrace.libs=" + System.getProperty("btrace.libs"),
                "-Dbtrace.suppressJavaDeprecationWarning=true",
                "-cp",
                clientClasspath,
                "io.btrace.boot.Loader",
                "-p",
                String.valueOf(getBTracePort()),
                "-cp",
                eventsClassPath,
                "-d",
                Paths.get(System.getProperty("java.io.tmpdir"), "btrace-test").toString()));
    argVals.addAll(4, clientProtocolSettings.arguments());
    if (debugBTrace) {
      argVals.add("-v");
    }
    if (dumpOneliner) {
      int cpIdx = argVals.indexOf("-cp");
      if (cpIdx > -1) {
        argVals.add(cpIdx, "-Dbtrace.oneliner.dump=true");
      }
    }
    if (unattended) {
      argVals.add("-x");
    }
    argVals.addAll(Arrays.asList(pid, traceFile.getAbsolutePath()));
    if (cmdArgs != null) {
      argVals.addAll(Arrays.asList(cmdArgs));
    }
    if (Files.exists(Paths.get(javaHome, "lib", "modules"))) {
      argVals.addAll(
          1,
          Arrays.asList("--add-exports", "jdk.internal.jvmstat/sun.jvmstat.monitor=ALL-UNNAMED"));
    }
    replaceClientBtraceLibs(argVals);
    argVals.addAll(1, coverageJvmArgs());
    ProcessBuilder pb = new ProcessBuilder(argVals);

    pb.environment().remove("JAVA_TOOL_OPTIONS");
    Process p = pb.start();
    // The btrace client runs in its own JVM; a stall on the client side is the shape this
    // watchdog exists for, so its threads must be dumpable too. No ready: line to parse --
    // TargetRegistry falls back to Process.pid().
    registerProcess(p, "attach client", jcmdFor(javaHome));

    boolean completed =
        OutputPump.run(
            p,
            completion,
            timeout,
            debugBTrace,
            Arrays.asList(
                "Server VM warning",
                "XML libraries not available",
                "Connection reset",
                " uses BTraceUtils, "),
            Arrays.asList("[traced app]", "[btrace out]"),
            stdout,
            stderr);
    if (!completed) {
      System.out.println(
          "[harness] timed out after "
              + timeout
              + "ms waiting for "
              + completion.describe()
              + "; stdout so far:\n"
              + stdout);
    }

    return p;
  }

  private void configureTargetEnvironment(ProcessBuilder processBuilder) {
    processBuilder.environment().remove("JAVA_TOOL_OPTIONS");
    // Filesystem extensions register at a higher priority than embedded ones, so a developer with
    // a distribution install exported would silently have BTRACE_HOME satisfy anything a probe
    // injects. Tests would then pass without exercising what they name.
    processBuilder.environment().remove("BTRACE_HOME");
    if (targetExtensionPath != null) {
      processBuilder.environment().put("BTRACE_EXT_PATH", targetExtensionPath);
    }
  }

  private void replaceClientBtraceLibs(List<String> arguments) {
    if (clientBtraceLibs == null) {
      return;
    }
    for (int i = 0; i < arguments.size(); i++) {
      if (arguments.get(i).startsWith("-Dbtrace.libs=")) {
        arguments.set(i, "-Dbtrace.libs=" + clientBtraceLibs);
        return;
      }
    }
    throw new IllegalStateException("Client invocation is missing -Dbtrace.libs");
  }

  private static String clientClasspath() {
    String explicitClientJar = System.getProperty("btrace.client.jar");
    if (explicitClientJar == null || explicitClientJar.trim().isEmpty()) {
      return cp;
    }
    int firstSeparator = cp.indexOf(File.pathSeparator);
    if (firstSeparator < 0) {
      return explicitClientJar;
    }
    return explicitClientJar + cp.substring(firstSeparator);
  }

  private Process attachOneliner(
      String pid,
      String oneliner,
      String[] cmdArgs,
      Completion completion,
      StringBuffer stdout,
      StringBuffer stderr)
      throws Exception {
    List<String> argVals =
        new ArrayList<>(
            Arrays.asList(
                javaHome + "/bin/java",
                "-Dcom.sun.btrace.unsafe=" + isUnsafe,
                "-Dcom.sun.btrace.debug=" + debugBTrace,
                "-Dcom.sun.btrace.trackRetransforms=" + trackRetransforms,
                "-Dbtrace.comm.protocol=2",
                "-Dbtrace.comm.autoNegotiate=false",
                "-Dbtrace.comm.forceVersion=true",
                "-Dbtrace.suppressJavaDeprecationWarning=true",
                "-cp",
                cp,
                "io.btrace.boot.Loader",
                "-cp",
                eventsClassPath,
                "-d",
                Paths.get(System.getProperty("java.io.tmpdir"), "btrace-test").toString(),
                "-n",
                oneliner));
    if (debugBTrace) {
      argVals.add("-v");
    }
    if (unattended) {
      argVals.add("-x");
    }
    if (btracePort > 0) {
      argVals.add("-p");
      argVals.add(String.valueOf(btracePort));
    }
    argVals.addAll(Arrays.asList(pid));
    if (cmdArgs != null) {
      argVals.addAll(Arrays.asList(cmdArgs));
    }
    if (Files.exists(Paths.get(javaHome, "lib", "modules"))) {
      argVals.addAll(
          1,
          Arrays.asList("--add-exports", "jdk.internal.jvmstat/sun.jvmstat.monitor=ALL-UNNAMED"));
    }
    argVals.addAll(1, coverageJvmArgs());
    ProcessBuilder pb = new ProcessBuilder(argVals);

    pb.environment().remove("JAVA_TOOL_OPTIONS");
    Process p = pb.start();
    // The btrace client runs in its own JVM; a stall on the client side is the shape this
    // watchdog exists for, so its threads must be dumpable too. No ready: line to parse --
    // TargetRegistry falls back to Process.pid().
    registerProcess(p, "attachOneliner client", jcmdFor(javaHome));

    boolean completed =
        OutputPump.run(
            p,
            completion,
            timeout,
            debugBTrace,
            Arrays.asList(
                "Server VM warning",
                "XML libraries not available",
                "Successfully started BTrace probe",
                "Connection reset",
                "terminally deprecated method in sun.misc.Unsafe",
                "sun.misc.Unsafe::objectFieldOffset",
                "sun.misc.Unsafe::arrayBaseOffset",
                "Please consider reporting this to the maintainers of class",
                "org.jctools.util.UnsafeAccess",
                "A restricted method",
                // old-style test probes on purpose: the compiler names the extensions they need
                " uses BTraceUtils, "),
            Arrays.asList("[traced app]", "[btrace out]"),
            stdout,
            stderr);
    if (!completed) {
      System.out.println(
          "[harness] timed out after "
              + timeout
              + "ms waiting for "
              + completion.describe()
              + "; stdout so far:\n"
              + stdout);
    }

    return p;
  }

  private static final class ProtocolSettings {
    private final int protocol;
    private final boolean autoNegotiate;
    private final boolean forceVersion;

    private ProtocolSettings(int protocol, boolean autoNegotiate, boolean forceVersion) {
      this.protocol = protocol;
      this.autoNegotiate = autoNegotiate;
      this.forceVersion = forceVersion;
    }

    private List<String> arguments() {
      return Arrays.asList(
          "-Dbtrace.comm.protocol=" + protocol,
          "-Dbtrace.comm.autoNegotiate=" + autoNegotiate,
          "-Dbtrace.comm.forceVersion=" + forceVersion);
    }
  }

  protected void ensureBTracePort() {
    if (btracePort > 0) {
      return;
    }
    try (ServerSocket ss = new ServerSocket(0)) {
      btracePort = ss.getLocalPort();
    } catch (IOException e) {
      throw new RuntimeException("Failed to find a free port", e);
    }
  }

  protected int getBTracePort() {
    return btracePort > 0 ? btracePort : Integer.getInteger("btrace.port", 2020);
  }

  protected String getEventsClassPath() {
    return eventsClassPath;
  }

  protected static String getTargetAppClassPath() {
    return targetAppCp;
  }

  protected Client createClientForTests() {
    String libs = System.getProperty("btrace.libs");
    String agentJar = null;

    if (libs != null) {
      Path maskedJar = Paths.get(libs, "btrace.jar");
      if (Files.exists(maskedJar)) {
        agentJar = maskedJar.toString();
      }
    }

    return new Client(
        getBTracePort(), null, debugBTrace, trackRetransforms, false, false, null, null, agentJar);
  }

  protected List<String> listProbesWithProtocol(String host) throws IOException {
    int port = getBTracePort();
    try (Socket socket = new Socket(host, port);
        WireProtocol protocol = createClientProtocol(socket, host)) {
      ProtocolConfig config = ProtocolConfig.fromSystemProperties();
      if (config.isForceVersion()
          && config.getVersion() == ProtocolVersion.V2
          && !(protocol instanceof BinaryWireProtocol)) {
        throw new IOException("Expected V2 protocol but got: " + protocol.getClass().getName());
      }
      protocol.write(new ListProbesCommand());
      Command cmd = protocol.read();
      if (cmd instanceof ListProbesCommand) {
        return ((ListProbesCommand) cmd).getProbes();
      }
      return Collections.emptyList();
    } catch (ClassNotFoundException e) {
      throw new IOException(e);
    }
  }

  private WireProtocol createClientProtocol(Socket socket, String host) throws IOException {
    ProtocolConfig config = ProtocolConfig.fromSystemProperties();
    ProtocolVersion preferred = config.getVersion();

    if (config.isAutoNegotiate() && preferred == ProtocolVersion.V2) {
      try {
        return createV2Protocol(socket);
      } catch (IOException e) {
        closeSocketQuietly(socket);
        Socket fallback = new Socket(host, getBTracePort());
        return createV1Protocol(fallback);
      }
    }

    if (config.isForceVersion() && preferred == ProtocolVersion.V2) {
      return createV2Protocol(socket);
    }

    return createV1Protocol(socket);
  }

  private WireProtocol createV1Protocol(Socket socket) throws IOException {
    InputStream in = socket.getInputStream();
    OutputStream out = socket.getOutputStream();
    return new JavaSerializationProtocol(in, out);
  }

  private WireProtocol createV2Protocol(Socket socket) throws IOException {
    InputStream in = socket.getInputStream();
    OutputStream out = socket.getOutputStream();
    ProtocolNegotiator negotiator = new ProtocolNegotiator(ProtocolVersion.V2);
    int timeoutMs = ProtocolNegotiator.getNegotiationTimeoutMs();
    int previousTimeout = socket.getSoTimeout();
    try {
      socket.setSoTimeout(timeoutMs);
      ProtocolVersion negotiated = negotiator.negotiateClient(in, out, ProtocolVersion.V2);
      if (negotiated != ProtocolVersion.V2) {
        throw new IOException("Protocol negotiation failed: expected V2");
      }
      return new BinaryWireProtocol(in, out);
    } finally {
      socket.setSoTimeout(previousTimeout);
    }
  }

  private void closeSocketQuietly(Socket socket) {
    if (socket == null) {
      return;
    }
    try {
      socket.close();
    } catch (IOException ignore) {
      // best effort
    }
  }

  public interface ResultValidator {
    void validate(String stdout, String stderr, int retcode, String jfrFile);
  }
}
