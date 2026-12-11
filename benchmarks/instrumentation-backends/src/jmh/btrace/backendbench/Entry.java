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

/** ENTRY probe with the receiver and ordinary arguments, on one method of the target. */
@BTrace
public class Entry {
  @OnMethod(clazz = "io.btrace.instr.bench.BenchTarget", method = "args")
  public static void handler(@Self Object self, String a, long b, String[] c, int[] d) {
    println(a);
  }
}
