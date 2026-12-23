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
package io.btrace.core.annotations;

/**
 * Tells whether a handler runs just before or just after the place in the probed method that a
 * {@link Location} describes.
 *
 * <p>Use it as the value of {@link Location#where()}, for example {@code @Location(value =
 * Kind.CALL, clazz = "/.*&#47;", method = "/.*&#47;", where = Where.AFTER)}.
 *
 * @see Location
 * @see Kind
 */
public enum Where {

  /**
   * The handler runs once the instruction of interest has completed.
   *
   * <p>Because the instruction has already executed, its result can be passed to the handler
   * through a parameter annotated with {@link Return}, and the time it took through a parameter
   * annotated with {@link Duration}, for those location kinds that support them.
   */
  AFTER,

  /**
   * The handler runs before the instruction of interest executes, for example before the method
   * call, the field access or the object allocation.
   *
   * <p>This is the default value of {@link Location#where()}.
   */
  BEFORE
}
