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
