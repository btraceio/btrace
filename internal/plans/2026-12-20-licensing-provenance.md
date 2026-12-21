# Licensing provenance report

Generated 2026-12-20 from `4134df03` (branch `btraceutils-split`, rebased on `origin/main`).
Internal working document, not legal advice; it records who wrote the code that is in the tree
now, so that each file can be given a decision. The per-file data is in
[2026-12-20-licensing-provenance.csv](2026-12-20-licensing-provenance.csv).

## Method

- Every tracked `.java`, `.groovy`, `.gradle`, `.kts`, `.c`, `.h`, `.btrc`, `.py`, `.sh`, `.properties`, `.yaml` and `.yml` file outside `internal/`: 1237 files.
- `git blame -w -M -C -C --line-porcelain HEAD`, the rule fixed for this cleanup.
- Counted lines are the Phase 2 ones: non-blank, outside comments, not `import`/`package`. Lines are
  then reported as *non-trivial*, which drops `}`, `@Override`, `try {`, `return null;` and the like,
  because `-C -C` hands such lines to the oldest author that ever wrote the same text.
- Header: the first 3000 bytes mention the GPL (`gpl`), the Apache License (`apache`), another
  copyright (`other`), or nothing (`none`).
- Contributions made only after the relicensing (2026-05-03, 7176e0e5) came in under Apache-2.0
  (section 5 of that license) and are counted apart from earlier ones.
- To rerun from the repository root (about two minutes):
  `python -I internal/plans/2026-12-20-licensing-provenance-census.py . census.json`, then
  `python -I internal/plans/2026-12-20-licensing-provenance-report.py census.json . <out.md> <out.csv>`.

## Summary

Non-trivial lines (files) by origin. *Non-GPL* = files with an Apache header, another header or none.

| Origin | Non-GPL files | GPL files |
|---|---:|---:|
| You, personal and btrace.io addresses | 81,301 (938) | 1,505 (175) |
| A. Sundararajan (Sun Microsystems, now Oracle) | 1,260 (125) | 828 (9) |
| You, oracle.com address (2014) | 1,487 (92) | 121 (37) |
| You, datadoghq.com address (2020–2021) | 2,377 (147) | 1,273 (162) |
| You, unraveldata.com address (2018) | 41 (2) | 0 (0) |
| You, kenai.com / netbeans.org address (2008–2012) | 1,280 (71) | 819 (104) |
| Outside contributors, before the relicensing | 200 (47) | 34 (18) |
| Outside contributors, after the relicensing | 56 (4) | 0 (0) |
| AI agents (Claude, Copilot), merged by you | 235 (30) | 0 (0) |
| Dependency bots (Renovate, Dependabot) | 229 (24) | 0 (0) |

Headers: 809 Apache, 227 GPL, 1 other, 200 none.

Files replaced by clean-room rewrites are in neither column (see section 1).

The non-GPL column is where decisions are needed. Outside contributions to GPL files stay under
GPLv2+CPE, the license they were contributed under. Lines from employer addresses in GPL files
raise the same ownership question as in section 2, with less at stake, since they keep the
license they were released under.

## 1. Sun code left in non-GPL files

125 non-GPL files hold 1,260 non-trivial Sundararajan lines. All are
under the 30% threshold that decided which files went back to GPLv2+CPE, but a file-level share
is not a copyright test: 100 lines of someone else's expression are 100 lines whatever the file
around them. Proposed tiers:

| Tier | Non-trivial Sun lines | Files | Lines | Proposed action |
|---|---|---:|---:|---|
| A | 20 or more | 20 | 937 | Restore the GPLv2+CPE header and list the file, or rewrite the Sun parts clean-room |
| B | 5–19 | 22 | 202 | Rewrite those lines clean-room, or restore the header |
| C | 1–4 | 83 | 121 | Review: mostly signatures, constants and idioms that `-C -C` attributes to the oldest author; rewrite what is not |

A clean-room rewrite here means the replacement is written from a description of the behaviour
(tests, docs, a spec written by someone else), not by editing or looking at the Sun lines.

### Tiers A and B

