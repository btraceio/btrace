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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.Reader;
import java.io.StringReader;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.JavaFileObject.Kind;
import javax.tools.SimpleJavaFileObject;

/**
 * A file manager that compiles sources held in strings and keeps the generated class files in
 * memory. All other operations are delegated to the wrapped file manager.
 */
public final class MemoryJavaFileManager extends ForwardingJavaFileManager<JavaFileManager> {

  private static final String FALLBACK_URI = "mfm:///org/openjdk/btrace/script/java/java_source";

  private Map<String, byte[]> classBytes;

  /**
   * Creates a file manager delegating to the given one, starting with no class files.
   *
   * @param fileManager the file manager to delegate to
   */
  public MemoryJavaFileManager(JavaFileManager fileManager) {
    super(fileManager);
    classBytes = new HashMap<>();
  }

  static JavaFileObject makeStringSource(String name, String code) {
    return new StringInputBuffer(name, code);
  }

  static URI toURI(String name) {
    File file = new File(name);
    if (file.exists()) {
      return file.toURI();
    }
    try {
      return URI.create("mfm:///" + name);
    } catch (IllegalArgumentException e) {
      return URI.create(FALLBACK_URI);
    }
  }

  /**
   * Returns the map of compiled classes, keyed by binary class name.
   *
   * @return the current class map
   */
  public Map<String, byte[]> getClassBytes() {
    return classBytes;
  }

  /**
   * Discards the collected class files by starting a new empty class map. The delegate is not
   * closed.
   *
   * @throws IOException never
   */
  @Override
  public void close() throws IOException {
    classBytes = new HashMap<>();
  }

  /**
   * Does nothing.
   *
   * @throws IOException never
   */
  @Override
  public void flush() throws IOException {}

  /**
   * Returns an in-memory class file object for class output, otherwise the delegate's result.
   *
   * @param location the output location
   * @param className the binary class name
   * @param kind the kind of file
   * @param sibling a hint for placement, may be {@code null}
   * @return the file object for output
   * @throws IOException if the delegate fails
   */
  @Override
  public JavaFileObject getJavaFileForOutput(
      JavaFileManager.Location location, String className, Kind kind, FileObject sibling)
      throws IOException {
    if (kind == Kind.CLASS) {
      return new ClassOutputBuffer(className);
    }
    return super.getJavaFileForOutput(location, className, kind, sibling);
  }

  private static final class StringInputBuffer extends SimpleJavaFileObject {
    private final String code;

    StringInputBuffer(String name, String code) {
      super(toURI(name), Kind.SOURCE);
      this.code = code;
    }

    @Override
    public CharSequence getCharContent(boolean ignoreEncodingErrors) {
      return code;
    }

    @Override
    public Reader openReader(boolean ignoreEncodingErrors) {
      return new StringReader(code);
    }
  }

  private final class ClassOutputBuffer extends SimpleJavaFileObject {
    private final String name;

    ClassOutputBuffer(String name) {
      super(toURI(name), Kind.CLASS);
      this.name = name;
    }

    @Override
    public OutputStream openOutputStream() {
      return new FilterOutputStream(new ByteArrayOutputStream()) {
        @Override
        public void write(byte[] b, int off, int len) throws IOException {
          out.write(b, off, len);
        }

        @Override
        public void close() throws IOException {
          out.close();
          ByteArrayOutputStream bos = (ByteArrayOutputStream) out;
          classBytes.put(name, bos.toByteArray());
        }
      };
    }
  }
}
