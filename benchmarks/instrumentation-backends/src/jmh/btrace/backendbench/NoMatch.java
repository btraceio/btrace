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

/** Matches no class: measures the cost of rejecting a class, the common case in an agent. */
@BTrace
public class NoMatch {
  @OnMethod(clazz = "com.example.DoesNotExist", method = "nope")
  public static void handler(@ProbeMethodName String pmn) {
    println(pmn);
  }
}
