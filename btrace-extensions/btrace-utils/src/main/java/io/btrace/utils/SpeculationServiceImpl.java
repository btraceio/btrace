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
package io.btrace.utils;

import io.btrace.core.extensions.Extension;

/** Implementation of {@link SpeculationService}: the runtime keeps the buffers. */
public final class SpeculationServiceImpl extends Extension implements SpeculationService {
  @Override
  public int speculation() {
    return getContext().speculation();
  }

  @Override
  public void speculate(int id) {
    getContext().speculate(id);
  }

  @Override
  public void commit(int id) {
    getContext().commitSpeculation(id);
  }

  @Override
  public void discard(int id) {
    getContext().discardSpeculation(id);
  }
}
