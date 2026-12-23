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
package io.btrace.env;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.btrace.core.comm.StringMapDataCommand;
import org.junit.jupiter.api.Test;

class EnvironmentServiceImplTest {
  @Test
  void readsAndPrintsTheEnvironment() throws Exception {
    EnvironmentServiceImpl env = new EnvironmentServiceImpl();
    RecordingContext ctx = new RecordingContext();
    env.initialize(ctx);
    String key = System.getenv().keySet().iterator().next();
    assertEquals(System.getenv(key), env.getenv(key));
    assertEquals(System.getenv(), env.getenv());
    env.printEnv();
    assertEquals(System.getenv(), ((StringMapDataCommand) ctx.sent.get(0)).getData());
  }
}
