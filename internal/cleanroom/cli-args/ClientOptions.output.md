```java
package io.btrace.client;

import java.util.Locale;

/**
 * The options of the {@code btrace} command line, read from its arguments up to the target JVM
 * argument: {@code btrace &lt;options&gt; &lt;target JVM&gt; &lt;script file&gt; &lt;script
 * arguments&gt;}.
 */
final class ClientOptions {

  /** Thrown when the arguments are invalid; a {@code null} message means "print the usage". */
  static final class Invalid extends Exception {
    private static final long serialVersionUID = 1L;

    Invalid(String message) {
      super(message);
    }
  }

  final int port;
  final boolean portGiven;
  final String host;
  final boolean hostGiven;
  final String classPath;
  final boolean classPathGiven;
  final boolean trusted;
  final String outputFile;
  final String dumpDir;
  final String statsd;
  final String compat;
  final String resumeProbe;
  final String probeCommand;
  final String probeCommandArg;
  final boolean listProbes;
  final boolean listFailedExtensions;
  final boolean unattended;
  final String oneliner;
  final int targetIndex;

  private ClientOptions(Builder b) {
    this.port = b.port;
    this.portGiven = b.portGiven;
    this.host = b.host;
    this.hostGiven = b.hostGiven;
    this.classPath = b.classPath;
    this.classPathGiven = b.classPathGiven;
    this.trusted = b.trusted;
    this.outputFile = b.outputFile;
    this.dumpDir = b.dumpDir;
    this.statsd = b.statsd;
    this.compat = b.compat;
    this.resumeProbe = b.resumeProbe;
    this.probeCommand = b.probeCommand;
    this.probeCommandArg = b.probeCommandArg;
    this.listProbes = b.listProbes;
    this.listFailedExtensions = b.listFailedExtensions;
    this.unattended = b.unattended;
    this.oneliner = b.oneliner;
    this.targetIndex = b.targetIndex;
  }

  /** Mutable holder for the values collected while parsing. */
  private static final class Builder {
    int port = 2020;
    boolean portGiven;
    String host = "localhost";
    boolean hostGiven;
    String classPath = ".";
    boolean classPathGiven;
    boolean trusted;
    String outputFile;
    String dumpDir;
    String statsd = "";
    String compat;
    String resumeProbe;
    String probeCommand;
    String probeCommandArg;
    boolean listProbes;
    boolean listFailedExtensions;
    boolean unattended;
    String oneliner;
    int targetIndex = -1;
  }

  static ClientOptions parse(String[] args) throws Invalid {
    if (args == null || args.length < 2) {
      throw new Invalid(null);
    }
    Builder b = new Builder();
    int i = 0;
    while (i < args.length) {
      String arg = args[i];
      if (arg.isEmpty()) {
        i++;
        continue;
      }
      if (!arg.startsWith("-")) {
        b.targetIndex = i;
        break;
      }
      if (i == args.length - 1) {
        throw new Invalid(null);
      }
      String next = args[i + 1];
      switch (arg) {
        case "-p":
          if (b.portGiven) {
            throw new Invalid(null);
          }
          try {
            b.port = Integer.parseInt(next);
          } catch (NumberFormatException e) {
            throw new Invalid(null);
          }
          b.portGiven = true;
          i += 2;
          break;
        case "-host":
          if (b.hostGiven) {
            throw new Invalid(null);
          }
          b.host = next;
          b.hostGiven = true;
          i += 2;
          break;
        case "-cp":
        case "-classpath":
          if (b.classPathGiven) {
            throw new Invalid(null);
          }
          b.classPath = next;
          b.classPathGiven = true;
          i += 2;
          break;
        case "-u":
          b.trusted = true;
          i++;
          break;
        case "-o":
          b.outputFile = next;
          i += 2;
          break;
        case "-d":
          b.dumpDir = next;
          i += 2;
          break;
        case "-statsd":
          b.statsd = next;
          i += 2;
          break;
        case "--compat":
          b.compat = next.toLowerCase(Locale.ROOT);
          if (!"btrace2".equalsIgnoreCase(b.compat)) {
            throw new Invalid(
                "Unknown compatibility level '"
                    + b.compat
                    + "' for --compat; the only known level is btrace2");
          }
          i += 2;
          break;
        case "-v":
          i++;
          break;
        case "-r":
          {
            b.resumeProbe = next;
            int probeIdx = i + 1;
            i = probeIdx + 1;
            if (args.length - 1 - probeIdx >= 2 && !args[probeIdx + 1].startsWith("-")) {
              int cmdIdx = probeIdx + 1;
              b.probeCommand = args[cmdIdx].toLowerCase();
              i = cmdIdx + 1;
              if ("event".equalsIgnoreCase(b.probeCommand) && args.length - 1 - cmdIdx >= 2) {
                b.probeCommandArg = args[cmdIdx + 1];
                i = cmdIdx + 2;
              }
            }
            break;
          }
        case "-lp":
          b.listProbes = true;
          i++;
          break;
        case "-le":
          b.listFailedExtensions = true;
          i++;
          break;
        case "-x":
          b.unattended = true;
          i++;
          break;
        case "-n":
        case "--oneliner":
          b.oneliner = next;
          i += 2;
          break;
        default:
          throw new Invalid(null);
      }
    }
    if (b.targetIndex < 0) {
      throw new Invalid(null);
    }
    return new ClientOptions(b);
  }
}
```

- To fill `final` fields from `parse`, the method collects the values in a private mutable `Builder` and passes it to the private constructor.
- After the "is it the last argument?" check, an option that takes no value (`-u`, `-v`, `-lp`, `-le`, `-x`) moves forward by one argument only. Whatever follows it is read as the next option or as the target.
- For `-r`, the command is the argument right after the probe and must not start with `-`. An empty string does not start with `-`, so it is accepted as a command.
- `Invalid` declares a `serialVersionUID`, since it extends the serializable `Exception`.
- A `null` argument array is treated the same as too few arguments: it raises usage.
