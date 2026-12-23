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
package io.btrace.extension.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileSystemExtensionRepositoryTest {
  @TempDir Path dir;

  /**
   * Which of several matching jars the file system lists first is not defined, and on Windows the
   * match ignores case: an extension directory with more than one is refused, not guessed at.
   */
  @Test
  void aDirectoryWithMoreThanOneApiJarIsRefused() throws IOException {
    assertNull(FileSystemExtensionRepository.findOnlyJar(dir, "*-api.jar"));
    Files.write(dir.resolve("x-1.0-api.jar"), new byte[0]);
    assertEquals(
        dir.resolve("x-1.0-api.jar"), FileSystemExtensionRepository.findOnlyJar(dir, "*-api.jar"));
    Files.write(dir.resolve("y-1.0-api.jar"), new byte[0]);
    IOException e =
        assertThrows(
            IOException.class, () -> FileSystemExtensionRepository.findOnlyJar(dir, "*-api.jar"));
    assertTrue(e.getMessage().contains("More than one *-api.jar"), e.getMessage());
  }

  /** BTrace-Extension-Impl names a jar beside the api jar, never one in another directory. */
  @Test
  void anImplementationNameMustBeAPlainFileName() {
    assertTrue(FileSystemExtensionRepository.isPlainFileName("x-1.0-impl.jar"));
    for (String bad :
        new String[] {"", ".", "..", "../y/y-impl.jar", "lib/x-impl.jar", "..\\y.jar", "C:x.jar"}) {
      assertFalse(FileSystemExtensionRepository.isPlainFileName(bad), bad);
    }
  }
}
