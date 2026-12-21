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
package io.btrace.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.ArgsMap;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Pins how a script's output file name is turned into a path below the working directory. */
class ResolveFileNameCharacterizationTest {
  private static final String CLS = "ResolveFileNameCharacterization";
  private static final char S = File.separatorChar;
  private final List<String> created = new ArrayList<>();

  private String resolve(ArgsMap args, String name) {
    BTraceRuntimeImpl_8 runtime = new BTraceRuntimeImpl_8(CLS, args, cmd -> {}, null);
    try {
      String path = runtime.resolveFileName(name);
      if (path.startsWith("." + S)) {
        created.add(path.substring(2, path.indexOf(S, 2)));
      }
      return path;
    } finally {
      runtime.handleExit(0);
    }
  }

  private static ArgsMap first(String key, String value) {
    Map<String, String> m = new LinkedHashMap<>();
    m.put(key, value);
    m.put("second", "ignored");
    return new ArgsMap(m);
  }

  @AfterEach
  void removeDirectories() throws IOException {
    for (String top : created) {
      Path p = Paths.get(top);
      if (Files.exists(p)) {
        try (Stream<Path> s = Files.walk(p)) {
          s.sorted(Comparator.reverseOrder()).forEach(q -> q.toFile().delete());
        }
      }
    }
  }

  @Test
  void withoutArgumentsTheFileGoesToBtraceSlashClassName() {
    String path = resolve(new ArgsMap(), "out.txt");
    assertEquals("." + S + "btrace" + S + CLS + S + "out.txt", path);
    assertTrue(new File("btrace" + S + CLS).isDirectory());
    assertFalse(new File(path).exists());
  }

  @Test
  void theFirstArgumentIsSanitizedAndAppended() {
    assertEquals(
        "." + S + "btracerun_1_x_y_z" + S + CLS + S + "f", resolve(first("run 1", "x/y\\z"), "f"));
    assertTrue(new File("btracerun_1_x_y_z" + S + CLS).isDirectory());
  }

  @Test
  void aKeyWithoutValueIsUsedAlone() {
    assertEquals("." + S + "btracemode" + S + CLS + S + "f", resolve(first("mode", null), "f"));
  }

  @Test
  void runsOfUnderscoresCollapseAndOtherCharactersBecomeUnderscores() {
    assertEquals(
        "." + S + "btrace_a..b--_" + S + CLS + S + "f",
        resolve(first("__a..b--\u00e9", null), "f"));
  }

  @Test
  void anEmptyFirstArgumentAddsNothing() {
    assertEquals("." + S + "btrace" + S + CLS + S + "f", resolve(first("", null), "f"));
  }

  @Test
  void theNameIsKeptAsGiven() {
    assertEquals("." + S + "btrace" + S + CLS + S + "a b?.txt", resolve(new ArgsMap(), "a b?.txt"));
  }

  @Test
  void directoriesAreRejectedBeforeAnythingIsCreated() {
    created.add("btracerejected");
    IllegalArgumentException e =
        assertThrows(
            IllegalArgumentException.class,
            () -> resolve(first("rejected", null), "sub" + S + "f"));
    assertEquals("directories are not allowed", e.getMessage());
    assertFalse(new File("btracerejected").exists());
  }
}
