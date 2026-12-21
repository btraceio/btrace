Write the Java source file for the class `io.btrace.instr.PersistedProbeVerifier` described by the specification below.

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


## Environment (common to batch 10)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks.
- Package: `io.btrace.instr`. Write no license header and no `@author` tag; the build adds the
  header. Formatting is applied by google-java-format afterwards. Each class gets a short Javadoc
  comment. Write no fully qualified type name; import every type and use its simple name.
  `Opcodes` constants may be imported statically, one by one or with `Opcodes.*`.
- Bytecode library: ASM 9 (`org.objectweb.asm`): `ClassReader`, `ClassVisitor`, `MethodVisitor`,
  `FieldVisitor`, `AnnotationVisitor`, `Label`, `Handle`, `Type`, `Opcodes` (use API level
  `Opcodes.ASM9`). Calling the superclass version of a visitor method passes the event on to the
  next visitor in the chain.
- The class being verified is called the *probe class* below. Its name is given in JVM internal
  form (`a/b/C`).
- Existing types the new code may use. Only the members listed here exist for this task:
  - `io.btrace.core.VerifierException`, an unchecked exception.
  - `class Verifier` (package `io.btrace.instr`):
    - `public static void reportError(String key)` and
      `public static void reportError(String key, String detail)`: always throw a
      `VerifierException` whose message is the user-facing text for `key`, followed by `": "` and
      `detail` when `detail` is not null. Every refusal in this batch goes through one of them, so
      verification stops at the first rule broken.
    - `static void verifyHandlerSignature(String annotationDesc, String methodName,
      String methodDesc)`: checks the parameters of a handler method against the annotation with
      descriptor `annotationDesc`, and calls `reportError` if they do not fit.
  - `class Constants`, `public static final String` fields, values in JVM internal or
    descriptor form:
    `CONSTRUCTOR` = `<init>`, `CLASS_INITIALIZER` = `<clinit>`,
    `OBJECT_INTERNAL` = `java/lang/Object`, `STRING_BUILDER_INTERNAL` = `java/lang/StringBuilder`,
    `THREAD_LOCAL_INTERNAL` = `java/lang/ThreadLocal`,
    `BTRACERTACCESS_INTERNAL` = `io/btrace/core/BTraceRuntimeAccess`,
    `BTRACERTBRIDGE_INTERNAL` = `io/btrace/core/BTraceRuntimeBridge`,
    `BTRACE_UTILS` = `io/btrace/core/BTraceUtils`, `BTRACE_DSL` = `io/btrace/BTrace`,
    `BTRACE_BOOTSTRAP` = `io/btrace/runtime/BTraceBootstrap`,
    `INDY_DISPATCHER` = `io/btrace/runtime/IndyDispatcher`,
    `BTRACE_DESC` = `Lio/btrace/core/annotations/BTrace;`.
  - `class TypeUtils`: `public static String descriptorToSimplified(String desc,
    String owner, String name)`: a readable form of a method, for messages.
  - `public final class CallGraph`: `public CallGraph()`; `public static String methodId(String
    name, String desc)`: an id for a method of one class; `public void addEdge(String fromId,
    String toId)`: records that one method calls another; `public void addStarting(String id)`:
    marks a method as an entry point; `public boolean hasCycle()`: whether some entry point can
    reach a cycle of calls.
  - `final class HandlerCallVerifier`: `static void check(ClassReader reader)`: further checks on
    a whole class; may throw `VerifierException`.
  - `public class BTraceMethodNode`, the node a probe method is recorded in:
    - `public boolean isBTraceHandler()`: whether the method is an event handler of the probe.
    - `public boolean isSampled()`: whether the handler is sampled.
    - `public OnMethod getOnMethod()`: the method-probe description of the handler, or null when
      the handler is not a method probe.
    - `boolean isFieldInjected(String fieldName)`: whether that static field of the probe class
      holds an injected extension service.
    - `boolean isServiceType(String internalName)`: whether the type is an extension service type
      or a type that such services return.
  - `public final class OnMethod`: `public Location getLocation()` and
    `public Sampled.Sampler getSamplerKind()`.
  - `public class Location`: `public Kind getValue()`.
  - `io.btrace.core.annotations.Kind`, an enum; constants used here: `ENTRY`, `RETURN`, `ERROR`,
    `CALL`.
  - `io.btrace.core.annotations.Sampled.Sampler`, an enum with a constant `None`.
  - `class StackTrackingMethodVisitor extends MethodVisitor` (package `io.btrace.instr`): follows
    the operand stack as instructions pass through it. It must see every instruction, so a
    subclass passes each one on by calling the superclass method.
    - Constructor: `StackTrackingMethodVisitor(MethodVisitor next, String className,
      String methodDesc, boolean isStatic)`.
    - `protected List<StackItem> getMethodParams(String desc, boolean isStatic)`: the stack items a
      call with that descriptor is about to consume, in parameter order; when `isStatic` is false
      the receiver comes first.
    - `public abstract static class StackItem`: `public final Set<StackItem> getParents()`, the
      items this value was computed from.
    - `public static class ResultItem extends StackItem`: a value read from a field or returned by
      a method; `public String getOwner()` (internal name of the declaring class) and
      `public String getName()` (field or method name).
