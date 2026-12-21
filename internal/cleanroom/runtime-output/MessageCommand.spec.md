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
