```java
package io.btrace.compiler;

import java.io.ByteArrayOutputStream;
import java.io.File;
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
import javax.tools.SimpleJavaFileObject;

/**
 * A file manager that compiles sources held in strings and keeps the produced class files in
 * memory. Everything else is delegated to the wrapped file manager.
 */
public final class MemoryJavaFileManager extends ForwardingJavaFileManager<JavaFileManager> {
  private static final String UNNAMED_SOURCE_URI = "mfm:///org/openjdk/btrace/script/java/java_source";

  private Map<String, byte[]> compiled;

  /**
   * Creates a new memory file manager.
   *
   * @param fileManager the file manager to delegate to
   */
  public MemoryJavaFileManager(JavaFileManager fileManager) {
    super(fileManager);
    compiled = new HashMap<>();
  }

  static JavaFileObject makeStringSource(String name, String code) {
    return new InlineSource(name, code);
  }

  static URI toURI(String name) {
    File file = new File(name);
    if (file.exists()) {
      return file.toURI();
    }
    try {
      return URI.create("mfm:///" + name);
    } catch (Exception e) {
      return URI.create(UNNAMED_SOURCE_URI);
    }
  }

  /**
   * Returns the map of compiled classes.
   *
   * @return the map from binary class name to class file bytes
   */
  public Map<String, byte[]> getClassBytes() {
    return compiled;
  }

  /**
   * Discards the compiled classes by starting a new, empty class map. The delegate is not
   * closed.
   *
   * @throws IOException never
   */
  @Override
  public void close() throws IOException {
    compiled = new HashMap<>();
  }

  /**
   * Does nothing.
   *
   * @throws IOException never
   */
  @Override
  public void flush() throws IOException {}

  /**
   * Returns an in-memory class file for class output; otherwise delegates.
   *
   * @param location the output location
   * @param className the binary class name
   * @param kind the kind of file
   * @param sibling a hint for placement, may be null
   * @return the file object for output
   * @throws IOException if the delegate fails
   */
  @Override
  public JavaFileObject getJavaFileForOutput(
      JavaFileManager.Location location,
      String className,
      JavaFileObject.Kind kind,
      FileObject sibling)
      throws IOException {
    if (kind == JavaFileObject.Kind.CLASS) {
      return new CompiledClassFile(className, compiled);
    }
    return super.getJavaFileForOutput(location, className, kind, sibling);
  }

  private static final class InlineSource extends SimpleJavaFileObject {
    private final String text;

    InlineSource(String name, String code) {
      super(toURI(name), JavaFileObject.Kind.SOURCE);
      this.text = code;
    }

    @Override
    public CharSequence getCharContent(boolean ignoreErrors) {
      return text;
    }

    @Override
    public Reader openReader(boolean ignoreErrors) {
      return new StringReader(text);
    }
  }

  private static final class CompiledClassFile extends SimpleJavaFileObject {
    private final String binaryName;
    private final Map<String, byte[]> target;

    CompiledClassFile(String name, Map<String, byte[]> target) {
      super(toURI(name), JavaFileObject.Kind.CLASS);
      this.binaryName = name;
      this.target = target;
    }

    @Override
    public OutputStream openOutputStream() {
      return new CapturingStream(target, binaryName);
    }
  }

  private static final class CapturingStream extends ByteArrayOutputStream {
    private final Map<String, byte[]> sink;
    private final String key;

    CapturingStream(Map<String, byte[]> sink, String key) {
      this.sink = sink;
      this.key = key;
    }

    @Override
    public void close() throws IOException {
      super.close();
      sink.put(key, toByteArray());
    }
  }
}
```

- `UNNAMED_SOURCE_URI` is a `String`. `toURI` catches any exception from `URI.create`, which covers the `IllegalArgumentException` thrown for invalid names, and then returns `URI.create(UNNAMED_SOURCE_URI)`.
- `CompiledClassFile` holds the map object that `compiled` refers to when the class file is created. Bytes written after `close()` swaps in a new map go into the old map. This follows from the spec saying the old map "is left as it was".
- Closing a `CapturingStream` stores its bytes every time it is called. Closing the same stream twice stores the same bytes again under the same name, which has no visible effect.
- `CapturingStream` is declared `private static final` to match the other nested types.
