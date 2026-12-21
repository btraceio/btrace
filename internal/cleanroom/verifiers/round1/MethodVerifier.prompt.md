Write the Java source file for the class `io.btrace.instr.MethodVerifier` described by the specification below.

# MethodVerifier

Package `io.btrace.instr`. Declared `final class MethodVerifier extends StackTrackingMethodVisitor`
(package-private class).

Checks one method of a probe class while the agent reads the class, and refuses the probe when the
method could change the traced application's state, run unbounded, throw, allocate, or call code
it is not allowed to call. It sits in the chain of visitors in front of the method's
`BTraceMethodNode`, which it receives as the next visitor, and passes every event on to it through
the superclass.

## API other code depends on

- `public MethodVerifier(BTraceMethodNode node, int access, String className, String methodName,
  String desc, ClassLoader ctxClassLoader)`: `access` are the method's access flags,
  `className` the probe class (internal form), `methodName` and `desc` the method's name and
  descriptor. `ctxClassLoader` is not used. The superclass is constructed with `node` as the next
  visitor, `className`, `desc`, and whether `access` has `ACC_STATIC`.
- `static boolean isPrimitiveWrapper(String internalName)`: true exactly for the eight wrapper
  classes `java/lang/Boolean`, `Byte`, `Character`, `Short`, `Integer`, `Long`, `Float`,
  `Double` (all in `java/lang/`).
- `static boolean isUnboxMethod(String name)`: true exactly for `booleanValue`, `byteValue`,
  `charValue`, `shortValue`, `intValue`, `longValue`, `floatValue`, `doubleValue`.

Both static methods are also used by another class of the package.

## Rules

Each rule refuses by calling `Verifier.reportError` with the key given, and with the detail given
when there is one. Every visitor method that checks something passes its event on to the
superclass after the check (a refusal throws, so it never gets there).

### Annotations of the method

For every annotation on the method, call `Verifier.verifyHandlerSignature(annotationDesc,
methodName, desc)`, then pass the annotation on.

### Fields

- Writing any instance field (`PUTFIELD`): `no.assignment`, no detail.
- Writing a static field (`PUTSTATIC`) whose owner is not the probe class: `no.assignment`, no
  detail. Writing the probe class's own static fields is allowed.

### Instructions without operands

- Any of the eight array store instructions (`IASTORE`, `LASTORE`, `FASTORE`, `DASTORE`,
  `AASTORE`, `BASTORE`, `CASTORE`, `SASTORE`): `no.assignment`, no detail.
- `ATHROW`: `no.throw`, no detail.
- `MONITORENTER`, `MONITOREXIT`: `no.synchronized.blocks`, no detail.

### Allocation

- `NEWARRAY`: `no.array.creation`, no detail.
- `ANEWARRAY`: `no.array.creation`, detail: the element type operand.
- `MULTIANEWARRAY`: `no.array.creation`, no detail.
- `NEW` of `java/lang/StringBuilder` is allowed (string concatenation). `NEW` of anything else:
  `no.new.object`, detail: the type operand.

### Control flow

- A jump instruction (`visitJumpInsn`, any opcode) whose target label has already been visited in
  this method is a backward jump: `no.loops`, no detail. Labels are remembered per method as they
  are visited, and forgotten when the method ends. Switch instructions are not checked by this
  rule.
- Any try/catch block: `no.catch`, no detail.
- `RET`: `no.try`, no detail.

### Class constants

When the method loads a constant that is a class (an `LDC` whose value is an ASM `Type`), that
constant is remembered. Every method call instruction that comes after it, whatever its kind and
even when the call itself is allowed, is then refused with `no.class.literals`, detail: the
remembered constant's `toString()`. This check comes after the call checks below.

### Method calls

Calls whose owner is `io/btrace/core/jfr/JfrEvent` are allowed whatever their kind. For the
others, by kind, detail `owner + "." + name + desc` when refused with `no.method.calls`:

- `INVOKEVIRTUAL` is allowed when:
  - the owner is a primitive wrapper and the name an unbox method (inserted by javac for
    auto-unboxing), or
  - the owner is `java/lang/StringBuilder`, or
  - the receiver is an injected service, or
  - the node says the owner is a service type (`isServiceType(owner)`).

  The receiver is the first item of `getMethodParams(desc, false)`. An item is an injected
  service when it is a `ResultItem` whose owner is the probe class and whose name is a field for
  which the node's `isFieldInjected` is true, or when any of its parents, searched recursively, is.
  Otherwise `no.method.calls`.
- `INVOKEINTERFACE` is allowed when the node says the owner is a service type; otherwise
  `no.method.calls`.
- `INVOKESPECIAL` is allowed for `java/lang/Object.<init>` and for any method of
  `java/lang/StringBuilder`; otherwise `no.method.calls`.
- `INVOKESTATIC` is allowed when the owner is `Constants.BTRACE_UTILS`, or starts with
  `Constants.BTRACE_UTILS` followed by `$` (its nested classes), or is `Constants.BTRACE_DSL`, or
  is the probe class, or when the owner is a primitive wrapper and the name is `valueOf` (inserted
  by javac for autoboxing); otherwise `no.method.calls`.

### invokedynamic

Allowed when the bootstrap method's owner is `Constants.BTRACE_BOOTSTRAP` or
`Constants.INDY_DISPATCHER`. Otherwise `no.method.calls`, detail
`name + desc + " [bootstrap: " + bootstrapOwner + "]"`, where `name` and `desc` are those of the
invokedynamic instruction.

### End of the method

At the end of the method, first pass the event on to the superclass, then:

1. When the node is an event handler (`isBTraceHandler()`):
   - a method without `ACC_PUBLIC` whose name is not `<clinit>`: `method.should.be.public`,
     detail `methodName + desc`;
   - a return type other than `void`: `return.type.should.be.void`, detail `methodName + desc`.
2. When the node is sampled (`isSampled()`):
   - if `getOnMethod()` is null: `sampler.invalid.location`, detail `methodName + desc`;
   - otherwise, if its sampler kind is not `Sampled.Sampler.None` and its location's kind is none
     of `ENTRY`, `RETURN`, `ERROR`, `CALL`: `sampler.invalid.location`, detail
     `methodName + desc`.

Then forget the remembered labels.

## Tests that must pass

`btrace-agent`: `VerifierRulesCharacterizationTest`, `MethodVerifierDslTest`,
`HandlerCallVerifierTest`, and the instrumentation tests that load compiled probes
(`InstrumentorTestBase` subclasses, golden bytecode under
`src/test/resources/instrumentorTestData/`).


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
