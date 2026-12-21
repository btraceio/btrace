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
    return System.getProperty(key);
  }

  @Override
  public Properties properties() {
    return System.getProperties();
  }

  @Override
  public void printProperties() {
    printMap(System.getProperties());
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
    return System.getProperty("java.class.path");
  }

  @Override
  public String libraryPath() {
    return System.getProperty("java.library.path");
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

  /**
   * A key or value as text without running application code: {@code toString()} is called only on
   * classes of the JDK (the bootstrap class loader); any other object becomes its class name and
   * identity hash.
   */
  private static String asText(Object o) {
    if (o == null || o.getClass().getClassLoader() == null) {
      return String.valueOf(o);
    }
    return o.getClass().getName() + "@" + Integer.toHexString(System.identityHashCode(o));
  }
}
