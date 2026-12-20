Write the Java source file for the class `io.btrace.utils.CollectionsServiceImpl` described by the specification below.

# CollectionsServiceImpl

Package `io.btrace.utils`. Implements `CollectionsService`.

Maps, deques, atomics and references that tracing scripts use for their own data, and printing
of maps and numbers. The central rule: a script must never run code of the application it traces
through this service. Methods of an application's own collection class could do anything, so
only collections this service created, or JDK classes, are operated on.

## BTrace types it uses

```java
package io.btrace.core.types;

/** Thread-safe map wrapper; marks maps created for scripts. */
public final class BTraceMap<K, V> implements java.util.Map<K, V> {
  public BTraceMap(java.util.Map<K, V> delegate);
}

/** Marks collections created for scripts. */
public interface BTraceCollection<E> extends java.util.Collection<E> {}

/** Deque wrapper; marks deques created for scripts. */
public class BTraceDeque<V> implements java.util.Deque<V>, BTraceCollection<V> {
  public BTraceDeque(java.util.Deque<V> delegate);
}
```

```java
package io.btrace.core.comm;

// protocol messages; each implements io.btrace.core.extensions.ClientMessage
public class NumberDataCommand { public NumberDataCommand(String name, Number value); }
public class NumberMapDataCommand {
  public NumberMapDataCommand(String name, java.util.Map<String, ? extends Number> data);
}
public class StringMapDataCommand {
  public StringMapDataCommand(String name, java.util.Map<String, String> data);
}
```

```java
package io.btrace.core.extensions;

public abstract class Extension implements AutoCloseable {
  /** The context of the script this extension instance serves; never null once in use. */
  protected final ExtensionContext getContext();
  // other members are not used here
}

public interface ExtensionContext {
  /** Sends one line of text to the user's console (a line separator is added). */
  void send(String line);

  /** Sends a protocol message to the user's console. */
  void send(ClientMessage message);

  // other members are not used here
}
```

