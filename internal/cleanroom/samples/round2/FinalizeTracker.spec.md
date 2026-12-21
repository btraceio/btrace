# FinalizeTracker

Helps find `java.io.FileInputStream` objects that are left for the garbage collector to clean up
instead of being closed.

- Look up the `fd` field of `java.io.FileInputStream` once, when the script loads.
- Every 4 seconds, ask the JVM to run pending finalizers.
- On entry to `FileInputStream.finalize()`: print that the stream is being finalized (with the
  stream), then the stream's fields, then the fields of its `fd` value, then a separator line.
- On entry to `FileInputStream.close()`: print that the stream is being closed (with the stream),
  the current thread, the stream's fields and the fields of its `fd` value, then the current
  thread's stack, then a separator line.

Comparing the two outputs shows which streams were closed and which were only finalized.

The class comment explains the JDK limits: `FileInputStream.finalize()` exists only on older JDKs
(JDK 8 has it, JDK 21 does not), so on newer JDKs only the `close()` part reports anything; and
from JDK 9 on, reading the private `fd` field fails unless the traced JVM was started with
`--add-opens java.base/java.io=ALL-UNNAMED`.
