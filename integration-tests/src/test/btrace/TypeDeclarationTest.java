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
package btrace;

import static io.btrace.core.BTraceUtils.*;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.ProbeMethodName;

/** One varargs type declaration, one malformed one, and a handler that must work regardless. */
@BTrace
public class TypeDeclarationTest {
  @OnMethod(
      clazz = "resources.TypeDeclarationTarget",
      method = "varargs",
      type = "void (java.lang.Object...)")
  public static void onVarargs() {
    println("varargs matched");
  }

  @OnMethod(
      clazz = "resources.TypeDeclarationTarget",
      method = "startWork",
      location =
          @Location(
              value = Kind.CALL,
              clazz = "resources.TypeDeclarationTarget",
              method = "/.*/",
              type = "void (java.lang.Object...)"))
  public static void onVarargsCall() {
    println("call type matched");
  }

  @OnMethod(
      clazz = "resources.TypeDeclarationTarget",
      method = "@java.lang.Deprecated",
      type = "void (java.lang.String)")
  public static void onAnnotated(@ProbeMethodName String method) {
    println(strcat("annotated ", method));
  }

  // No parameter list. The handler is compared with every method of the class.
  @OnMethod(clazz = "resources.TypeDeclarationTarget", method = "/.*/", type = "void")
  public static void onMalformed() {
    println("malformed matched");
  }

  @OnMethod(clazz = "resources.TypeDeclarationTarget", method = "plain")
  public static void onPlain() {
    println("plain matched");
  }
}