```java
package io.btrace.utils;

import java.lang.ref.Reference;
import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;
import java.util.Collection;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Maps, deques, atomics and references for a probe's own data, and printing of maps and numbers.
 *
 * <p>Only BTrace's own collections (from this service) and JDK classes are accepted; anything else
 * is refused with {@link IllegalArgumentException}, so a probe never runs application code
 * through these methods.
 */
public interface CollectionsService {
  /** Prints a map: as key-value data for a BTrace or JDK map, otherwise as text. */
  void printMap(Map<?, ?> map);

  /** Prints a named number. */
  void printNumber(String name, Number value);

  /** Prints a named map of numbers. */
  void printNumberMap(String name, Map<String, ? extends Number> data);

  /** Prints a named map of strings. */
  void printStringMap(String name, Map<String, String> data);

  /** A new map for the probe's own data. */
  <K, V> Map<K, V> newHashMap();

  /** A new map with weak keys for the probe's own data. */
  <K, V> Map<K, V> newWeakMap();

  /** A new deque for the probe's own data. */
  <V> Deque<V> newDeque();

  /** {@link Map#get}. */
  <K, V> V get(Map<K, V> map, K key);

  /** {@link Map#containsKey}. */
  <K, V> boolean containsKey(Map<K, V> map, K key);

  /** {@link Map#containsValue}. */
  <K, V> boolean containsValue(Map<K, V> map, V value);

  /** {@link Map#put}. */
  <K, V> V put(Map<K, V> map, K key, V value);

  /** {@link Map#remove}. */
  <K, V> V remove(Map<K, V> map, K key);

  /** {@link Map#clear}. */
  <K, V> void clear(Map<K, V> map);

  /** {@link Map#size}. */
  <K, V> int size(Map<K, V> map);

  /** {@link Map#isEmpty}. */
  <K, V> boolean isEmpty(Map<K, V> map);

  /** Puts every entry of {@code src} into {@code dst}. */
  <K, V> void putAll(Map<K, V> src, Map<K, V> dst);

  /** Replaces the contents of {@code dst} with those of {@code src}. */
  <K, V> void copy(Map<K, V> src, Map<K, V> dst);

  /** Replaces the contents of {@code dst} with those of {@code src}. */
  <V> void copy(Collection<V> src, Collection<V> dst);

  /** {@link Collection#size}. */
  <E> int size(Collection<E> c);

  /** {@link Collection#isEmpty}. */
  <E> boolean isEmpty(Collection<E> c);

  /** Whether the collection holds an element equal to {@code o}. */
  <E> boolean contains(Collection<E> c, Object o);

  /** Whether the array holds an element equal to {@code o}. */
  boolean contains(Object[] array, Object o);

  /** {@link Collection#toArray()}; an empty array for {@code null}. */
  <E> Object[] toArray(Collection<E> c);

  /** {@link Deque#push}. */
  <V> void push(Deque<V> d, V v);

  /** {@link Deque#addLast}. */
  <V> void addLast(Deque<V> d, V v);

  /** {@link Deque#peek}. */
  <V> V peek(Deque<V> d);

  /** {@link Deque#peekFirst}. */
  <V> V peekFirst(Deque<V> d);

  /** {@link Deque#peekLast}. */
  <V> V peekLast(Deque<V> d);

  /** {@link Deque#poll}. */
  <V> V poll(Deque<V> d);

  /** {@link Deque#removeFirst}. */
  <V> V removeFirst(Deque<V> d);

  /** {@link Deque#removeLast}. */
  <V> V removeLast(Deque<V> d);

  /** A new AtomicInteger. */
  AtomicInteger newAtomicInteger(int initial);

  /** {@link AtomicInteger#get}. */
  int get(AtomicInteger a);

  /** {@link AtomicInteger#set}. */
  void set(AtomicInteger a, int v);

  /** {@link AtomicInteger#lazySet}. */
  void lazySet(AtomicInteger a, int v);

  /** {@link AtomicInteger#compareAndSet}. */
  boolean compareAndSet(AtomicInteger a, int expect, int update);

  /** {@link AtomicInteger#weakCompareAndSet}. */
  boolean weakCompareAndSet(AtomicInteger a, int expect, int update);

  /** {@link AtomicInteger#getAndIncrement}. */
  int getAndIncrement(AtomicInteger a);

  /** {@link AtomicInteger#getAndDecrement}. */
  int getAndDecrement(AtomicInteger a);

  /** {@link AtomicInteger#incrementAndGet}. */
  int incrementAndGet(AtomicInteger a);

  /** {@link AtomicInteger#decrementAndGet}. */
  int decrementAndGet(AtomicInteger a);

  /** {@link AtomicInteger#getAndAdd}. */
  int getAndAdd(AtomicInteger a, int delta);

  /** {@link AtomicInteger#addAndGet}. */
  int addAndGet(AtomicInteger a, int delta);

  /** {@link AtomicInteger#getAndSet}. */
  int getAndSet(AtomicInteger a, int v);

  /** A new AtomicLong. */
  AtomicLong newAtomicLong(long initial);

  /** {@link AtomicLong#get}. */
  long get(AtomicLong a);

  /** {@link AtomicLong#set}. */
  void set(AtomicLong a, long v);

  /** {@link AtomicLong#lazySet}. */
  void lazySet(AtomicLong a, long v);

  /** {@link AtomicLong#compareAndSet}. */
  boolean compareAndSet(AtomicLong a, long expect, long update);

  /** {@link AtomicLong#weakCompareAndSet}. */
  boolean weakCompareAndSet(AtomicLong a, long expect, long update);

  /** {@link AtomicLong#getAndIncrement}. */
  long getAndIncrement(AtomicLong a);

  /** {@link AtomicLong#getAndDecrement}. */
  long getAndDecrement(AtomicLong a);

  /** {@link AtomicLong#incrementAndGet}. */
  long incrementAndGet(AtomicLong a);

  /** {@link AtomicLong#decrementAndGet}. */
  long decrementAndGet(AtomicLong a);

  /** {@link AtomicLong#getAndAdd}. */
  long getAndAdd(AtomicLong a, long delta);

  /** {@link AtomicLong#addAndGet}. */
  long addAndGet(AtomicLong a, long delta);

  /** {@link AtomicLong#getAndSet}. */
  long getAndSet(AtomicLong a, long v);

  /** A weak reference to {@code o}. */
  <T> WeakReference<T> weakRef(T o);

  /** A soft reference to {@code o}. */
  <T> SoftReference<T> softRef(T o);

  /** The referent of a JDK reference. */
  <T> T deref(Reference<T> ref);
}
```

