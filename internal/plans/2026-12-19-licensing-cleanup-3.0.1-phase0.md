# BTrace 3.0.1 licensing cleanup: Phase 0 report

Branch `licensing-cleanup-3.0.1` from `main` at 5f8a8d45. Report only; no code changed.
Blame method throughout: `git blame -w -M -C -C` on HEAD.

## Baseline (Windows 11, JDK 8/11/24/26 toolchains)

| Check | Result |
|---|---|
| `spotlessJavaCheck` | fails in every module (known CRLF behaviour on this machine) |
| btrace-agent | 1115 tests, 122 skipped, 10 failed (`OnMethodInstrumenterTest`) |
| btrace-qe | 108 tests, 2 failed (`TargetLauncherTest`) |
| btrace-boot / client / compiler / core / runtime / dist | 3 / 112 / 94 / 357 / 47 / 31, all pass |
| extensions (contracts, gpu-bridge, llm-trace, metrics, otel, rag-quality, statsd, hadoop, spark) | all pass |
| dist archives (zip, tgz, sdkman zip, deb, rpm) | built (with `-x spotlessJavaCheck -x spotlessCheck`) |
| `-Pintegration :integration-tests:test` | 137 tests, 8 skipped, 84 failed (list below) |

## Blame table: A. Sundararajan lines per .java file

Counted: non-blank, non-comment, non-import/package lines. "non-trivial" further drops lines such as `}`, `@Override`, `try {`, `return null;`, which `-C -C` attributes to the oldest matching author regardless of origin.

