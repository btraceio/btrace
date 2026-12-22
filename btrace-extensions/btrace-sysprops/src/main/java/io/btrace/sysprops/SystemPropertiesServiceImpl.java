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

import io.btrace.core.comm.StringMapDataCommand;
import io.btrace.core.extensions.Extension;
import io.btrace.core.extensions.SafeValues;
import java.lang.management.ManagementFactory;
import java.lang.management.RuntimeMXBean;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Implementation of {@link SystemPropertiesService}. */
public final class SystemPropertiesServiceImpl extends Extension
    implements SystemPropertiesService {
  @Override
  public String property(String key) {
    Properties p = jdkProperties();
    return p != null ? p.getProperty(key) : null;
  }

  @Override
  public Properties properties() {
    return System.getProperties();
  }

  @Override
  public void printProperties() {
    Properties p = jdkProperties();
    if (p == null) {
      getContext()
          .send(
              "System properties not read: the application replaced them with an instance of "
                  + System.getProperties().getClass().getName());
      return;
    }
    printMap(p);
  }

  /**
   * The system properties when they are a plain {@code java.util.Properties}, or {@code null} when
   * the application has installed its own subclass with {@code System.setProperties}, whose methods
   * are application code. Reading or locking that object would run it, so {@link #property}, {@link
   * #classPath} and {@link #libraryPath} then return {@code null} and {@link #printProperties} says
   * why it printed nothing.
   */
  private static Properties jdkProperties() {
    Properties p = System.getProperties();
    return p.getClass() == Properties.class ? p : null;
  }

  @Override
  public List<String> vmArguments() {
    return runtime().getInputArguments();
  }

  @Override
  public void printVmArguments() {
    getContext().send(String.valueOf(vmArguments()));
  }

  @Override
  public String vmVersion() {
    return runtime().getVmVersion();
  }

  @Override
  public boolean isBootClassPathSupported() {
    return runtime().isBootClassPathSupported();
  }

  @Override
  public String bootClassPath() {
    return runtime().getBootClassPath();
  }

  @Override
  public String classPath() {
    return property("java.class.path");
  }

  @Override
  public String libraryPath() {
    return property("java.library.path");
  }

  private static RuntimeMXBean runtime() {
    return ManagementFactory.getRuntimeMXBean();
  }

  /**
   * Sends the entries as text. The map is locked while it is read: on JDK 8 {@code Properties} is a
   * {@code Hashtable}, whose iterator fails if another thread changes it meanwhile.
   */
  @SuppressWarnings("SynchronizationOnLocalVariableOrMethodParameter")
  private void printMap(Map<?, ?> map) {
    Map<String, String> text = new HashMap<>();
    synchronized (map) {
      for (Map.Entry<?, ?> e : map.entrySet()) {
        text.put(asText(e.getKey()), asText(e.getValue()));
      }
    }
    getContext().send(new StringMapDataCommand(null, text));
  }

  private static String asText(Object o) {
    return SafeValues.str(o);
  }
}
