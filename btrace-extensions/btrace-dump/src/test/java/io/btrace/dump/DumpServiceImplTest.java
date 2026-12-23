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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ObjectInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DumpServiceImplTest {
  @TempDir Path dir;

  private DumpServiceImpl dump() throws Exception {
    DumpServiceImpl dump = new DumpServiceImpl();
    RecordingContext ctx = new RecordingContext();
    ctx.dir = dir;
    dump.initialize(ctx);
    return dump;
  }

  @Test
  void serializesToTheResolvedFile() throws Exception {
    dump().serialize("hello", "obj.ser");
    try (ObjectInputStream in =
        new ObjectInputStream(Files.newInputStream(dir.resolve("obj.ser")))) {
      assertEquals("hello", in.readObject());
    }
  }

  @Test
  void dumpsTheHeapToTheResolvedFile() throws Exception {
    dump().dumpHeap("heap.hprof");
    assertTrue(Files.size(dir.resolve("heap.hprof")) > 0);
  }
}
