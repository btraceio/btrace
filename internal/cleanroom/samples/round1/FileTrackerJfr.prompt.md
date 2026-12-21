Write the Java source file for the BTrace sample script `FileTrackerJfr` described by the specification below.

# FileTrackerJfr

The same tracing as a file-open tracker (see below), but instead of printing it records a JDK
Flight Recorder event per opened file.

- Declare an event type with name `fileEvent`, a label and description that describe it as a
  BTrace sample file event, categories `btrace` and `samples`, and two `STRING` fields:
  `fileName` and `operation`.
- Constructing `java.io.FileInputStream` from a `java.io.File`: when the constructor returns,
  record an event with the file name and the operation `read`.
- Constructing `java.io.FileOutputStream` from a `File` and a `boolean`: when the constructor
  returns, record an event with the file name and the operation `write`.

Record the file name on constructor entry in a `@TLS` field, and create, fill and commit the event
in a handler at the constructor's return, then clear the field; restrict each return handler to
the matching constructor with `type`. The class comment notes that streams created from a
`FileDescriptor` are not reported, and that the events appear in a flight recording of the
traced JVM.

## Environment (common to batch 5)

You are writing a sample script for BTrace, a dynamic tracing tool for Java. A BTrace script is a
Java source file that BTrace compiles and injects into a running JVM; its annotated methods
(handlers) run when the traced application reaches the points the annotations describe. The
sample is shipped with BTrace for users to read and copy, so it must be clear and well commented.

### Form of the file

- Java 8 source. The class is in the default package (no `package` line), is `public`, has the
  name given in the specification, and is annotated `@io.btrace.core.annotations.BTrace`.
- Write no license header and no `@author` tag. Give the class a Javadoc comment that tells a
  reader what the sample shows and anything they need to run it. Comment the handlers where it
  helps a reader.
- Everything is `static`: fields, handlers and helper methods. Handlers are `public static void`.
- Use 4-space indentation.

### What a script may not do

The script is checked before it is injected. It must not: create threads, declare other classes
(including nested or anonymous ones), use `synchronized`, contain loops (`for`, `while`, `do`),
use `try`/`catch`/`throw`, use `new` (string concatenation with `+` is fine), call methods other
than the BTrace API below and the script's own `private static` methods, or call one handler from
another (put shared code in a `private static` method). Static fields of the script itself may be
read and assigned.

### Annotations (package `io.btrace.core.annotations`)

- `@OnMethod(clazz = ..., method = ..., type = ..., location = @Location(...))` on a handler:
  run it at a point in matching methods.
  - `clazz`: a class name (`"java.lang.Thread"`); a regular expression between slashes
    (`"/java\\.io\\..*/"`); or `"+name"`, meaning the class or interface `name` and all of its
    subtypes.
  - `method`: a method name, `"<init>"` for constructors, or a regular expression between slashes.
  - `type`: optional; selects one overload by its signature, written like
    `"void (java.io.File, boolean)"`.
  - `location`: where in the method; default is method entry.
- `@Location(value = Kind.X, line = ..., clazz = ...)`, with `Kind` from the same package.
  `Kind.ENTRY` (default), `Kind.RETURN` (just before the method returns), `Kind.LINE` (at a source
  line; `line = -1` means every line), `Kind.NEWARRAY` (just before the method creates an array;
  `clazz` names the element type, for example `"char"`).
- Handler parameters:
  - at entry, parameters without an annotation receive the traced method's arguments, in order,
    and the probe is placed only into overloads whose parameter types fit them. A single
    parameter of type `io.btrace.core.types.AnyType[]` instead receives all the arguments of any
    overload;
  - `@Self` the instance the method runs on; `@Return` the return value (at `Kind.RETURN`);
    `@ProbeClassName String` and `@ProbeMethodName String` the traced class and method names;
  - at `Kind.LINE`, an extra `int` parameter receives the line number;
  - at `Kind.NEWARRAY`, two extra parameters, in this order, after the annotated ones: `String`
    (the array's type) and `int` (its number of dimensions).
- `@OnTimer(ms)` on a no-argument handler: run it every `ms` milliseconds.
- `@OnExit` on a handler taking `int`: run once when the script exits through `exit(int)`.
- `@OnLowMemory(pool = "...", threshold = bytes)` on a handler taking
  `java.lang.management.MemoryUsage`: run when the named memory pool's usage crosses the
  threshold.
- `@TLS` on a static field: one value per application thread (use it to pass data from an entry
  handler to the matching return handler on the same thread).
- `@Export` on a static `long` field: also publish the field as a jvmstat performance counter
  named `btrace.<ScriptClassName>.<fieldName>`. Needs the `btrace-jvmstat` extension.
- `@Property` on a static field: also publish the field as an attribute of a JMX MBean for the
  script. Needs the `btrace-jmx` extension.
- `@Injected` on a static field of an extension service type: BTrace fills it in.
- `@Event(name, label, description, category = {...}, fields = {@Event.Field(type =
  Event.FieldType.STRING, name = "...")})` on a static field of type
  `io.btrace.core.jfr.JfrEvent.Factory`: declares a JDK Flight Recorder event type; BTrace fills
  the field with its factory.

A static initializer (`static { ... }`) runs once when the script is loaded, before any handler.

### BTrace API

Static methods of `io.btrace.core.BTraceUtils` and of its nested classes, used as
`BTraceUtils.Threads.jstack()` or via static imports (`import static
io.btrace.core.BTraceUtils.*;` brings the nested classes `Threads`, `Sys`, `Strings`, `Time`,
`Reflective`, `Jfr` into scope, and the top-level methods too).

- Top level: `println(Object)`, `print(Object)`, `str(Object)`, `concat(String, String)`,
  `printArray(Object[])`, `printFields(Object)` (prints an object's fields),
  `field(String className, String fieldName)` returning `java.lang.reflect.Field`,
  `get(Field, Object)` returning the field's value, `runFinalization()`,
  `printProperties()`, `printVmArguments()`, `printEnv()`, `exit(int)`.
- `Threads`: `currentThread()`, `name(Thread)`, `jstack()` (prints the current thread's stack),
  `jstack(Throwable)` (prints that throwable's stack), `jstackAll()` (prints all threads'
  stacks), `deadlocks()` (prints deadlocked threads, with their stacks), `deadlocks(boolean
  stackTraces)`.
- `Sys`: `$(String key)` (the value of a `key=value` argument the user gave the BTrace client after
  the script name, or `null` if there is none), `exit(int)` (ends the script, not the traced
  application).
- `Sys.Memory`: `heapUsage()`, `nonHeapUsage()` (both `MemoryUsage`), `dumpHeap(String fileName)`.
- `Sys.Env`: `property(String)` (a system property of the traced JVM).
- `Sys.VM`: `vmVersion()` (`String`), `vmStartTime()` and `vmUptime()` (`long`, milliseconds).
- `Strings`: `str(Object)`, `strcat(String, String)`, `strcmp(String, String)` (0 when equal).
- `Time`: `millis()` (current time in milliseconds).
- `Reflective`: `name(Class<?>)` (the class's name).
- `Jfr`: `prepareEvent(JfrEvent.Factory)` returning `io.btrace.core.jfr.JfrEvent`,
  `setEventField(JfrEvent, String fieldName, String value)`, `commit(JfrEvent)`.

The extension service `io.btrace.jvmstat.PerfCounters` (from `btrace-jvmstat`) has
`long perfLong(String counterName)`.

### Reply

Reply with the complete source file in one fenced `java` block, then a short list of any choices
you made that the specification left open.
