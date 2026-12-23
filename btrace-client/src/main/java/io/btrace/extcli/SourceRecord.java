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
package io.btrace.extcli;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * {@code .btracex-source} in an installed extension's directory: where the extension came from, how
 * it was checked, and how its license was accepted. Written by {@code btracex install}; read by
 * {@code list}, {@code inspect} and later installs of the same id.
 */
final class SourceRecord {
  static final String FILE = ".btracex-source";

  static final String ORIGIN = "origin";
  static final String SHA256 = "sha256";
  static final String VERIFIED = "verified";
  static final String LICENSE = "license";
  static final String LICENSE_ACCEPTED = "license.accepted";
  static final String INSTALLED = "installed";

  private SourceRecord() {}

  static void write(Path extensionDir, Properties p) throws IOException {
    try (OutputStream out = Files.newOutputStream(extensionDir.resolve(FILE))) {
      p.store(out, "Written by btracex install");
    }
  }

  /** The record of {@code extensionDir}, or {@code null} when it has none. */
  static Properties read(Path extensionDir) throws IOException {
    Path f = extensionDir.resolve(FILE);
    if (!Files.isRegularFile(f)) {
      return null;
    }
    Properties p = new Properties();
    try (InputStream in = Files.newInputStream(f)) {
      p.load(in);
    }
    return p;
  }
}
