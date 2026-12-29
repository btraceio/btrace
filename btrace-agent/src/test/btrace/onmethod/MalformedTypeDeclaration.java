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
package traces.onmethod;

import static io.btrace.core.BTraceUtils.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Self;

/** A malformed type declaration matches nothing; the other handler still works. */
@BTrace
public class MalformedTypeDeclaration {
  // The method name does not belong in the type. The handler is compared with every method.
  @OnMethod(
      clazz = "/.*\\.VarargsTarget/",
      method = "/.*/",
      type = "void varargs(java.lang.Object...)")
  public static void malformed() {
    println("malformed");
  }

  @OnMethod(clazz = "/.*\\.VarargsTarget/", method = "plain")
  public static void plain(@Self Object self, String value) {
    println("plain");
  }
}
