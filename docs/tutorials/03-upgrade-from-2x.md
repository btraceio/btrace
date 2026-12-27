# Upgrade from 2.x in 10 Minutes

Move your scripts and deployments to BTrace 3.0. For almost everything, the answer to "what do I
need to change?" is **nothing** — this tutorial proves it, and shows you the one-line fix for the
rest.

![Demo 02: a BTrace 2.2.6 probe deploys on 3.0 untouched](images/02-upgrade-from-2x.gif)

*Recorded from [`demos/02-upgrade-from-2x/run.sh`](../../demos/02-upgrade-from-2x/README.md); the MP4 is next to the GIF.*

**Persona:** BTrace 2.x users planning a move to 3.0. **Time:** ~10 minutes.

## What you'll need

- BTrace 3.0 installed — `bin/btrace` on your PATH ([installation options](../GettingStarted.md#installation))
- A checkout of the BTrace repository (for `scripts/migrate-btrace-script.sh`) — or copy that one
  script to your machine
- Optionally, one of your own BTrace 2.x script sources to migrate for real

## Step 1 — See what actually needs to change

BTrace 3.0 renamed its package from `org.openjdk.btrace` to `io.btrace`. Here's a small,
representative 2.x-style probe ([demo/legacy/SlowChargeProbe.java](demo/legacy/SlowChargeProbe.java))
— the kind of thing you might have sitting in a `scripts/` directory:

<!-- btraceutils: the 2.x probe being upgraded -->
```java
/*
 * Example 2.x-style BTrace probe used by "Upgrade from 2.x in 10 Minutes"
 * (docs/tutorials/03-upgrade-from-2x.md). This file intentionally still uses
 * the pre-3.0 org.openjdk.btrace package so the tutorial has something real
 * to run scripts/migrate-btrace-script.sh against.
 */

import org.openjdk.btrace.core.annotations.BTrace;
import org.openjdk.btrace.core.annotations.OnMethod;
import org.openjdk.btrace.core.annotations.Duration;
import org.openjdk.btrace.core.annotations.Kind;
import org.openjdk.btrace.core.annotations.Location;
import static org.openjdk.btrace.core.BTraceUtils.println;
import static org.openjdk.btrace.core.BTraceUtils.str;

@BTrace
public class SlowChargeProbe {
  @OnMethod(
      clazz = "OrderService",
      method = "chargeCard",
      location = @Location(Kind.RETURN))
  public static void onCharge(@Duration long duration) {
    if (duration > 200_000_000L) {
      println("slow chargeCard: " + str(duration / 1_000_000) + " ms");
    }
  }
}
```

Every one of its seven imports is an `org.openjdk.btrace.*` reference (and so is the header
comment, which matters in a moment). That's the entire migration surface — there's no other
syntax change between 2.x and 3.0.

## Step 2 — Preview the fix

BTrace ships a small helper that rewrites exactly that prefix. Preview what it would change,
without touching anything — run this (and Step 3) from the root of your BTrace repository checkout,
where both the script and the demo file resolve:

```sh
scripts/migrate-btrace-script.sh --dry-run docs/tutorials/demo/legacy/SlowChargeProbe.java
```

**You should see:**

<!-- btraceutils: quoted output of the migration script -->
```
would migrate: docs/tutorials/demo/legacy/SlowChargeProbe.java
    4: * the pre-3.0 org.openjdk.btrace package so the tutorial has something real
    8:import org.openjdk.btrace.core.annotations.BTrace;
    9:import org.openjdk.btrace.core.annotations.OnMethod;
    10:import org.openjdk.btrace.core.annotations.Duration;
    11:import org.openjdk.btrace.core.annotations.Kind;
    12:import org.openjdk.btrace.core.annotations.Location;
    13:import static org.openjdk.btrace.core.BTraceUtils.println;
    14:import static org.openjdk.btrace.core.BTraceUtils.str;
Dry run: 1 file(s) would be migrated (of 1 examined).
```

Line 4 is the header comment: the script matches the package name anywhere in the file, not just
in `import` statements.

## Step 3 — Apply it

```sh
scripts/migrate-btrace-script.sh docs/tutorials/demo/legacy/SlowChargeProbe.java
```

**You should see:**

<!-- btraceutils: quoted output of the migration script -->
```
migrated: docs/tutorials/demo/legacy/SlowChargeProbe.java (backup: docs/tutorials/demo/legacy/SlowChargeProbe.java.bak)
    4: * the pre-3.0 io.btrace package so the tutorial has something real
    8:import io.btrace.core.annotations.BTrace;
    9:import io.btrace.core.annotations.OnMethod;
    10:import io.btrace.core.annotations.Duration;
    11:import io.btrace.core.annotations.Kind;
    12:import io.btrace.core.annotations.Location;
    13:import static io.btrace.core.BTraceUtils.println;
    14:import static io.btrace.core.BTraceUtils.str;
Done: 1 file(s) migrated (of 1 examined).
```

Your original file is preserved as `SlowChargeProbe.java.bak` next to it; the script itself now imports
`io.btrace.*` and deploys against BTrace 3.0 exactly as before — `@BTrace`, `@OnMethod`,
`@Duration`, `@Location`/`Kind`, and `BTraceUtils.println`/`str` all exist with the same <!-- btraceutils: names the 2.x API -->
names and signatures in 3.0. (3.1 removed `BTraceUtils` from the runtime; the script still compiles and
runs, because the agent rewrites its calls, and **Going further** below shows the current form.) Deploy it against the demo app from
[Tutorial 1](01-first-trace-in-2-minutes.md) (`btrace <PID> docs/tutorials/demo/legacy/SlowChargeProbe.java`)
and it prints one line for every `chargeCard` call slower than 200 ms:

```
slow chargeCard: 294 ms
slow chargeCard: 329 ms
```

> **What just happened?** The tool does one thing: it finds `org.openjdk.btrace` (as an import, a
> fully-qualified reference, or — as line 4 shows — plain text in a comment) and replaces it with
> `io.btrace`, everywhere in the file. That's the entire migration for script *sources*. Pass `-r`
> to point it at a whole directory of scripts instead of one file at a time.

> **Going further:** since the 3.0 compiler auto-injects `import static io.btrace.BTrace.*;` and
> `import io.btrace.core.annotations.*;` into any script that doesn't already import the DSL or
> the annotations package, you can now *delete* all seven import lines and keep only the logic.
> `println` and `str` come from the flat DSL, `io.btrace.BTrace`, which replaces `BTraceUtils`:
>
> ```java
> @BTrace
> public class SlowChargeProbe {
>   @OnMethod(clazz = "OrderService", method = "chargeCard", location = @Location(Kind.RETURN))
>   public static void onCharge(@Duration long duration) {
>     if (duration > 200_000_000L) {
>       println("slow chargeCard: " + str(duration / 1_000_000) + " ms");
>     }
>   }
> }
> ```
>
> Helpers that are not in the flat DSL (reflection, counters, JFR events, and so on) moved to
> extension services that you inject with `@Injected`; the
> [Migration guide](../Migration-2.x-to-3.0.md) lists where each one went. See
> [From Oneliner to Script](02-oneliner-to-script.md) for the flat DSL itself.

## Step 4 — What about probes you already deployed?

If you have *compiled* `.class` probes — persisted, pre-built, deployed as part of some other
tool — you don't need to touch them at all, and you don't need the migration script for them
either. When the BTrace 3.0 agent loads a probe class file, it scans the bytecode for
`org/openjdk/btrace/` references and, only if it finds any, rewrites every class, method, field,
descriptor, and annotation reference to `io/btrace/` **in memory**, before the probe runs. A
`.class` file with no legacy references is loaded unchanged — there's no overhead for probes that
are already on the new namespace. This also covers probes compiled against the even older
pre-2.0 `com/sun/btrace` namespace.

Since 3.1 the agent also rewrites the probe's `BTraceUtils` calls at load time: each one becomes a
call to the flat DSL or to the extension service that took the method over. For `println` and
`str`, as in `SlowChargeProbe`, that needs nothing from you. Some of those extensions are
privileged, though (`btrace-reflection`, `btrace-classloader`, `btrace-env`, `btrace-jvmcontrol`,
`btrace-dump`). An old probe that reads private fields, loads classes by name, reads environment
variables, triggers GC or dumps the heap needs the extension allowed in the permission policy, for
example `btracex policy set --allowExtensions btrace-reflection`, or the `compat=btrace2` switch.
See [BTrace 2 compatibility](../PermissionPolicy.md#btrace-2-compatibility).

There is nothing to run for this step — it's automatic, every time the agent loads a probe. See
[Migrating from 2.x to 3.0](../Migration-2.x-to-3.0.md) for the full picture (Maven/Gradle
coordinates, the single `btrace.jar`, the `libs=`-to-extensions path, and wire-protocol
compatibility).

## Step 5 — Check your target JVM's Java version

BTrace 3.0 still fully supports Java 8 through the latest release — but running against a JVM
**older than Java 17 is now deprecated**. Nothing breaks; you'll just see a one-time notice.

Check what your target is running:

```sh
java -version
```

If it reports anything below `17`, the next time you attach BTrace to it you'll see, once, on the
agent side:

```
[BTrace] WARNING: This JVM is Java <N>. Running BTrace on Java versions older than 17 is deprecated and support will be removed in the next major release. Please upgrade to Java 17 or newer. Suppress this warning with -Dbtrace.suppressJavaDeprecationWarning=true.
```

and a matching notice on the client console when you attach. If this is expected in your
environment (a fleet you're migrating gradually, say) and you'd rather not see it, the same
property silences each side separately: set `-Dbtrace.suppressJavaDeprecationWarning=true` on the
target JVM for the agent-side warning, and on the `btrace` client JVM for the console notice — the
launcher script takes no JVM flags, so hand it over via `JAVA_TOOL_OPTIONS`, exactly as
[Tutorial 2](02-oneliner-to-script.md) does for `btrace.oneliner.dump`:

```sh
JAVA_TOOL_OPTIONS="-Dbtrace.suppressJavaDeprecationWarning=true" btrace <PID> docs/tutorials/demo/legacy/SlowChargeProbe.java
```

> **What just happened?** Nothing enforced — this is advance notice, not a breaking change.
> Support for Java 8–16 will be removed in BTrace's *next* major release, not this one.

## Troubleshooting

- **The migration script says "no such file"** — run it from a directory where the path you gave
  it actually resolves, or pass an absolute path.
- **The script refuses a directory** — that's intentional: pass `-r` explicitly to recurse
  (`scripts/migrate-btrace-script.sh -r path/to/scripts/`), so you don't accidentally rewrite a
  directory you pointed at by mistake.
- **A script still won't compile after migrating** — the migration only rewrites the package
  prefix; if your script also used APIs that changed between 2.x and 3.0 (for example the
  `libs=` profiles, now replaced by extensions), you'll need to port those separately. Check
  [Migrating from 2.x to 3.0](../Migration-2.x-to-3.0.md) for the full list of what changed.

## Clean up

Nothing to detach here — this tutorial didn't attach to a running JVM. If you migrated a real
file, keep the `.bak` backup until you've confirmed the migrated script deploys and behaves as
expected. If you ran Step 3 against the repository's own demo file, put it back so the next run of
this tutorial starts from the 2.x version:

```sh
git checkout -- docs/tutorials/demo/legacy/SlowChargeProbe.java
rm docs/tutorials/demo/legacy/SlowChargeProbe.java.bak
```

## Go deeper

- The complete picture — coordinates, packaging, `libs=` removal, wire protocol, license, and
  the full Java support policy: [Migrating from 2.x to 3.0](../Migration-2.x-to-3.0.md)
- Drop the imports entirely with the flat DSL: [From Oneliner to Script](02-oneliner-to-script.md)
- Why Java < 17 is deprecated (and what BTrace itself gains from newer JDKs):
  [Instrumentation Backends](../architecture/InstrumentationBackends.md)
