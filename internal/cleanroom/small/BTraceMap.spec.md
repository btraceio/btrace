# BTraceMap

Package `io.btrace.core.types`.

## Role

The map type that BTrace scripts use for aggregated data. Scripts create maps through the
runtime, which wraps a `java.util.HashMap` or a `java.util.WeakHashMap` in a `BTraceMap`. Handlers
run on many application threads at once, so every operation is synchronized; the runtime also
recognises its own maps by this class.

## Declaration

`public final class BTraceMap<K, V> implements java.util.Map<K, V>, Cloneable` (direct subclass of
`Object`).

| Member | Behaviour |
|---|---|
| `public BTraceMap(java.util.Map<K, V> m)` | wraps `m` (no copy: the map passed in is the storage). `null` throws `NullPointerException`. Remembers whether `m` is a `WeakHashMap` (`instanceof`). |
| `size`, `isEmpty`, `containsKey`, `containsValue`, `get`, `put`, `remove`, `putAll`, `clear` | `public synchronized`; each does the same operation on the wrapped map and returns its result |
| `keySet`, `entrySet`, `values` | `public synchronized`; return the wrapped map's own view (live, not a copy). The view is fetched on the first call and the same object is returned on later calls. |
| `equals(Object)`, `hashCode()`, `toString()` | `public synchronized`; the wrapped map's result (so a `BTraceMap` equals any map with the same entries) |
| `protected Object clone() throws CloneNotSupportedException` | returns a new, empty `BTraceMap` around a new `WeakHashMap` if the wrapped map was a `WeakHashMap`, otherwise around a new `HashMap`. Entries are not copied. |

All synchronization is on the `BTraceMap` instance itself (`synchronized` methods). No other
non-private members.

## Acceptance

`CoreSmallClassesCharacterizationTest` in `btrace-core` (`btraceMapDelegates`,
`btraceMapViewsAreTheBackingViewsAndCached`, `btraceMapCloneIsEmptyAndKeepsWeakness`,
`btraceMapIsSynchronizedOnItself`, `btraceMapShape`).
