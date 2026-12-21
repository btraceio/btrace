```java
package io.btrace.compiler;

import io.btrace.core.BTraceRuntimeAccess;
import io.btrace.core.Messages;
import java.io.File;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The {@code btracec} command line: compiles BTrace script files into probe files. */
final class BtracecCommand {
  private static final Logger log = LoggerFactory.getLogger(BtracecCommand.class);

  private BtracecCommand() {}

  /**
   * Runs the command.
   *
   * @param args the command line arguments
   * @param err the stream receiving every message
   * @return {@code 0} when every file was compiled and written, {@code 1} otherwise
   */
  static int run(String[] args, PrintStream err) {
    if (args.length == 0) {
      return usage(err);
    }

    disableUniqueClientClassNames();

    String classPath = null;
    String outputDir = null;
    boolean trusted = false;
    boolean noPack = false;
    String packExt = null;

    int i = 0;
    while (i < args.length && !args[i].isEmpty() && args[i].startsWith("-")) {
      String option = args[i];
      if (i == args.length - 1) {
        return usage(err);
      }
      if (option.equals("-cp") || option.equals("-classpath")) {
        if (classPath != null) {
          return usage(err);
        }
        classPath = args[i + 1];
        i += 2;
      } else if (option.equals("-d")) {
        if (outputDir != null) {
          return usage(err);
        }
        outputDir = args[i + 1];
        i += 2;
      } else if (option.equals("-trusted") || option.equals("-unsafe")) {
        if (trusted) {
          return usage(err);
        }
        trusted = true;
        i++;
      } else if (option.equals("-nopack")) {
        noPack = true;
        i++;
      } else if (option.equals("-packext")) {
        packExt = args[i + 1];
        i += 2;
      } else {
        return usage(err);
      }
    }

    if (i >= args.length) {
      return usage(err);
    }

    if (noPack && packExt != null) {
      err.println("Can not specify pack extension if not using packs (-nopack)");
      return 1;
    }

    File[] files = new File[args.length - i];
    for (int j = i; j < args.length; j++) {
      File file = new File(args[j]);
      if (!file.exists()) {
        err.println("File not found: " + args[j]);
        return 1;
      }
      files[j - i] = file;
    }

    if (trusted) {
      err.println(Messages.get("btracec.trusted.ignored"));
    }

    if (classPath == null) {
      classPath = ".";
    }
    if (outputDir == null) {
      outputDir = ".";
    }
    String extension = packExt != null ? packExt : "class";
    String fullClassPath =
        classPath + File.pathSeparator + System.getProperty("java.class.path");

    PrintWriter writer = new PrintWriter(err);
    try {
      Map<String, byte[]> classes =
          new Compiler(!noPack).compile(files, writer, ".", fullClassPath);
      writer.flush();
      if (classes == null) {
        return 1;
      }
      for (Map.Entry<String, byte[]> entry : classes.entrySet()) {
        String name = entry.getKey();
        int lastDot = name.lastIndexOf('.');
        File dir;
        String simpleName;
        if (lastDot < 0) {
          dir = new File(outputDir);
          simpleName = name;
        } else {
          dir =
              new File(outputDir, name.substring(0, lastDot).replace('.', File.separatorChar));
          simpleName = name.substring(lastDot + 1);
        }
        if (!dir.isDirectory()) {
          dir.mkdirs();
        }
        File out = new File(dir, simpleName + "." + extension);
        Files.write(out.toPath(), entry.getValue());
      }
      return 0;
    } catch (Throwable t) {
      writer.flush();
      log.error("Compiler invocation failed", t);
      err.println("ERROR: Compiler failed: " + t.getMessage());
      return 1;
    } finally {
      writer.flush();
    }
  }

  private static int usage(PrintStream err) {
    err.println(Messages.get("btracec.usage"));
    return 1;
  }

  private static void disableUniqueClientClassNames() {
    try {
      Field field = BTraceRuntimeAccess.class.getDeclaredField("uniqueClientClassNames");
      field.setAccessible(true);
      field.setBoolean(null, false);
    } catch (Exception e) { // swallow: failing to disable unique names is harmless
    }
  }
}
```

- A missing source file is detected with `File.exists()`, checked in argument order. The `File` objects are built from the arguments exactly as given.
- The output directory is created with `mkdirs()` when it is not already a directory. The file is written with `Files.write` using its default options, which create the file or truncate an existing one.
- Step 10 catches `Throwable`, so that "anything thrown" is handled. The `PrintWriter` wrapping `err` is flushed after compilation and again in `finally`, so the compiler's diagnostics are not lost.
- The reflection in step 2 catches `Exception`, and the swallow comment is on the `catch` line, as the build rule requires.
- Option values are taken as given, even when the value itself starts with `-`.
