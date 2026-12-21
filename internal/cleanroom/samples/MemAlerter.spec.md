# MemAlerter

Shows low-memory alerts. When the memory pool `G1 Old Gen` crosses 6,000,000 bytes of usage,
print the pool's usage.

The class comment explains that the old-generation pool is named after the garbage collector in
use: `G1 Old Gen` with G1 (default from JDK 9 on), `PS Old Gen` with Parallel GC (default on
JDK 8), `Tenured Gen` with Serial GC. A wrong name produces a warning from the agent that names
the pools available. The handler could do something else than print, for example dump the heap.

## Names and output text

- Handler: `poolAboveThreshold(MemoryUsage usage)`.
- Line printed: `memory pool above threshold: <usage>`.
