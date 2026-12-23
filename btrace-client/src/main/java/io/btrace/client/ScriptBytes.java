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
package io.btrace.client;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Helpers of the {@code btrace} client for getting the bytes of the tracing script submitted to the
 * agent, either from a compiled {@code .class} file or from the compiler's result.
 */
final class ScriptBytes {
  private static final Logger log = LoggerFactory.getLogger(ScriptBytes.class);

  private ScriptBytes() {}

  /**
   * Reads the whole content of the given class file.
   *
   * @param file the file to read
   * @param err where to report a read failure
   * @return the file content, or {@code null} when reading failed
   */
  static byte[] readClassFile(File file, PrintWriter err) {
    try (InputStream in = new FileInputStream(file)) {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buffer = new byte[8192];
      int read;
      while ((read = in.read(buffer)) != -1) {
        out.write(buffer, 0, read);
      }
      return out.toByteArray();
    } catch (IOException e) { // swallow: reported to the user through err
      err.println(e.getMessage());
      return null;
    }
  }

  /**
   * Returns the bytes of the only class produced by compiling a script.
   *
   * @param classes the compiler's result, class name to class bytes, or {@code null} on failure
   * @param scriptName the script name used in log messages
   * @return the bytes of the only class, or {@code null} when there is not exactly one class
   */
  static byte[] onlyClass(Map<String, byte[]> classes, String scriptName) {
    if (classes == null) {
      log.error("btrace compilation for script {} failed!", scriptName);
      return null;
    }
    if (classes.size() != 1) {
      log.error("no classes or more than one class in script {}", scriptName);
      return null;
    }
    return classes.values().iterator().next();
  }
}
