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

  private ClientOptions(
      int port,
      boolean portGiven,
      String host,
      boolean hostGiven,
      String classPath,
      boolean classPathGiven,
      boolean trusted,
      String outputFile,
      String dumpDir,
      String statsd,
      String compat,
      String resumeProbe,
      String probeCommand,
      String probeCommandArg,
      boolean listProbes,
      boolean listFailedExtensions,
      boolean unattended,
      String oneliner,
      int targetIndex) {
    this.port = port;
    this.portGiven = portGiven;
    this.host = host;
    this.hostGiven = hostGiven;
    this.classPath = classPath;
    this.classPathGiven = classPathGiven;
    this.trusted = trusted;
    this.outputFile = outputFile;
    this.dumpDir = dumpDir;
    this.statsd = statsd;
    this.compat = compat;
    this.resumeProbe = resumeProbe;
    this.probeCommand = probeCommand;
    this.probeCommandArg = probeCommandArg;
    this.listProbes = listProbes;
    this.listFailedExtensions = listFailedExtensions;
    this.unattended = unattended;
    this.oneliner = oneliner;
    this.targetIndex = targetIndex;
  }

  static ClientOptions parse(String[] args) throws Invalid {
    if (args == null || args.length < 2) {
      throw usage();
    }
    int port = 2020;
    boolean portGiven = false;
    String host = "localhost";
    boolean hostGiven = false;
    String classPath = ".";
    boolean classPathGiven = false;
    boolean trusted = false;
    String outputFile = null;
    String dumpDir = null;
    String statsd = "";
    String compat = null;
    String resumeProbe = null;
    String probeCommand = null;
    String probeCommandArg = null;
    boolean listProbes = false;
    boolean listFailedExtensions = false;
    boolean unattended = false;
    String oneliner = null;
    int targetIndex = -1;

    int i = 0;
    while (i < args.length) {
      String arg = args[i];
      if (arg.isEmpty()) {
        i++;
        continue;
      }
      if (!arg.startsWith("-")) {
        targetIndex = i;
        break;
      }
      if (i == args.length - 1) {
        throw usage();
      }
      String next = args[i + 1];
      if (arg.equals("-p")) {
        if (portGiven) {
          throw usage();
        }
        try {
          port = Integer.parseInt(next);
        } catch (NumberFormatException e) {
          throw usage();
        }
        portGiven = true;
        i += 2;
      } else if (arg.equals("-host")) {
        if (hostGiven) {
          throw usage();
        }
        host = next;
        hostGiven = true;
        i += 2;
      } else if (arg.equals("-cp") || arg.equals("-classpath")) {
        if (classPathGiven) {
          throw usage();
        }
        classPath = next;
        classPathGiven = true;
        i += 2;
      } else if (arg.equals("-u")) {
        trusted = true;
        i++;
      } else if (arg.equals("-o")) {
        outputFile = next;
        i += 2;
      } else if (arg.equals("-d")) {
        dumpDir = next;
        i += 2;
      } else if (arg.equals("-statsd")) {
        statsd = next;
        i += 2;
      } else if (arg.equals("--compat")) {
        compat = next.toLowerCase(Locale.ROOT);
        if (!compat.equalsIgnoreCase("btrace2")) {
          throw new Invalid(
              "Unknown compatibility level '"
                  + compat
                  + "' for --compat; the only known level is btrace2");
        }
        i += 2;
      } else if (arg.equals("-v")) {
        i++;
      } else if (arg.equals("-r")) {
        int probeIndex = i + 1;
        resumeProbe = args[probeIndex];
        int nextIndex = probeIndex + 1;
        if (args.length - probeIndex - 1 >= 3 && !args[probeIndex + 1].startsWith("-")) {
          int commandIndex = probeIndex + 1;
          probeCommand = args[commandIndex].toLowerCase();
          nextIndex = commandIndex + 1;
          if (probeCommand.equalsIgnoreCase("event") && args.length - commandIndex - 1 >= 3) {
            probeCommandArg = args[commandIndex + 1];
            nextIndex = commandIndex + 2;
          }
        }
        i = nextIndex;
      } else if (arg.equals("-lp")) {
        listProbes = true;
        i++;
      } else if (arg.equals("-le")) {
        listFailedExtensions = true;
        i++;
      } else if (arg.equals("-x")) {
        unattended = true;
        i++;
      } else if (arg.equals("-n") || arg.equals("--oneliner")) {
        oneliner = next;
        i += 2;
      } else {
        throw usage();
      }
    }
    if (targetIndex < 0) {
      throw usage();
    }
    return new ClientOptions(
        port,
        portGiven,
        host,
        hostGiven,
        classPath,
        classPathGiven,
        trusted,
        outputFile,
        dumpDir,
        statsd,
        compat,
        resumeProbe,
        probeCommand,
        probeCommandArg,
        listProbes,
        listFailedExtensions,
        unattended,
        oneliner,
        targetIndex);
  }

  private static Invalid usage() {
    return new Invalid(null);
  }
}
```

- I read the arguments into local variables first. A private constructor then sets every `final` field in one place.
- The `-r` look-ahead follows the rule as written: at least three arguments must follow the probe (and the command, for `event`). Because of that, the example `-r p1 exit <target>` only yields the command `exit` when a script argument also follows the target.
- The `-p` value is parsed with `Integer.parseInt`, which also accepts a leading sign such as `+5` or `-5`. A `NumberFormatException` is turned into the usage `Invalid` and thrown again.
- An option that takes no value is checked against the "must not be the last argument" rule, but the argument after it is not consumed.
- Option values are always the next argument, even when that argument is empty or starts with `-`. Only arguments read as options or as the target are skipped when empty.
