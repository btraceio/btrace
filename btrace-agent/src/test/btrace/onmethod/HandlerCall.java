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

import static io.btrace.core.BTraceUtils.println;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnMethod;

/**
 * Issue #1028: a guarded handler calling another guarded handler. The preprocessor splits each
 * handler into a guarded entry plus an unguarded body and redirects the call to the callee's body,
 * so both handlers really run.
 */
@BTrace
public class HandlerCall {

  @OnMethod(clazz = "/.*\\.OnMethodTest/", method = "noargs")
  public static void caller() {
    println("caller");
    callee();
  }

  @OnMethod(clazz = "/.*\\.OnMethodTest/", method = "noargs")
  public static void callee() {
    println("callee");
  }
}