(The interface's own annotations are left out here; they do not affect the implementation.)

## Accepted objects

- A map is accepted when it is a `BTraceMap` or of a JDK class.
- A collection or deque is accepted when it is a `BTraceCollection` or of a JDK class.
- An atomic or a reference is accepted when it is of a JDK class (application subclasses are not).
- Every operation on a map, collection, deque, atomic or reference that is not accepted, or is
  `null` (apart from the `null` cases stated below), throws `IllegalArgumentException`. For
  `putAll` and both `copy` methods, both arguments must be accepted.

## Equality for `contains`

Two values `a` (the element) and `b` (the value looked for) are equal when: `a` is `null` and `b`
is `null`; or `a` is a `String` and `a.equals(b)`; or `a` is of a JDK class, `b` is `null` or of a
JDK class, and `a.equals(b)`; otherwise only when `a == b`. (`equals` of an application class is
never called.)

## Text of an object, for `printMap`

`null` gives `null`; an object of a JDK class gives its `toString()`; any other object gives its
class name, `@`, and its identity hash code in lower-case hexadecimal
(`System.identityHashCode`).

## Methods

- `newHashMap()`: a `BTraceMap` over a new `HashMap`. `newWeakMap()`: a `BTraceMap` over a new
  `WeakHashMap`. `newDeque()`: a `BTraceDeque` over a new `ArrayDeque`.
- Map, collection and deque methods named after a JDK method (`get`, `containsKey`,
  `containsValue`, `put`, `remove`, `clear`, `size`, `isEmpty`, `push`, `addLast`, `peek`,
  `peekFirst`, `peekLast`, `poll`, `removeFirst`, `removeLast`) check the argument and then call
  that method and return its result.
- `putAll(src, dst)` puts all entries of `src` into `dst`. `copy(src, dst)` for maps and for
  collections clears `dst` and then adds everything from `src`.
- `contains(Collection, Object)` iterates the accepted collection and returns whether an element
  is equal to the value. `contains(Object[], Object)` does the same over an array; a `null` array
  gives `false`.
- `toArray(c)`: a new empty `Object[]` for `null`; otherwise checks `c` and returns
  `c.toArray()`.
- `newAtomicInteger(v)` and `newAtomicLong(v)` return a plain `AtomicInteger`/`AtomicLong`. The
  other atomic methods check the atomic and call the `AtomicInteger`/`AtomicLong` method of the
  same name.
- `weakRef(o)` and `softRef(o)` return a new `WeakReference`/`SoftReference` to `o`. `deref(r)`
  checks the reference and returns `r.get()`.
- `printMap(map)`: for an accepted map, under `synchronized (map)`, build a `HashMap<String,
  String>` from the text of every key to the text of its value and send a `StringMapDataCommand`
  with name `null` and that data. For any other non-null map, send the text of the map as a line
  with `send(String)`. A `null` map sends the line `null`.
- `printNumber(name, value)` sends `new NumberDataCommand(name, value)`.
  `printNumberMap(name, data)` sends `new NumberMapDataCommand(name, data)`.
  `printStringMap(name, data)` sends `new StringMapDataCommand(name, data)`.

## Acceptance

`CollectionsServiceImplTest` in `btrace-extensions/btrace-utils`.

## Environment (common to batch 8)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks, no
  `StackWalker`.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The class is part of a BTrace extension: a separately packaged library whose services tracing
  scripts call. Its declaration is
  `public final class <Name> extends Extension implements <Service>`, with an implicit or explicit
  public no-argument constructor. Every method of the service is implemented with `@Override`;
  private members are free; add no other non-private members.
- Import `io.btrace.core.extensions.Extension`; reach the context through `getContext()`.
- Each class gets a short Javadoc comment; the overriding methods need none. In Javadoc, write `<`
  and `>` as `&lt;` and `&gt;`.
- Only the Java standard library and the BTrace types named in the specification are available.
  Do not use `java.lang.reflect`, `Class.forName`, class loaders, or anything that starts threads.
- This code runs inside other people's applications, at points where their methods are being
  traced. Throw only the exceptions the specification asks for, and do not log or print other
  than through the context.
- "Line" means text followed by the platform line separator, `System.lineSeparator()`.
- A class is a *JDK class* when `getClass().getClassLoader()` of an object, or
  `getClassLoader()` of a class, is `null`.
