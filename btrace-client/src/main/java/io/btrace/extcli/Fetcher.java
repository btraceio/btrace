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
import java.nio.file.Path;
import java.util.Map;

/** Network access for {@code btracex install}; replaced in tests. */
interface Fetcher {
  /**
   * Downloads {@code url} into a new temporary file.
   *
   * @throws IOException when the URL is not https, or the server does not answer 200
   */
  Path download(String url, Map<String, String> headers) throws IOException;

  /**
   * Reads a small text resource, such as a checksum file or an API response.
   *
   * @return the body, or {@code null} when the server answers 404
   * @throws IOException when the URL is not https, or for any other status
   */
  String text(String url, Map<String, String> headers) throws IOException;
}
