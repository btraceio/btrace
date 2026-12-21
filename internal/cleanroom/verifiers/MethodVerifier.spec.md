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