| File | Sun lines | Share | Tier | Note |
|---|---:|---:|---|---|
| `btrace-core/src/main/java/io/btrace/core/BTraceRuntime.java` | 100 | 11.6% | A | BTraceUtils split |
| `btrace-agent/src/main/java/io/btrace/instr/Instrumentor.java` | 76 | 4.7% | A |  |
| `btrace-client/src/main/java/io/btrace/client/Main.java` | 75 | 16.4% | A |  |
| `btrace-client/src/main/java/io/btrace/client/Client.java` | 74 | 5.6% | A |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/VerifierVisitor.java` | 69 | 9.9% | A |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/Compiler.java` | 59 | 25.5% | A |  |
| `btrace-runtime/src/main/java/io/btrace/runtime/BTraceRuntimeImplBase.java` | 54 | 5.9% | A | BTraceUtils split |
| `btrace-agent/src/main/java/io/btrace/instr/MethodVerifier.java` | 47 | 17.3% | A |  |
| `btrace-agent/src/main/java/io/btrace/instr/ClassFilter.java` | 41 | 18.1% | A |  |
| `btrace-core/src/main/resources/io/btrace/core/messages.properties` | 40 | 24.8% | A |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/Verifier.java` | 39 | 25.2% | A |  |
| `btrace-agent/src/main/java/io/btrace/instr/Assembler.java` | 38 | 7.6% | A |  |
| `btrace-agent/src/main/java/io/btrace/agent/Main.java` | 35 | 2.5% | A |  |
| `btrace-agent/src/main/java/io/btrace/instr/PersistedProbeVerifier.java` | 35 | 14.5% | A |  |
| `btrace-agent/src/main/java/io/btrace/instr/Constants.java` | 32 | 25.8% | A |  |
| `btrace-agent/src/main/java/io/btrace/instr/OnMethod.java` | 29 | 10.7% | A |  |
| `btrace-agent/src/main/java/io/btrace/instr/InstrumentUtils.java` | 26 | 17.2% | A |  |
| `btrace-agent/src/main/java/io/btrace/instr/MethodInstrumentor.java` | 25 | 4.3% | A |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/Postprocessor.java` | 23 | 3.3% | A |  |
| `btrace-core/src/main/java/io/btrace/core/comm/MessageCommand.java` | 20 | 25.3% | A | wire command model (V1 and V2) |
| `btrace-compiler/src/main/java/io/btrace/compiler/CompilerHelper.java` | 18 | 6.7% | B |  |
| `btrace-agent/src/main/java/io/btrace/instr/Verifier.java` | 16 | 11.9% | B |  |
| `btrace-agent/src/main/java/io/btrace/instr/ArrayAllocInstrumentor.java` | 15 | 26.8% | B |  |
| `btrace-core/src/main/java/io/btrace/core/comm/InstrumentCommand.java` | 14 | 24.1% | B | wire command model (V1 and V2) |
| `btrace-agent/src/main/java/io/btrace/agent/RemoteClient.java` | 13 | 2.3% | B |  |
| `btrace-agent/src/main/java/io/btrace/agent/Client.java` | 10 | 1.4% | B |  |
| `btrace-agent/src/main/java/io/btrace/instr/FieldAccessInstrumentor.java` | 10 | 25.6% | B |  |
| `btrace-core/src/main/java/io/btrace/core/comm/v2/BinaryCommand.java` | 10 | 12.8% | B | V2 protocol |
| `btrace-agent/src/main/java/io/btrace/instr/LineNumberInstrumentor.java` | 9 | 7.5% | B |  |
| `btrace-core/src/main/java/io/btrace/core/comm/ErrorCommand.java` | 9 | 13.4% | B | wire command model (V1 and V2) |
| `btrace-agent/src/main/java/io/btrace/instr/InstrumentingMethodVisitor.java` | 8 | 0.5% | B |  |
| `btrace-agent/src/main/java/io/btrace/instr/ErrorReturnInstrumentor.java` | 7 | 18.9% | B |  |
| `btrace-agent/src/main/java/io/btrace/instr/ThrowInstrumentor.java` | 7 | 29.2% | B |  |
| `btrace-compiler/src/main/java/io/btrace/compiler/Printer.java` | 7 | 15.9% | B |  |
| `btrace-core/src/main/java/io/btrace/core/DebugSupport.java` | 7 | 9.5% | B |  |
| `btrace-dist/src/main/resources/samples/Histogram.java` | 7 | 29.2% | B | sample or demo |
| `btrace-agent/src/main/java/io/btrace/agent/FileClient.java` | 6 | 5.8% | B |  |
| `btrace-agent/src/main/java/io/btrace/instr/BTraceMethodNode.java` | 6 | 1.7% | B |  |
| `btrace-agent/src/main/java/io/btrace/instr/BTraceProbePersisted.java` | 6 | 1.0% | B |  |
| `btrace-agent/src/main/java/io/btrace/instr/ClassInfo.java` | 6 | 2.2% | B |  |
| `btrace-agent/src/main/java/io/btrace/instr/StackTrackingMethodVisitor.java` | 6 | 0.5% | B |  |
| `btrace-core/src/main/java/io/btrace/core/comm/v2/BinaryInstrumentCommand.java` | 5 | 10.6% | B | V2 protocol |

