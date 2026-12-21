/*
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.btrace.compiler;

import io.btrace.core.BTraceRuntimeAccess;
import io.btrace.core.Messages;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The {@code btracec} command line: compiles BTrace script files into probe files. */
final class BtracecCommand {
  private static final Logger LOGGER = LoggerFactory.getLogger(BtracecCommand.class);

  private BtracecCommand() {}

  static int run(String[] args, PrintStream err) {
    if (args.length == 0) {
      return showUsage(err);
    }

    turnOffUniqueNames();

    int pos = 0;
    String searchPath = null;
    String targetDir = null;
    String extension = null;
    boolean plainClasses = false;
    boolean trustFlag = false;

    while (pos < args.length && args[pos].startsWith("-")) {
      String opt = args[pos];
      if (pos == args.length - 1) {
        return showUsage(err);
      }
      if (opt.equals("-cp") || opt.equals("-classpath")) {
        if (searchPath != null) {
          return showUsage(err);
        }
        pos++;
        searchPath = args[pos];
      } else if (opt.equals("-d")) {
        if (targetDir != null) {
          return showUsage(err);
        }
        pos++;
        targetDir = args[pos];
      } else if (opt.equals("-trusted") || opt.equals("-unsafe")) {
        if (trustFlag) {
          return showUsage(err);
        }
        trustFlag = true;
      } else if (opt.equals("-nopack")) {
        plainClasses = true;
      } else if (opt.equals("-packext")) {
        pos++;
        extension = args[pos];
      } else {
        return showUsage(err);
      }
      pos++;
    }

    if (pos >= args.length) {
      return showUsage(err);
    }

    if (plainClasses && extension != null) {
      err.println("Can not specify pack extension if not using packs (-nopack)");
      return 1;
    }

    List<File> sources = new ArrayList<>();
    for (int i = pos; i < args.length; i++) {
      File source = new File(args[i]);
      if (!source.exists()) {
        err.println("File not found: " + args[i]);
        return 1;
      }
      sources.add(source);
    }

    if (trustFlag) {
      err.println(Messages.get("btracec.trusted.ignored"));
    }

    String outputDir = targetDir != null ? targetDir : ".";
    String fileExtension = extension != null ? extension : "class";

    try {
      String fullPath =
          (searchPath != null ? searchPath : ".")
              + File.pathSeparator
              + System.getProperty("java.class.path");
      PrintWriter writer = new PrintWriter(err);
      Map<String, byte[]> compiled =
          new Compiler(!plainClasses).compile(sources.toArray(new File[0]), writer, ".", fullPath);
      writer.flush();
      if (compiled == null) {
        return 1;
      }
      for (Map.Entry<String, byte[]> entry : compiled.entrySet()) {
        String binaryName = entry.getKey();
        int lastDot = binaryName.lastIndexOf('.');
        File folder;
        String simpleName;
        if (lastDot == -1) {
          folder = new File(outputDir);
          simpleName = binaryName;
        } else {
          folder =
              new File(
                  outputDir, binaryName.substring(0, lastDot).replace('.', File.separatorChar));
          simpleName = binaryName.substring(lastDot + 1);
        }
        folder.mkdirs();
        File destination = new File(folder, simpleName + "." + fileExtension);
        try (OutputStream stream = new FileOutputStream(destination)) {
          stream.write(entry.getValue());
        }
      }
    } catch (Throwable t) {
      LOGGER.error("Compiler invocation failed", t);
      err.println("ERROR: Compiler failed: " + t.getMessage());
      return 1;
    }
    return 0;
  }

  private static int showUsage(PrintStream err) {
    err.println(Messages.get("btracec.usage"));
    return 1;
  }

  private static void turnOffUniqueNames() {
    try {
      Field field = BTraceRuntimeAccess.class.getDeclaredField("uniqueClientClassNames");
      field.setAccessible(true);
      field.setBoolean(null, false);
    } catch (Throwable t) { // swallow: unique names are only a convenience, failure is harmless
    }
  }
}
