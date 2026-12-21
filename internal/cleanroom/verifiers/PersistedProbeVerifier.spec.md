# PersistedProbeVerifier

Package `io.btrace.instr`. Declared `final class PersistedProbeVerifier` (package-private), not
instantiable (a private constructor).

Checks the bytecode of a probe class loaded from a probe pack. A pack can come
from any client that reaches the agent, so it carries no assurance that it was checked when it
was compiled; this class applies the safety rules to the bytecode itself. Trusted-mode agents
skip it.

## API other code depends on

`static void verify(byte[] classData, Predicate<String> isServiceType) throws VerifierException`:
`classData` is the probe class file; `isServiceType` tells, for a type in internal form, whether
probes may use it as an extension service. Returns normally when the probe passes; otherwise throws, through
`Verifier.reportError`, at the first rule broken.

## How it reads the class

Read the class once with ASM, skipping debug information and stack map frames
(`ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES`), checking the rules below as the events
arrive. After that pass has completed without a refusal, call `HandlerCallVerifier.check` with the
same `ClassReader`.

For the instruction rules below, primitive wrappers and unbox methods are as decided by
`MethodVerifier.isPrimitiveWrapper(String)` and `MethodVerifier.isUnboxMethod(String)`.

## Class rules, in the order the class header is checked

1. The class is an interface or an enum: `btrace.program.should.be.class`, no detail.
2. The class is not public: `class.should.be.public`, detail: the class name.
3. The superclass is not `java/lang/Object`: `object.superclass.required`, detail: the
   superclass name.
4. The class implements any interface: `no.interface.implementation`, no detail.

Then, as the rest of the class is read:

- An inner-class entry whose outer class is the probe class: `no.nested.class`, no detail.
- An enclosing-method (outer class) entry: `no.outer.class`, no detail.
- The class annotation `Constants.BTRACE_DESC` with an element named `unsafe` or `trusted` whose
  value is `Boolean.TRUE`: `agent.unsafe.not.allowed`, no detail. Other annotations and elements
  are not checked.
- A field without `ACC_STATIC`: `agent.no.instance.variables`, detail: the field name.

## Method rules

For each method, the detail `TypeUtils.descriptorToSimplified(desc, className, methodName)` is
called the *readable name* below.

1. A method with `ACC_SYNCHRONIZED`: `no.synchronized.methods`, detail: the readable name.
2. A method without `ACC_STATIC`, other than constructors (`<init>`): `no.instance.method`,
   detail: the readable name.
3. The class initializer (`<clinit>`) is not checked further.

Every other method's body is checked as follows.

- Annotations: an annotation whose descriptor starts with `Lio/btrace/core/annotations/` makes
  the method an event handler. For every annotation call
  `Verifier.verifyHandlerSignature(annotationDesc, methodName, desc)`.
- Writing any instance field (`PUTFIELD`), or a static field (`PUTSTATIC`) whose owner is not
  the probe class: `no.assignment`, no detail.
- Any of the eight array store instructions: `no.assignment`, no detail. `ATHROW`: `no.throw`,
  no detail. `MONITORENTER`, `MONITOREXIT`: `no.synchronized.blocks`, no detail.
- `NEWARRAY` and `MULTIANEWARRAY`: `no.array.creation`, no detail. `ANEWARRAY`:
  `no.array.creation`, detail: the element type.
- `NEW` is allowed for `java/lang/StringBuilder` and for service types; otherwise
  `no.new.object`, detail: the type.
- A jump instruction whose target label has already been visited in this method:
  `no.loops`, no detail.
- `RET`: `no.try`, no detail.
- Method calls; detail `owner + "." + name + desc` when refused with `no.method.calls`:
  - `INVOKEVIRTUAL` is allowed when the owner is a primitive wrapper and the name an unbox
    method, or the owner is `Constants.STRING_BUILDER_INTERNAL`,
    `Constants.THREAD_LOCAL_INTERNAL`, `Constants.BTRACERTACCESS_INTERNAL` or
    `Constants.BTRACERTBRIDGE_INTERNAL`, or the owner is a service type.
  - `INVOKEINTERFACE` is allowed when the owner is `Constants.BTRACERTBRIDGE_INTERNAL` or a
    service type.
  - `INVOKESPECIAL` is allowed for `java/lang/Object.<init>`, for any method of
    `Constants.STRING_BUILDER_INTERNAL` or `Constants.THREAD_LOCAL_INTERNAL`, and when the owner
    is a service type.
  - `INVOKESTATIC` is allowed when the owner starts with `io/btrace/`, or is the probe class, or
    when the owner is a primitive wrapper and the name is `valueOf`.
- Try/catch blocks, class constants and invokedynamic instructions are not checked here.

## Calls between the probe's own methods

Keep one `CallGraph` for the class. Each method's id is `CallGraph.methodId(name, desc)`.

- Every `INVOKESTATIC` whose owner is the probe class adds an edge from the calling method's id to
  `CallGraph.methodId(calledName, calledDesc)`. The edge is added before the call is checked.
- At the end of a method that is an event handler, mark its id as a starting point.
- At the end of the class, if the graph has a cycle reachable from a starting point:
  `execution.loop.danger`, no detail.

## Tests that must pass

`btrace-agent`: `VerifierRulesCharacterizationTest`, `PersistedProbeVerifierTest`,
`MethodVerifierDslTest`, `HandlerCallVerifierTest`, and the probe-pack tests
(`BTraceProbePersisted` round trips).
