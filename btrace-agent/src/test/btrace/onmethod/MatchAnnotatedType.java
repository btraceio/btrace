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
import io.btrace.core.annotations.ProbeMethodName;

/** An annotation pattern selects only the annotated methods that also have the declared type. */
@BTrace
public class MatchAnnotatedType {
  @OnMethod(clazz = "/.*\\.AnnotatedTarget/", method = "@java.lang.Deprecated", type = "void (java.lang.String)")
  public static void byName(@ProbeMethodName String method) {
    println("byName");
  }

  @OnMethod(clazz = "/.*\\.AnnotatedTarget/", method = "@/.*\\.Deprecated/", type = "void (int)")
  public static void byRegex(@ProbeMethodName String method) {
    println("byRegex");
  }

  @OnMethod(clazz = "/.*\\.AnnotatedTarget/", method = "@java.lang.Deprecated", type = "void")
  public static void malformed(@ProbeMethodName String method) {
    println("malformed");
  }
}
