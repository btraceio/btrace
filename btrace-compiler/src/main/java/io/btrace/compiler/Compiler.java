/*
 * Copyright (c) 2008, 2024, Jaroslav Bachorik <j.bachorik@btrace.io>.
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

import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * Compiler for a BTrace program. Note that a BTrace program is a Java program that is specially
 * annotated and can *not* use many Java constructs (essentially java--). We use JSR 199 API to
 * compile BTrace program but validate the program (for BTrace safety rules) using JSR 269 and
 * javac's Tree API.
 *
 * @author A. Sundararajan
 */
public class Compiler {
  private final CompilerHelper compilerHelper;
  private final StandardJavaFileManager stdManager;
  private final String packExtension = "class";

  public Compiler(boolean generatePack) {
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    stdManager = compiler.getStandardFileManager(null, null, null);
    compilerHelper = new CompilerHelper(compiler, generatePack);
  }

  public Compiler() {
    this(false);
  }

  // simple test main
  @SuppressWarnings({"DefaultCharset", "RedundantThrows"})
  public static void main(String[] args) throws Exception {
    int status = BtracecCommand.run(args, System.err);
    if (status != 0) {
      System.exit(status);
    }
  }

  /**
   * Runs {@code btracec} with the command-line arguments {@code args} and returns its exit status,
   * without exiting. For callers that run the compiler inside a longer-lived JVM, such as a build
   * tool's daemon, where {@link #main} would end that JVM on a failed compile.
   *
   * @param args the {@code btracec} command-line arguments
   * @return 0 on success, otherwise the status {@code btracec} would exit with
   */
  public static int run(String[] args) {
    return BtracecCommand.run(args, System.err);
  }

  private static final String DSL_IMPORT = "import static io.btrace.BTrace.*; ";
  private static final String ANNOTATIONS_IMPORT = "import io.btrace.core.annotations.*; ";

  private static final Pattern DSL_IMPORT_DECL =
      Pattern.compile(
          "(?:^|;)\\s*import\\s+static\\s+io\\s*\\.\\s*btrace\\s*\\.\\s*"
              + "(?:BTrace|core\\s*\\.\\s*BTraceUtils)\\b",
          Pattern.MULTILINE);
  private static final Pattern ANNOTATIONS_IMPORT_DECL =
      Pattern.compile(
          "(?:^|;)\\s*import\\s+io\\s*\\.\\s*btrace\\s*\\.\\s*core\\s*\\.\\s*" + "annotations\\b",
          Pattern.MULTILINE);
  private static final Pattern PACKAGE_DECL =
      Pattern.compile("^\\s*package\\s+[\\w.\\s]+;", Pattern.MULTILINE);

  /**
   * Adds the implicit DSL and annotation imports unless the script declares them. Comments and
   * literals are ignored when looking for the declarations. The imports are inserted without line
   * breaks (right after the package statement, or at the start of the first line) so that
   * diagnostics keep reporting the line numbers of the user's file.
   */
  static String injectDslImport(String source) {
    String code = blankCommentsAndLiterals(source);
    boolean hasDsl = DSL_IMPORT_DECL.matcher(code).find();
    boolean hasAnnotations = ANNOTATIONS_IMPORT_DECL.matcher(code).find();
    if (hasDsl && hasAnnotations) return source;

    String imports = (!hasDsl ? DSL_IMPORT : "") + (!hasAnnotations ? ANNOTATIONS_IMPORT : "");
    Matcher pkg = PACKAGE_DECL.matcher(code);
    if (pkg.find()) {
      int insertAt = pkg.end();
      return source.substring(0, insertAt) + " " + imports + source.substring(insertAt);
    }
    return imports + source;
  }

  /**
   * Replaces comments and string/char literals with spaces, keeping line breaks, so that the result
   * has the same length and line structure as {@code source}.
   */
  static String blankCommentsAndLiterals(String source) {
    char[] out = source.toCharArray();
    int n = out.length;
    int i = 0;
    while (i < n) {
      char c = out[i];
      char next = i + 1 < n ? out[i + 1] : 0;
      if (c == '/' && next == '/') {
        while (i < n && out[i] != '\n' && out[i] != '\r') {
          out[i++] = ' ';
        }
      } else if (c == '/' && next == '*') {
        out[i++] = ' ';
        out[i++] = ' ';
        while (i < n && !(out[i] == '*' && i + 1 < n && out[i + 1] == '/')) {
          if (out[i] != '\n' && out[i] != '\r') {
            out[i] = ' ';
          }
          i++;
        }
        for (int k = 0; k < 2 && i < n; k++) {
          out[i++] = ' ';
        }
      } else if (c == '"' || c == '\'') {
        char quote = c;
        out[i++] = ' ';
        while (i < n && out[i] != quote && out[i] != '\n') {
          if (out[i] == '\\' && i + 1 < n) {
            out[i++] = ' ';
          }
          out[i++] = ' ';
        }
        if (i < n && out[i] == quote) {
          out[i++] = ' ';
        }
      } else {
        i++;
      }
    }
    return new String(out);
  }

  public Map<String, byte[]> compile(File file, Writer err, String sourcePath, String classPath) {
    File[] files = new File[1];
    files[0] = file;
    return compile(files, err, sourcePath, classPath);
  }

  public Map<String, byte[]> compile(
      File[] files, Writer err, String sourcePath, String classPath) {
    List<JavaFileObject> preprocessedCompUnits = new ArrayList<>();
    try {
      for (File file : files) {
        String source = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        preprocessedCompUnits.add(
            MemoryJavaFileManager.makeStringSource(file.getName(), injectDslImport(source)));
      }
    } catch (IOException ioExp) {
      throw new RuntimeException(ioExp);
    }
    return compile(preprocessedCompUnits, err, sourcePath, classPath);
  }

  /**
   * Compile probe from text
   *
   * @param fileName synthetic file name
   * @param source the probe source
   * @param err the error writer
   * @param sourcePath the source path
   * @param classPath the class path
   * @return @return map of generated bytecode data or {@literal null} when compilation fails
   */
  public Map<String, byte[]> compile(
      String fileName, String source, Writer err, String sourcePath, String classPath) {
    // create a new memory JavaFileManager
    MemoryJavaFileManager manager = new MemoryJavaFileManager(stdManager);

    // prepare the compilation unit
    List<JavaFileObject> compUnits = new ArrayList<>(1);
    compUnits.add(MemoryJavaFileManager.makeStringSource(fileName, injectDslImport(source)));
    return compile(manager, compUnits, err, sourcePath, classPath);
  }

  /**
   * Compile the probe scripts
   *
   * @param compUnits the compilation units
   * @param err error writer
   * @param sourcePath source path
   * @param classPath class path
   * @return map of generated bytecode data or {@literal null} when compilation fails
   */
  public Map<String, byte[]> compile(
      Iterable<? extends JavaFileObject> compUnits,
      Writer err,
      String sourcePath,
      String classPath) {
    // create a new memory JavaFileManager
    MemoryJavaFileManager manager = new MemoryJavaFileManager(stdManager);
    return compilerHelper.compile(manager, compUnits, err, sourcePath, classPath);
  }

  private Map<String, byte[]> compile(
      MemoryJavaFileManager manager,
      Iterable<? extends JavaFileObject> compUnits,
      Writer err,
      String sourcePath,
      String classPath) {
    // to collect errors, warnings etc.
    // javac options
    // create a compilation task
    // we add BTrace Verifier as a (JSR 269) Processor
    // print dignostics messages in case of failures.

    // collect .class bytes of all compiled classes
    return compilerHelper.compile(manager, compUnits, err, sourcePath, classPath);
  }
}
