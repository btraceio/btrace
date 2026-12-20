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

## File Format (properties)
- `allowExtensions=id1,id2`
- `denyExtensions=id3,id4`
- `allowPrivileged=false`
- `grant=perm1,perm2`
- `deny=perm3`

Example:
```
allowExtensions=btrace-statsd,my-metrics
denyExtensions=legacy-foo
allowPrivileged=false
grant=NETWORK
deny=EXEC
```

`btracex policy set --grant <perms> --deny <perms>` edits the two permission lists.

## Behavior
Rules are checked in this order; the first that applies decides:

1. `denyExtensions` names the extension: blocked.
2. The extension declares a permission listed in `deny`: blocked.
3. The extension declares no privileged permission: links.
4. `allowPrivileged`/`grantAll` is true, `allowExtensions` names the extension, or `grant` lists
   every privileged permission it declares: links.
5. Otherwise: blocked, with a message naming the `allowExtensions=` and `grant=` values that would
   allow it.

A blocked implementation is not linked; APIs remain available, so optional injections fall back to
a throwing stub or SHIM and non-optional ones fail the deployment. Agent arguments add to the lists
read from the policy file. Extensions can still read their own declared permissions through the
deprecated `ExtensionContext.getPermissions()` and `hasPermission()`.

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
  flagged at all. The check makes an inaccurate declaration visible and closes the easy path past
  the policy; it is not a sandbox. Allow only extensions you trust.
