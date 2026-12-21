# FinalizeTracker

Helps find `java.io.FileInputStream` objects that are left for the garbage collector to clean up
instead of being closed.

- Every 4 seconds, ask the JVM to run pending finalizers.
- On entry to `FileInputStream.finalize()`: print that the stream is being finalized (with the
  stream), then the stream's fields, then the fields of the value of its private `fd` field, then a separator line.
- On entry to `FileInputStream.close()`: print that the stream is being closed (with the stream),
  the current thread, the stream's fields and the fields of the value of its `fd` field, then the current
  thread's stack, then a separator line.

Comparing the two outputs shows which streams were closed and which were only finalized.

The class comment explains the JDK limits: `FileInputStream.finalize()` exists only on older JDKs
(JDK 8 has it, JDK 21 does not), so on newer JDKs only the `close()` part reports anything; and
from JDK 9 on, reading the private `fd` field fails unless the traced JVM was started with
`--add-opens java.base/java.io=ALL-UNNAMED`.

## Names and output text

- Injected fields: `fields` (`ReflectionService`), `finalizers` (`JvmControlService`).
- Handlers: `runFinalizers()` (the timer), `streamFinalizing(@Self Object stream)`,
  `streamClosing(@Self Object stream)`.
- Lines printed: `finalize() called on <stream>`, `close() called on <stream>`,
  `called from thread <thread>`; each report ends with the separator, a line of 40 `-` characters.
