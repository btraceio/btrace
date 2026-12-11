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
package io.btrace.qe.probe;

import static io.btrace.core.BTraceUtils.println;

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.OnError;
import io.btrace.core.annotations.OnTimer;

/**
 * Issue #1028: a guarded handler calling another guarded handler. The {@code @OnError} handler
 * never fires on its own in a healthy probe, so a "report" line can only come from {@code tick}
 * calling it - and it only really runs because the preprocessor redirects that call past the
 * callee's re-entrancy guard into the callee's body.
 */
@BTrace
public class HandlerCallProbe {

  @OnTimer(300)
  public static void tick() {
    println("tick");
    report();
  }

  @OnError
  public static void report() {
    println("report");
  }
}
