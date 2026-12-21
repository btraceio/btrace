Write the Java source file for the class `io.btrace.core.comm.MessageCommand` described by the specification below.

# MessageCommand

Package `io.btrace.core.comm`. Declared `public class MessageCommand extends DataCommand` (not
final: other code may extend it).

The command that carries text a tracing script printed, from the agent to the client, which
prints it. The text is printed exactly as sent: it holds its own line breaks, so a script that
prints a word without ending the line and then prints the rest of the line produces one line.
A message may carry the time at which it was produced, and may be urgent, which makes the
client flush its output right after printing it.

## Constructors

- `public MessageCommand(long time, String msg)`: not urgent.
- `public MessageCommand(long time, String msg, boolean urgent)`: the type is `Command.MESSAGE`,
  the data command's name is `null`.
- `public MessageCommand(String msg)`: time 0, not urgent.
- `public MessageCommand(String msg, boolean urgent)`: time 0.
- `protected MessageCommand()`: time 0, no message (`null`), not urgent. Used when a command is
  read from a stream.

`time` is milliseconds since the epoch, or 0 for "no time". `msg` may be `null`.

## Methods

`public static String terminated(String msg)`: `msg` itself when it is `null` or already ends
with `"\n"`; otherwise `msg` followed by `System.lineSeparator()` (so the empty string gives the
line separator alone).

`public static MessageCommand line(String msg)`: `new MessageCommand(terminated(msg))`. Used for
diagnostics that must appear as a whole line.

`public long getTime()` and `public String getMessage()`.

`protected void write(ObjectOutput out) throws IOException` writes, in order:

1. `writeBoolean`: whether the command is urgent;
2. `writeLong`: the time;
3. `writeInt`: the number of bytes of the message in UTF-8 (0 for a `null` message);
4. those bytes (nothing when there are none).

`protected void read(ObjectInput in) throws ClassNotFoundException, IOException` reads that
layout into this command: if the boolean is `true`, mark the command urgent (`setUrgent()`);
then the time; then the byte count and exactly that many bytes. A single `read` call may return
fewer bytes than asked for, so keep reading until all have arrived; if the stream ends first
(`read` returns -1), throw `new IOException("Unexpected end of stream")`. The message is the bytes
decoded as UTF-8, so a `null` message comes back as the empty string.

`public void print(PrintWriter out)`:

1. If the time is not 0, print it as a local time in the pattern `HH:mm:ss:SSS` (as
   `java.text.SimpleDateFormat` with that pattern and the default time zone formats it), then
   `" : "`. Probes print from many threads at once, so the formatting must be safe to use from
   several threads.
2. If the message is not `null`, print it exactly as it is, with nothing added.
3. If the command is urgent, call `out.flush()`. Otherwise do not flush.

## Tests that must pass

`btrace-core`: `MessageCommandCharacterizationTest`, `MessageCommandPrintTest`,
`CommCommandsCharacterizationTest`, `NullSafetyTest`, `BinaryWireProtocolConcurrencyTest`.


## Environment (common to batch 14)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks.
- Packages: `io.btrace.runtime` (the runtime that runs inside the traced JVM and passes what a
  tracing script reports to the client) and `io.btrace.core.comm` (the commands that the BTrace
  agent and client exchange). Write no license header and no `@author` tag; the build adds the
  header. Formatting is applied by google-java-format afterwards. Each class gets a short Javadoc
  comment, and so does each public or protected member; in Javadoc write `<` and `>` as `&lt;`
  and `&gt;`, and never start a line with `@` in a code example. Write no fully qualified type
  name; import every type and use its simple name.
- Every declaration the specification lists is exact: name, parameter and return types,
  modifiers and thrown exceptions. Private members are free. Add no public, protected or
  package-private members beyond those listed.
- The build rejects a `catch` block that neither rethrows nor logs at warn level or above, unless
  the `catch` line itself ends with a comment `// swallow: <reason>`.
- Libraries: the JDK; JCTools (`org.jctools.queues.atomic.MpmcAtomicArrayQueue<E>`: a lock-free
  bounded queue that many threads may use at once; `new MpmcAtomicArrayQueue<>(int capacity)`
  rounds the capacity up to a power of two; it implements `java.util.Queue`, so it has `offer`
  (returns `false` when full), `poll`, `clear`, `size` and iteration in queue order).
- Existing types the new code may use. Only the members listed here exist for this task:
  - `io.btrace.core.comm.Command` (abstract, `java.io.Serializable`): the `public static final
    byte` type constants `MESSAGE` and `EXIT` (among others); `protected Command(byte type,
    boolean urgent)`; `public final byte getType()`; `public final boolean isUrgent()`; `final
    void setUrgent()` (package-private: marks the command urgent); `protected abstract void
    write(ObjectOutput out) throws IOException` and `protected abstract void read(ObjectInput in)
    throws IOException, ClassNotFoundException`, which put the command's body on a data stream
    and read it back (only the data methods of `ObjectOutput`/`ObjectInput` are used, never
    `writeObject`).
  - `io.btrace.core.comm.DataCommand extends Command implements PrintableCommand` (abstract):
    `public DataCommand(byte type, String name, boolean urgent)`; `protected String name`;
    `public String getName()`.
  - `io.btrace.core.comm.PrintableCommand`: `void print(PrintWriter out)`; writes the command
    in human-readable form.
  - `io.btrace.runtime.CommandQueue` (package-private, the queue the runtime's sender thread
    takes commands from for the client): `boolean enqueue(Command cmd)`; `boolean
    addAll(Collection<? extends Command> commands)`, which enqueues them in iteration order;
    `void clear()`.
  - `io.btrace.core.comm.MessageCommand` (written in this batch, see its specification), for
    the runtime: `public static MessageCommand line(String text)`.
