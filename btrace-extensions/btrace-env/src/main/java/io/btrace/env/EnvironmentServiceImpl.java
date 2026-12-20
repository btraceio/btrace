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

import io.btrace.core.comm.StringMapDataCommand;
import io.btrace.core.extensions.Extension;
import java.util.HashMap;
import java.util.Map;

/** Implementation of {@link EnvironmentService}. */
public final class EnvironmentServiceImpl extends Extension implements EnvironmentService {
  @Override
  public String getenv(String name) {
    return System.getenv(name);
  }

  @Override
  public Map<String, String> getenv() {
    return System.getenv();
  }

  @Override
  public void printEnv() {
    printMap(System.getenv());
  }

  private void printMap(Map<?, ?> map) {
    Map<String, String> text = new HashMap<>();
    for (Map.Entry<?, ?> e : map.entrySet()) {
      text.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
    }
    getContext().send(new StringMapDataCommand(null, text));
  }
}
