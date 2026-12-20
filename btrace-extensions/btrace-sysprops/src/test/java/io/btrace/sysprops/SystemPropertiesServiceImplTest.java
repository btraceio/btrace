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
package io.btrace.sysprops;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.btrace.core.comm.StringMapDataCommand;
import java.lang.management.ManagementFactory;
import org.junit.jupiter.api.Test;

class SystemPropertiesServiceImplTest {
  @Test
  void readsProperties() {
    SystemPropertiesServiceImpl sp = new SystemPropertiesServiceImpl();
    assertEquals(System.getProperty("java.version"), sp.property("java.version"));
    assertEquals(System.getProperty("java.class.path"), sp.classPath());
    assertEquals(System.getProperty("java.library.path"), sp.libraryPath());
    assertEquals(ManagementFactory.getRuntimeMXBean().getInputArguments(), sp.vmArguments());
  }

  @Test
  void printsPropertiesAndArguments() throws Exception {
    SystemPropertiesServiceImpl sp = new SystemPropertiesServiceImpl();
    RecordingContext ctx = new RecordingContext();
    sp.initialize(ctx);
    sp.printProperties();
    sp.printVmArguments();
    assertEquals(
        System.getProperty("java.version"),
        ((StringMapDataCommand) ctx.sent.get(0)).getData().get("java.version"));
    assertEquals(String.valueOf(sp.vmArguments()), ctx.sent.get(1));
  }
}
