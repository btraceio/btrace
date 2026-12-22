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

import io.btrace.core.extensions.SafeValues;

/**
 * Converts values to text without running application code, so that tracing scripts can safely
 * produce text while the traced application is running. The rules are {@link SafeValues}'.
 */
final class DslStrings {

  private DslStrings() {}

  /**
   * Returns a safe textual form of {@code value}: values and describable JDK objects describe
   * themselves, enum constants give their name, arrays and plain JDK collections are listed element
   * by element, and any other object, a JDK wrapper around application data included, gives its
   * identity form. See {@link SafeValues#str(Object)}.
   *
   * @param value the value to convert, may be {@code null}
   * @return the text for {@code value}, never {@code null}
   */
  static String str(Object value) {
    return SafeValues.str(value);
  }

  /**
   * Returns the elements of {@code values} converted with {@link #str(Object)}, separated by {@code
   * ", "} and enclosed in square brackets.
   *
   * @param values the array to convert, may be {@code null}
   * @return the text for {@code values}, never {@code null}
   */
  static String str(Object[] values) {
    return SafeValues.str(values);
  }

  /**
   * Returns the binary class name of {@code value}, an at sign, and the lowercase hexadecimal
   * identity hash code, without running any of the object's code.
   *
   * @param value the value to describe, may be {@code null}
   * @return the identity text for {@code value}, never {@code null}
   */
  static String identityStr(Object value) {
    return SafeValues.identityStr(value);
  }
}
