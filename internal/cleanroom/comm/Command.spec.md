# Command

## Role

The base class of every message exchanged between the BTrace client and agent. A command has a
one-byte type code and an "urgent" flag; subclasses add their payload and write and read it
themselves.

## Declaration

`public abstract class Command implements java.io.Serializable,
io.btrace.core.extensions.ClientMessage` (in that order). No `serialVersionUID` is needed.

Public constants, all `public static final byte`, with these values:

| Name | Value | Name | Value |
|---|---|---|---|
| `ERROR` | 0 | `GRID_DATA` | 10 |
| `EVENT` | 1 | `RETRANSFORMATION_START` | 11 |
| `EXIT` | 2 | `RETRANSFORM_CLASS` | 12 |
| `INSTRUMENT` | 3 | `SET_PARAMS` | 13 |
| `MESSAGE` | 4 | `LIST_PROBES` | 14 |
| `RENAME` | 5 | `DISCONNECT` | 15 |
| `STATUS` | 6 | `RECONNECT` | 16 |
| `NUMBER_MAP` | 7 | `LIST_FAILED_EXTENSIONS` | 17 |
| `STRING_MAP` | 8 | `HEARTBEAT` | 18 |
| `NUMBER` | 9 | | |

`FIRST_COMMAND` (also `public static final byte`) equals `ERROR`, and `LAST_COMMAND` equals
`HEARTBEAT`. `HEARTBEAT` is sent while a connection has nothing else to carry, to show that the
peer is still there. Only protocol version 2 knows it: in version 1 an unknown type code breaks
the stream. Say so in its Javadoc.

`public static final Command NULL`: a placeholder command meaning "no command". Its type is `-1`,
it is urgent, and writing or reading it does nothing (no bytes). Callers compare against it by
identity.

Other members:

| Member | Behaviour |
|---|---|
| `protected byte type` | the type code (a field, readable and writable by subclasses) |
| `protected Command(byte type)` | same as `Command(type, true)` |
| `protected Command(byte type, boolean urgent)` | throws `IllegalArgumentException` when `type` is outside `FIRST_COMMAND`..`LAST_COMMAND`; otherwise stores both values |
| `protected abstract void write(java.io.ObjectOutput out) throws java.io.IOException` | writes the payload (not the type) |
| `protected abstract void read(java.io.ObjectInput in) throws java.io.IOException, ClassNotFoundException` | reads the payload written by `write` |
| `public final byte getType()` | the type code |
| `public final boolean isUrgent()` | whether a sender should flush the stream right after this command |
| `final void setUrgent()` (package-private) | sets the urgent flag to `true` |

`NULL` cannot pass through the range check of the protected constructors, so the class needs a
private way to build it.

## Acceptance

`CommCommandsCharacterizationTest` in `btrace-core` (`commandTypeConstants`,
`commandConstructionAndUrgency`, `nullCommand`, `classShapes`, `apiSurface`,
`checkedExceptionsOfReadAndWrite`), and every test of the `comm` package.
