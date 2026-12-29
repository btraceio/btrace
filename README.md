# BTrace

**Trace a running JVM in one line. No restart, nothing left behind.**

[![CI](https://github.com/btraceio/btrace/actions/workflows/continuous.yml/badge.svg?branch=main)](https://github.com/btraceio/btrace/actions/workflows/continuous.yml)
[![Release](https://img.shields.io/github/v/release/btraceio/btrace?sort=semver&include_prereleases)](https://github.com/btraceio/btrace/releases)
[![codecov](https://codecov.io/gh/btraceio/btrace/branch/main/graph/badge.svg)](https://app.codecov.io/gh/btraceio/btrace/tree/main)

```sh
jbang io.btrace:btrace:3.1.0-RC2 -n 'com.myapp.**::* @return if duration>100ms { print method, duration }' $(pgrep -f myapp)
```

That attaches to the live JVM and prints every method in `com.myapp` slower than 100 ms. Press Ctrl-C and
the probe is removed and the original bytecode restored. No script file, no restart. (On JDK 21+, start
production JVMs with `-XX:+EnableDynamicAgentLoading` or in prepared mode so attaching keeps working once
the JDK disallows it by default; see [the FAQ](docs/FAQ.md#does-btrace-work-with-jdk-21-and-newer-versions).)

> **Quick links:** [Project site](https://btrace.io/btrace/) · [Quick Reference](docs/QuickReference.md) · [Step-by-Step Tutorial](docs/GettingStarted.md)

---

## Why BTrace?

- **One line answers a live question** - Which methods are slow, who throws this exception, how often is this called: a [one-liner](docs/OnelinerGuide.md) attaches to a running JVM, prints the answer, and detaches. When one line is not enough, a probe is one annotated class with no imports.
- **Safe to point at production** - Probes are verified against a [restricted subset](docs/QuickReference.md#restrictions) (no loops, no new threads, no external calls) before they load. Prepared mode accepts only authenticated local clients. Whoever launches the JVM can cap probe rate and lifetime, and a client cannot raise either. On exit the probe is removed and the original bytecode restored. Verification does not bound overhead: cost scales with how often the probed methods run, which is what the operator caps are for. See [production precautions](docs/FAQ.md#is-btrace-safe-to-use-in-production) and the [misuse-resilience QE](docs/QEAgent.md).
- **Your coding agent can use it, with fewer privileges than you** - An [MCP server](https://github.com/btraceio/agent-plugins) lets Claude Code, Codex and Pi deploy probes. It exposes no way to switch off the verifier, and operator budgets apply to the agent's probes too.
- **Arguments, not just timings** - Method entry, return and exceptions with arguments, return values and `this`, field access, allocations, and filters on any of them.

### Supported Java Versions

BTrace 3.0 runs on Java 8–27+. Running BTrace against a JVM older than Java 17 is deprecated: it continues to work throughout 3.x but emits a deprecation warning. Support for Java < 17 will be removed in the next major release (4.0). See the [migration guide](docs/Migration-2.x-to-3.0.md) for details on upgrading from BTrace 2.x and the [3.0.0 release notes](.github/release-notes/v3.0.0.md) for everything that changed.

---

## Get Started in 30 Seconds

```sh
# Install JBang (one time)
curl -Ls https://sh.jbang.dev | bash -s - app setup

# Trace slow methods in your running app (straight from Maven Central)
jbang io.btrace:btrace:3.1.0-RC2 -n 'com.myapp.**::* @return if duration>100ms { print method, duration }' $(pgrep -f myapp)
```

---

## Trace Anything

**Method timing:**
```sh
btrace -n 'org.postgresql.jdbc.PgStatement::execute* @return { print method, duration }' <PID>
```

**Exception tracking:**
```sh
btrace -n 'java.lang.Exception::<init> @return { print self, stack(5) }' <PID>
```

**Custom probes:**
```java
@BTrace public class Trace {
    @OnMethod(clazz = "com.example.OrderService", method = "checkout",
              location = @Location(Kind.RETURN))
    public static void onCheckout(@Self Object self, @Duration long ns) {
        println("checkout: " + str(ns / 1_000_000) + "ms");
    }
}
```

See the [Oneliner Guide](docs/OnelinerGuide.md) for complete syntax.

---

## Install

The 30-second path above needs nothing else. Alternatives:

```sh
# JBang by Maven coordinate (no catalog needed, version pinned)
jbang io.btrace:btrace:3.1.0-RC2 <PID> script.java

# Manual download (assets are versioned: btrace-v<version>-bin.tar.gz)
BTRACE_VERSION=3.1.0-RC2
curl -LO https://github.com/btraceio/btrace/releases/download/v${BTRACE_VERSION}/btrace-v${BTRACE_VERSION}-bin.tar.gz

# Docker: copy /opt/btrace from a version-pinned image into your own
#   FROM ghcr.io/btraceio/btrace:3.1.0-RC2 AS btrace

# SDKMan (installs the latest final release, never a release candidate)
sdk install btrace
```

With an installed distribution the commands are `btrace <PID> <script.java>` (attach), `btracec <script.java>` (compile) and `btracer <script.class> <java-args>` (launch with the agent; `<java-args>` is what you would pass to `java`, without the word `java`).

Details for every option live in one place each:
- [Installation](docs/GettingStarted.md#installation): archives, RPM/DEB packages, JBang, using the agent JAR with `-javaagent`
- [Four ways to run BTrace](docs/GettingStarted.md#four-ways-to-run-btrace) and the [startup-mode security boundary](docs/GettingStarted.md#startup-modes-and-the-30-security-boundary)
- [Docker images](docker/README.md): the Debian, Alpine and distroless variants, tags and Kubernetes patterns

---

## Documentation

| Resource | Description |
|----------|-------------|
| [Project site](https://btrace.io/btrace/) | Overview of BTrace 3.0: one-line probes, coding-agent workflows, AI observability |
| [Quick Reference](docs/QuickReference.md) | Cheat sheet for experienced users |
| [Getting Started](docs/GettingStarted.md) | Step-by-step first trace tutorial |
| [Full Tutorial](docs/BTraceTutorial.md) | Complete walkthrough of all features |
| [Oneliners](docs/OnelinerGuide.md) | DTrace-style quick probes |
| [Extensions](docs/BTraceExtensionDevelopmentGuide.md) | StatsD, custom integrations |
| [Documentation Hub](docs/README.md) | All docs and guides |
| [Wiki](https://github.com/btraceio/btrace/wiki/Home) | External wiki with additional resources |

---

## Using BTrace

### Extensions and Removed libs/profiles

Extensions add functionality via a stable API on bootstrap and an isolated implementation. See the extension development guide and examples.

Note: The legacy `libs`/profiles mechanism has been removed. The `libs=<profile>` argument is ignored like any unknown argument and loads nothing, so custom classes that used to arrive that way will no longer resolve. Package integrations as extensions and use provided-style class loading patterns (object hand-off + TCCL). For migration guidance and examples, see:
- `docs/architecture/migrating-from-libs-profiles.md`
- `docs/architecture/provided-style-extensions.md`
- `docs/examples/README.md`

As a last resort (discouraged), you may append a single jar to the system classpath: set `-Dbtrace.system.appendJar=/abs/path/lib.jar` on the target JVM together with the `trusted=true` **agent argument** (`-javaagent:btrace.jar=trusted=true,...`); the `-Dbtrace.trusted` system property has no effect and the agent ignores the jar without the agent argument. In both cases the agent logs a warning that names the `trusted=true` agent argument.

### Fat Agent JAR (Single-JAR Deployment)

For environments where managing multiple JARs is impractical (Spark, Hadoop, Kubernetes), BTrace provides a fat agent JAR with embedded extensions:

```sh
# Build fat agent with the default extensions
./gradlew :btrace-dist:fatAgentJar

# Build with specific extensions only
./gradlew :btrace-dist:fatAgentJar -PembedExtensions=btrace-metrics,btrace-statsd

# Use the fat agent
java -javaagent:btrace-agent-fat.jar <your-app>
```

The fat agent JAR includes:
- All agent and boot classes
- Embedded extension API classes (bootstrap)
- Embedded extension impl classes (runtime-loaded)
- Extension metadata for auto-discovery

For custom fat agent builds, use the Gradle plugin:
```groovy
plugins {
    id 'io.btrace.fat-agent'
}

btraceFatAgent {
    embedExtensions {
        // BTrace bundles extension packages in its distribution's extensions/ directory.
        file('/path/to/btrace-metrics-3.0.0-extension.zip')
        project(':my-custom-extension')
    }
}
```

See [Fat Agent Plugin Architecture](docs/architecture/fat-agent-plugin.md) and [Gradle Plugin README](btrace-gradle-plugin/README.md) for details.

### Extensions and Permissions
BTrace supports extensions (like the bundled StatsD extension) that provide additional functionality. Extensions require explicit permissions for security:

* **Default permissions** (always granted): MESSAGING, JFR_EVENTS
* **Standard permissions** (granted unless denied with `deny=`): FILE_READ, SYSTEM_PROPS, THREAD_INFO, MEMORY_INFO
* **Privileged permissions** (require an explicit grant): FILE_WRITE, NETWORK, THREADS, NATIVE, EXEC, REFLECTION, CLASSLOADER, UNLIMITED_MEMORY, ENVIRONMENT, JVM_CONTROL, APPLICATION_ACCESS

Permissions are declared by extensions and decided per extension by the target JVM's agent options and permission policy file; nothing is granted per probe.

An extension that declares a privileged permission links only when the operator allows it via agent options (there is no client-side flag): `grant=` lists every privileged permission it declares, `allowExtensions=` names it, or `allowPrivileged=true` (alias `grantAll=true`) allows them all. `deny=` and `denyExtensions=` block extensions and win over any allow. For example, when starting the target with the agent:
```sh
java -javaagent:btrace.jar=allowExtensions=btrace-metrics ... MainClass
```
or `grant=THREADS,REFLECTION,CLASSLOADER`, or persistently via a policy file (see [PermissionPolicy](docs/PermissionPolicy.md)).

If extensions fail to load, use `-le` to troubleshoot:
```sh
btrace -le <PID>
```

See the [Tutorial](docs/BTraceTutorial.md) for detailed documentation.

Extensions CLI: use `btracex` to inspect and manage extensions and the simplified permission policy:
- `btracex inspect <zip|dir>` prints extension id, version, services, and whether it’s privileged.
- `btracex policy print|set [--policy-file <path>|--home|--classpath <outDir>]` edits `allowExtensions`, `denyExtensions`, `allowPrivileged`.
- `btracex list` shows installed extensions; `btracex install` installs one from a GitHub release
  (`gh:<owner>/<repo>@<tag>/<extension-id>`, checked against its build provenance attestation), a
  Maven coordinate (checked against its published checksum) or, with `--trust-unverified`, a local
  zip. It shows the extension's license first, and asks you to accept any license other than
  Apache-2.0, MIT or BSD. BTrace-built packages are supplied in the distribution's `extensions/`
  directory, attached to each GitHub release, and published to Maven Central as
  `io.btrace:<extension-id>:<version>`. See [Installing Extensions](docs/InstallingExtensions.md).

Note: Extension “required permissions” are informational and help operators assess risk. Implementation linking is controlled by per‑extension allow/deny lists and the `allowPrivileged` flag. When an extension is blocked, a plain `@Injected` field fails the probe deployment fast; only `@Injected(optional = true)` falls back, and the fallback is a throwing stub by default (`mode = SHIM` or `-Dbtrace.extension.shimMode=shim` selects a no-op shim).

#### Agent Policy and Allow/Deny Lists
- Launch-time policy can be set via agent args (operator-controlled):
  - `-javaagent:btrace.jar=...,allowExtensions=btrace-statsd,my-metrics,denyExtensions=legacy-foo`
  - `-javaagent:btrace.jar=...,allowPrivileged=true` (every privileged extension; use with caution)
- Optional policy file (process-local): `-Dbtrace.permissions=/path/to/permissions.properties` or `~/.btrace/permissions.properties`.
- When an extension impl is blocked, the API remains on bootstrap so `@Injected(optional = true)` fields can be bound to a shim or throwing stub; non-optional fields fail the probe fast.

See docs/PermissionPolicy.md for details and examples.

#### btracex TUI (interactive)
- Launch: `btracex inspect` (with no args) opens an interactive view of installed extensions.
- Header: shows current policy file path and the list of scanned repositories.
- Table: columns State, Id, Version. State uses compact symbols: `?` (default), `+` (allowed), `-` (denied).
- Details: selection updates automatically; shows the full-word state: `default` / `allowed` / `denied` and the full path.
- Legend: a short legend under the table maps the state symbols.

The TUI provides a keyboard-driven, terminal-based view for browsing installed extensions and toggling their allow/deny state without editing the policy file by hand.

Keys
- Navigate: Arrow keys, PageUp/PageDown, Home/End
- Toggle state: space (flows `? → + (confirm) → - → +`; only `c` clears to default)
- Clear: `c` (removes extension id from both allow and deny lists)
- Explain privileges: `e` (opens a dialog with required permissions and risk descriptions)
- Filter: `/` (filter by id or path)
- Sort: `s` (choose column; repeat to toggle asc/desc)
- Adjust split: `m` (enter mode), then Up/Down to resize; press `Esc` or `m` again to exit
- Help / Quit: `?` / `q`

### Maven Integration

**Fat Agent Plugin:** The unpublished in-repository Maven fat-agent module was removed for 3.0.0
because it cannot consume the published 3.0 extension layout safely. Use the
`io.btrace.fat-agent` Gradle plugin documented above.

**Script Compilation Plugin** ([external repo](https://github.com/btraceio/btrace-maven)):
- Compilation of BTrace scripts during the build process
- BTrace Project Archetype for quick project setup

## Telemetry and privacy

BTrace sends no telemetry unless you opt in. The default agent start performs no network operation
and creates no telemetry thread; only the explicit `telemetry=true` agent argument enables a single
`agent_start` event. See [Getting Started: Optional agent telemetry](docs/GettingStarted.md#optional-agent-telemetry)
for what is sent and how to disable it again.

## Building from Source

```sh
git clone https://github.com/btraceio/btrace.git
cd btrace
./gradlew :btrace-dist:build
```

See [CONTRIBUTING.md](CONTRIBUTING.md) for development setup (required JDK toolchains, running tests) and [docs/README.md](docs/README.md) for architecture.

Tips:
- Prefer IPv4 if your environment has odd local IPs: set `GRADLE_OPTS="-Djava.net.preferIPv4Stack=true -Djava.net.preferIPv6Addresses=false"`.
- Run specific modules:
  - Runtime: `./gradlew :btrace-runtime:test`
  - Core (incl. extension SPI): `./gradlew :btrace-core:test`
  - Compiler: `./gradlew :btrace-compiler:test`
  - Agent (incl. instrumentation): `./gradlew :btrace-agent:test`
- Update instrumentor golden files when bytecode output changes: `./gradlew test -PupdateTestData`.

Integration tests (optional; without `-Pintegration` the task is skipped and runs nothing):
```sh
./gradlew --no-daemon -Pintegration :integration-tests:test
```

Misuse-resilience QE (optional):
```sh
./gradlew :btrace-qe:qe
```
Runs the abuse corpus in `btrace-qe/cases/` against real JVMs and writes a findings report to `btrace-qe/build/qe-report/`. See the [QE Agent guide](docs/QEAgent.md). Every abuse idea explored so far (kept, rejected, blocked, open leads) is logged in [btrace-qe/EXPLORATION.md](btrace-qe/EXPLORATION.md); check it before proposing new cases.

## Community & Contributing

- **Slack:** [btrace.slack.com](http://btrace.slack.com/)
- **Gitter:** [gitter.im/btraceio/btrace](https://gitter.im/btraceio/btrace)
- **Issues:** [GitHub Issues](https://github.com/btraceio/btrace/issues)

Contributions are accepted under the [Apache License 2.0](LICENSE). See [CONTRIBUTING.md](CONTRIBUTING.md) for the workflow and expectations, and [AGENTS.md](AGENTS.md) for the rules coding agents follow.

## License

Apache License 2.0. See [LICENSE](LICENSE). The exceptions are licensed under GPLv2 with the
Classpath Exception:

- the `btrace-jvmstat` and `btrace-jmx` extensions, which carry code originally written at Sun
  Microsystems; each ships its own LICENSE and NOTICE;
- the files listed in [NOTICE](NOTICE). One of them ships: the `BTraceUtils` compatibility class
  from `btrace-legacy-api`, which `btrace.jar` contains so that the script compiler can still
  compile scripts written for BTrace 3.0 and earlier. The traced JVM never loads it.

---

**Credits:** Built with [ASM](http://asm.ow2.org/), [JCTools](https://github.com/JCTools/JCTools), [hppcrt](https://github.com/vsonnier/hppcrt). Optimized with [JProfiler](http://www.ej-technologies.com/products/jprofiler/overview.html).
