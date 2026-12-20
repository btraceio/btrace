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
package io.btrace;

import io.btrace.core.extensions.ExtensionValue;

/**
 * Converts values to text without running application code, so that tracing scripts can safely
 * produce text while the traced application is running.
 */
final class DslStrings {

  private DslStrings() {}

  /**
   * Returns a safe textual form of {@code value}. Only objects of bootstrap-loaded classes and
   * {@link ExtensionValue}s (such as the handles extension services return) are asked for their
   * {@code toString()}. Enum constants of other classes give their name. Any other object gives its
   * identity form.
   *
   * @param value the value to convert, may be {@code null}
   * @return the text for {@code value}, never {@code null}
   */
  static String str(Object value) {
    if (value == null) {
      return "null";
    }
    if (value instanceof String) {
      return (String) value;
    }
    Class<?> clazz = value.getClass();
    if (clazz.getClassLoader() == null || value instanceof ExtensionValue) {
      try {
        String s = value.toString();
        return s != null ? s : "null";
      } catch (NullPointerException e) {
        return "null";
      }
    }
    if (value instanceof Enum) {
      return ((Enum<?>) value).name();
    }
    return identityStr(value);
  }

  /**
   * Returns the elements of {@code values} converted with {@link #str(Object)}, separated by {@code
   * ", "} and enclosed in square brackets. Nested arrays are not expanded.
   *
   * @param values the array to convert, may be {@code null}
   * @return the text for {@code values}, never {@code null}
   */
  static String str(Object[] values) {
    if (values == null) {
      return "null";
    }
    int length = values.length;
    if (length == 0) {
      return "[]";
    }
    StringBuilder sb = new StringBuilder(2 + length * 8);
    sb.append('[');
    for (int i = 0; i < length; i++) {
      if (i > 0) {
        sb.append(", ");
      }
      sb.append(str(values[i]));
    }
    return sb.append(']').toString();
  }

  /**
   * Returns the binary class name of {@code value}, an at sign, and the lowercase hexadecimal
   * identity hash code, without running any of the object's code.
   *
   * @param value the value to describe, may be {@code null}
   * @return the identity text for {@code value}, never {@code null}
   */
  static String identityStr(Object value) {
    if (value == null) {
      return "null";
    }
    return value.getClass().getName() + "@" + Integer.toHexString(System.identityHashCode(value));
  }
}
