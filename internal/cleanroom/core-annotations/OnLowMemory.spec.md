# OnLowMemory

## Role

Marks a handler that runs when the usage of a named memory pool of the JVM reaches a threshold.

## Declaration

A public annotation type, runtime retention, target: methods. Members, in this order, neither
with a default:

| Member | Type |
|---|---|
| `pool` | `String` |
| `threshold` | `long` |

## Facts for the documentation

- `pool`: the memory pool's name as the JVM reports it. Which pools exist is up to the collector
  in use (Serial GC has `Tenured Gen`, G1 has `G1 Old Gen`; every collector has `Metaspace`). An
  unknown name, or a pool without threshold support, produces a warning in the agent log and a
  message to the client that lists the pools that can be used.
- `threshold`: the usage, in bytes, at which the handler runs.
- Handler signature: no parameter, or one parameter of type `java.lang.management.MemoryUsage`,
  which receives the pool's usage at the moment the threshold was crossed. Other signatures fail
  verification.
- The handler is called on the script's worker thread; the thread on which the JVM delivers
  memory notifications only hands the call over. An exception from the handler is passed to the
  script's `@OnError` handlers, or reported to the client when the script has none.
- Several handlers may watch one pool. A pool has a single usage threshold in the JVM, so it is set
  to the lowest of the requested values; on a notification, every handler whose own threshold is
  at or below the reported usage is called. A notification comes once per crossing of the set
  threshold, not continuously while usage stays above it.
- The threshold is state of the whole JVM. When the last script watching a pool ends, the pool's
  earlier threshold is restored, unless the application has changed it in the meantime.

## Acceptance

`CoreAnnotationsCharacterizationTest.valuedHandlers` in `btrace-core`.
