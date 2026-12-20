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

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;

/**
 * Writes heap dumps and serialized objects to files. Privileged: it writes to the disk of the
 * traced application's host.
 *
 * <p>A file name may not contain a directory. Files are written under {@code btrace<argument>/
 * <script class>/} in the traced JVM's working directory, the same place as other BTrace output
 * files.
 */
@ServiceDescriptor(permissions = {Permission.FILE_WRITE})
public interface DumpService {
  /** Dumps the live objects of the heap to the file; the name must end in {@code .hprof}. */
  void dumpHeap(String fileName);

  /** Dumps the heap, only live objects if {@code live}; the name must end in {@code .hprof}. */
  void dumpHeap(String fileName, boolean live);

  /**
   * Writes the object to the file with Java serialization. The object must be {@link
   * java.io.Serializable}; the parameter is declared {@code Object} because service signatures may
   * not use {@code java.io} types.
   *
   * @throws IllegalArgumentException if the object is not serializable
   */
  void serialize(Object object, String fileName);
}
