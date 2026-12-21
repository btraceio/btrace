# SpeculativeQueueManager

Package `io.btrace.runtime`. Declared `final class SpeculativeQueueManager` (package-private),
with a package-private constructor taking no arguments.

A tracing script can speculate: it asks for a speculation id, switches the current thread to that
id, and from then on whatever the script reports on that thread is held back in a buffer. Later
the script either commits the id, and the held-back commands go to the client after all, or
discards it, and they are dropped. Each script runtime has one instance; the runtime passes in its
outgoing command queue (`result` below), from which commands go to the client.

## Members

- `interface TestHook` (nested, package-private) with the single method
  `void afterOpenCheck(String operation)`.
- `void clear(CommandQueue result)`
- `int speculation()`
- `void send(Command cmd, CommandQueue result)`
- `void speculate(int id)`
- `void commit(int id, CommandQueue result)`
- `void discard(int id)`
- `void setTestHook(TestHook testHook)`
- `int speculativeQueueCountForTest()`

All methods are package-private.

## State

- A buffer per open speculation id, in a map that many threads may use at once. A buffer is a
  queue that many threads may use at once and holds at most 32768 commands.
- For each thread, the id it currently speculates on, or none.
- The next id to hand out, starting at 0.
- Whether the manager is closed (set by `clear`, never reset).
- The test hook, initially none.

## Behaviour

`speculation()`: returns a new id and creates an empty buffer for it. Ids are 0, 1, 2 and so on,
handed out one at a time (two threads never get the same id). At most 32767 ids are ever handed
out: when the next id would be 32767, return -1 and create nothing.

`speculate(id)`: the current thread now speculates on `id`, replacing whatever id it had.

`send(cmd, result)`: if the current thread speculates on an id, the command is not of type
`Command.EXIT`, and a buffer for that id exists, add the command to that buffer. If the buffer is
full, empty it and put in it the single command `MessageCommand.line("speculative buffer
overflow: " + id)`; the commands sent after that are added after it as usual. In every other
case, hand the command to `result.enqueue(cmd)`. An exit command is therefore never held back.

`commit(id, result)`: the current thread no longer speculates on any id (also when it was
speculating on a different id). Then, if the buffer for `id` exists, hand its commands to
`result.addAll(...)` in the order they were added, and remove the buffer.

`discard(id)`: the current thread no longer speculates on any id. Then remove the buffer for `id`
and drop its commands.

`speculate`, `commit` and `discard` first check that a buffer for `id` exists. If not, they throw
`new RuntimeException("invalid speculative buffer id: " + id)`, exactly that class, and change
nothing. An id that was committed or discarded is no longer valid.

`speculativeQueueCountForTest()`: the number of buffers that currently exist.

`setTestHook(hook)`: sets or (with `null`) removes the test hook.

## Closing and concurrency

The runtime calls `clear(result)` once when it shuts down, while probes may still be calling the
other methods from other threads. After `clear` returns, nothing may be added to `result` or to
any buffer, and no buffer may exist.

- Guard the manager with a `java.util.concurrent.locks.ReentrantReadWriteLock`.
- `clear(result)` holds the write lock while it marks the manager closed, removes every buffer,
  and calls `result.clear()`.
- `speculation`, `send`, `speculate`, `commit` and `discard` each hold the read lock for their
  whole work, so they run alongside each other but never alongside `clear`. Under the read lock
  each first checks whether the manager is closed: if it is, it does nothing at all (no check of
  the id, no exception) and `speculation()` returns -1. If it is open, it calls the test hook, if
  one is set, with its own method name (`"speculation"`, `"send"`, `"speculate"`, `"commit"` or
  `"discard"`), and only then does the work described above.
- `speculativeQueueCountForTest` and `setTestHook` need no lock.

## Names

- Constants: `ID_LIMIT` (32767) and `BUFFER_CAPACITY` (32768).
- Fields: `buffers` (the map from id to buffer), `threadSpeculation` (a `ThreadLocal<Integer>`,
  the current thread's id), `idCounter` (a `java.util.concurrent.atomic.AtomicInteger`, the next
  id), `guard` (the `ReentrantReadWriteLock`), `shutDown` (the closed flag, `volatile`),
  `hookForTest` (the test hook, `volatile`).
- Private methods: `requireBuffer(int id)`, which throws the `RuntimeException` described above
  when there is no buffer for `id`, and `notifyHook(String operation)`, which calls the test hook
  if one is set.

## Tests that must pass

`btrace-runtime`: `SpeculationCharacterizationTest` and `BTraceRuntimeImplBaseTest`.
