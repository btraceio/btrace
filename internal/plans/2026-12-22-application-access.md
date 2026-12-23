# btrace-appaccess: calls into application code, behind a permission

Status: implemented, 2026-12-22 (see "As built" at the end).

## Problem

The coverage tests for btrace-utils and btrace-reflection found that several "safe" operations run
application code, although `CollectionsService` promises a probe "never runs application code
through these methods" and the DSL's `str`, `hash` and `compare` promise the same.

All of them assume that an object of a JDK class is safe to call. That is true of values
(`String`, boxed numbers) and false of containers and wrappers:

- `List.toString`, `List.hashCode`, `List.equals` call the elements' methods.
- `Collections.unmodifiableMap(appMap)`, `synchronizedList(appList)` and `checkedSet(...)` are JDK
  classes that delegate every call, `size()` included, to an application object.
- `TreeMap` and `TreeSet` call their comparator, which may be an application class.
- `Hashtable.get(k)` calls the stored key's `equals`; an access-ordered `LinkedHashMap.get` reorders
  the application's map.
- `printMap` locks the application's map with `synchronized`.

BTrace 2 had the same assumption, so probes written for it rely on it.

## Decision

1. A new privileged permission, `APPLICATION_ACCESS`, appended after `JVM_CONTROL` (so it is
   privileged by ordinal). Risk: "Run application code (toString, hashCode, equals, compareTo,
   collection methods) inside a probe. Risk: Side effects, application locks, re-entering
   instrumented code, exceptions."
2. A new extension, `btrace-appaccess`, whose service declares it with
   `@ServiceDescriptor(permissions = APPLICATION_ACCESS)`. The bytecode scanner cannot see "calls
   application code" (a virtual call to `Object.hashCode` looks the same either way), so the
   permission rests on the declaration; `PermissionPolicy.md` says so.
3. The sanitized operations become safe in fact; the real ones live in `btrace-appaccess`.

## The safe rule (btrace-utils, the DSL, sysprops, reflection printing)

- Safe values: `null`, `String`, the boxed primitives, `BigInteger`, `BigDecimal`, `Class`, and
  enum constants (by `name()`, since an enum may override `toString`). Their `toString`,
  `hashCode` and `equals` are called.
- Plain JDK containers: a fixed list of concrete JDK classes that never call out: `ArrayList`,
  `LinkedList`, `ArrayDeque`, `HashMap`, `LinkedHashMap`, `HashSet`, `LinkedHashSet`,
  `ConcurrentHashMap`, `IdentityHashMap`, `CopyOnWriteArrayList`, `Vector`, `Arrays.asList`, and the
  empty and singleton collections, plus arrays. They are read element by element, with a cycle
  guard, and never locked.
- Everything else is handled by identity: printed as `identityStr`, hashed with
  `identityHashCode`, compared with `==`.

So `str(list)` of a list of application objects prints `[com.acme.Order@1b2c3d, ...]`, and
`str(unmodifiableList(appList))` prints the wrapper's identity.

## btrace-utils CollectionsService after the change

- BTrace's own maps and collections: everything as now, but keys of own maps must be safe values;
  an application key is refused with a message naming `identityStr(o)` as a key and
  `btrace-appaccess`. Comparisons with non-safe values (`containsValue`, `contains`) are by
  identity.
- Application maps and collections of the plain JDK classes above: reads only (`size`, `isEmpty`,
  `toArray`, `peek*`, `contains` by the safe rule, the source of `copy`/`putAll`, `printMap`).
  Lookups by key (`get`, `containsKey`) are refused for application maps; they go to
  btrace-appaccess.
- Any other application map or collection, wrappers included: refused.

## btrace-appaccess AppAccessService

The real operations, named like their safe counterparts so a probe chooses by the service it calls:

- `str(Object)`: `String.valueOf(o)`, the object's own `toString`.
- `hash(Object)`: `o.hashCode()`, 0 for null.
- `equals(Object, Object)`: `Objects.equals`.
- `compare(T, T)` for `Comparable`.
- Collections with application equality: `get`, `containsKey`, `containsValue`, `contains`
  (collection, array), on any map or collection; `put` and `remove` with any key on BTrace's own
  maps; `printMap` through the entries' own `toString`.

Exceptions from application code propagate as they are; the javadoc says so.

## BTrace 2 compatibility

`btrace-appaccess` joins `PermissionPolicy.BTRACE2_EXTENSIONS`. The rewriter sends the old
`BTraceUtils` map and collection calls (`get`, `containsKey`, `containsValue`, `put`, `remove`,
`contains`, `printMap`) to btrace-appaccess, so rewritten probes keep BTrace 2's results under
`compat=btrace2`. `str`, `hash` and `compare` stay with the safe versions, as in BTrace 2. The compat
warning names `grant=APPLICATION_ACCESS` as the replacement.

## Not in scope

- Invoking application methods by reflection.
- Changing `BTraceMap`'s key semantics (identity keys were considered and rejected: a second kind
  of map, and different answers for rewritten BTrace 2 probes).

## As built

- `SafeValues` (`io.btrace.core.extensions`, in btrace-core) holds the safe rule; the DSL's `str`
  and `compare`, `ClassInfoService.hash`, `CollectionsService`, sysprops printing and reflection
  field printing use it. Describable JDK objects (threads, JDK throwables, files, paths, URIs,
  UUIDs, dates, `java.time` values, locales, atomics, `ExtensionValue`s) describe themselves too.
  Arrays are listed element by element, nested ones included.
- `BTraceRuntime.compare`, Sun-era code that nothing called any more, was deleted.
- `AppAccessService` names: `str`, `hash`, `equals`, `compareTo` (not `compare`, which would clash
  with the DSL's boolean `compare`), the map lookups, `put`/`remove`/`putAll`/`copy` into BTrace's
  own maps, `contains` and `printMap`.
- Rewriter: a call-table entry may end with `compat=svc:...`. Only the 2.x calls that used the
  application's own equality get one: `get`, `containsKey`, `containsValue`, `put`, `remove`,
  `putAll`, `copy(Map, Map)`. 2.x `contains` and `printMap` already compared and printed the safe
  way, so they stay with btrace-utils. The compat target is used only under `compat=btrace2` and
  only when btrace-appaccess is installed and the policy lets it link; otherwise the call goes to
  btrace-utils, so an old probe with string keys keeps working without the switch, and with it
  under `deny=APPLICATION_ACCESS`.
