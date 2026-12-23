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
package io.btrace.instr;

import org.objectweb.asm.Type;

/**
 * Checks whether the parameter types of a probe handler can accept the values available at an
 * instrumented call site.
 */
final class ArgumentTypes {
  private ArgumentTypes() {}

  static boolean isAssignable(Type[] to, Type[] from, ClassLoader cl, boolean exactTypeCheck) {
    if (to.length != from.length) {
      return false;
    }
    for (int i = 0; i < to.length; i++) {
      if (!accepts(to[i], from[i], cl, exactTypeCheck)) {
        return false;
      }
    }
    return true;
  }

  private static boolean accepts(Type to, Type from, ClassLoader cl, boolean exactTypeCheck) {
    if (to.equals(from)) {
      return true;
    }
    if (TypeUtils.isAnyType(to)) {
      int sort = from.getSort();
      if (sort == Type.OBJECT || sort == Type.ARRAY || TypeUtils.isPrimitive(from)) {
        return true;
      }
    }
    return InstrumentUtils.isAssignable(to, from, cl, exactTypeCheck);
  }
}
