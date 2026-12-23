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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.comm.StringMapDataCommand;
import java.lang.management.ManagementFactory;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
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

  @Test
  void printingPropertiesNeverRunsApplicationToString() throws Exception {
    AppValue value = new AppValue();
    System.getProperties().put("btrace.test.appValue", value);
    try {
      SystemPropertiesServiceImpl sp = new SystemPropertiesServiceImpl();
      RecordingContext ctx = new RecordingContext();
      sp.initialize(ctx);
      sp.printProperties();
      String text = ((StringMapDataCommand) ctx.sent.get(0)).getData().get("btrace.test.appValue");
      assertFalse(value.called, "toString() of an application object was called");
      assertTrue(text.startsWith(AppValue.class.getName() + "@"), text);
    } finally {
      System.getProperties().remove("btrace.test.appValue");
    }
  }

  /**
   * An application can install its own Properties subclass, whose methods would run inside the
   * probe and whose monitor it would lock: the service reads nothing from it.
   */
  @Test
  void propertiesTheApplicationReplacedAreNotRead() throws Exception {
    Properties original = System.getProperties();
    AppProperties app = new AppProperties(original);
    System.setProperties(app);
    try {
      SystemPropertiesServiceImpl sp = new SystemPropertiesServiceImpl();
      RecordingContext ctx = new RecordingContext();
      sp.initialize(ctx);
      assertNull(sp.property("java.version"));
      assertNull(sp.classPath());
      sp.printProperties();
      assertTrue(
          String.valueOf(ctx.sent.get(0)).contains(AppProperties.class.getName()),
          String.valueOf(ctx.sent.get(0)));
      assertFalse(app.called, "a method of the application's Properties ran");
    } finally {
      System.setProperties(original);
    }
  }

  /** Records calls, from the thread that made it, to the methods the service would use. */
  private static final class AppProperties extends Properties {
    private final Thread owner = Thread.currentThread();
    volatile boolean called;

    AppProperties(Properties from) {
      putAll(from);
    }

    @Override
    public String getProperty(String key) {
      called |= Thread.currentThread() == owner;
      return super.getProperty(key);
    }

    @Override
    public Set<Map.Entry<Object, Object>> entrySet() {
      called |= Thread.currentThread() == owner;
      return super.entrySet();
    }
  }

  /** An application object whose toString() must not run inside a probe. */
  private static final class AppValue {
    boolean called;

    @Override
    public String toString() {
      called = true;
      return "app";
    }
  }
}
