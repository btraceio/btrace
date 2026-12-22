# BTrace Permission Policy

The per-extension policy that decides whether an extension may link its implementation. It is the
only permission gate: permissions are declared by extensions, and nothing is granted per probe. API
types remain available on the bootstrap classpath, so a probe that declares the service as
`@Injected(optional = true)` still deploys when the implementation is blocked: it gets a throwing
stub by default, or a no-op SHIM with `mode = SHIM` / `-Dbtrace.extension.shimMode=shim`. A plain
`@Injected` field never falls back; deploying such a probe fails fast.

## Sources (first found wins)
- `-Dbtrace.permissions=/path/to/permissions.properties`
- `~/.btrace/permissions.properties` or `~/.config/btrace/permissions.properties`
- Classpath resource `META-INF/btrace/permissions.properties`

## Agent Arguments (optional)
- `allowExtensions=<id1,id2>`: allow specific extension IDs to link implementations.
- `denyExtensions=<id1,id2>`: block specific extension IDs (optional injections fall back, non-optional ones fail).
- `allowPrivileged=true|false`: allow all privileged extensions to link implementations.
- `grant=<perm1,perm2>`: a privileged extension links when every privileged permission it declares
  is granted. Names are case-insensitive; unknown names are logged and skipped.
- `deny=<perm1,perm2>`: an extension that declares any of these permissions does not link. Default
  permissions (`MESSAGING`, `JFR_EVENTS`) are always granted and cannot be denied.
