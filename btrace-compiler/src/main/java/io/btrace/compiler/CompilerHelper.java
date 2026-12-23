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

import com.sun.source.util.JavacTask;
import io.btrace.boot.MaskedClassLoader;
import io.btrace.boot.MaskedJarUtils;
import io.btrace.core.PackGenerator;
import io.btrace.core.SharedSettings;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.Writer;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.stream.Stream;
import javax.annotation.processing.Processor;
import javax.tools.Diagnostic;
import javax.tools.Diagnostic.Kind;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class CompilerHelper {
  private static final Logger log = LoggerFactory.getLogger(CompilerHelper.class);
  private final boolean generatePack;

  // JSR 199 compiler
  private final JavaCompiler compiler;

  CompilerHelper(JavaCompiler compiler, boolean generatePack) {
    this.compiler = compiler;
    this.generatePack = generatePack;
  }

  /**
   * Extends the classpath with JARs from extension directories. Scans the canonical 3.0 paths,
   * legacy paths, and {@code BTRACE_EXT_PATH}, in that order.
   *
   * @param classPath original classpath (may be null)
   * @return extended classpath including extension JARs
   */
  private String extendClassPathWithExtensions(String classPath) {
    List<String> extensionJars = new ArrayList<>();

    // 1. Built-in extensions. The distribution explodes each extension into its own directory.
    String btraceHome = getBTraceHome();
    if (btraceHome != null) {
      Path builtinExtPath = Paths.get(btraceHome, "extensions");
      addExtensionJars(builtinExtPath, extensionJars);

      // Legacy pre-3.0 location.
      builtinExtPath = Paths.get(btraceHome, "libs", "ext");
      addExtensionJars(builtinExtPath, extensionJars);
    }

    // 2. User extensions.
    String userHome = System.getProperty("user.home");
    if (userHome != null) {
      Path userExtPath = Paths.get(userHome, ".btrace", "extensions");
      addExtensionJars(userExtPath, extensionJars);

      // Legacy pre-3.0 location.
      userExtPath = Paths.get(userHome, ".btrace", "ext");
      addExtensionJars(userExtPath, extensionJars);
    }

    // 3. Environment variable: BTRACE_EXT_PATH
    String extPath = System.getenv("BTRACE_EXT_PATH");
    if (extPath != null && !extPath.isEmpty()) {
      String[] paths = extPath.split(File.pathSeparator);
      for (String path : paths) {
        addExtensionJars(Paths.get(path), extensionJars);
      }
    }

    // Combine with original classpath
    if (extensionJars.isEmpty()) {
      return classPath;
    }

    StringBuilder sb = new StringBuilder();
    if (classPath != null && !classPath.isEmpty()) {
      sb.append(classPath);
    }

    for (String jar : extensionJars) {
      if (sb.length() > 0) {
        sb.append(File.pathSeparator);
      }
      sb.append(jar);
    }

    return sb.toString();
  }

  /**
   * Attempts to determine BTRACE_HOME: {@code -Dbtrace.libs} (the parent of the named libs
   * directory), then the BTRACE_HOME environment variable, then the compiler classpath.
   *
   * @return BTRACE_HOME path, or null if not found
   */
  private String getBTraceHome() {
    // An explicitly configured engine (the client's -Dbtrace.libs) wins, so a BTrace JAR that
    // merely shares the classpath cannot substitute its own extensions for it
    String libsProp = System.getProperty("btrace.libs");
    if (libsProp != null && !libsProp.isEmpty()) {
      File home = new File(libsProp).getAbsoluteFile().getParentFile();
      return home != null ? home.getAbsolutePath() : null;
    }

    String envHome = System.getenv("BTRACE_HOME");
    if (envHome != null && Files.isDirectory(Paths.get(envHome))) {
      return envHome;
    }

    return btraceHomeFromClassPath(System.getProperty("java.class.path"));
  }

  /**
   * Derives BTRACE_HOME from a classpath entry that is a BTrace jar inside a {@code libs}
   * directory. The launchers put the single {@code <home>/libs/btrace.jar} on the classpath and do
   * not export BTRACE_HOME, so without recognizing that jar a script that injects an extension
   * fails to compile ("package io.btrace.metrics does not exist") unless the user exported it.
   * {@code btrace-compiler*.jar} and {@code btrace-boot*.jar} are the pre-3.0 layout.
   *
   * @param classPath the classpath to search (may be null)
   * @return BTRACE_HOME path, or null if no entry is a BTrace jar in a {@code libs} directory
   */
  static String btraceHomeFromClassPath(String classPath) {
    if (classPath == null) {
      return null;
    }
    for (String entry : classPath.split(File.pathSeparator)) {
      File jarFile = new File(entry);
      String name = jarFile.getName();
      boolean btraceJar =
          name.equals("btrace.jar")
              || name.startsWith("btrace-compiler")
              || name.startsWith("btrace-boot");
      if (!btraceJar || !jarFile.isFile()) {
        continue;
      }
      File libsDir = jarFile.getAbsoluteFile().getParentFile();
      if (libsDir != null && libsDir.getName().equals("libs")) {
        File home = libsDir.getParentFile();
        if (home != null && home.isDirectory()) {
          return home.getAbsolutePath();
        }
      }
    }
    return null;
  }

  /**
   * Adds all JAR files from the given directory to the list.
   *
   * @param directory directory to scan
   * @param jars list to add JAR paths to
   */
  private void addExtensionJars(Path directory, List<String> jars) {
    if (!Files.isDirectory(directory)) {
      return;
    }

    try (Stream<Path> stream = Files.walk(directory)) {
      stream
          .filter(Files::isRegularFile)
          .filter(path -> path.getFileName().toString().endsWith(".jar"))
          .map(path -> path.toAbsolutePath().normalize().toString())
          .sorted()
          .forEach(jars::add);
    } catch (IOException ignored) {
      // Directory not accessible, skip silently
    }
  }

  /**
   * Compile the probe code
   *
   * @param manager java file manager
   * @param compUnits compilation units
   * @param err error writer
   * @param sourcePath source path
   * @param classPath class path
   * @return map of generated bytecode data or {@literal null} when compilation fails
   */
  @SuppressWarnings("rawtypes")
  Map<String, byte[]> compile(
      MemoryJavaFileManager manager,
      Iterable<? extends JavaFileObject> compUnits,
      Writer err,
      String sourcePath,
      String classPath) {
    // Extend classpath with extension JARs
    classPath = extendClassPathWithExtensions(classPath);

    // to collect errors, warnings etc.
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();

    // javac options
    List<String> options = new ArrayList<>();
    options.add("-Xlint:all");
    options.add("-g:lines");
    options.add("-deprecation");
    options.add("-source");
    options.add("8");
    options.add("-target");
    options.add("8");
    if (sourcePath != null) {
      options.add("-sourcepath");
      options.add(sourcePath);
    }

    if (classPath != null) {
      options.add("-classpath");
      options.add(classPath);
    }

    // Wrap the file manager with MaskedJavaFileManager if a masked JAR is on the classpath
    javax.tools.JavaFileManager effectiveManager = manager;
    File maskedJar = MaskedJarUtils.findMaskedJarInClasspath(classPath);
    ClassLoader maskedClassLoader = null;
    if (maskedJar != null) {
      try {
        effectiveManager = new MaskedJavaFileManager(manager, maskedJar);
        log.debug("Using MaskedJavaFileManager for: {}", maskedJar.getAbsolutePath());
        // Create a MaskedClassLoader for CompilerClassWriter to use
        maskedClassLoader = new MaskedClassLoader(maskedJar, "client", getClass().getClassLoader());
      } catch (IOException e) {
        log.warn("Failed to create MaskedJavaFileManager, falling back to standard manager", e);
      }
    }

    // create a compilation task
    JavacTask task =
        (JavacTask) compiler.getTask(err, effectiveManager, diagnostics, options, null, compUnits);
    Verifier btraceVerifier = new Verifier();
    task.setTaskListener(btraceVerifier);

    // we add BTrace Verifier as a (JSR 269) Processor
    List<Processor> processors = new ArrayList<>(1);
    processors.add(btraceVerifier);
    task.setProcessors(processors);

    PrintWriter perr = (err instanceof PrintWriter) ? (PrintWriter) err : new PrintWriter(err);

    // print dignostics messages in case of failures.
    if (!task.call() || containsErrors(diagnostics)) {
      for (Diagnostic diagnostic : diagnostics.getDiagnostics()) {
        printDiagnostic(diagnostic, perr);
      }
      printImportHints(diagnostics, perr);
      perr.flush();
      return null;
    }
    // the verifier's own warnings, once each (it runs in more than one compiler phase); javac's
    // lint warnings stay quiet on success, as before
    Set<String> warnings = new LinkedHashSet<>();
    for (Diagnostic<?> diagnostic : diagnostics.getDiagnostics()) {
      if (diagnostic.getKind() == Diagnostic.Kind.WARNING
          && "compiler.warn.proc.messager".equals(diagnostic.getCode())) {
        warnings.add(diagnostic.getMessage(null));
      }
    }
    for (String warning : warnings) {
      perr.println("warning: " + warning);
    }
    perr.flush();

    // collect .class bytes of all compiled classes
    Map<String, byte[]> result = new HashMap<>();
    try {
      Map<String, byte[]> classBytes = manager.getClassBytes();
      List<String> classNames = btraceVerifier.getClassNames();
      for (String name : classNames) {
        if (classBytes.containsKey(name)) {
          dump(name + "_before", classBytes.get(name));
          ClassReader cr = new ClassReader(classBytes.get(name));
          ClassWriter cw = new CompilerClassWriter(classPath, perr, maskedClassLoader);
          cr.accept(new Postprocessor(cw), ClassReader.EXPAND_FRAMES + ClassReader.SKIP_DEBUG);
          byte[] classData = cw.toByteArray();
          dump(name + "_after", classData);
          if (generatePack) {
            // Pack generation runs the probe through the runtime pipeline, which requires the
            // "trusted" gate. Save and restore the previous value instead of permanently flipping
            // the process-wide GLOBAL singleton (which would silently disable verification for the
            // rest of the JVM's life and race across concurrent compilations).
            boolean prevTrusted = SharedSettings.GLOBAL.isTrusted();
            SharedSettings.GLOBAL.setTrusted(true);

            String[] pathElements = classPath.split(File.pathSeparator);
            List<URL> urlElements = new ArrayList<>(pathElements.length);

            for (String pathElement : pathElements) {
              File f = new File(pathElement);
              urlElements.add(f.toURI().toURL());
            }
            try (URLClassLoader generatorCL =
                new URLClassLoader(
                    urlElements.toArray(new URL[0]), Compiler.class.getClassLoader())) {
              ServiceLoader<PackGenerator> generators =
                  ServiceLoader.load(PackGenerator.class, generatorCL);
              Iterator<PackGenerator> iter = generators.iterator();
              if (iter.hasNext()) {
                PackGenerator generator = iter.next();
                SharedSettings.GLOBAL.setBootClassPath(classPath);
                classData = generator.generateProbePack(classData);
              }
            } finally {
              SharedSettings.GLOBAL.setTrusted(prevTrusted);
            }
          }
          result.put(name, classData);
        }
      }
    } catch (IOException e) {
      log.error("Compilation failed", e);
      perr.append("ERROR: Compilation failed: ").append(e.getMessage()).append("\n");
      return null;
    } finally {
      // Close masked resources first (they wrap/depend on the base manager)
      if (maskedClassLoader != null) {
        try {
          ((AutoCloseable) maskedClassLoader).close();
        } catch (Exception ignored) {
        }
      }
      if (effectiveManager != manager) {
        try {
          effectiveManager.close();
        } catch (IOException ignored) {
        }
      }
      try {
        manager.close();
      } catch (IOException ignored) {
      }
    }
    return result;
  }

  private void dump(String name, byte[] code) {
    OutputStream os = null;
    try {
      name = name.replace(".", "_") + ".class";
      File f = new File(System.getProperty("java.io.tmpdir") + File.separator + name);
      if (!f.exists()) {
        f.getParentFile().createNewFile();
      }
      os = new FileOutputStream(f);
      os.write(code);
    } catch (IOException ignored) {

    } finally {
      if (os != null) {
        try {
          os.close();
        } catch (IOException ignored) {
        }
      }
    }
  }

  private void printDiagnostic(Diagnostic diagnostic, PrintWriter perr) {
    perr.println(diagnostic);
  }

  /** The usual import mistakes get an answer javac's own message cannot give. */
  private void printImportHints(DiagnosticCollector<?> diagnostics, PrintWriter perr) {
    Set<String> hints = new LinkedHashSet<>();
    for (Diagnostic<?> diagnostic : diagnostics.getDiagnostics()) {
      String message = diagnostic.getMessage(null);
      if ("compiler.err.doesnt.exist".equals(diagnostic.getCode())) {
        if (message.contains("org.openjdk.btrace")) {
          hints.add(
              "BTrace 3 moved org.openjdk.btrace to io.btrace. Replace the imports, or drop them:"
                  + " the annotations and the DSL are imported automatically.");
        } else if (message.contains("io.btrace.annotations")) {
          hints.add(
              "the annotations are in io.btrace.core.annotations, and are imported automatically.");
        }
      } else if (diagnostic.getCode() != null
          && diagnostic.getCode().startsWith("compiler.err.cant.resolve")
          && (message.contains("Profiling") || message.contains("Profiler"))) {
        hints.add(
            "the method profiler (BTraceUtils.Profiling and io.btrace.core.Profiler) was removed in"
                + " BTrace 3.1.0.");
      } else if ("compiler.err.ref.ambiguous".equals(diagnostic.getCode())
          && message.contains("io.btrace.BTrace")) {
        hints.add(
            "remove the wildcard import of io.btrace: its BTrace class is the DSL, and clashes with"
                + " the @BTrace annotation.");
      }
    }
    for (String hint : hints) {
      perr.println("hint: " + hint);
    }
  }

  /**
   * Checks if the list of diagnostic messages contains at least one error. Certain {@link
   * JavacTask} implementations may return success error code even though errors were reported.
   */
  private boolean containsErrors(DiagnosticCollector<?> diagnostics) {
    for (Diagnostic<?> diagnostic : diagnostics.getDiagnostics()) {
      if (diagnostic.getKind() == Kind.ERROR) {
        return true;
      }
    }
    return false;
  }
}
