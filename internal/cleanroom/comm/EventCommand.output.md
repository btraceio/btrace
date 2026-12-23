```java
package io.btrace.core.comm;

import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;

/**
 * A command carrying the name of a script event that the client asks the agent to deliver to the
 * script's event handlers. An unnamed event is sent as an empty string.
 */
public class EventCommand extends Command {
  private String event;

  /**
   * Creates an urgent event command for the given event name.
   *
   * @param event the event name; an empty string denotes an unnamed event
   */
  public EventCommand(String event) {
    super(EVENT, true);
    this.event = event;
  }

  /** Creates an event command with no value; used when the command is read from a stream. */
  protected EventCommand() {
    this(null);
  }

  /**
   * Returns the event name carried by this command.
   *
   * @return the event name, an empty string for an unnamed event
   */
  public String getEvent() {
    return event;
  }

  /**
   * Writes the event name as modified UTF-8.
   *
   * @param out the output to write to
   * @throws IOException if writing fails
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeUTF(event);
  }

  /**
   * Reads the event name as modified UTF-8 and stores it.
   *
   * @param in the input to read from
   * @throws ClassNotFoundException never thrown by this implementation
   * @throws IOException if reading fails
   */
  @Override
  protected void read(ObjectInput in) throws ClassNotFoundException, IOException {
    event = in.readUTF();
  }
}
```

- I assumed `Command` has a `(byte type, boolean urgent)` constructor that this class can reach. The specification only says "type `Command.EVENT`, urgent", so the call `super(EVENT, true)` is my guess at that signature.
- `write` passes the value straight to `out.writeUTF`. A `null` value therefore throws a `NullPointerException`, which the specification allows; it is not checked or replaced.
- The value is kept in a private, non-final field because `read` has to store into it after construction.