### Tier C

- `btrace-agent/src/main/java/io/btrace/instr/BTraceProbeSupport.java`: 4
- `btrace-agent/src/main/java/io/btrace/instr/LastFrameAtOffsetVisitor.java`: 4
- `btrace-agent/src/main/java/io/btrace/instr/ObjectAllocInstrumentor.java`: 4
- `btrace-compiler/src/test/resources/HistoProbe.java`: 4 (test code)
- `btrace-core/src/main/java/io/btrace/core/comm/v2/BinaryDataCommand.java`: 4 (V2 protocol)
- `btrace-core/src/main/java/io/btrace/core/extensions/ExternalType.java`: 4
- `btrace-agent/src/main/java/io/btrace/instr/MethodCallInstrumentor.java`: 3
- `btrace-dist/src/main/resources/samples/Sizeof.java`: 3 (sample or demo)
- `btrace-agent/src/main/java/io/btrace/instr/MethodEntryInstrumentor.java`: 2
- `btrace-agent/src/main/java/io/btrace/instr/Preprocessor.java`: 2
- `btrace-core/src/main/java/io/btrace/core/comm/DisconnectCommand.java`: 2 (wire command model (V1 and V2))
- `btrace-core/src/main/java/io/btrace/core/comm/HeartbeatCommand.java`: 2 (wire command model (V1 and V2))
- `btrace-core/src/main/java/io/btrace/core/comm/ListFailedExtensionsCommand.java`: 2 (wire command model (V1 and V2))
- `btrace-core/src/main/java/io/btrace/core/comm/ListProbesCommand.java`: 2 (wire command model (V1 and V2))
- `btrace-core/src/main/java/io/btrace/core/comm/ReconnectCommand.java`: 2 (wire command model (V1 and V2))
- `btrace-core/src/main/java/io/btrace/core/comm/RetransformClassNotification.java`: 2 (wire command model (V1 and V2))
- `btrace-core/src/main/java/io/btrace/core/comm/RetransformationStartNotification.java`: 2 (wire command model (V1 and V2))
- `btrace-core/src/main/java/io/btrace/core/comm/SetSettingsCommand.java`: 2 (wire command model (V1 and V2))
- `btrace-core/src/main/java/io/btrace/core/comm/StatusCommand.java`: 2 (wire command model (V1 and V2))
- `btrace-core/src/main/java/io/btrace/core/extensions/PermissionSet.java`: 2
- `btrace-dist/src/main/resources/samples/AllMethods.java`: 2 (sample or demo)
- `btrace-dist/src/main/resources/samples/AllMethods1.java`: 2 (sample or demo)
- `btrace-dist/src/main/resources/samples/LogTracer.java`: 2 (sample or demo)
- `integration-tests/src/test/java/resources/Issue888RuntimeHardeningTarget.java`: 2 (test code)
- `benchmarks/agent-benchmark/src/jmh/java/benchmark/BTraceBench.java`: 1 (test code)
- `benchmarks/instrumentation-backends/src/jmh/java/io/btrace/instr/ColdStart.java`: 1 (test code)
- `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/ClassFilterBenchmark.java`: 1 (test code)
- `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/OnMethodTemplateBenchmark.java`: 1 (test code)
- `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/ProbeLoadingBenchmark.java`: 1 (test code)
- `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/ProfilerBenchmark.java`: 1 (test code)
- `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/StatsdBenchmark.java`: 1 (test code)
- `benchmarks/runtime-benchmarks/src/jmh/java/io/btrace/bench/StringOpBenchmark.java`: 1 (test code)
- `btrace-agent/src/main/java/io/btrace/agent/ControlServer.java`: 1
- `btrace-agent/src/main/java/io/btrace/agent/PreparedModeCredentials.java`: 1
- `btrace-agent/src/main/java/io/btrace/instr/BTraceClassWriter.java`: 1
- `btrace-agent/src/main/java/io/btrace/instr/BTraceProbeNode.java`: 1
- `btrace-agent/src/main/java/io/btrace/instr/BTraceTransformer.java`: 1
- `btrace-agent/src/main/java/io/btrace/instr/IndyScanner.java`: 1
- `btrace-agent/src/main/java/io/btrace/instr/LinkerInstrumentor.java`: 1
- `btrace-agent/src/main/java/io/btrace/instr/MethodEntryExitInstrumentor.java`: 1
- `btrace-agent/src/main/java/io/btrace/instr/ProbeDump.java`: 1
- `btrace-agent/src/main/java/io/btrace/instr/ProbePackageMigrator.java`: 1
- `btrace-agent/src/main/java/io/btrace/instr/ProbeUpgradeVisitor_1_2.java`: 1
- `btrace-agent/src/test/java/io/btrace/instr/InstrumentorTestBase.java`: 1 (test code)
- `btrace-agent/src/test/java/resources/Main.java`: 1 (test code)
- `btrace-agent/src/test/java/resources/issues/BTRACE256.java`: 1 (test code)
- `btrace-boot/src/main/java/io/btrace/boot/Loader.java`: 1
- `btrace-boot/src/main/java/io/btrace/boot/MaskedClassLoader.java`: 1
- `btrace-client/src/main/java/io/btrace/client/Doctor.java`: 1
- `btrace-client/src/main/java/io/btrace/client/ProbePrinter.java`: 1
- `btrace-client/src/main/java/io/btrace/extcli/Main.java`: 1
- `btrace-compiler/src/main/java/io/btrace/compiler/CompilerClassWriter.java`: 1
- `btrace-compiler/src/main/java/io/btrace/compiler/MaskedJavaFileManager.java`: 1
- `btrace-core/src/main/java/io/btrace/core/comm/BinaryWireProtocol.java`: 1 (wire command model (V1 and V2))
- `btrace-core/src/main/java/io/btrace/core/comm/JavaSerializationProtocol.java`: 1 (V1 protocol only (deprecated))
- `btrace-core/src/test/java/io/btrace/core/comm/JavaSerializationProtocolLeakTest.java`: 1 (V1 protocol only (deprecated))
- `btrace-core/src/test/java/io/btrace/core/comm/ProtocolNegotiatorTest.java`: 1 (wire command model (V1 and V2))
- `btrace-core/src/test/java/io/btrace/extension/processor/CompileTestHarness.java`: 1 (test code)
- `btrace-dist/src/test/resources/external-type-processor-smoke/extension-src/example/ExternalTypeSmoke.java`: 1 (test code)
- `btrace-qe/src/targets/java/qe/targets/AttachDemoTarget.java`: 1 (test code)
- `btrace-qe/src/targets/java/qe/targets/DeafTarget.java`: 1 (test code)
- `btrace-qe/src/targets/java/qe/targets/ExitAfterReadyTarget.java`: 1 (test code)
- `btrace-qe/src/targets/java/qe/targets/SteadyStateTarget.java`: 1 (test code)
- `btrace-runtime/src/main/java/io/btrace/runtime/BTraceRuntimeAccessImpl.java`: 1
- `btrace-runtime/src/main/java11/io/btrace/runtime/BTraceRuntimeImpl_11.java`: 1
- `btrace-runtime/src/main/java9/io/btrace/runtime/BTraceRuntimeImpl_9.java`: 1
- `demos/01-oneliner/OrderServiceApp.java`: 1 (sample or demo)
- `demos/04-llm-trace/LlmTicketApp.java`: 1 (sample or demo)
- `demos/05-rag-and-inference/RagSearchApp.java`: 1 (sample or demo)
- `demos/06-ai-assistant/checkout-service/CheckoutServiceApp.java`: 1 (sample or demo)
- `demos/07-production-safe-attach/HotLoopApp.java`: 1 (sample or demo)
- `docs/tutorials/demo/DemoApp.java`: 1 (sample or demo)
- `docs/tutorials/demo/LlmDemoApp.java`: 1 (sample or demo)
- `integration-tests/src/test/java/resources/BudgetLoopTarget.java`: 1 (test code)
- `integration-tests/src/test/java/resources/FailingTarget.java`: 1 (test code)
- `integration-tests/src/test/java/resources/IgnoreStopApp.java`: 1 (test code)
- `integration-tests/src/test/java/resources/Main.java`: 1 (test code)
- `integration-tests/src/test/java/resources/MainJdkApi.java`: 1 (test code)
- `integration-tests/src/test/java/resources/MetaspaceTarget.java`: 1 (test code)
- `integration-tests/src/test/java/resources/MultiReturnTarget.java`: 1 (test code)
- `integration-tests/src/test/java/resources/ThreadSpawner.java`: 1 (test code)
- `integration-tests/src/test/java/tests/harness/StallCaptureTest.java`: 1 (test code)
- `integration-tests/src/test/resources/sourcelaunch/HelloSource.java`: 1 (test code)

