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
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.TargetMethodOrField;
import io.btrace.core.annotations.Where;

/**
 * Selects the called method by its type alone: every handler accepts any method name. One handler
 * per point, as the backends run several in different orders.
 */
@BTrace
public class CallTypeDeclaration {
  @OnMethod(
      clazz = "/.*\\.VarargsTarget/",
      method = "caller",
      location =
          @Location(
              value = Kind.CALL,
              where = Where.BEFORE,
              clazz = "/.*\\.VarargsTarget/",
              method = "/.*/",
              type = "void (java.lang.Object...)"))
  public static void beforeVarargs(@TargetMethodOrField String called) {
    println("beforeVarargs");
  }

  @OnMethod(
      clazz = "/.*\\.VarargsTarget/",
      method = "caller",
      location =
          @Location(
              value = Kind.CALL,
              where = Where.AFTER,
              clazz = "/.*\\.VarargsTarget/",
              method = "/.*/",
              type = "void (java.lang.String)"))
  public static void afterPlain(@TargetMethodOrField String called) {
    println("afterPlain");
  }

  @OnMethod(
      clazz = "/.*\\.VarargsTarget/",
      method = "caller",
      location =
          @Location(
              value = Kind.CALL,
              where = Where.AFTER,
              clazz = "/.*\\.VarargsTarget/",
              method = "/.*/",
              type = "([Ljava/lang/Object;)V"))
  public static void byDescriptor(@TargetMethodOrField String called) {
    println("byDescriptor");
  }

  @OnMethod(
      clazz = "/.*\\.VarargsTarget/",
      method = "caller",
      location =
          @Location(
              value = Kind.CALL,
              clazz = "/.*\\.VarargsTarget/",
              method = "/.*/",
              type = "/.*String;\\)V/"))
  public static void byRegex(@TargetMethodOrField String called) {
    println("byRegex");
  }

  @OnMethod(
      clazz = "/.*\\.VarargsTarget/",
      method = "caller",
      location =
          @Location(
              value = Kind.CALL,
              where = Where.BEFORE,
              clazz = "/.*\\.VarargsTarget/",
              method = "/.*/",
              type = "void name(java.lang.Object...)"))
  public static void malformed(@TargetMethodOrField String called) {
    println("malformed");
  }
}
