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

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;

/**
 * Speculative output: a probe can buffer what it prints and later commit or discard it, for example
 * to print a method's details only when it turns out to be slow.
 */
@ServiceDescriptor(permissions = {Permission.MESSAGING})
public interface SpeculationService {
  /** Starts a new speculation buffer and returns its id. */
  int speculation();

  /** Sends what this thread prints from now on to the speculation buffer {@code id}. */
  void speculate(int id);

  /** Sends the buffered output of speculation {@code id} to the client. */
  void commit(int id);

  /** Drops the buffered output of speculation {@code id}. */
  void discard(int id);
}
