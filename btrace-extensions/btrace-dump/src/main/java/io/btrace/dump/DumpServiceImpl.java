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
package io.btrace.dump;

import com.sun.management.HotSpotDiagnosticMXBean;
import io.btrace.core.extensions.Extension;
import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;

/** Implementation of {@link DumpService}. */
public final class DumpServiceImpl extends Extension implements DumpService {
  @Override
  public void dumpHeap(String fileName) {
    dumpHeap(fileName, true);
  }

  @Override
  public void dumpHeap(String fileName, boolean live) {
    String path = getContext().resolveFileName(fileName);
    try {
      ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).dumpHeap(path, live);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @Override
  public void serialize(Object object, String fileName) {
    if (!(object instanceof Serializable)) {
      throw new IllegalArgumentException(
          "not serializable: " + (object == null ? "null" : object.getClass().getName()));
    }
    String path = getContext().resolveFileName(fileName);
    try (ObjectOutputStream out =
        new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(path)))) {
      out.writeObject(object);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
