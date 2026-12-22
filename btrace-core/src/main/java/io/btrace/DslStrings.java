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

  /**
   * Returns the arguments of a {@code printf} as {@link String#format} may be given them without
   * running application code. {@code %s} calls an argument's {@code toString}, or {@code formatTo}
   * if it is {@link java.util.Formattable}, and {@code %h} its {@code hashCode}. So values and
   * describable JDK objects (see {@link SafeValues#isSafeKey}) stay as they are, numbers and dates
   * for their conversions; enum constants, whose {@code toString} may be overridden, become their
   * name; and any other object becomes its {@link #str(Object)} text.
   *
   * @param args the arguments, may be {@code null}
   * @return the arguments to format, {@code null} for {@code null}
   */
  static Object[] formatArgs(Object[] args) {
    if (args == null) {
      return null;
    }
    Object[] out = new Object[args.length];
    for (int i = 0; i < args.length; i++) {
      Object a = args[i];
      if (a instanceof Enum) {
        out[i] = ((Enum<?>) a).name();
      } else if (SafeValues.isSafeKey(a)) {
        out[i] = a;
      } else {
        out[i] = SafeValues.str(a);
      }
    }
    return out;
  }
}
