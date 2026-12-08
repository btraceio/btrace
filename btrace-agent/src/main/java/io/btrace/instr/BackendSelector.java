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
package io.btrace.instr;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chooses an {@link InstrumentationBackend} based on the class file major version. The ASM backend
 * handles versions &le; {@link AsmInstrumentationBackend#MAX_ASM_MAJOR_VERSION}. For higher
 * versions the JDK ClassFile API backend is attempted; it is loaded reflectively so there is no
 * compile-time dependency on {@code java.lang.classfile} in the main (Java 8-compiled) source set.
 *
 * <p>The {@value #BACKEND_PROPERTY} system property overrides that split. {@code classfile} sends
 * every class from Java 7 on to the ClassFile API backend when it can load (JDK 24+), and falls
 * back to ASM where it cannot. The default, {@code auto}, keeps the split by version. The property
 * is read for each class, so the agent argument {@code $btrace.instr.backend=classfile} also works
 * on attach.
 */
final class BackendSelector {
  /** System property naming the preferred backend: {@code auto} (default) or {@code classfile}. */
  static final String BACKEND_PROPERTY = "btrace.instr.backend";

  private static final Logger log = LoggerFactory.getLogger(BackendSelector.class);

  private static final InstrumentationBackend ASM = new AsmInstrumentationBackend();

  // Probes are invokedynamic calls, which need class file version 51 (Java 7). The ASM backend
  // raises older class files to 51 and recomputes every method's frames; the ClassFile API backend
  // does not change the version, so those older class files stay on ASM even when it is preferred.
  private static final int MIN_CLASS_FILE_API_MAJOR_VERSION = 51;

  // Lazily initialized: only loaded the first time a class-file version > MAX_ASM_MAJOR_VERSION is
  // seen, or the first class when the ClassFile API backend is preferred. With the default setting
  // on JDK 8-27 neither happens, so this never causes a disk read or a defineClass() failure,
  // avoiding a startup-path JAR-read that was delaying first-transform on slow CI machines and
  // intermittently pushing tests over their 10-second timeout.
  private static volatile InstrumentationBackend classFileApiBackend;
  private static volatile Throwable classFileApiFailure;
  private static volatile boolean classFileApiAttempted;
  private static volatile boolean preferenceFallbackReported;

  private BackendSelector() {}

  private static InstrumentationBackend loadClassFileApiBackend() {
    try {
      Class<?> cls =
          Class.forName(
              "io.btrace.instr.ClassFileApiBackend", true, BackendSelector.class.getClassLoader());
      return (InstrumentationBackend) cls.getDeclaredConstructor().newInstance();
    } catch (Throwable t) {
      classFileApiFailure = t;
      log.warn(
          "ClassFile API backend failed to load; class files newer than major version "
              + AsmInstrumentationBackend.MAX_ASM_MAJOR_VERSION
              + " cannot be instrumented",
          t);
      return null;
    }
  }

  private static InstrumentationBackend classFileApiBackend() {
    InstrumentationBackend cfApi = classFileApiBackend;
    if (cfApi != null || classFileApiAttempted) {
      return cfApi;
    }
    synchronized (BackendSelector.class) {
      if (!classFileApiAttempted) {
        // Publish the backend before the flag: a caller that reads the flag outside the lock
        // must never see "attempted" while the backend is still null (it would fall back to ASM).
        classFileApiBackend = loadClassFileApiBackend();
        classFileApiAttempted = true;
      }
    }
    return classFileApiBackend;
  }

  /** Whether {@value #BACKEND_PROPERTY} asks for the ClassFile API backend for every class. */
  static boolean prefersClassFileApi() {
    return isClassFileApiPreferred(System.getProperty(BACKEND_PROPERTY));
  }

  static boolean isClassFileApiPreferred(String value) {
    if (value == null) {
      return false;
    }
    String v = value.trim();
    if (v.equalsIgnoreCase("classfile")) {
      return true;
    }
    if (!v.isEmpty() && !v.equalsIgnoreCase("auto")) {
      reportOnce("Unknown " + BACKEND_PROPERTY + " value '" + value + "'; using 'auto'");
    }
    return false;
  }

  /**
   * Returns the most appropriate backend for the given class file major version.
   *
   * <p>Uses the ASM backend for versions &le; {@link
   * AsmInstrumentationBackend#MAX_ASM_MAJOR_VERSION} (71, Java 27). For higher versions uses the
   * ClassFile API backend. With {@value #BACKEND_PROPERTY}{@code =classfile}, uses the ClassFile
   * API backend for every version from 51 (Java 7) on, if it loads.
   *
   * @throws IllegalStateException if the version needs the ClassFile API backend and it failed to
   *     load; the message names the load failure, which ASM's own "unsupported class file version"
   *     error would hide
   */
  static InstrumentationBackend select(int classFileMajorVersion) {
    boolean preferClassFileApi = prefersClassFileApi();
    if (!preferClassFileApi && ASM.supports(classFileMajorVersion)) {
      return ASM;
    }
    InstrumentationBackend cfApi = classFileApiBackend();
    if (preferClassFileApi && cfApi == null) {
      reportOnce(
          BACKEND_PROPERTY
              + "=classfile needs the ClassFile API backend (JDK 24+), which is unavailable;"
              + " using ASM");
    }
    return choose(classFileMajorVersion, preferClassFileApi, cfApi, classFileApiFailure);
  }

  static InstrumentationBackend choose(
      int classFileMajorVersion,
      boolean preferClassFileApi,
      InstrumentationBackend classFileApi,
      Throwable loadFailure) {
    if (preferClassFileApi
        && classFileApi != null
        && classFileMajorVersion >= MIN_CLASS_FILE_API_MAJOR_VERSION) {
      return classFileApi;
    }
    if (ASM.supports(classFileMajorVersion)) {
      return ASM;
    }
    if (classFileApi != null) {
      return classFileApi;
    }
    throw new IllegalStateException(
        "Class file major version "
            + classFileMajorVersion
            + " needs the ClassFile API backend, which failed to load: "
            + loadFailure,
        loadFailure);
  }

  private static void reportOnce(String message) {
    if (!preferenceFallbackReported) {
      preferenceFallbackReported = true;
      log.warn(message);
    }
  }
}
