# Memory

Prints the traced JVM's memory usage every 4 seconds: a heading and the heap usage, then a heading
and the non-heap usage. The class comment suggests extending it, for example to dump the heap
when usage passes a limit.

## Names and output text

- Injected field: `memory` (`MemoryService`).
- Handler: `reportMemory()`.
- Lines printed: `heap usage:`, then the heap usage; `non-heap usage:`, then the non-heap usage.
