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
package io.btrace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.btrace.runtime.auxiliary.FakeHandler;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import org.junit.jupiter.api.Test;

/** Acceptance test for the clean-room {@code ProbeSite} (internal/cleanroom/dsl). */
class ProbeSiteTest {

  private static String nameAt(int depth) {
    return ProbeSite.methodName(depth);
  }

  private static int lineAt(int depth) {
    return ProbeSite.lineNumber(depth);
  }

  private static String handler() {
    return nameAt(2);
  }

  private static String tracedMethod() {
    return handler();
  }

  @Test
  void depthCountsFromTheCaller() {
    assertEquals("nameAt", nameAt(0));
    assertEquals("depthCountsFromTheCaller", nameAt(1));
    assertEquals("nameAt", nameAt(-5));
  }

  @Test
  void depthTwoIsTheMethodThatCalledTheHandler() {
    assertEquals("tracedMethod", tracedMethod());
  }

  @Test
  void methodHandleFramesAreNotCounted() throws Throwable {
    // DSL calls link through invokedynamic; a direct method handle adds no reported frame
    MethodHandle mh =
        MethodHandles.lookup()
            .findStatic(
                ProbeSiteTest.class, "nameAt", MethodType.methodType(String.class, int.class));
    assertEquals("methodHandleFramesAreNotCounted", (String) mh.invokeExact(1));
  }

  @Test
  void handlerClassFramesAreSkipped() {
    // frames: nameAt, the lambda, FakeHandler.run (skipped), this test method
    assertEquals("handlerClassFramesAreSkipped", FakeHandler.run(() -> nameAt(2)));
  }

  @Test
  void lineNumbers() {
    int expected = new Throwable().getStackTrace()[0].getLineNumber() + 1;
    assertEquals(expected, lineAt(1));
  }

  @Test
  void beyondTheStack() {
    assertNull(nameAt(100_000));
    assertEquals(-1, lineAt(100_000));
  }
}