### Clean-room rewrites

These files were replaced by clean-room rewrites recorded in `internal/cleanroom/`. Blame still
credits some of their lines to Sundararajan or to the earlier authors, because it matches
identical text (class declarations, API signatures the rewrite had to keep, `case` labels and
the like), not origin. They are not counted in the tiers above.

| File | Batch | Lines blame matches to Sun |
|---|---|---:|
| `btrace-agent/src/main/java/io/btrace/instr/ArrayAccessInstrumentor.java` | instr | 18 |
| `btrace-agent/src/main/java/io/btrace/instr/CatchInstrumentor.java` | instr | 7 |
| `btrace-agent/src/main/java/io/btrace/instr/Location.java` | instr | 36 |
| `btrace-agent/src/main/java/io/btrace/instr/MethodReturnInstrumentor.java` | instr | 6 |
| `btrace-agent/src/main/java/io/btrace/instr/SynchronizedInstrumentor.java` | instr | 18 |
| `btrace-agent/src/main/java/io/btrace/instr/TypeCheckInstrumentor.java` | instr | 8 |
| `btrace-agent/src/main/java/io/btrace/instr/TypeUtils.java` | instr | 47 |
| `btrace-compiler/src/main/java/io/btrace/compiler/MemoryJavaFileManager.java` | small | 26 |
| `btrace-core/src/main/java/io/btrace/core/Messages.java` | small | 4 |
| `btrace-core/src/main/java/io/btrace/core/VerifierException.java` | small | 3 |
| `btrace-core/src/main/java/io/btrace/core/annotations/BTrace.java` | core-annotations | 3 |
| `btrace-core/src/main/java/io/btrace/core/annotations/Kind.java` | core-annotations | 17 |
| `btrace-core/src/main/java/io/btrace/core/annotations/Location.java` | core-annotations | 10 |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnError.java` | core-annotations | 2 |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnEvent.java` | core-annotations | 4 |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnExit.java` | core-annotations | 2 |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnLowMemory.java` | core-annotations | 2 |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnMethod.java` | core-annotations | 6 |
| `btrace-core/src/main/java/io/btrace/core/annotations/OnTimer.java` | core-annotations | 3 |
| `btrace-core/src/main/java/io/btrace/core/annotations/TLS.java` | core-annotations | 2 |
| `btrace-core/src/main/java/io/btrace/core/annotations/Where.java` | core-annotations | 3 |
| `btrace-core/src/main/java/io/btrace/core/comm/Command.java` | comm | 18 |
| `btrace-core/src/main/java/io/btrace/core/comm/CommandListener.java` | comm | 1 |
| `btrace-core/src/main/java/io/btrace/core/comm/DataCommand.java` | comm | 4 |
| `btrace-core/src/main/java/io/btrace/core/comm/EventCommand.java` | comm | 11 |
| `btrace-core/src/main/java/io/btrace/core/comm/ExitCommand.java` | comm | 12 |
| `btrace-core/src/main/java/io/btrace/core/comm/GridDataCommand.java` | comm | 23 |
| `btrace-core/src/main/java/io/btrace/core/comm/NumberDataCommand.java` | comm | 13 |
| `btrace-core/src/main/java/io/btrace/core/comm/NumberMapDataCommand.java` | comm | 15 |
| `btrace-core/src/main/java/io/btrace/core/comm/RenameCommand.java` | comm | 12 |
| `btrace-core/src/main/java/io/btrace/core/comm/StringMapDataCommand.java` | comm | 15 |
| `btrace-core/src/main/java/io/btrace/core/comm/WireIO.java` | comm | 16 |
| `btrace-core/src/main/java/io/btrace/core/types/BTraceMap.java` | small | 40 |
| `btrace-dist/src/main/resources/samples/AllLines.java` | samples | 5 |
| `btrace-dist/src/main/resources/samples/ArgArray.java` | samples | 4 |
| `btrace-dist/src/main/resources/samples/Classload.java` | samples | 4 |
| `btrace-dist/src/main/resources/samples/CommandArg.java` | samples | 0 |
| `btrace-dist/src/main/resources/samples/Deadlock.java` | samples | 1 |
| `btrace-dist/src/main/resources/samples/FileTracker.java` | samples | 3 |
| `btrace-dist/src/main/resources/samples/FileTrackerJfr.java` | samples | 1 |
| `btrace-dist/src/main/resources/samples/FinalizeTracker.java` | samples | 0 |
| `btrace-dist/src/main/resources/samples/JInfo.java` | samples | 8 |
| `btrace-dist/src/main/resources/samples/JMap.java` | samples | 3 |
| `btrace-dist/src/main/resources/samples/JStack.java` | samples | 3 |
| `btrace-dist/src/main/resources/samples/MemAlerter.java` | samples | 3 |
| `btrace-dist/src/main/resources/samples/Memory.java` | samples | 4 |
| `btrace-dist/src/main/resources/samples/MultiClass.java` | samples | 3 |
| `btrace-dist/src/main/resources/samples/NewArray.java` | samples | 0 |
| `btrace-dist/src/main/resources/samples/OnThrow.java` | samples | 7 |
| `btrace-dist/src/main/resources/samples/ProbeExit.java` | samples | 3 |
| `btrace-dist/src/main/resources/samples/SocketTracker.java` | samples | 42 |
| `btrace-dist/src/main/resources/samples/SubtypeTracer.java` | samples | 2 |
| `btrace-dist/src/main/resources/samples/SysProp.java` | samples | 5 |
| `btrace-dist/src/main/resources/samples/ThreadCounter.java` | samples | 2 |
| `btrace-dist/src/main/resources/samples/ThreadCounterBean.java` | samples | 4 |
| `btrace-dist/src/main/resources/samples/ThreadStart.java` | samples | 0 |
| `btrace-dist/src/main/resources/samples/Timers.java` | samples | 3 |
| `btrace-dist/src/main/resources/samples/URLTracker.java` | samples | 2 |

## 2. Code committed from employer addresses

Lines you committed from an employer's address. Whether you or the employer owns them depends on
your employment or IP agreement at the time; the address alone does not decide it. If an employer
owns them, the options are a written release from that employer, or a rewrite.

### kenai.com / netbeans.org address (2008–2012): 1,280 non-trivial lines in 71 non-GPL files

Project-hosting account addresses (Kenai, NetBeans), not necessarily an employer's. They are
listed because they cover 2008–2012, when BTrace was hosted by Sun and then Oracle. Whether
these lines are yours depends on whether you wrote them under an employment agreement then.

Largest: `Postprocessor.java` (295), `Instrumentor.java` (184), `MethodInstrumentor.java` (98), `BTraceDeque.java` (81), `CallGraph.java` (79), `TraceOutputWriter.java` (46), `Profiler.java` (43), `MethodInvocationRecorder.java` (42), `MethodInvocationProfiler.java` (40), `OnMethodTest.java` (37), `InstrumentorTestBase.java` (31), `BTraceRuntime.java` (30), `StackTrackingMethodVisitor.java` (25), `VerifierVisitor.java` (21), `Client.java` (18), and 56 more (see the CSV).

### oracle.com address (2014): 1,487 non-trivial lines in 92 non-GPL files

Largest: `StackTrackingMethodVisitor.java` (474), `Assembler.java` (148), `Instrumentor.java` (120), `MethodTracker.java` (80), `RuntimeTest.java` (73), `BTraceMethodNode.java` (72), `MethodInstrumentor.java` (55), `MethodVerifier.java` (28), `StringOpBenchmark.java` (24), `BTraceBench.java` (23), `MethodTrackingContext.java` (22), `VerifierVisitor.java` (20), `BTraceFunctionalTests.java` (20), `StackTrackerTest.java` (19), `InstrumentingMethodVisitor.java` (17), and 77 more (see the CSV).

### datadoghq.com address (2020–2021): 2,377 non-trivial lines in 147 non-GPL files

Largest: `Instrumentor.java` (261), `Preprocessor.java` (168), `RuntimeTest.java` (143), `InstrumentingMethodVisitor.java` (137), `StackTrackingMethodVisitor.java` (116), `MethodInstrumentor.java` (102), `BTraceRuntimeImplBase.java` (72), `Postprocessor.java` (71), `BTraceMethodNode.java` (61), `BTraceRuntime.java` (54), `Profiler.java` (49), `Main.java` (46), `VerifierVisitor.java` (39), `TraceScript.java` (37), `Assembler.java` (37), and 132 more (see the CSV).

### unraveldata.com address (2018): 41 non-trivial lines in 2 non-GPL files

Largest: `ArgsMapTest.java` (34), `ArgsMap.java` (7).

## 3. Outside contributors

BTrace has no CLA or DCO (`CONTRIBUTING.md`, `.github/`). Contributions before the relicensing came in
under GPLv2+CPE (and, in the OpenJDK years, the Oracle Contributor Agreement). Asking for consent
is not practical: an earlier attempt to reach these contributors got no replies and most of the
addresses are defunct. Their lines in non-GPL files are rewritten. Contributors whose every
commit came after the relicensing are covered by Apache-2.0 section 5.

| Contributor | First commit | Non-trivial lines in non-GPL files | Files | Status |
|---|---|---:|---:|---|
| Thomas Mohme | 2015-04-03 | 57 | 24 | rewrite |
| WANYUEZI | 2026-12-14 | 56 | 4 | covered (after relicensing) |
| ElNounch (AlxNu) | 2023-01-15 | 53 | 12 | rewrite |
| A4Vision | 2018-08-26 | 39 | 4 | rewrite |
| Joachim Haagen Skeie | 2010-04-24 | 17 | 4 | rewrite |
| yewton | 2024-08-03 | 17 | 5 | rewrite |
| 陵隅 | 2018-11-09 | 7 | 2 | rewrite |
| ggggght | 2022-10-05 | 7 | 1 | rewrite |
| mfilser | 2015-07-16 | 1 | 1 | rewrite |
| yanfeipeng | 2017-03-10 | 1 | 1 | rewrite |
| Oliver Schrenk | 2015-06-14 | 1 | 1 | rewrite |

Most of Thomas Mohme's and ElNounch's lines are in Gradle build files; check whether they are
more than boilerplate before rewriting them. Files per contributor whose lines are rewritten:

- **Thomas Mohme**: `benchmarks/agent-benchmark/build.gradle` (6), `benchmarks/runtime-benchmarks/build.gradle` (6), `gradle/wrapper/gradle-wrapper.properties` (4), `common.gradle` (3), `btrace-boot/build.gradle` (2), `btrace-dist/build.gradle` (2), `btrace-extensions/btrace-contracts/build.gradle` (2), `btrace-extensions/btrace-ext-test/build.gradle` (2), `btrace-extensions/btrace-gpu-bridge/build.gradle` (2), `btrace-extensions/btrace-jmx/build.gradle` (2), `btrace-extensions/btrace-jvmstat/build.gradle` (2), `btrace-extensions/btrace-llm-trace/build.gradle` (2), `btrace-extensions/btrace-metrics/build.gradle` (2), `btrace-extensions/btrace-otel/build.gradle` (2), `btrace-extensions/btrace-rag-quality/build.gradle` (2), `btrace-extensions/btrace-statsd/build.gradle` (2), `btrace-extensions/btrace-utils/build.gradle` (2), `btrace-extensions/examples/btrace-hadoop/build.gradle` (2), `btrace-extensions/examples/btrace-spark/build.gradle` (2), `btrace-qe/build.gradle` (2), `btrace-runtime/build.gradle` (2), `integration-tests/build.gradle` (2), `benchmarks/agent-benchmark/src/jmh/java/benchmark/BTraceBench.java` (1), `btrace-agent/src/test/java/io/btrace/instr/InstrumentorTestBase.java` (1)
- **ElNounch (AlxNu)**: `settings.gradle` (14), `btrace-agent/build.gradle` (8), `btrace-core/build.gradle` (5), `benchmarks/agent-benchmark/build.gradle` (4), `btrace-client/build.gradle` (4), `btrace-dist/build.gradle` (4), `integration-tests/src/test/java/tests/RuntimeTest.java` (4), `benchmarks/runtime-benchmarks/build.gradle` (3), `common.gradle` (3), `btrace-compiler/build.gradle` (2), `build.gradle` (1), `integration-tests/src/test/java/tests/ProbeBudgetIntegrationTest.java` (1)
- **A4Vision**: `btrace-compiler/src/main/java/io/btrace/compiler/Printer.java` (17), `btrace-compiler/src/main/java/io/btrace/compiler/CompilerHelper.java` (16), `btrace-compiler/src/main/java/io/btrace/compiler/Compiler.java` (5), `btrace-core/src/test/java/io/btrace/extension/processor/CompileTestHarness.java` (1)
- **Joachim Haagen Skeie**: `btrace-agent/src/main/java/io/btrace/agent/TraceOutputWriter.java` (7), `btrace-agent/src/main/java/io/btrace/agent/Main.java` (5), `btrace-core/src/main/java/io/btrace/core/BTraceRuntime.java` (4), `btrace-agent/src/main/java/io/btrace/agent/Client.java` (1)
- **yewton**: `buildSrc/shared.gradle` (7), `integration-tests/src/test/java/resources/Main.java` (4), `btrace-client/build.gradle` (2), `btrace-core/build.gradle` (2), `integration-tests/src/test/java/tests/BTraceFunctionalTests.java` (2)
- **陵隅**: `btrace-client/src/main/java/io/btrace/client/Main.java` (6), `btrace-client/src/main/java/io/btrace/client/Client.java` (1)
- **ggggght**: `btrace-core/src/test/java/io/btrace/core/ReflectiveFieldAccessTest.java` (7)
- **mfilser**: `btrace-agent/src/main/java/io/btrace/agent/Client.java` (1)
- **yanfeipeng**: `btrace-agent/src/main/java/io/btrace/instr/ErrorReturnInstrumentor.java` (1)
- **Oliver Schrenk**: `btrace-client/src/main/java/io/btrace/client/Client.java` (1)

## 4. AI agents and bots

- AI agents: 235 non-trivial lines in 30 non-GPL files,
  authored as Claude or Copilot in commits you merged. They carry no third-party copyright claim
  that consent could resolve; whether such output is copyrightable at all is unsettled, which
  does not stop it being distributed under Apache-2.0.
- Bots: 229 non-trivial lines in 24 files, dependency version bumps. No action.

## 5. What this report cannot see

- **History before the 2008 import.** Blame starts at the first commit; code brought in from the
  earlier Sun repository shows as that commit's author.
- **Code copied from outside the repository** (other projects, Stack Overflow, the JDK) shows as
  the author who committed it. A search for comments such as "copied from" or "adapted from"
  found one: `BTraceRuntime.java` says "The following constants are copied from VM code for
  jvmstat", but the constants it introduced are gone (the comment is stale). No vendored
  third-party packages are in `src/main` (the only non-`io.btrace` packages are test and demo
  fixtures).
- **Files outside the scanned types**: Markdown docs, images, video, test golden data, Windows
  batch files. They were not blamed.
- **`-C -C` attribution is an approximation.** It finds the oldest identical text, so short
  common lines can be credited to Sundararajan when they were written independently, and code
  rewritten in a different style is credited to the person who rewrote it even where it
  follows the Sun original closely. Tier C exists for the first case; the second is a limit of
  any line-based census.
- **Third-party dependencies** shipped in the distribution (ASM, SLF4J and others) need
  their own notices; that is Phase 4, not this census.

## Proposed order of work

0. GPL files in shipped modules: clean-room rewrites, recorded in `internal/cleanroom/`. Batch 1
   (the seven `io.btrace.instr` classes), batch 2 (the eleven core script annotations) and
   batch 3 (the eleven `comm` command classes) and batch 4 (four single classes; `ExitException`
   was unused and deleted) and batch 5 (25 samples; six more deleted) are done. Left in shipped
   code: `BTraceUtils`, which the planned split replaces.
1. Tier A files: decide per file between restoring the GPLv2+CPE header and a clean-room rewrite.
   The files the BTraceUtils split rewrites anyway are the cheap ones; the `comm` command classes
   are shared by V1 and V2, so the V1 removal does not take them away.
2. Outside contributors before the relicensing: rewrite their lines in non-GPL files (consent
   cannot be obtained). Add a DCO (`Signed-off-by`) requirement so new contributions state
   their license.
3. Employer addresses: check the agreements; get releases or rewrite.
4. Tier B, then tier C.
5. Rerun this census.