| file | his lines | of which non-trivial | total | % | header at 7176e0e5^ | Phase 1 |
|---|---:|---:|---:|---:|---|---|
| `btrace-core/src/main/java/io/btrace/core/BTraceUtils.java` | 1104 | 668 | 2057 | 54% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/BTraceUtils.java`) |  |
| `btrace-runtime/src/main/java/io/btrace/runtime/DOTWriter.java` | 469 | 334 | 560 | 84% | GPLv2+CPE (was `btrace-runtime/src/main/java/org/openjdk/btrace/runtime/DOTWriter.java`) | **delete** |
| `btrace-runtime/src/main/java/io/btrace/runtime/XMLSerializer.java` | 306 | 208 | 331 | 92% | GPLv2+CPE (was `btrace-runtime/src/main/java/org/openjdk/btrace/runtime/XMLSerializer.java`) | **delete** |
| `btrace-runtime/src/main/java/io/btrace/runtime/BTraceMBean.java` | 207 | 143 | 482 | 43% | GPLv2+CPE (was `btrace-runtime/src/main/java/org/openjdk/btrace/runtime/BTraceMBean.java`) |  |
| `btrace-client/src/main/java/io/btrace/client/Client.java` | 243 | 124 | 1435 | 17% | GPLv2+CPE (was `btrace-client/src/main/java/org/openjdk/btrace/client/Client.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/TypeUtils.java` | 138 | 111 | 238 | 58% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/TypeUtils.java`) |  |
| `btrace-runtime/src/main/java/io/btrace/runtime/BTraceRuntimeImplBase.java` | 171 | 108 | 1137 | 15% | GPLv2+CPE (was `btrace-runtime/src/main/java/org/openjdk/btrace/runtime/BTraceRuntimeImplBase.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/BTraceRuntime.java` | 198 | 107 | 897 | 22% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/BTraceRuntime.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/Instrumentor.java` | 218 | 76 | 1612 | 14% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/Instrumentor.java`) |  |
| `btrace-client/src/main/java/io/btrace/client/Main.java` | 126 | 76 | 463 | 27% | GPLv2+CPE (was `btrace-client/src/main/java/org/openjdk/btrace/client/Main.java`) |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/VerifierVisitor.java` | 167 | 69 | 745 | 22% | GPLv2+CPE (was `btrace-compiler/src/main/java/org/openjdk/btrace/compiler/VerifierVisitor.java`) |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/Compiler.java` | 89 | 59 | 231 | 39% | GPLv2+CPE (was `btrace-compiler/src/main/java/org/openjdk/btrace/compiler/Compiler.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/GridDataCommand.java` | 85 | 58 | 172 | 49% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/GridDataCommand.java`) |  |
| `btrace-dtrace/src/main/java/io/btrace/dtrace/DTrace.java` | 94 | 56 | 108 | 87% | GPLv2+CPE (was `btrace-dtrace/src/main/java/org/openjdk/btrace/dtrace/DTrace.java`) | **delete** |
| `btrace-dist/src/main/resources/samples/SocketTracker.java` | 70 | 48 | 101 | 69% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/MethodVerifier.java` | 88 | 47 | 271 | 32% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/MethodVerifier.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/types/BTraceMap.java` | 64 | 43 | 88 | 73% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/types/BTraceMap.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/ClassFilter.java` | 82 | 41 | 226 | 36% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/ClassFilter.java`) |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/Verifier.java` | 60 | 39 | 155 | 39% | GPLv2+CPE (was `btrace-compiler/src/main/java/org/openjdk/btrace/compiler/Verifier.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/Assembler.java` | 44 | 38 | 502 | 9% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/Assembler.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/Location.java` | 51 | 36 | 80 | 64% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/Location.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/PersistedProbeVerifier.java` | 67 | 35 | 241 | 28% | created after 7176e0e5 |  |
| `btrace-agent/src/main/java/io/btrace/agent/Main.java` | 63 | 35 | 1437 | 4% | GPLv2+CPE (was `btrace-agent/src/main/java/org/openjdk/btrace/agent/Main.java`) |  |
| `btrace-dist/src/main/resources/samples/SocketTracker1.java` | 50 | 33 | 67 | 75% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/OnMethod.java` | 47 | 33 | 281 | 17% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/OnMethod.java`) |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/MemoryJavaFileManager.java` | 52 | 32 | 74 | 70% | GPLv2+CPE (was `btrace-compiler/src/main/java/org/openjdk/btrace/compiler/MemoryJavaFileManager.java`) |  |
| `btrace-agent/src/main/java/io/btrace/agent/PerfReaderImpl.java` | 49 | 32 | 61 | 80% | GPLv2+CPE (was `btrace-agent/src/main/java/org/openjdk/btrace/agent/PerfReaderImpl.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/Constants.java` | 33 | 32 | 124 | 27% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/Constants.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/WireIO.java` | 50 | 31 | 85 | 59% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/WireIO.java`) |  |
| `btrace-dtrace/src/main/java/io/btrace/dtrace/DTraceExtension.java` | 50 | 30 | 124 | 40% | GPLv2+CPE (was `btrace-dtrace/src/main/java/org/openjdk/btrace/dtrace/DTraceExtension.java`) | **delete** |
| `btrace-agent/src/main/java/io/btrace/instr/OnProbe.java` | 39 | 27 | 60 | 65% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/OnProbe.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/InstrumentUtils.java` | 39 | 26 | 151 | 26% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/InstrumentUtils.java`) |  |
| `btrace-runtime/src/main/java11/io/btrace/runtime/BTraceRuntimeImpl_11.java` | 32 | 26 | 284 | 11% | GPLv2+CPE (was `btrace-runtime/src/main/java11/org/openjdk/btrace/runtime/BTraceRuntimeImpl_11.java`) |  |
| `btrace-runtime/src/main/java9/io/btrace/runtime/BTraceRuntimeImpl_9.java` | 32 | 26 | 190 | 17% | GPLv2+CPE (was `btrace-runtime/src/main/java9/org/openjdk/btrace/runtime/BTraceRuntimeImpl_9.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/MethodInstrumentor.java` | 45 | 25 | 588 | 8% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/MethodInstrumentor.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/SynchronizedInstrumentor.java` | 42 | 25 | 59 | 71% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/SynchronizedInstrumentor.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/NumberMapDataCommand.java` | 39 | 25 | 50 | 78% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/NumberMapDataCommand.java`) |  |
| `btrace-runtime/src/main/java/io/btrace/runtime/BTraceRuntimeImpl_8.java` | 30 | 25 | 192 | 16% | GPLv2+CPE (was `btrace-runtime/src/main/java/org/openjdk/btrace/runtime/BTraceRuntimeImpl_8.java`) |  |
| `btrace-dist/src/main/resources/samples/OnThrow.java` | 36 | 24 | 45 | 80% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/ArrayAccessInstrumentor.java` | 32 | 24 | 60 | 53% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/ArrayAccessInstrumentor.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/StringMapDataCommand.java` | 34 | 23 | 47 | 72% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/StringMapDataCommand.java`) |  |
| `btrace-dist/src/main/resources/samples/FileTracker.java` | 34 | 23 | 43 | 79% | GPLv2+CPE |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/Postprocessor.java` | 27 | 23 | 690 | 4% | GPLv2+CPE (was `btrace-compiler/src/main/java/org/openjdk/btrace/compiler/Postprocessor.java`) |  |
| `btrace-dist/src/main/resources/samples/FileTrackerJfr.java` | 30 | 22 | 60 | 50% | GPLv2+CPE |  |
| `btrace-core/src/main/java/io/btrace/core/comm/MessageCommand.java` | 31 | 20 | 79 | 39% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/MessageCommand.java`) |  |
| `btrace-dist/src/main/resources/samples/FinalizeTracker.java` | 25 | 20 | 31 | 81% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/ProbeDescriptor.java` | 27 | 19 | 29 | 93% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/ProbeDescriptor.java`) |  |
| `btrace-dist/src/main/resources/samples/URLTracker.java` | 26 | 18 | 32 | 81% | GPLv2+CPE |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/CompilerHelper.java` | 23 | 18 | 268 | 9% | none (was `btrace-compiler/src/main/java/org/openjdk/btrace/compiler/CompilerHelper.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/Command.java` | 22 | 18 | 58 | 38% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/Command.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/Kind.java` | 18 | 18 | 19 | 95% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/Kind.java`) |  |
| `btrace-dtrace/src/main/java/io/btrace/dtrace/DTraceDataCommand.java` | 24 | 17 | 27 | 89% | GPLv2+CPE (was `btrace-dtrace/src/main/java/org/openjdk/btrace/dtrace/DTraceDataCommand.java`) | **delete** |
| `btrace-agent/src/main/java/io/btrace/instr/Verifier.java` | 38 | 16 | 135 | 28% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/Verifier.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/ArrayAllocInstrumentor.java` | 26 | 15 | 56 | 46% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/ArrayAllocInstrumentor.java`) |  |
| `btrace-dist/src/main/resources/samples/HistogramBean.java` | 22 | 15 | 25 | 88% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/ProbeDescriptorLoader.java` | 32 | 14 | 91 | 35% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/ProbeDescriptorLoader.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/InstrumentCommand.java` | 23 | 14 | 58 | 40% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/InstrumentCommand.java`) |  |
| `btrace-dist/src/main/resources/samples/HistoOnEvent.java` | 21 | 14 | 24 | 88% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/agent/RemoteClient.java` | 39 | 13 | 547 | 7% | GPLv2+CPE (was `btrace-agent/src/main/java/org/openjdk/btrace/agent/RemoteClient.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/NumberDataCommand.java` | 20 | 13 | 31 | 65% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/NumberDataCommand.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/ExitCommand.java` | 18 | 12 | 21 | 86% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/ExitCommand.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/RenameCommand.java` | 18 | 12 | 21 | 86% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/RenameCommand.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/MethodReturnInstrumentor.java` | 19 | 11 | 32 | 59% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/MethodReturnInstrumentor.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/EventCommand.java` | 17 | 11 | 21 | 81% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/EventCommand.java`) |  |
| `btrace-dtrace/src/main/java/io/btrace/dtrace/DTraceDropCommand.java` | 17 | 11 | 21 | 81% | GPLv2+CPE (was `btrace-dtrace/src/main/java/org/openjdk/btrace/dtrace/DTraceDropCommand.java`) | **delete** |
| `btrace-dist/src/main/resources/samples/DTraceRefDemo.java` | 16 | 11 | 21 | 76% | GPLv2+CPE | **delete** |
| `btrace-dtrace/src/main/java/io/btrace/dtrace/DTraceErrorCommand.java` | 16 | 11 | 18 | 89% | GPLv2+CPE (was `btrace-dtrace/src/main/java/org/openjdk/btrace/dtrace/DTraceErrorCommand.java`) | **delete** |
| `btrace-agent/src/main/java/io/btrace/agent/Client.java` | 37 | 10 | 683 | 5% | GPLv2+CPE (was `btrace-agent/src/main/java/org/openjdk/btrace/agent/Client.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/CatchInstrumentor.java` | 17 | 10 | 33 | 52% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/CatchInstrumentor.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/FieldAccessInstrumentor.java` | 17 | 10 | 39 | 44% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/FieldAccessInstrumentor.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/TypeCheckInstrumentor.java` | 17 | 10 | 30 | 57% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/TypeCheckInstrumentor.java`) |  |
| `btrace-dtrace/src/main/java/io/btrace/dtrace/DTraceConsumerCommand.java` | 16 | 10 | 19 | 84% | GPLv2+CPE (was `btrace-dtrace/src/main/java/org/openjdk/btrace/dtrace/DTraceConsumerCommand.java`) | **delete** |
| `btrace-dist/src/main/resources/samples/AllSync.java` | 15 | 10 | 19 | 79% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/JInfo.java` | 12 | 10 | 12 | 100% | GPLv2+CPE |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/Location.java` | 11 | 10 | 11 | 100% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/Location.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/v2/BinaryCommand.java` | 10 | 10 | 78 | 13% | none (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/v2/BinaryCommand.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/LineNumberInstrumentor.java` | 16 | 9 | 120 | 13% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/LineNumberInstrumentor.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/ErrorCommand.java` | 15 | 9 | 67 | 22% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/ErrorCommand.java`) |  |
| `btrace-dist/src/main/resources/samples/WebServiceTracker.java` | 14 | 9 | 22 | 64% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/ProbeExit.java` | 13 | 9 | 16 | 81% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/InstrumentingMethodVisitor.java` | 18 | 8 | 1685 | 1% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/InstrumentingMethodVisitor.java`) |  |
| `btrace-dist/src/main/resources/samples/ThreadCounterBean.java` | 12 | 8 | 16 | 75% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/BTraceProbeNode.java` | 10 | 8 | 438 | 2% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/BTraceProbeNode.java`) |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/Printer.java` | 14 | 7 | 44 | 32% | none (was `btrace-compiler/src/main/java/org/openjdk/btrace/compiler/Printer.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/DebugSupport.java` | 14 | 7 | 74 | 19% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/DebugSupport.java`) |  |
| `btrace-dist/src/main/resources/samples/Histogram.java` | 14 | 7 | 24 | 58% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/ErrorReturnInstrumentor.java` | 12 | 7 | 37 | 32% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/ErrorReturnInstrumentor.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/ThrowInstrumentor.java` | 12 | 7 | 24 | 50% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/ThrowInstrumentor.java`) |  |
| `btrace-dist/src/main/resources/samples/AWTEventTracer.java` | 11 | 7 | 13 | 85% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/NewComponent.java` | 11 | 7 | 15 | 73% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/ThreadCounter.java` | 11 | 7 | 17 | 65% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/DTraceInline.java` | 10 | 7 | 12 | 83% | GPLv2+CPE | **delete** |
| `btrace-agent/src/main/java/io/btrace/instr/BTraceMethodNode.java` | 7 | 7 | 374 | 2% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/BTraceMethodNode.java`) |  |
| `btrace-agent/src/main/java/io/btrace/agent/FileClient.java` | 16 | 6 | 103 | 16% | GPLv2+CPE (was `btrace-agent/src/main/java/org/openjdk/btrace/agent/FileClient.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/ClassInfo.java` | 16 | 6 | 273 | 6% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/ClassInfo.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/BTraceProbePersisted.java` | 15 | 6 | 650 | 2% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/BTraceProbePersisted.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/Messages.java` | 10 | 6 | 15 | 67% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/Messages.java`) |  |
| `btrace-dist/src/main/resources/samples/JMap.java` | 10 | 6 | 14 | 71% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/JStack.java` | 8 | 6 | 8 | 100% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/StackTrackingMethodVisitor.java` | 7 | 6 | 1194 | 1% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/StackTrackingMethodVisitor.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnMethod.java` | 7 | 6 | 10 | 70% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/OnMethod.java`) |  |
| `btrace-runtime/src/main/java/io/btrace/runtime/DotWriterFormatter.java` | 7 | 6 | 14 | 50% | none (was `btrace-runtime/src/main/java/org/openjdk/btrace/runtime/DotWriterFormatter.java`) | **delete** |
| `btrace-core/src/main/java/io/btrace/core/comm/v2/BinaryInstrumentCommand.java` | 11 | 5 | 47 | 23% | none (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/v2/BinaryInstrumentCommand.java`) |  |
| `btrace-dist/src/main/resources/samples/Timers.java` | 9 | 5 | 15 | 60% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/AllLines.java` | 8 | 5 | 10 | 80% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/MemAlerter.java` | 8 | 5 | 10 | 80% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/SubtypeTracer.java` | 8 | 5 | 12 | 67% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/SysProp.java` | 8 | 5 | 11 | 73% | GPLv2+CPE |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnProbe.java` | 6 | 5 | 6 | 100% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/OnProbe.java`) |  |
| `btrace-dist/src/main/resources/samples/NewArray.java` | 6 | 5 | 16 | 38% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/ObjectAllocInstrumentor.java` | 9 | 4 | 52 | 17% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/ObjectAllocInstrumentor.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/BTraceProbeSupport.java` | 8 | 4 | 258 | 3% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/BTraceProbeSupport.java`) |  |
| `btrace-dist/src/main/resources/samples/CommandArg.java` | 8 | 4 | 12 | 67% | GPLv2+CPE |  |
| `btrace-core/src/main/java/io/btrace/core/comm/DataCommand.java` | 7 | 4 | 10 | 70% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/DataCommand.java`) |  |
| `btrace-dist/src/main/resources/samples/ArgArray.java` | 7 | 4 | 12 | 58% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/Classload.java` | 7 | 4 | 13 | 54% | GPLv2+CPE |  |
| `btrace-runtime/src/main/java/io/btrace/runtime/ExitException.java` | 7 | 4 | 9 | 78% | GPLv2+CPE (was `btrace-runtime/src/main/java/org/openjdk/btrace/runtime/ExitException.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/v2/BinaryDataCommand.java` | 6 | 4 | 24 | 25% | none (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/v2/BinaryDataCommand.java`) |  |
| `btrace-dist/src/main/resources/samples/Memory.java` | 6 | 4 | 10 | 60% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/LastFrameAtOffsetVisitor.java` | 5 | 4 | 98 | 5% | created after 7176e0e5 |  |
| `btrace-compiler/src/test/resources/HistoProbe.java` | 5 | 4 | 18 | 28% | none |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/DTrace.java` | 5 | 4 | 5 | 100% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/DTrace.java`) | **delete** |
| `btrace-core/src/main/java/io/btrace/core/annotations/DTraceRef.java` | 5 | 4 | 5 | 100% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/DTraceRef.java`) | **delete** |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnEvent.java` | 5 | 4 | 5 | 100% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/OnEvent.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/extensions/ExternalType.java` | 4 | 4 | 37 | 11% | created after 7176e0e5 |  |
| `btrace-agent/src/main/java/io/btrace/instr/MethodCallInstrumentor.java` | 8 | 3 | 34 | 24% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/MethodCallInstrumentor.java`) |  |
| `btrace-runtime/src/main/java/io/btrace/runtime/NullPerfReaderImpl.java` | 7 | 3 | 17 | 41% | GPLv2+CPE (was `btrace-runtime/src/main/java/org/openjdk/btrace/runtime/NullPerfReaderImpl.java`) |  |
| `btrace-dist/src/main/resources/samples/MultiClass.java` | 6 | 3 | 10 | 60% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/Sizeof.java` | 6 | 3 | 11 | 55% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/ThreadStart.java` | 6 | 3 | 11 | 55% | GPLv2+CPE |  |
| `btrace-core/src/main/java/io/btrace/core/VerifierException.java` | 5 | 3 | 8 | 62% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/VerifierException.java`) |  |
| `btrace-dist/src/main/resources/samples/Deadlock.java` | 5 | 3 | 7 | 71% | GPLv2+CPE |  |
| `btrace-dtrace/src/main/java/io/btrace/dtrace/DTraceStartCommand.java` | 5 | 3 | 5 | 100% | GPLv2+CPE (was `btrace-dtrace/src/main/java/org/openjdk/btrace/dtrace/DTraceStartCommand.java`) | **delete** |
| `btrace-dtrace/src/main/java/io/btrace/dtrace/DTraceStopCommand.java` | 5 | 3 | 5 | 100% | GPLv2+CPE (was `btrace-dtrace/src/main/java/org/openjdk/btrace/dtrace/DTraceStopCommand.java`) | **delete** |
| `btrace-core/src/main/java/io/btrace/core/annotations/BTrace.java` | 4 | 3 | 9 | 44% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/BTrace.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnTimer.java` | 4 | 3 | 6 | 67% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/OnTimer.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/Property.java` | 4 | 3 | 6 | 67% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/Property.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/Where.java` | 4 | 3 | 4 | 100% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/Where.java`) |  |
| `btrace-dist/src/main/resources/samples/Test.java` | 4 | 3 | 4 | 100% | GPLv2+CPE | **delete** |
| `integration-tests/src/test/btrace/ThreadStart.java` | 4 | 3 | 10 | 40% | GPLv2+CPE |  |
| `btrace-agent/src/main/java/io/btrace/instr/Preprocessor.java` | 50 | 2 | 1531 | 3% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/Preprocessor.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/MethodEntryInstrumentor.java` | 6 | 2 | 20 | 30% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/MethodEntryInstrumentor.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/extensions/PermissionSet.java` | 6 | 2 | 114 | 5% | none (was `btrace-core/src/main/java/org/openjdk/btrace/core/extensions/PermissionSet.java`) |  |
| `btrace-dist/src/main/resources/samples/AllMethods.java` | 5 | 2 | 12 | 42% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/AllMethods1.java` | 5 | 2 | 12 | 42% | GPLv2+CPE |  |
| `btrace-dist/src/main/resources/samples/LogTracer.java` | 5 | 2 | 11 | 45% | GPLv2+CPE |  |
| `btrace-core/src/main/java/io/btrace/core/comm/HeartbeatCommand.java` | 4 | 2 | 21 | 19% | created after 7176e0e5 |  |
| `btrace-core/src/main/java/io/btrace/core/comm/StatusCommand.java` | 4 | 2 | 26 | 15% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/StatusCommand.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnLowMemory.java` | 3 | 2 | 6 | 50% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/OnLowMemory.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/DisconnectCommand.java` | 3 | 2 | 29 | 10% | none (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/DisconnectCommand.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/ReconnectCommand.java` | 3 | 2 | 23 | 13% | none (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/ReconnectCommand.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/Export.java` | 2 | 2 | 3 | 67% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/Export.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnError.java` | 2 | 2 | 3 | 67% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/OnError.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnExit.java` | 2 | 2 | 3 | 67% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/OnExit.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/annotations/TLS.java` | 2 | 2 | 3 | 67% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/annotations/TLS.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/ListFailedExtensionsCommand.java` | 2 | 2 | 50 | 4% | none (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/ListFailedExtensionsCommand.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/ListProbesCommand.java` | 2 | 2 | 37 | 5% | none (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/ListProbesCommand.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/RetransformClassNotification.java` | 2 | 2 | 25 | 8% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/RetransformClassNotification.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/RetransformationStartNotification.java` | 2 | 2 | 22 | 9% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/RetransformationStartNotification.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/SetSettingsCommand.java` | 2 | 2 | 36 | 6% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/SetSettingsCommand.java`) |  |
| `integration-tests/src/test/java/resources/Issue888RuntimeHardeningTarget.java` | 2 | 2 | 41 | 5% | created after 7176e0e5 |  |
| `btrace-agent/src/main/java/io/btrace/instr/MethodEntryExitInstrumentor.java` | 4 | 1 | 17 | 24% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/MethodEntryExitInstrumentor.java`) |  |
| `btrace-core/src/test/java/io/btrace/core/comm/ProtocolNegotiatorTest.java` | 3 | 1 | 175 | 2% | none (was `btrace-core/src/test/java/org/openjdk/btrace/core/comm/ProtocolNegotiatorTest.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/ProbePackageMigrator.java` | 2 | 1 | 354 | 1% | created after 7176e0e5 |  |
| `btrace-agent/src/main/java/io/btrace/instr/ProbeUpgradeVisitor_1_2.java` | 2 | 1 | 118 | 2% | none (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/ProbeUpgradeVisitor_1_2.java`) |  |
| `btrace-agent/src/test/btrace/OnTimerTest.java` | 2 | 1 | 14 | 14% | GPLv2+CPE (was `btrace-instr/src/test/btrace/OnTimerTest.java`) |  |
| `btrace-agent/src/test/java/io/btrace/instr/InstrumentorTestBase.java` | 2 | 1 | 311 | 1% | GPLv2+CPE (was `btrace-instr/src/test/java/org/openjdk/btrace/instr/InstrumentorTestBase.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/BinaryWireProtocol.java` | 2 | 1 | 77 | 3% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/BinaryWireProtocol.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/CommandListener.java` | 2 | 1 | 3 | 67% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/CommandListener.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/comm/JavaSerializationProtocol.java` | 2 | 1 | 95 | 2% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/comm/JavaSerializationProtocol.java`) |  |
| `btrace-runtime/src/main/java/io/btrace/runtime/BTraceRuntimeAccessImpl.java` | 2 | 1 | 216 | 1% | GPLv2+CPE (was `btrace-runtime/src/main/java/org/openjdk/btrace/runtime/BTraceRuntimeAccess.java`) |  |
| `btrace-runtime/src/main/java/io/btrace/runtime/PerfReader.java` | 2 | 1 | 5 | 40% | GPLv2+CPE (was `btrace-runtime/src/main/java/org/openjdk/btrace/runtime/PerfReader.java`) |  |
| `integration-tests/src/test/btrace/OnTimerArgTest.java` | 2 | 1 | 14 | 14% | GPLv2+CPE |  |
| `integration-tests/src/test/btrace/OnTimerTest.java` | 2 | 1 | 14 | 14% | GPLv2+CPE |  |
| `benchmarks/agent-benchmark/src/jmh/java/benchmark/BTraceBench.java` | 1 | 1 | 205 | 0% | GPLv2+CPE |  |
| `benchmarks/instrumentation-backends/src/jmh/java/io/btrace/instr/ColdStart.java` | 1 | 1 | 170 | 1% | created after 7176e0e5 |  |
| `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/ClassFilterBenchmark.java` | 1 | 1 | 56 | 2% | GPLv2+CPE (was `benchmarks/runtime-benchmarks/src/jmh/java/org/openjdk/btrace/bench/ClassFilterBenchmark.java`) |  |
| `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/OnMethodTemplateBenchmark.java` | 1 | 1 | 37 | 3% | GPLv2+CPE (was `benchmarks/runtime-benchmarks/src/jmh/java/org/openjdk/btrace/bench/OnMethodTemplateBenchmark.java`) |  |
| `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/ProbeLoadingBenchmark.java` | 1 | 1 | 38 | 3% | GPLv2+CPE (was `benchmarks/runtime-benchmarks/src/jmh/java/org/openjdk/btrace/bench/ProbeLoadingBenchmark.java`) |  |
| `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/ProfilerBenchmark.java` | 1 | 1 | 80 | 1% | GPLv2+CPE (was `benchmarks/runtime-benchmarks/src/jmh/java/org/openjdk/btrace/bench/ProfilerBenchmark.java`) |  |
| `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/StatsdBenchmark.java` | 1 | 1 | 32 | 3% | GPLv2+CPE (was `benchmarks/runtime-benchmarks/src/jmh/java/org/openjdk/btrace/bench/StatsdBenchmark.java`) |  |
| `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/StringOpBenchmark.java` | 1 | 1 | 44 | 2% | GPLv2+CPE (was `benchmarks/runtime-benchmarks/src/jmh/java/org/openjdk/btrace/bench/StringOpBenchmark.java`) |  |
| `btrace-agent/src/main/java/io/btrace/agent/ControlServer.java` | 1 | 1 | 141 | 1% | created after 7176e0e5 |  |
| `btrace-agent/src/main/java/io/btrace/agent/PreparedModeCredentials.java` | 1 | 1 | 195 | 1% | created after 7176e0e5 |  |
| `btrace-agent/src/main/java/io/btrace/instr/BTraceClassWriter.java` | 1 | 1 | 52 | 2% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/BTraceClassWriter.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/BTraceTransformer.java` | 1 | 1 | 291 | 0% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/BTraceTransformer.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/IndyScanner.java` | 1 | 1 | 39 | 3% | created after 7176e0e5 |  |
| `btrace-agent/src/main/java/io/btrace/instr/LinkerInstrumentor.java` | 1 | 1 | 115 | 1% | none (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/LinkerInstrumentor.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/ProbeDump.java` | 1 | 1 | 13 | 8% | none (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/ProbeDump.java`) |  |
| `btrace-agent/src/test/java/resources/Main.java` | 1 | 1 | 31 | 3% | GPLv2+CPE (was `btrace-instr/src/test/java/resources/Main.java`) |  |
| `btrace-agent/src/test/java/resources/issues/BTRACE256.java` | 1 | 1 | 25 | 4% | none (was `btrace-instr/src/test/java/resources/issues/BTRACE256.java`) |  |
| `btrace-boot/src/main/java/io/btrace/boot/Loader.java` | 1 | 1 | 137 | 1% | created after 7176e0e5 |  |
| `btrace-boot/src/main/java/io/btrace/boot/MaskedClassLoader.java` | 1 | 1 | 146 | 1% | created after 7176e0e5 |  |
| `btrace-client/src/main/java/io/btrace/client/Doctor.java` | 1 | 1 | 559 | 0% | created after 7176e0e5 |  |
| `btrace-client/src/main/java/io/btrace/client/ProbePrinter.java` | 1 | 1 | 35 | 3% | none (was `btrace-client/src/main/java/org/openjdk/btrace/client/ProbePrinter.java`) |  |
| `btrace-client/src/main/java/io/btrace/extcli/Main.java` | 1 | 1 | 143 | 1% | none (was `btrace-ext-cli/src/main/java/org/openjdk/btrace/extcli/Main.java`) |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/CompilerClassWriter.java` | 1 | 1 | 49 | 2% | GPLv2+CPE (was `btrace-compiler/src/main/java/org/openjdk/btrace/compiler/CompilerClassWriter.java`) |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/MaskedJavaFileManager.java` | 1 | 1 | 91 | 1% | created after 7176e0e5 |  |
| `btrace-core/src/test/java/io/btrace/core/comm/JavaSerializationProtocolLeakTest.java` | 1 | 1 | 29 | 3% | none (was `btrace-core/src/test/java/org/openjdk/btrace/core/comm/JavaSerializationProtocolLeakTest.java`) |  |
| `btrace-core/src/test/java/io/btrace/extension/processor/CompileTestHarness.java` | 1 | 1 | 173 | 1% | created after 7176e0e5 |  |
| `btrace-dist/src/test/resources/external-type-processor-smoke/extension-src/example/ExternalTypeSmoke.java` | 1 | 1 | 47 | 2% | created after 7176e0e5 |  |
| `btrace-qe/src/targets/java/qe/targets/AttachDemoTarget.java` | 1 | 1 | 39 | 3% | created after 7176e0e5 |  |
| `btrace-qe/src/targets/java/qe/targets/DeafTarget.java` | 1 | 1 | 12 | 8% | GPLv2+CPE (was `btrace-instr/src/test/java/resources/AbstractClass.java`) |  |
| `btrace-qe/src/targets/java/qe/targets/ExitAfterReadyTarget.java` | 1 | 1 | 11 | 9% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/Level.java`) |  |
| `btrace-qe/src/targets/java/qe/targets/SteadyStateTarget.java` | 1 | 1 | 42 | 2% | created after 7176e0e5 |  |
| `demos/01-oneliner/OrderServiceApp.java` | 1 | 1 | 65 | 2% | created after 7176e0e5 |  |
| `demos/04-llm-trace/LlmTicketApp.java` | 1 | 1 | 58 | 2% | created after 7176e0e5 |  |
| `demos/05-rag-and-inference/RagSearchApp.java` | 1 | 1 | 79 | 1% | created after 7176e0e5 |  |
| `demos/06-ai-assistant/checkout-service/CheckoutServiceApp.java` | 1 | 1 | 109 | 1% | created after 7176e0e5 |  |
| `demos/07-production-safe-attach/HotLoopApp.java` | 1 | 1 | 32 | 3% | created after 7176e0e5 |  |
| `docs/tutorials/demo/DemoApp.java` | 1 | 1 | 65 | 2% | created after 7176e0e5 |  |
| `docs/tutorials/demo/LlmDemoApp.java` | 1 | 1 | 58 | 2% | created after 7176e0e5 |  |
| `integration-tests/src/test/java/resources/BudgetLoopTarget.java` | 1 | 1 | 45 | 2% | created after 7176e0e5 |  |
| `integration-tests/src/test/java/resources/FailingTarget.java` | 1 | 1 | 27 | 4% | none (was `integration-tests/src/test/java/resources/ThreadSpawner.java`) |  |
| `integration-tests/src/test/java/resources/IgnoreStopApp.java` | 1 | 1 | 16 | 6% | created after 7176e0e5 |  |
| `integration-tests/src/test/java/resources/Main.java` | 1 | 1 | 50 | 2% | GPLv2+CPE |  |
| `integration-tests/src/test/java/resources/MainJdkApi.java` | 1 | 1 | 40 | 2% | created after 7176e0e5 |  |
| `integration-tests/src/test/java/resources/MetaspaceTarget.java` | 1 | 1 | 22 | 5% | none (was `integration-tests/src/test/java/resources/ThreadSpawner.java`) |  |
| `integration-tests/src/test/java/resources/MultiReturnTarget.java` | 1 | 1 | 28 | 4% | none (was `integration-tests/src/test/java/resources/ThreadSpawner.java`) |  |
| `integration-tests/src/test/java/resources/ThreadSpawner.java` | 1 | 1 | 28 | 4% | none |  |
| `integration-tests/src/test/java/tests/harness/StallCaptureTest.java` | 1 | 1 | 172 | 1% | created after 7176e0e5 |  |
| `integration-tests/src/test/resources/sourcelaunch/HelloSource.java` | 1 | 1 | 6 | 17% | none (was `btrace-runtime/src/test/java/test/shim/ShimService.java`) |  |
| `btrace-agent/src/main/java/io/btrace/agent/ClientContext.java` | 4 | 0 | 30 | 13% | GPLv2+CPE (was `btrace-agent/src/main/java/org/openjdk/btrace/agent/ClientContext.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/BTraceProbeFactory.java` | 4 | 0 | 102 | 4% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/BTraceProbeFactory.java`) |  |
| `btrace-agent/src/test/btrace/issues/BTRACE69.java` | 3 | 0 | 14 | 21% | GPLv2+CPE (was `btrace-instr/src/test/btrace/issues/BTRACE69.java`) |  |
| `integration-tests/src/test/btrace/ExtensionLifecycleMultipleTest.java` | 3 | 0 | 16 | 19% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/aggregation/Count.java`) |  |
| `btrace-dist/src/main/resources/samples/AllMethodsSampled.java` | 2 | 0 | 13 | 15% | GPLv2+CPE |  |
| `integration-tests/src/test/btrace/ExtensionLifecycleErrorTest.java` | 2 | 0 | 14 | 14% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/aggregation/Minimum.java`) |  |
| `integration-tests/src/test/btrace/ExtensionLifecycleFullTest.java` | 2 | 0 | 13 | 15% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/aggregation/Average.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/random/SharedRandomIntProvider.java` | 1 | 0 | 7 | 14% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/random/SharedRandomIntProvider.java`) |  |
| `btrace-agent/src/main/java/io/btrace/instr/random/ThreadLocalRandomIntProvider.java` | 1 | 0 | 6 | 17% | GPLv2+CPE (was `btrace-instr/src/main/java/org/openjdk/btrace/instr/random/ThreadLocalRandomIntProvider.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/BTraceRuntimeBridge.java` | 1 | 0 | 15 | 7% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/aggregation/Sum.java`) |  |
| `btrace-core/src/main/java/io/btrace/core/types/AnyType.java` | 1 | 0 | 9 | 11% | GPLv2+CPE (was `btrace-core/src/main/java/org/openjdk/btrace/core/types/AnyType.java`) |  |
| `btrace-core/src/main/java/io/btrace/extension/processor/ExternalTypeProcessor.java` | 1 | 0 | 583 | 0% | created after 7176e0e5 |  |

