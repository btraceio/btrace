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
package io.btrace.core;

/**
 * Unchecked exception thrown by the BTrace script verifier when a compiled class is not an
 * acceptable BTrace script, for example because it uses a construct scripts may not use.
 */
public class VerifierException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  /**
   * Creates a verifier exception with the given message and no cause.
   *
   * @param msg the detail message
   */
  public VerifierException(String msg) {
    super(msg);
  }

  /**
   * Creates a verifier exception wrapping the given cause. The message is the one {@link
   * RuntimeException#RuntimeException(Throwable)} produces.
   *
   * @param cause the cause of this exception
   */
  public VerifierException(Throwable cause) {
    super(cause);
  }
}
