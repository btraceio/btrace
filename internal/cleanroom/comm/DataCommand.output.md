```java
package io.btrace.core.comm;

/**
 * Base class for commands that carry output data from a script to the client, such as numbers,
 * maps, tables and messages. Each data command has an optional name that is used as a heading when
 * the command is printed.
 */
public abstract class DataCommand extends Command implements PrintableCommand {
  /** The name of this data command; may be {@code null}. */
  protected String name;

  /**
   * Creates a data command.
   *
   * @param type the command type
   * @param name the name used as a heading when printed; may be {@code null}
   * @param urgent whether the command is urgent
   */
  public DataCommand(byte type, String name, boolean urgent) {
    super(type, urgent);
    this.name = name;
  }

  /**
   * Returns the name of this data command.
   *
   * @return the name, or {@code null} if none was given
   */
  public String getName() {
    return name;
  }
}
```

- I assumed `Command` has a `protected` or `public` constructor `Command(byte type, boolean urgent)`, and `type` and `urgent` are passed to it in that order.
- `name` is stored exactly as given. It is not checked or changed, and `null` is allowed.
- `print` is not declared again here. It stays abstract through `PrintableCommand`, and no other members were added.
