Write the Java source file for the class `io.btrace.threads.ThreadDumps` described by the specification below.

# ThreadDumps

Package `io.btrace.threads`. Declaration: `final class ThreadDumps` (package-private), with a
private no-argument constructor and the two static methods below. It formats what the JVM reports
about its threads as text that BTrace sends to the user's console.

## `static String allStacks(int maxFrames, boolean noteOmitted)`

A text dump of the stacks of all live threads, from `Thread.getAllStackTraces()`.

- Threads appear in ascending order of `Thread.getId()`.
- For each thread, in this order:
  1. a line holding the thread's `toString()`;
  2. an empty line;
  3. its frames, top of the stack first, one line per frame: a tab character followed by the
     frame's `StackTraceElement.toString()`;
  4. an empty line.
- When `maxFrames` is greater than 0, at most `maxFrames` frames of each thread are listed (the
  topmost ones). If frames were left out and `noteOmitted` is true, a line follows the listed
  frames: a tab character, the number of frames left out, and ` more frame(s) ...`. When
  `noteOmitted` is false nothing marks the omission.
- When `maxFrames` is 0 or negative, all frames are listed.
- A thread with no frames gets steps 1, 2 and 4 only.
- If there are no threads, the result is the empty string.

## `static String deadlocks(ThreadMXBean bean, boolean withStacks)`

`bean` is a `java.lang.management.ThreadMXBean`. Returns a report of the threads that are
deadlocked, or `null` when there is nothing to report.

- If `bean.isSynchronizerUsageSupported()` is false, return `null`.
- Take the ids from `bean.findDeadlockedThreads()`. If that is `null` or empty, return `null`.
- Get `bean.getThreadInfo(ids, true, true)` and report each non-null `ThreadInfo` in array order.
  If every entry is `null` (the threads ended meanwhile), return `null`.

For each thread, in this order (here `I` stands for four spaces):

1. One header line, made of these parts in order:
   - `Thread "` + `getThreadName()` + `" (id ` + `getThreadId()` + `) ` + `getThreadState()`
   - if `getLockName()` is not null: `, waiting on ` + the lock name
   - if `isSuspended()`: `, suspended`
   - if `isInNative()`: `, in native code`
2. If `getLockOwnerName()` is not null, a line: `I` + `lock held by "` + the owner name +
   `" (id ` + `getLockOwnerId()` + `)`.
3. If `withStacks` is true: for each element `e` of `getStackTrace()`, at index `d` (0 is the
   top), a line `I` + `at ` + `e.toString()`; directly after it, for each `MonitorInfo m` of
   `getLockedMonitors()` whose `getLockedStackDepth()` equals `d`, a line `I` + `  holds ` +
   `m.toString()`.
4. For the ownable synchronizers from `getLockedSynchronizers()`: if there are none, a line
   `I` + `holds no ownable synchronizers`; otherwise a line `I` + `holds ` + their count +
   ` ownable synchronizer(s):`, followed by one line per synchronizer: `I` + `  ` +
   `toString()` of the `LockInfo`.
5. An empty line.

## Names

- Constant: `PAD`, the four spaces written `I` above.
- Private static method `describe(StringBuilder out, ThreadInfo info, boolean withStacks)`,
  which appends the lines for one thread of `deadlocks`. No other private methods.
- In `allStacks`: `byThread` (the map from `Thread.getAllStackTraces()`), `ordered` (the threads
  sorted by id), `out` (the `StringBuilder`), `frames` (one thread's frames), `shown` (how many
  are listed) and `hidden` (how many are left out).
- In `deadlocks`: `stuck` (the ids), `details` (the `ThreadInfo` array), `report` (the
  `StringBuilder`) and `reported` (whether any entry was non-null).
- In `describe`: `frames`, `held` (the locked monitors), `syncs` (the locked synchronizers),
  `depth` (the frame index), `mon` (one monitor) and `sync` (one synchronizer).

## Acceptance

`ThreadDumpsTest` in `btrace-extensions/btrace-threads`.

## Environment (common to batch 7)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks, no
  `StackWalker`.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The class is part of a BTrace extension: a separately packaged library whose services tracing
  scripts call. Every declaration listed in a specification is exact; private members are free;
  add no other non-private members.
- Each class and each listed method gets a short Javadoc comment. In Javadoc, write `<` and `>`
  as `&lt;` and `&gt;`, and do not use `@throws` for exceptions the method does not declare.
- Only the Java standard library and the BTrace types named in the specification are available.
- This code runs inside other people's applications, at points where their methods are being
  traced. It must not throw an exception the specification does not ask for, must not start
  threads, take locks (other than what the JDK calls named here do internally), log, or print.
- "Line" below means text followed by the platform line separator, `System.lineSeparator()`.
  "An empty line" is the line separator alone.

### Names

The specification gives a `## Names` section: the names of the class's constants, fields, nested
types and private methods, and of some local variables. Use those names exactly. Do not add
constants, fields, nested types or private methods it does not name. Any other name (another
local variable, a parameter of a private or overriding method) you choose yourself. Do not take
names from any existing version of the class.
