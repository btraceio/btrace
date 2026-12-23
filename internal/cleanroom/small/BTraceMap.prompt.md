Write the Java source file for the class `io.btrace.core.types.BTraceMap` described by the specification below.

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

## Environment (common to batch 4)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The package of each class is given in its specification. Other code calls these classes, so
  every public, protected and package-private declaration listed is exact. Private members are
  free; add no other non-private members.
- Each public type and each public or protected member gets a short Javadoc comment. In Javadoc
  code examples, never start a line with `@`.
- Only the Java standard library is available (including `javax.tools` for the compiler class).
