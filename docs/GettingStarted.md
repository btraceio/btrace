# BTrace Getting Started Guide

## What is BTrace?

BTrace is a safe, dynamic tracing tool for the Java platform. It allows you to dynamically instrument running Java applications without stopping them, recompiling code, or adding logging statements. BTrace works by injecting tracing code into the bytecode of target applications at runtime.

**Use BTrace when you need to:**
- Debug production issues without redeploying
- Profile application performance in real-time
- Track method calls, arguments, and return values
- Monitor memory allocations and object creation
- Investigate thread behavior and synchronization
- Capture stack traces at specific points

## Prerequisites

- Java 8 or higher. BTrace 3.0 runs on Java 8–27+. Running BTrace against a JVM older than Java 17 is deprecated: it continues to work throughout 3.x but emits a deprecation warning. Support for Java < 17 will be removed in the next major release (4.0).
- Basic knowledge of Java programming
- Target Java application running with appropriate permissions

## Installation

### Download and Install

1. **Download** the latest release from [GitHub releases](https://github.com/btraceio/btrace/releases/latest)

2. **Extract** the distribution:
   ```bash
   # For .tar.gz
   tar -xzf btrace-v<version>-bin.tar.gz

   # For .zip
   unzip btrace-v<version>-bin.zip
   ```

3. **Set environment variables** (optional but recommended):
   ```bash
   export BTRACE_HOME=/path/to/btrace
   export PATH=$BTRACE_HOME/bin:$PATH
   ```
   The launchers find their own installation without `BTRACE_HOME`; an exported `BTRACE_HOME`
   takes precedence, so it must point at the installation you run.

### Package Manager Installation

**RPM-based systems (RedHat, CentOS, Fedora):**
```bash
sudo rpm -i btrace-<version>-1.noarch.rpm
```

**Debian-based systems (Ubuntu, Debian):**
```bash
sudo dpkg -i btrace_<version>-1_all.deb
```

### JBang Installation (Recommended for Quick Start)

[JBang](https://www.jbang.dev/) makes it incredibly easy to use BTrace without manual installation. It automatically downloads and caches BTrace from Maven Central.

**Install JBang** (one time):
```bash
# macOS / Linux
curl -Ls https://sh.jbang.dev | bash -s - app setup

# Windows (PowerShell)
iex "& { $(iwr https://ps.jbang.dev) } app setup"

# Or use package managers
brew install jbangdev/tap/jbang    # macOS
sdk install jbang                   # SDKMAN
```

**Use BTrace with JBang** (no separate BTrace installation needed):
```bash
# Attach to running application (replace <version> with desired version, e.g., 3.0.0)
jbang io.btrace:btrace:<version> <PID> <script.java>

# Add the BTrace JBang catalog (one time), then use the shorter alias
jbang catalog add --name btraceio https://raw.githubusercontent.com/btraceio/jbang-catalog/main/jbang-catalog.json
jbang btrace@btraceio <PID> <script.java>
```

**Extensions:** The published artifact bundles the default extensions, so a script that injects a
service such as `MetricsService` or `TextService` works under jbang without a separate
BTrace installation. A distribution install resolves extensions from `$BTRACE_HOME/extensions/`
instead; those take precedence over the embedded copies when both are present.

**Agent JAR:** The client automatically discovers the masked agent JAR (`btrace.jar`) on its classpath — no extraction step is needed. If you want to use the agent JAR directly (e.g., with `-javaagent`), find it in the Maven local repository (default `~/.m2`) after jbang downloads BTrace:
```bash
# The masked agent JAR is cached at:
~/.m2/repository/io/btrace/btrace/<version>/btrace-<version>.jar

# Use it directly with -javaagent:
java -javaagent:$HOME/.m2/repository/io/btrace/btrace/<version>/btrace-<version>.jar=script=MyTrace.class MyApp
```

**Benefits:**
- No manual download or installation
- Automatic version management via Maven coordinates
- Works across all platforms (Windows, macOS, Linux)
- Perfect for CI/CD pipelines and containers

### Verify Installation

```bash
btrace --version
# or with JBang
jbang btrace@btraceio --version
```

The output is `BTrace v.<version> (<build commit>)`; a build made outside a git checkout prints
`dev` instead of the commit. Running `btrace` without arguments prints the help message with the
available options.

## 2-Minute Oneliner Quick Start

**New in BTrace:** DTrace-style oneliners let you debug without writing script files!

### Quick Examples

```bash
# Find your Java application's PID
jps

# Trace method entry with arguments
btrace -n 'TestApp::processData @entry { print method, args }' <PID>

# Find slow methods (>50ms)
btrace -n 'TestApp::* @return if duration>50ms { print method, duration }' <PID>

# Count method invocations
btrace -n 'TestApp::doWork @entry { count }' <PID>

# Print stack traces
btrace -n 'TestApp::processData @entry { stack(5) }' <PID>
```

**Oneliner Syntax:**
```
class-pattern::method-pattern @location [filter] { action }
```

- **Locations**: `@entry`, `@return`, `@error`
- **Actions**: `print`, `count`, `time`, `stack`
- **Filters**: `if duration>NUMBERms`, `if args[N]==VALUE`

**For complete oneliner documentation**, see [Oneliner Guide](OnelinerGuide.md).

**Want full BTrace power?** Continue to the full 5-minute quick start below.

## 5-Minute Quick Start

Let's trace a simple Java application to see BTrace in action with full Java scripts.

### Step 1: Prepare a Test Application

Create a simple Java program (`TestApp.java`):

```java
public class TestApp {
    public static void main(String[] args) throws Exception {
        System.out.println("TestApp started. Press Enter to begin...");
        System.in.read();

        while (true) {
            doWork();
            Thread.sleep(1000);
        }
    }

    private static void doWork() {
        String result = processData("example", 42);
        System.out.println("Processed: " + result);
    }

    private static String processData(String name, int value) {
        return name + "-" + value;
    }
}
```

Compile and run it:
```bash
javac TestApp.java
java TestApp
```

### Step 2: Create Your First BTrace Script

Create a BTrace script (`TraceMethods.java`) to trace method calls:

```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;

@BTrace
public class TraceMethods {
    @OnMethod(clazz = "TestApp", method = "processData")
    public static void onProcessData(String name, int value) {
        println("Called processData: name=" + name + ", value=" + str(value));
    }
}
```

> **Note:** `println` and `str` are part of BTrace's built-in flat DSL — they are auto-imported by
> the compiler so you don't need any explicit import. See the
> [Flat DSL lesson in the BTrace Tutorial](BTraceTutorial.md#lesson-7---flat-dsl) for all
> available methods.

### Step 3: Attach BTrace to the Running Application

1. **Find the process ID** of your TestApp:
   ```bash
   jps
   ```
   Output will show something like:
   ```
   12345 TestApp
   12346 Jps
   ```

2. **Attach BTrace**:
   ```bash
   btrace 12345 TraceMethods.java
   ```

3. **Press Enter** in the TestApp window to start processing

4. **Observe the output** in the BTrace terminal:
   ```
   Called processData: name=example, value=42
   Called processData: name=example, value=42
   ...
   ```

5. **Detach BTrace**: Press `Ctrl+C` in the BTrace terminal and choose option `1` (exit) from the menu

Congratulations! You've successfully traced your first Java application with BTrace.

## Quick Start: Histogram Metrics Extension

Capture latency distributions and simple stats without external systems using the built-in histogram metrics extension (HdrHistogram-based).

1. Ensure you built the distribution so extensions are available under `BTRACE_HOME/extensions/`.
2. Allow the extension to link. `btrace-metrics` declares privileged permissions (`THREADS`,
   `REFLECTION`, `CLASSLOADER`), so the agent blocks it until you say otherwise. On the
   machine running the target JVM:
   ```bash
   mkdir -p ~/.btrace
   echo 'allowExtensions=btrace-metrics' >> ~/.btrace/permissions.properties
   ```
   (For a `-javaagent` start you can pass `allowExtensions=btrace-metrics` as an agent argument
   instead. See [Permission Policy](PermissionPolicy.md).)
3. Create a probe that injects `MetricsService`:

```java
import io.btrace.core.annotations.*;
import io.btrace.metrics.MetricsService;
import io.btrace.metrics.histogram.*;
import io.btrace.metrics.stats.*;

@BTrace
public class LatencyProbe {
   @Injected
   private static MetricsService metrics;
   private static HistogramMetric h;
   private static StatsMetric s;

   @OnMethod(clazz = "TestApp", method = "processData")
   public static void onEntry() {
      if (h == null) {
         h = metrics.histogramMicros("testapp.process");
         s = metrics.stats("testapp.process.stats");
      }
   }

   @OnMethod(clazz = "TestApp", method = "processData", location = @Location(Kind.RETURN))
   public static void onReturn(@Duration long durNs) {
      long us = durNs / 1000;
      h.record(us);
      s.record(us);
   }

   @OnTimer(1000)
   public static void report() {
      if (h == null) {
         return; // processData has not run yet
      }
      HistogramSnapshot hs = h.snapshot();
      StatsSnapshot ss = s.snapshot();
      println("=== Metrics Report ===");
      println("Count: " + ss.count());
      println("Mean: " + ss.mean() + " μs");
      println("Min: " + ss.min() + " μs");
      println("Max: " + ss.max() + " μs");
      println("P50: " + hs.p50() + " μs");
      println("P95: " + hs.p95() + " μs");
      println("P99: " + hs.p99() + " μs");
      println("======================");
   }
}
```

4. Attach to your running app:
```bash
btrace <PID> LatencyProbe.java
```

See the full tutorial section: “Using the Histogram Metrics Extension (btrace-metrics)” in `docs/BTraceTutorial.md` for configuration and details.

## Four Ways to Run BTrace

BTrace offers multiple deployment modes to suit different use cases:

### 1. JBang Mode (Easiest - Recommended)

Use JBang to run BTrace without installation:

```bash
jbang io.btrace:btrace:<version> <PID> <script.java>

# One-time catalog setup for the short alias
jbang catalog add --name btraceio https://raw.githubusercontent.com/btraceio/jbang-catalog/main/jbang-catalog.json
```

**When to use:**
- Quick start without installation
- CI/CD pipelines
- Trying BTrace for the first time
- Containers and cloud environments

**Examples:**
```bash
# Basic usage
jbang btrace@btraceio 12345 MyTrace.java

# With verbose output
jbang btrace@btraceio -v 12345 MyTrace.java arg1 arg2
```

The masked agent JAR (`btrace.jar`) is discovered automatically from the client's classpath. After jbang downloads BTrace, the JAR is also available in the Maven local repository at `~/.m2/repository/io/btrace/btrace/<version>/btrace-<version>.jar` for direct `-javaagent` use.

**Benefits:**
- Zero installation required
- Works everywhere (Windows, macOS, Linux, containers)
- Automatic version management
- Perfect for reproducible builds

### 2. Attach Mode (Most Common)

Attach to an already running Java process:

```bash
btrace [options] <PID> <script.java> [script-args]
```

**When to use:**
- Debugging production issues
- Ad-hoc performance analysis
- You don't want to restart the application

**Example:**
```bash
btrace -v 12345 MyTrace.java arg1 arg2
```

**Common options:**
- `-v` - Verbose output
- `-p <port>` - Specify port for communication
- `-o <file>` - Redirect output to file

Before attaching, inspect readiness without loading an agent or opening the BTrace command socket:

```bash
btrace doctor <pid>
btrace doctor <pid> --json
```

Doctor reads target properties through the Attach API and then detaches. It reports the target
JDK/vendor, Attach availability, an existing BTrace endpoint, and next-deployment remediation.
Dynamic-agent loading permission is always reported as `not_tested`, because observing it would
require the state-changing load that doctor deliberately avoids. Exit codes are stable: `0` ready,
`2` `PREPARATION_REQUIRED`, `3` `INACCESSIBLE`, and `4` `UNEXPECTED_FAILURE` or invalid invocation
(the human report prints `Status: <STATUS> (exit <code>)`; `--json` uses lower-case names such as
`preparation_required`).

### 3. Java Agent Mode (Pre-compiled Scripts)

Start a Java application with BTrace agent and a pre-compiled script:

```bash
java -javaagent:btrace.jar=script=<script.class>,noServer=true[,arg1=value1]... YourApp
```

**When to use:**
- Tracing from application startup
- Capturing initialization issues
- Controlled environments

**Example:**
```bash
# First compile the script
btracec MyTrace.java

# Then run with agent
java -javaagent:/path/to/btrace.jar=script=MyTrace.class,noServer=true MyApp
```

#### Startup modes and the 3.0 security boundary

BTrace 3.0 distinguishes launch-time startup scripts from prepared mode:

- **Startup-script mode** runs reviewed probes supplied at launch. Use `noServer=true` when no
  later client connection is needed:

  ```bash
  java -javaagent:/path/to/btrace.jar=script=MyTrace.class,noServer=true MyApp
  ```

- **Prepared mode** is required to start an authenticated, loopback-only control endpoint for
  later probe submission. Start the agent without a startup script and let the operating system
  choose the port:

  ```bash
  java -javaagent:/path/to/btrace.jar=port=0 MyApp
  ```

  A plain `java -javaagent:/path/to/btrace.jar MyApp` (no `port=`) is also a prepared endpoint,
  authenticated the same way, on the default port 2020. The rule: the command server starts unless
  `noServer=true` is given, or `script=`/`scriptdir=` is given and `noServer` is unset.

  The agent binds a loopback address, generates an owner-protected token file, and publishes the
  actual address, port, and token-file path through target JVM properties. A 3.0 client discovers
  those values through the Attach API when you run `btrace <pid> ...`; the token itself is never a
  process argument or system property. Generated token files are removed during orderly shutdown.

  Use `authTokenFile=/owner/protected/path` to supply or create credentials at a controlled path,
  and `bindAddress=127.0.0.1` or `bindAddress=::1` to select a loopback family. Non-loopback and
  wildcard addresses are rejected: the agent reports `invalid agent option bindAddress=<value>:
  ...; the command server was not started` and starts without a command server, and the
  application keeps running (see [Troubleshooting](Troubleshooting.md#invalid-agent-option-the-command-server-was-not-started)).
  A fixed `port=` that is already in use is different: binding fails with a plain `BindException`,
  agent initialization aborts and a JVM launched with `-javaagent` does not start, so prefer
  `port=0` when the port is not under your control. To
  keep a startup script and accept later authenticated connections, set `noServer=false`
  explicitly.

Prepared-mode authentication runs before V1 or V2 negotiation and before every operational
command. Older clients cannot connect to a 3.0 prepared endpoint. Remote prepared-mode operation
is not supported in 3.0.0; use startup-script mode with `noServer=true` or dynamic attach where the
target JVM's policy permits it instead of exposing the command server remotely.

#### Probe budgets

The operator of the target JVM can cap what any probe may cost. Two limits exist, each set either
as an agent argument or as a JVM system property:

| Agent argument | System property | Meaning |
| --- | --- | --- |
| `probeTtl=<seconds>` | `-Dio.btrace.probeTtl=<seconds>` | maximum lifetime of a probe, counted from its deploy |
| `probeMaxRate=<hits/s>` | `-Dio.btrace.probeMaxRate=<hits/s>` | maximum executions per second of one probe's handlers attached to application code, summed over those handlers |

```bash
java -javaagent:/path/to/btrace.jar=port=0,probeMaxRate=10000,probeTtl=600 MyApp
```

Unset means no limit, and then nothing changes. The system property is the operator's ceiling. The
agent arguments count only when the agent is loaded at JVM launch, where they can tighten the
property, so the smaller value wins. When the agent is loaded by dynamic attach, `probeTtl` and
`probeMaxRate` agent arguments are ignored with one line: the `-D` property set at JVM launch is
then the only way to have a limit. Both limits are fixed when the agent loads; a later attach to a
JVM that already has the agent cannot change them, and a `$io.btrace.probeTtl=...` or
`$io.btrace.probeMaxRate=...` agent argument is rejected. A JVM holds one agent:
loading the agent again does not create a second one. If the agent already there has no command
server (it was launched with `noServer=true`, or only with `script=`), that load makes it start
its server on the requested port, and a client can then attach. Every other argument of the later
load is ignored, with one line in the target JVM, so it cannot change the limits. An agent whose
launch-time budget is invalid starts no server this way.

A server started this way belongs to the agent loaded at launch, and its clients get that agent's
settings, a launch-time `trusted=true` included. It therefore requires the same token as a server
started at launch: the token file is the launch-time `authTokenFile=` if one was given, otherwise
the agent generates one when the server starts, and a 3.0 client run as the same user picks it up
without any option. What is ignored includes the options the client turns into agent arguments,
such as `-cp` and `-statsd`: a probe that needs extra classes on the target's class path gets
them only from the launch-time `bootClassPath=` and `systemClassPath=` arguments. The client's
`-u` is not among them. It is requested per connection and is honoured unless a probe budget is
in effect, as on any command server. An agent first loaded by dynamic attach that fails late in
its initialization cannot be replaced: a later load is answered with
`the agent failed to initialize; restart the JVM to use BTrace in it`.

`probeMaxRate` counts the handlers BTrace attaches to application code (`@OnMethod` and the other
instrumentation sites). Handlers the runtime calls itself, such as `@OnTimer`, `@OnEvent` and
`@OnLowMemory`, are not counted; only `probeTtl` bounds a probe that does its work there.

A probe that exceeds a limit is stopped and removed, and the client exits with code `5` (see
[Troubleshooting](Troubleshooting.md#probe-removed-a-budget-was-exceeded)). A client that has
stopped reading, or whose exit takes too long, is disconnected instead; the line logged in the
target JVM is then the record. A client cannot reconnect to a detached probe while it is being
removed. Probes the agent loads itself (from `script=` or `scriptdir=`, or
bundled into the agent) are exempt when the agent is loaded at JVM launch. When it is loaded by
dynamic attach, those probes are limited like any other; they have no client, so their removal is
logged in the target JVM. While a budget is set, a client cannot deploy a probe in trusted mode
(`-u`): the deploy fails with one line and the client exits with code `1` (see
[Troubleshooting](Troubleshooting.md#trusted-mode-is-not-available-under-a-probe-budget)). Under
dynamic attach with a budget set, a `trusted=true` agent argument is ignored, with one line in the
target JVM, and every probe is verified, including those from `script=` or `scriptdir=`. An operator
who puts `trusted=true` in the launch-time `-javaagent` arguments has opted out: probes then run
unverified, and an unverified probe is arbitrary code that a budget cannot contain.

A value that is not a positive whole number makes the agent print one line naming the option and
skip the command server, as for an invalid `port=`; the application keeps running. An invalid system
property found when the agent is loaded by dynamic attach also stops the agent from loading any
probe itself (`script=`, `scriptdir=`, bundled probes), and the line says so; at JVM launch the
operator's startup scripts still run.

#### Optional agent telemetry

Agent telemetry is disabled by default. The agent creates no telemetry thread and performs no
telemetry-related DNS or network operation unless the operator explicitly opts in:

```bash
java -javaagent:/path/to/btrace.jar=script=MyTrace.class,noServer=true,telemetry=true MyApp
```

The legacy target-JVM property `-Dbtrace.telemetry=true` is also recognized when the agent argument
is absent. An explicit `telemetry=false` agent argument overrides that property.

An opted-in startup attempts one `agent_start` event to
`https://eu.posthog.com/capture/`. The event contains a fresh random event identifier plus
`java_version`, `os_name`, `btrace_version`, and `agent_mode`; it contains no stable host identifier
or application data. HTTP connect and read timeouts are one second each, and a daemon guard requests
cancellation after two seconds. Telemetry failures are ignored and do not block agent startup.

### 4. Launcher Mode (btracer)

Use the `btracer` wrapper to launch an application with the agent and a pre-compiled script:

```bash
btracer [options] <script.class> <java-args>
```

`<java-args>` is everything you would pass to the `java` command (JVM options, class path, main
class, application arguments), without the word `java` itself.

**When to use:**
- Local development and testing
- Quick experiments
- You have control over application launch

**Example:**
```bash
# First compile the script
btracec MyTrace.java

# Launch app with trace
btracer MyTrace.class -cp myapp.jar com.example.Main
```

## Your First BTrace Scripts

### Example 1: Trace Method Entry

```java
import io.btrace.core.annotations.*;

@BTrace
public class MethodEntry {
    @OnMethod(clazz = "com.example.MyClass", method = "myMethod")
    public static void onEntry() {
        println("Method called!");
    }
}
```

### Example 2: Trace Method Arguments

```java
import io.btrace.core.annotations.*;

@BTrace
public class MethodArgs {
    @OnMethod(clazz = "com.example.MyClass", method = "calculate")
    public static void onCalculate(int x, int y) {
        println("calculate called with: x=" + str(x) + ", y=" + str(y));
    }
}
```

### Example 3: Trace Method Return Value

```java
import io.btrace.core.annotations.*;

@BTrace
public class MethodReturn {
    @OnMethod(clazz = "com.example.MyClass", method = "calculate", location = @Location(Kind.RETURN))
    public static void onReturn(@Return int result) {
        println("calculate returned: " + str(result));
    }
}
```

### Example 4: Measure Method Duration

```java
import io.btrace.core.annotations.*;

@BTrace
public class MethodDuration {
    @OnMethod(clazz = "com.example.MyClass", method = "slowMethod", location = @Location(Kind.RETURN))
    public static void onReturn(@Duration long durationNanos) {
        if (durationNanos > 0) {
            println("slowMethod took: " + str(durationNanos / 1000000) + " ms");
        }
    }
}
```

> **Tip:** `println`, `str`, and other common methods are part of BTrace's built-in flat DSL and are
> auto-imported by the compiler — no explicit import needed. For advanced operations (reflection,
> collections, JFR), inject an extension service, e.g. `@Injected private static
> io.btrace.utils.CollectionsService collections;`. jvmstat perf counters
> and JMX MBeans come from the `btrace-jvmstat` and `btrace-jmx` extensions; see
> [FAQ: Monitoring Integration](FAQ.md#can-i-integrate-btrace-with-monitoring-systems).

## Advanced: JFR Integration

BTrace integrates with Java Flight Recorder (JFR) to create high-performance events with <1% overhead. JFR events are recorded natively by the JVM and can be analyzed with JDK Mission Control.

**Requirements:** OpenJDK 8 (with backported JFR) or Java 11+ (not available in Java 9-10)

### Example: Create JFR Event

```java
import io.btrace.core.annotations.*;
import io.btrace.core.jfr.JfrEvent;
import io.btrace.jfr.JfrService;

@BTrace
public class MyJfrTrace {
    // Creates and commits JFR events (btrace-jfr extension)
    @Injected
    private static JfrService jfr;

    // Define JFR event factory
    @Event(
        name = "MethodCall",
        label = "Method Call Event",
        description = "Tracks method calls with duration",
        category = {"myapp", "performance"},
        fields = {
            @Event.Field(type = Event.FieldType.STRING, name = "method"),
            @Event.Field(type = Event.FieldType.LONG, name = "duration")
        }
    )
    private static JfrEvent.Factory callEventFactory;

    @TLS private static long startTime;

    @OnMethod(clazz = "com.example.MyClass", method = "process")
    public static void onEntry() {
        startTime = monotonic();
    }

    @OnMethod(clazz = "com.example.MyClass", method = "process",
             location = @Location(Kind.RETURN))
    public static void onReturn(@ProbeMethodName String method) {
        // Create and commit JFR event
        JfrEvent event = jfr.prepareEvent(callEventFactory);
        if (jfr.shouldCommit(event)) {
            jfr.setEventField(event, "method", method);
            jfr.setEventField(event, "duration", monotonic() - startTime);
            jfr.commit(event);
        }
    }
}
```

### Viewing JFR Events

After running the script, JFR events are recorded in the flight recorder:

```bash
# Run BTrace script
btrace <PID> MyJfrTrace.java

# Start flight recording (if not already running)
jcmd <PID> JFR.start name=my-recording

# Dump recording to file
jcmd <PID> JFR.dump name=my-recording filename=recording.jfr

# Analyze with Mission Control
jmc recording.jfr
```

**Benefits over println:**
- <1% overhead vs. 1-50% for println
- Native JVM recording (no string formatting)
- Can be analyzed offline
- Timeline visualization in Mission Control

For complete JFR documentation, see [BTrace Tutorial Lesson 5](BTraceTutorial.md) and [FAQ: JFR Integration](FAQ.md#how-does-btrace-integrate-with-jfr).

## BTrace in Containers and Kubernetes

BTrace works in containerized environments with some considerations.

### Docker Containers

**Attach to running container:**
```bash
# Find container ID/name
docker ps

# Execute BTrace in container
docker exec -it <container-id> btrace <PID> script.java
```

**Prerequisites:**
- JDK (not JRE) must be installed in container
- BTrace must be available in container or mounted
- Same user permissions as target JVM

**Example Dockerfile with official BTrace images:**
```dockerfile
# Option 1: Copy BTrace into your application image (recommended)
FROM ghcr.io/btraceio/btrace:3.1.0-RC2 AS btrace
FROM bellsoft/liberica-openjdk-debian:21-cds

COPY --from=btrace /opt/btrace /opt/btrace
ENV BTRACE_HOME=/opt/btrace
ENV PATH=$PATH:$BTRACE_HOME/bin

# Your application...
COPY target/myapp.jar /app/
ENTRYPOINT ["java", "-jar", "/app/myapp.jar"]
```

**Alternative: Manual installation (if not using official images):**
```dockerfile
FROM bellsoft/liberica-openjdk-debian:21-cds
RUN mkdir -p /opt/btrace \
    && curl -L https://github.com/btraceio/btrace/releases/download/v3.1.0-RC2/btrace-v3.1.0-RC2-bin.tar.gz \
    | tar -xz -C /opt/btrace
ENV BTRACE_HOME=/opt/btrace
ENV PATH=$PATH:$BTRACE_HOME/bin
```

Pin the image to a release tag as shown (and to a digest where builds must be reproducible); the
`latest` tags move with every release, including the next major one, and are meant for local
experiments only. See [docker/README.md](../docker/README.md#tags) for the tag scheme and more
Docker usage patterns.

### Kubernetes Pods

**Attach to pod:**
```bash
# Find pod and process ID
kubectl get pods
kubectl exec <pod-name> -- jps

# Run BTrace
kubectl exec -it <pod-name> -- btrace <PID> script.java
```

**Copy script to pod first (if needed):**
```bash
kubectl cp MyTrace.java <pod-name>:/tmp/
kubectl exec -it <pod-name> -- btrace <PID> /tmp/MyTrace.java
```

**Trace multiple pods:**
```bash
# Get all pods for a deployment
PODS=$(kubectl get pods -l app=myapp -o jsonpath='{.items[*].metadata.name}')

# Attach to each pod
for POD in $PODS; do
  echo "Tracing $POD..."
  kubectl exec $POD -- btrace 1 script.java &
done
```

### Sidecar Pattern

Add BTrace as a sidecar container for persistent availability:

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: myapp
spec:
  template:
    spec:
      shareProcessNamespace: true  # Important: enables cross-container process visibility
      containers:
      - name: app
        image: myapp:latest

      - name: btrace
        image: ghcr.io/btraceio/btrace:3.1.0-RC2-alpine  # Official BTrace Alpine image, pinned
        command: ["/bin/sh", "-c", "while true; do sleep 30; done"]
        volumeMounts:
        - name: btrace-scripts
          mountPath: /scripts
      volumes:
      - name: btrace-scripts
        configMap:
          name: btrace-scripts
```

**Note:** Requires `shareProcessNamespace: true` to allow sidecar to see app container processes.

**Using the sidecar:**
```bash
# Execute BTrace from sidecar
kubectl exec <pod-name> -c btrace -- sh -c 'btrace $(pgrep -f myapp) /scripts/MyTrace.java'

# View output
kubectl logs <pod-name> -c btrace
```

### Common Issues in K8s

1. **PID Discovery**: Use `jps` or `ps aux` to find Java process ID
2. **Port Conflicts**: BTrace uses port 2020 by default; use `-p` flag if needed. A fixed `port=`
   that is already bound aborts agent initialization with a `BindException` and the JVM does not
   start, so prefer `port=0` for prepared mode in pods
3. **Security Policies**: Pod Security Policies may block ptrace; adjust as needed
4. **Resource Limits**: BTrace overhead may trigger CPU/memory limits

For comprehensive troubleshooting, see [Troubleshooting: Kubernetes](Troubleshooting.md#kubernetes-and-cloud-deployments).

## Fat Agent JAR (Single-JAR Deployment)

For environments where even the `libs/btrace.jar` + `extensions/` directory layout is impractical (Spark executors, Hadoop nodes, minimal containers), BTrace provides a **fat agent JAR** with embedded extensions.

### Why Fat Agent?

Standard BTrace deployment requires multiple files:
- `btrace.jar` (or legacy `btrace-agent.jar` + `btrace-boot.jar`)
- Extension JARs in `$BTRACE_HOME/extensions/`

The fat agent bundles everything into a single JAR that works without `$BTRACE_HOME`.

### Building the Fat Agent

```bash
# Build with the default (released) extensions
./gradlew :btrace-dist:fatAgentJar

# Build with specific extensions only
./gradlew :btrace-dist:fatAgentJar -PembedExtensions=btrace-metrics,btrace-statsd

# Output location
ls btrace-dist/build/fat-agent/btrace-agent-fat.jar
```

### Using the Fat Agent

```bash
# Start application with fat agent
java -javaagent:/path/to/btrace-agent-fat.jar MyApp

# With agent options
java -javaagent:/path/to/btrace-agent-fat.jar=debug=true,port=2021 MyApp

# Verify embedded extensions loaded (look for "Extension system initialized with N")
java -javaagent:/path/to/btrace-agent-fat.jar=debug=true MyApp 2>&1 | grep "Extension"
```

### Spark Example

```bash
# Copy fat agent to cluster-accessible location
hdfs dfs -put btrace-agent-fat.jar /btrace/

# Submit with agent
spark-submit \
  --conf spark.driver.extraJavaOptions="-javaagent:btrace-agent-fat.jar" \
  --conf spark.executor.extraJavaOptions="-javaagent:btrace-agent-fat.jar" \
  --files btrace-agent-fat.jar \
  myapp.jar
```

### Kubernetes Example

```dockerfile
# Minimal container with fat agent only
FROM openjdk:17-slim

# Copy only the fat agent (no BTRACE_HOME needed)
COPY btrace-agent-fat.jar /opt/btrace/

# Your application
COPY myapp.jar /app/
ENTRYPOINT ["java", "-javaagent:/opt/btrace/btrace-agent-fat.jar", "-jar", "/app/myapp.jar"]
```

### Custom Fat Agent Builds

For custom extension combinations, use the Gradle plugin:

Built-in extensions are supplied as packages in the BTrace distribution's `extensions/` directory
and published as `io.btrace:<extension-id>:<version>`. Use `file(...)` for a package,
`project(...)` for an in-tree/custom extension, or `maven(...)` with the package named explicitly
(`maven('io.btrace:btrace-metrics:3.0.0:extension@zip')`; the plain coordinate resolves the API JAR). <!-- doc-version: ga-only the Gradle plugins publish with a final release, not with a candidate -->

```groovy
plugins {
    id 'io.btrace.fat-agent'
}

btraceFatAgent {
    baseName = 'my-btrace-agent'

    embedExtensions {
        // BTrace-built extension packages from the distribution's extensions/ directory
        file('/path/to/btrace-metrics-3.0.0-extension.zip')
        file('/path/to/btrace-statsd-3.0.0-extension.zip')

        // Custom/local extension package
        file('libs/my-custom-extension.zip')
    }
}
```

#### What ends up in the jar

Each embedded extension's API classes are copied into the jar root as plain `.class` files, so
they are on the bootstrap classpath for probes to link against. Its implementation classes are
renamed to `.classdata` and placed under `META-INF/btrace-extensions/<id>/` at their package
path, where only the classloader created for that extension looks for them. Two extensions can
therefore each carry a class of the same name without one replacing the other. API classes have
no such isolation: an API class provided by two extensions fails `stageExtensions` with a message
naming both. See [Fat Agent Plugin Architecture](architecture/fat-agent-plugin.md) for the layout.

#### Writing Extensions That Integrate With App Types (@ExternalType)

When your extension needs to interact with application-specific classes (Spark events, Hadoop objects, etc.), use `@ExternalType` to generate lazy reflective dispatchers at build time:

```java
// src/main/java/org/example/ext/api/JobEvent.java
@ExternalType("org.apache.spark.scheduler.SparkListenerJobStart")
public interface JobEvent {
    int jobId();
    long time();
}
```

The plugin auto-registers the annotation processor, which generates `JobEvent$Ext` with cached, lazy-resolving static methods. See the normative [Extension Development Guide](BTraceExtensionDevelopmentGuide.md#app-type-adapters-with-externaltype) for the exact supported boundary and required error policy.

#### Zero-Config Probe Auto-Selection

Extensions embedded in a fat agent can automatically activate the right bundled probes by implementing `ExtensionConfigurator`. The agent calls the configurator at startup to detect the environment (driver vs executor, namenode vs datanode, etc.) and enables the matching probes — no `probes=` argument needed. See [Extension Development Guide — Bundled Probes](BTraceExtensionDevelopmentGuide.md#bundled-probes-and-zero-config-auto-selection).

### Maven builds

The unpublished Maven fat-agent module was removed for 3.0.0 because its pre-3.0 artifact contract
cannot safely load published 3.0 extensions. Use the
[`io.btrace.fat-agent` Gradle plugin](../btrace-gradle-plugin/README.md), or deploy the published
`io.btrace:btrace` artifact directly. Note that the Maven artifact is itself a fat agent: it embeds
the bundled extensions, because a Maven or JBang user has no `$BTRACE_HOME/extensions/`
directory for the agent to discover. The distribution's `libs/btrace.jar` is the lean jar and
relies on the `extensions/` directory next to it; the two behave the same once extensions are
resolved.

## Common Pitfalls and Solutions

### 1. Permission Denied / Attachment Fails

**Problem:** `Failed to attach to PID <pid>`

**Solutions:**
- Ensure BTrace and target app run as the same user
- **Any JDK**: Check if target JVM has `-XX:+DisableAttachMechanism` (remove it)
- **JDK 21+**: Add `-XX:+EnableDynamicAgentLoading` to the target JVM, which silences the warning and keeps attach working once the JDK disallows it by default; or start the target in prepared mode (`-javaagent:/path/to/btrace.jar=port=0`)
- Verify JDK (not JRE) is installed

**Note**: JDK 21 to 27 allow dynamic agent loading by default and print a warning when it happens. JEP 451 prepares to disallow it by default in a later JDK release, not yet named; from then on, attach mode needs `-XX:+EnableDynamicAgentLoading` on the target or a target started in prepared mode. See [Troubleshooting: JVM Attachment Issues](Troubleshooting.md#jvm-attachment-issues) for details.

### 2. Script Verification Errors

**Problem:** `BTrace compilation failed`, after `error:` lines such as `object creation is not allowed`

**Common causes:**
- Using forbidden operations (creating new threads, I/O operations)
- Calling non-BTrace methods
- Using synchronization primitives

**Solution:** Use only BTrace-safe operations: the BTrace DSL (`io.btrace.BTrace`, auto-imported), injected extension services and objects returned from them.

### 3. No Output from Script

**Problem:** Script attaches but produces no output

**Checklist:**
- Verify class and method names are correct (case-sensitive)
- Check if the method is actually being called in the target app
- Use regular expressions carefully: `/com\\.example\\..*/` not `/com.example.*/`
- `println()` needs no import (it is auto-imported); with `-o <file>` the output goes to that file, not the console

### 4. Script Not Finding Classes

**Problem:** Script doesn't match any classes

**Solutions:**
- Use fully qualified class names: `"com.example.MyClass"` not `"MyClass"`
- For inner classes use `$`: `"com.example.Outer$Inner"`
- Test with wildcards: `"/com\\.example\\..*/"`

### 5. Performance Impact

**Problem:** BTrace slows down the application

**Solutions:**
- Use sampling: `@Sampled` annotation
- Add level filtering: `@Level` annotation
- Limit scope: trace specific methods, not all methods
- Avoid tracing high-frequency methods

### 6. Unicode or Special Characters in Output

**Problem:** Garbled output with special characters

**Solution:** Set the client JVM's encoding. `btrace` does not accept `-D` options, so pass them
through `JAVA_TOOL_OPTIONS` (`stdout.encoding` is what JDK 19+ uses for console output):
```bash
JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8" btrace <PID> script.java
```

## Next Steps

Now that you have BTrace running, explore these resources:

1. **[BTrace Tutorial](BTraceTutorial.md)** - Progressive lessons covering all features
2. **[Quick Reference](QuickReference.md)** - Annotation and API cheat sheet
3. **[Sample Scripts](../btrace-dist/src/main/resources/samples/)** - 40+ real-world examples
4. **[Troubleshooting Guide](Troubleshooting.md)** - Solutions to common problems
5. **[BTrace Wiki](https://github.com/btraceio/btrace/wiki/Home)** - Comprehensive user guide

## Tips for Success

- **Start simple**: Begin with basic method tracing before complex instrumentation
- **Test locally**: Verify scripts on test applications before production use
- **Use samples**: Browse the 40+ sample scripts for patterns
- **Monitor overhead**: Always measure BTrace's performance impact
- **Keep scripts focused**: One script per specific issue
- **Version control**: Save useful scripts for reuse

## See Also

- **[Documentation Hub](README.md)** - Complete documentation map and learning paths
- **[Quick Reference](QuickReference.md)** - Annotation and API cheat sheet
- **[BTrace Tutorial](BTraceTutorial.md)** - Progressive lessons covering all features
- **[Troubleshooting Guide](Troubleshooting.md)** - Solutions to common problems
- **[FAQ](FAQ.md)** - Common questions and best practices

## Getting Help

- **Slack**: [btrace.slack.com](http://btrace.slack.com/)
- **Gitter**: [gitter.im/btraceio/btrace](https://gitter.im/btraceio/btrace)
- **GitHub Issues**: [github.com/btraceio/btrace/issues](https://github.com/btraceio/btrace/issues)
- **Wiki**: [github.com/btraceio/btrace/wiki](https://github.com/btraceio/btrace/wiki/Home)