## Baseline integration-test failures

```
BTraceFunctionalTests.Flat DSL ops work without BTraceUtils import
BTraceFunctionalTests.Test HDR Histogram Metrics Integration
BTraceFunctionalTests.locateTracePrefersCurrentBuildOutput()
BTraceFunctionalTests.testDynamicAttachWithShippedProtocolDefaults()
BTraceFunctionalTests.testDynamicAttachWithV1ClientAgainstV2Agent()
BTraceFunctionalTests.testErrorHandlerWithBareThrowable()
BTraceFunctionalTests.testExtensionLifecycleClose()
BTraceFunctionalTests.testJfr()
BTraceFunctionalTests.testLegacyPackedProbe()
BTraceFunctionalTests.testOnExit()
BTraceFunctionalTests.testOnLowMemory()
BTraceFunctionalTests.testOnLowMemoryHandlerExceptionIsReported()
BTraceFunctionalTests.testOnLowMemoryRunsEveryHandlerOfAPool()
BTraceFunctionalTests.testOnLowMemoryUnknownPoolIsReported()
BTraceFunctionalTests.testOnMethod()
BTraceFunctionalTests.testOnMethodLevel()
BTraceFunctionalTests.testOnMethodLevelSuppressesHandlerAboveLevel()
BTraceFunctionalTests.testOnMethodReturn()
BTraceFunctionalTests.testOnMethodSubclass()
BTraceFunctionalTests.testOnMethodTrackRetransform()
BTraceFunctionalTests.testOnMethodUnattended()
BTraceFunctionalTests.testOnTimer()
BTraceFunctionalTests.testOnTimerArg()
BTraceFunctionalTests.testOnelinerClassWildcard()
BTraceFunctionalTests.testOnelinerCompilationError()
BTraceFunctionalTests.testOnelinerMethodEntry()
BTraceFunctionalTests.testOnelinerMethodWildcard()
BTraceFunctionalTests.testOnelinerRuntime()
BTraceFunctionalTests.testOnelinerStack()
BTraceFunctionalTests.testOnelinerVoidReturnOutput()
BTraceFunctionalTests.testOnelinerWithArguments()
BTraceFunctionalTests.testOnelinerWithRegexClassMatch()
BTraceFunctionalTests.testOnelinerWithReturn()
BTraceFunctionalTests.testPerfCounter()
BTraceFunctionalTests.testPrintLeavesLineOpen()
BTraceFunctionalTests.testProbeArgs()
BTraceFunctionalTests.testReflection()
BTraceFunctionalTests.testRequiredServiceBlockedByPolicyRefusesProbe()
BTraceFunctionalTests.testReturnDurationWithEarlyReturn()
BTraceFunctionalTests.testStopDetachedProbe()
BTraceFunctionalTests.testThreadStart: dynamic=false
BTraceFunctionalTests.testThreadStart: dynamic=true
BTraceFunctionalTests.testTraceAll()
ClassFileApiTests.ClassFile API: ENTRY probe on Math.abs
ClassFileApiTests.ClassFile API: RETURN probe with @Duration on Math.max
ClassFileApiTests.ClassFile API: RETURN probe with @Return on Math.abs
EmbeddedExtensionIntegrationTest.embeddedExtensionLinksWithoutADistribution()
ExtensionLifecycleIntegrationTest.testExtensionCloseCalledOnError()
ExtensionLifecycleIntegrationTest.testExtensionMethodCalled()
ExtensionLifecycleIntegrationTest.testMultipleExtensionsAllClosed()
ExternalTypeAdapterIntegrationTest.testExternalTypeAdapterExplicitLoader()
ExternalTypeAdapterIntegrationTest.testExternalTypeAdapterTagAndValue()
ExternalTypeAdapterIntegrationTest.testInjectedServiceInstanceSharedAcrossHandlers()
Issue884PublishedFatAgentE2ETest.publishedMarkersBuildFatAgentThatServesRealDynamicAttach()
Issue888RuntimeHardeningIntegrationTest.isolatesThrowingHandlersAndCompletesTerminalMBeanCleanup()
Issue888RuntimeHardeningIntegrationTest.targetShutdownDeliversSuccessfulExitToCli()
ManifestLibsTests.Dynamic attach with manifest-libs enabled
ManifestLibsTests.Launch-time agent with manifest-libs enabled
OTelExtensionIntegrationTest.exportsSpansAndDeltaCountersToCollector()
PreparedModeAuthenticationFunctionalTest.Prepared agent rejects an incorrect token and accepts a later valid client
PreparedModeAuthenticationFunctionalTest.Prepared client fails closed when the discovered token file disappears
PreparedModeAuthenticationFunctionalTest.client v1, server v1, auto=false, supplied token=true
PreparedModeAuthenticationFunctionalTest.client v2, server v1, auto=true, supplied token=true
PreparedModeAuthenticationFunctionalTest.client v2, server v2, auto=false, supplied token=false
PreparedModeAuthenticationFunctionalTest.client v2, server v2, auto=false, supplied token=true
ProbeBudgetIntegrationTest.agentArgumentTightensOperatorCeiling()
ProbeBudgetIntegrationTest.attachTimeBudgetArgumentIsIgnored()
ProbeBudgetIntegrationTest.attachTimeStartupScriptsAreBudgetedAndVerified()
ProbeBudgetIntegrationTest.detachedProbeIsRemovedByTtl()
ProbeBudgetIntegrationTest.dollarArgumentCannotOverwriteOperatorProperty()
ProbeBudgetIntegrationTest.failedFirstAttachDoesNotBlockARetry()
ProbeBudgetIntegrationTest.hotProbeIsRemovedWithReasonAndExitCode()
ProbeBudgetIntegrationTest.invalidOperatorBudgetStopsAttachTimeProbes()
ProbeBudgetIntegrationTest.launchArgumentCannotRaiseOperatorCeiling()
ProbeBudgetIntegrationTest.noLimitsBehavesAsBefore()
ProbeBudgetIntegrationTest.quietProbeSurvivesNextToHotProbe()
ProbeBudgetIntegrationTest.secondAgentLoadCannotRevokeLaunchTimeTrustedGrant()
ProbeBudgetIntegrationTest.secondAgentLoadIsRefusedAndTheBudgetStillHolds()
ProbeBudgetIntegrationTest.serverStartedOnAttachIsBoundByTheLaunchBudget()
ProbeBudgetIntegrationTest.serverStartedOnAttachRequiresTheLaunchTimeToken()
ProbeBudgetIntegrationTest.stockClientAttachesToAgentLaunchedWithoutServer()
ProbeBudgetIntegrationTest.trustedDeployIsRefusedUnderBudget()
ProbeBudgetIntegrationTest.trustedDeployIsRefusedUnderBudgetWithDynamicAttach()
ProbeBudgetIntegrationTest.trustedDeployWorksWithoutBudget()
```
