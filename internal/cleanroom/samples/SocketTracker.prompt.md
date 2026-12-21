Write the Java source file for the BTrace sample script `SocketTracker` described by the specification below.

# SocketTracker

Reports server sockets being created and bound, and connections being accepted, for both
`java.net.ServerSocket` and NIO server socket channels; it also shows sharing code between
handlers through `private static` methods.

- `ServerSocket(int port, int backlog, InetAddress bindAddr)`: record the port and the address on
  entry (per thread, `@TLS`); when that constructor returns, print the port if one was recorded
  and the address if one was recorded, each on a line saying a server socket was created there,
  and reset them. Use `-1` for "no port".
- `ServerSocket.bind(SocketAddress, int)` and `bind(SocketAddress, int)` of
  `sun.nio.ch.ServerSocketChannelImpl`: record the address on entry (`@TLS`); when the method
  returns, a shared helper prints that a server socket was bound to it and clears it.
- Return of `ServerSocket.accept()` (a `java.net.Socket`) and of
  `sun.nio.ch.ServerSocketChannelImpl.accept()` (a `java.nio.channels.SocketChannel`): a shared
  helper prints that a client connection was accepted, with the socket or channel, unless it is
  `null`.
- Return of `sun.nio.ch.ServerSocketChannelImpl.socket()`: print that a server socket was
  created, with the returned `ServerSocket`.

Restrict each return handler of a recorded entry to the same overload with `type`:
`"void (int, int, java.net.InetAddress)"` for the constructor,
`"void (java.net.SocketAddress, int)"` for `ServerSocket.bind`, and
`"java.nio.channels.ServerSocketChannel (java.net.SocketAddress, int)"` for the channel's `bind`.

## Names and output text

- `@TLS` fields: `requestedPort` (`int`, initially `-1`), `requestedAddress` (`InetAddress`),
  `bindTarget` (`SocketAddress`).
- Handlers, in this order:
  - `serverSocketCreating(int portNumber, int queueLength, InetAddress address)` and
    `serverSocketCreated()`;
  - `serverSocketBinding(SocketAddress endpoint, int queueLength)` and `serverSocketBound()`;
  - `channelBinding(SocketAddress endpoint, int queueLength)` and `channelBound()`;
  - `connectionAccepted(@Return Socket client)` and
    `channelConnectionAccepted(@Return SocketChannel client)`;
  - `channelSocketCreated(@Return ServerSocket server)`.
- Helpers: `reportBound()` and `reportAccepted(Object connection)`.
- Lines printed: `server socket created on port <port>`, `server socket created on address
  <address>`, `server socket bound to <endpoint>`, `connection accepted: <connection>`,
  `server socket created for a channel: <server>`.

## Environment (common to batch 5, round 3)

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

### Names and output text

The specification gives the names of the script's fields, handlers, helper methods and handler
parameters, and the exact text of every line the script prints (or of the event it records). Use
those names and texts exactly as given. Anything the specification does not name (a local
variable, for example) you name yourself. Do not take names or texts from any existing version of
the sample.

### BTrace API

Static methods of `io.btrace.BTrace`, used through static imports (`import static
io.btrace.BTrace.*;` or one import per method):

- Output: `print(...)`, `println(...)` (overloads for `String`, `Object` and the primitive
  types; `println()` prints an empty line), `printArray(Object[])` (prints the elements).
- Strings: `str(Object)` (and overloads for the primitive types), `concat(String, String)`.
- Threads and stacks: `currentThread()`, `threadName(Thread)`, `printStack()` (prints the current
  thread's stack).
- Script arguments: `$(String key)` (the value of a `key=value` argument the user gave the BTrace
  client after the script name, or `null` if there is none).
- `exit(int)`: ends the script, not the traced application.

Everything else comes from extension services. Declare a `private static` field of the service
type annotated `@Injected`; BTrace fills it in. Services used by the samples:

| Service | Extension | Methods |
|---|---|---|
| `io.btrace.utils.ClassInfoService` | `btrace-utils` | `String name(Class<?>)` |
| `io.btrace.utils.StackService` | `btrace-utils` | `void jstack(Throwable)` (prints that throwable's stack) |
| `io.btrace.memory.MemoryService` | `btrace-memory` | `MemoryUsage heapUsage()`, `MemoryUsage nonHeapUsage()` |
| `io.btrace.sysprops.SystemPropertiesService` | `btrace-sysprops` | `String property(String key)`, `void printProperties()`, `void printVmArguments()` |
| `io.btrace.jfr.JfrService` | `btrace-jfr` | `JfrEvent prepareEvent(JfrEvent.Factory)`, `void setEventField(JfrEvent, String fieldName, String value)`, `void commit(JfrEvent)` (`JfrEvent` is `io.btrace.core.jfr.JfrEvent`) |
| `io.btrace.reflection.ReflectionService` | `btrace-reflection` (privileged) | `void printFields(Object)` (prints an object's fields, private ones included), `Object get(String fieldName, Object instance)` (the value of a field, private ones included) |
| `io.btrace.jvmcontrol.JvmControlService` | `btrace-jvmcontrol` (privileged) | `void runFinalization()` |
| `io.btrace.env.EnvironmentService` | `btrace-env` (privileged) | `void printEnv()` (prints the environment variables) |
| `io.btrace.jvmstat.PerfCounters` | `btrace-jvmstat` (privileged) | `long perfLong(String counterName)` |

All these extensions ship with BTrace. A privileged one is refused until the permission policy of
the traced JVM allows it; a script that uses one says so in its class comment and gives the
command, for example `btracex policy set --allowExtensions btrace-reflection,btrace-jvmcontrol`.
The others need no setup.

### Reply

Reply with the complete source file in one fenced `java` block, then a short list of any choices
you made that the specification left open.
