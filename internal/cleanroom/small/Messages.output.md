```java
package io.btrace.core;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

/** Looks up the user-facing texts of BTrace in the resource bundle {@code io.btrace.core.messages}. */
public final class Messages {
  private static final String BUNDLE_NAME = "io.btrace.core.messages";

  private static final ResourceBundle BUNDLE =
      ResourceBundle.getBundle(BUNDLE_NAME, Locale.getDefault(), Messages.class.getClassLoader());

  private Messages() {}

  /**
   * Returns the text stored under the given key.
   *
   * @param key the message key
   * @return the bundle's text for {@code key}
   * @throws java.util.MissingResourceException if the key is unknown
   */
  public static String get(String key) {
    return BUNDLE.getString(key);
  }

  /**
   * Returns the text stored under the given key, formatted with {@link MessageFormat}.
   *
   * @param key the message key
   * @param args the arguments substituted into the text
   * @return the formatted text
   * @throws java.util.MissingResourceException if the key is unknown
   */
  public static String format(String key, Object... args) {
    return MessageFormat.format(get(key), args);
  }
}
```

- The bundle is loaded in a static field initializer using `Messages.class.getClassLoader()`. If the loader is the bootstrap loader, that call returns `null`. In that case `ResourceBundle.getBundle` throws an NPE. I accepted this, because BTrace core classes are never loaded by the bootstrap loader.
- `format` calls `MessageFormat.format(get(key), args)` directly. This means the usual `MessageFormat` quoting rules apply to apostrophes in the texts.
- No caching or fallback is added beyond what `ResourceBundle` itself does. Unknown keys throw `MissingResourceException` from both methods.
