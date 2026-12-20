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
package io.btrace.core;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * Looks up the user-facing texts of BTrace in the resource bundle {@code io.btrace.core.messages}.
 */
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