- `grantAll=true|false`: alias of `allowPrivileged`.
- `compat=btrace2`: lets probes written against `BTraceUtils` run as they did in BTrace 2 (see
  [BTrace 2 compatibility](#btrace-2-compatibility)). Off by default.

## File Format (properties)
- `allowExtensions=id1,id2`
- `denyExtensions=id3,id4`
- `allowPrivileged=false`
- `grant=perm1,perm2`
- `deny=perm3`
- `compat=btrace2`

Example:
```
allowExtensions=btrace-statsd,my-metrics
denyExtensions=legacy-foo
allowPrivileged=false
grant=NETWORK
deny=EXEC
```

`btracex policy set --grant <perms> --deny <perms>` edits the two permission lists, and
`btracex policy set --compat btrace2` (or `--compat none`) the compatibility level.

## Behavior
Rules are checked in this order; the first that applies decides:

1. `denyExtensions` names the extension: blocked.
2. The extension declares a permission listed in `deny`: blocked.
3. The extension declares no privileged permission: links.
4. `allowPrivileged`/`grantAll` is true, `allowExtensions` names the extension, or `grant` lists
   every privileged permission it declares: links.
5. `compat=btrace2` is on, the probe linking the extension is a rewritten `BTraceUtils` probe, and
   the extension is one of those `BTraceUtils` calls are rewritten to: links.
6. Otherwise: blocked, with a message naming the `allowExtensions=` and `grant=` values that would
   allow it.

A blocked implementation is not linked; APIs remain available, so optional injections fall back to
a throwing stub or SHIM and non-optional ones fail the deployment. Agent arguments add to the lists
read from the policy file. Extensions can still read their own declared permissions through the
deprecated `ExtensionContext.getPermissions()` and `hasPermission()`.

## BTrace 2 compatibility

Since 3.1.0 the agent rewrites the `BTraceUtils` calls of a probe written for an older release when
it loads the probe: each call becomes a call to the core DSL or to the extension service that took
the method over. Some of those extensions are privileged (`btrace-reflection`,
`btrace-classloader`, `btrace-env`, `btrace-jvmcontrol`, `btrace-dump`), so a probe that read
private fields, loaded classes by name, read environment variables, triggered GC or dumped the heap
needs a grant it never needed before.

`compat=btrace2` (agent option, policy file, `btrace --compat btrace2` for an agent the client
loads, or `btracex policy set --compat btrace2`) restores the old behaviour in one step:

- **What it allows.** The eleven extensions `BTraceUtils` calls are rewritten to (`btrace-utils`,
  `btrace-jfr`, `btrace-threads`, `btrace-memory`, `btrace-sysprops`, `btrace-env`,
  `btrace-jvmcontrol`, `btrace-reflection`, `btrace-classloader`, `btrace-dump`,
  `btrace-appaccess`) link even when privileged. That unlocks `REFLECTION`, `CLASSLOADER`,
  `THREADS`, `FILE_WRITE`, `ENVIRONMENT`, `JVM_CONTROL` and `APPLICATION_ACCESS` for them, and for
  nothing else: other privileged extensions stay blocked. `denyExtensions` and `deny=` still win.
- **Map lookups as in 2.x.** The 2.x map methods (`get`, `containsKey`, `containsValue`, `put`,
  `remove`, `putAll`, `copy`) used the keys' own `hashCode` and `equals`. `btrace-utils` does not
  run application code, so it refuses application objects as keys and lookups in the application's
  maps. With the switch on, the agent rewrites those calls to `btrace-appaccess` instead, when it
  is installed and the policy lets it link, and the lookups behave as in 2.x. Without the switch,
  or when `deny=APPLICATION_ACCESS` or `denyExtensions=btrace-appaccess` blocks it, they go to
  `btrace-utils`, which gives the same results for string, number and other JDK keys. One
  difference remains: `putAll` and `copy` change only maps the probe made with `newHashMap()` or
  `newWeakMap()`, never a map of the application's, which 2.x would also fill.
- **Which probes.** Only probes whose `BTraceUtils` calls the agent rewrote. A probe written against
  the new API gets the normal policy.
- **Extensions built before 3.1.0.** The 3.1.0 rules report `System.getenv` as `ENVIRONMENT` and
  `gc`/`runFinalization` as `JVM_CONTROL`, which older manifests could not declare. With the switch
  on, an extension whose manifest has no `BTrace-Permission-Rules` attribute is not refused for
  those two; it links with a warning asking for a rebuild.
- **What you see.** The agent logs a warning at startup saying the switch is on. Each probe that
  relies on it is reported, in the log and to the client, with the extensions it linked through the
  switch and the `allowExtensions=` or `grant=` value that would replace it:

  ```
  [BTRACE WARN] probe OldRefl links btrace-classloader [CLASSLOADER, THREADS], btrace-reflection [REFLECTION] through compat=btrace2; allowExtensions=btrace-classloader,btrace-reflection or grant=CLASSLOADER,REFLECTION,THREADS would replace it
  ```

The switch exists as long as `BTraceUtils` rewriting does.

## The declaration is checked against the code

The required permissions are a declaration in the extension's manifest
(`BTrace-Extension-Permissions`, or the `permissions` property of an embedded extension), written
when the extension was packaged. The agent does not take it on trust. Before it links an
implementation it reads the implementation's bytecode and works out which permissions the code
needs, with the same rules the Gradle plugin uses to write the declaration at build time (see
[what the rules cover](#what-the-check-reads-and-what-it-cannot-see)).

- **Code uses a privileged permission the extension does not declare.** The rules above are applied
  again to the declared permissions together with the ones the code uses: the extension is blocked
  if `deny` lists one of them, and otherwise unless `allowPrivileged=true`, `allowExtensions` names
  it, or `grant` lists every privileged permission among them. The refusal names the permissions:

  ```
  [BTRACE WARN] 1 extension(s) failed to load:
    - my-ext: Blocked privileged extension. Required=[NETWORK, THREADS]; allow it with allowExtensions=my-ext or grant=NETWORK,THREADS. Implementation code uses privileged permissions not declared by the extension: [NETWORK, THREADS]
  ```

- **The implementation cannot be read in full** (an entry that is not a readable class file, a
  class file version newer than the agent understands, an implementation JAR with a `Class-Path`
  manifest attribute that points at further JARs). The agent cannot tell what the code needs, so
  no `grant` can be known to cover it: the extension is blocked unless `allowExtensions` names it
  or `allowPrivileged=true`, with
  `Implementation code could not be verified against the declared permissions (...)`.

- **The policy allows the extension anyway.** `allowExtensions=<id>` and `allowPrivileged=true` are
  decisions about the extension as a whole, and a `grant` that covers what the code uses allows it
  too, so it links. The mismatch is still reported, in the
  agent log at warn and to every client that deploys a probe:

  ```
  [BTRACE WARN] extension my-ext: Implementation code uses privileged permissions not declared by the extension: [NETWORK, THREADS]; linked because the permission policy allows it
  ```

  Treat that line as a reason to look again at the extension: the permissions `btracex inspect` and
  `btrace -le` showed when you allowed it were not the whole story.

Undeclared *standard* permissions (`FILE_READ`, `SYSTEM_PROPS`, `THREAD_INFO`, `MEMORY_INFO`) do not
change whether an extension links, so they are not reported.

The fix belongs to the extension's author: rebuild it with `scanPermissions = true` (the default),
or add the missing permissions to `requiredPermissions`. See
[Metadata and Permissions](BTraceExtensionDevelopmentGuide.md#metadata-and-permissions-auto-generated).

### What the check reads, and what it cannot see

- **Filesystem extensions**: every class in the implementation JAR, including the dependencies
  shaded into it. Relocating a shaded package makes no difference, because the rules match the JDK
  API being called, not the class that calls it. A shaded library counts even if the extension
  never reaches the part of it that, say, opens a socket; the build-time scan counts it too.
- **Embedded extensions** (fat agent, and the extensions embedded in the published `btrace.jar`):
  every `.classdata` entry under `META-INF/btrace-extensions/<id>/`, the same tree the extension's
  class loader is confined to.
- **When**: the first time something tries to link the extension (a probe that injects one of its
  services is deployed), once per extension per agent. An extension no probe uses is never read,
  and an extension that is already blocked on its own declaration is not read either. The cost is
  one pass over the implementation's class files; for the extensions shipped with BTrace (20 to 94
  classes) that measured between 1 and 20 ms each on a development machine, the first one slower
  while the class-file reader itself loads, and it is logged at debug (`Read implementation of extension ...`).
- **Limits**: the rules look at which JDK methods the bytecode references, including method
  references and method handle constants. They do not follow what the code does at run time. Code
  that reaches an API through reflection, a class loaded by name, or a method handle looked up by
  name shows up as needing `REFLECTION` or `CLASSLOADER`, both privileged, not as the permission of
  the API it ends up calling, and a lookup through `java.lang.invoke.MethodHandles` alone is not
  flagged at all. A call to application code (an object's own `toString`, `hashCode` or `equals`)
  cannot be told from a call to a JDK class, so `APPLICATION_ACCESS` is never found by the check:
  it is only as good as the extension's declaration. The check makes an inaccurate declaration
  visible and closes the easy path past the policy; it is not a sandbox. Allow only extensions you
  trust.
