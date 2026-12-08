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
package backendbench;

import static io.btrace.core.BTraceUtils.*;

import io.btrace.core.annotations.*;

/** CALL probe on one call site of the target. */
@BTrace
public class Call {
  @OnMethod(
      clazz = "io.btrace.instr.bench.BenchTarget",
      method = "callTopLevel",
      location =
          @Location(
              value = Kind.CALL,
              clazz = "io.btrace.instr.bench.BenchTarget",
              method = "callTarget"))
  public static void handler(
      @TargetInstance Object callee,
      @TargetMethodOrField String target,
      String a,
      long b) {
    println(target);
  }
}
