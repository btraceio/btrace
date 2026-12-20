Write the Java source file for the class `io.btrace.utils.StackServiceImpl` described by the specification below.

# StackServiceImpl

Package `io.btrace.utils`. Implements `StackService`.

The current thread's stack and state, and the stacks of throwables, for tracing scripts.

## Types it uses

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

/**
 * The current thread's stack and state, and the stacks of throwables a probe holds.
 */
public interface StackService {
  /** Prints the traced code's stack on this thread, at most {@code numFrames} frames; 0 prints nothing, a negative number all. */
  void jstack(int numFrames);

  /** The traced code's stack on this thread as text; 0 gives the empty string, a negative number all frames. */
  String jstackStr(int numFrames);

  /** Prints a throwable with its stack and causes. */
  void jstack(Throwable t);

  /** Prints a throwable with at most {@code numFrames} frames per stack. */
  void jstack(Throwable t, int numFrames);

  /** A throwable with its stack and causes as text. */
  String jstackStr(Throwable t);

  /** A throwable with at most {@code numFrames} frames per stack as text. */
  String jstackStr(Throwable t, int numFrames);

  /** {@link Thread#getState}. */
  Thread.State threadState(Thread t);

  /** {@link Thread#holdsLock}. */
  boolean holdsLock(Object o);

  /** Whether the current thread is interrupted; does not clear the flag. (The name keeps the historical spelling.) */
  boolean isInteruppted();
}
```

(The interface's own annotations are left out here; they do not affect the implementation.)

## The traced code's stack

A script calls this service from a handler method that BTrace runs inside a traced method. The
stack the script wants starts at the traced method. Take `Thread.currentThread().getStackTrace()`
and skip its leading frames as long as the frame's class name
(`StackTraceElement.getClassName()`) is `java.lang.Thread`, or starts with `io.btrace.`,
`java.lang.invoke.`, `jdk.internal.` or `sun.reflect.`. The remaining frames, starting at the
first one not skipped, are the traced code's stack. (Frames of those packages further down are
kept.)

## Formatting frames

A list of frames limited to `n` frames: when `n` is negative, all frames; otherwise the first
`n`. Each listed frame is a line made of a tab character and the frame's `toString()`. When frames
were left out and the omission is to be noted, a line follows: a tab character, the number of
frames left out, and ` more frame(s) ...`.

## Methods

- `jstack(int n)`: when `n` is 0, nothing. Otherwise sends, with `send(String)` once, the traced
  code's stack limited to `n` frames, noting the omission. The text sent has no trailing line
  separator (`send` adds one).
- `jstackStr(int n)`: when `n` is 0, the empty string. Otherwise the traced code's stack limited
  to `n` frames, as lines, without the omission note.
- `jstack(Throwable t)` is `jstack(t, -1)`; `jstackStr(Throwable t)` is `jstackStr(t, -1)`.
- `jstackStr(Throwable t, int n)`: when `n` is 0, the empty string. Otherwise: a line with
  `t.toString()`, then `t.getStackTrace()` limited to `n` frames; then for each cause (following
  `getCause()`), a line `Caused by: ` + the cause's `toString()` and its frames limited to `n`.
  Stop following causes at `null` or at a throwable already printed. No omission note.
- `jstack(Throwable t, int n)`: when `n` is 0, nothing. Otherwise sends, with `send(String)`
  once, the same text as `jstackStr(t, n)` but with the omission note after each list of frames,
  and without the final line separator.
- A `null` throwable: `jstackStr` returns `null` and `jstack` sends the line `null`.
- `threadState(t)`: `t.getState()`, or `null` for a `null` thread. `holdsLock(o)`:
  `Thread.holdsLock(o)`; `false` for `null`. `isInteruppted()`: whether the current thread is
  interrupted, without clearing the flag.

## Acceptance

`StackServiceImplTest` in `btrace-extensions/btrace-utils`.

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
