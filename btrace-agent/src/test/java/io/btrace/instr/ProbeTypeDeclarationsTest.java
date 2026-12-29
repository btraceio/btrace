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
package io.btrace.instr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ProbeTypeDeclarationsTest {
  private static String descriptor(String declaration) {
    OnMethod handler = new OnMethod();
    handler.setTargetName("handler");
    return ProbeTypeDeclarations.toDescriptorOrNull(handler, declaration);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "void (java.lang.Object...)       | ([Ljava/lang/Object;)V",
        "void (int, java.lang.String ...) | (I[Ljava/lang/String;)V",
        "void (int[]... )                 | ([[I)V",
      })
  void varargsIsAnArray(String declaration, String expected) {
    assertEquals(expected, descriptor(declaration));
  }

  /** Whatever could match a method before must still be accepted. */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "void ()                                      | ()V",
        "int (int, long[])                            | (I[J)I",
        "void (java.io.File) throws java.io.IOException | (Ljava/io/File;)V",
        "void (int);                                  | (I)V",
        "void (int) throws a.B;                       | (I)V",
        "void (int,,int)                              | (II)V",
        "void (java/lang/String)                      | (Ljava/lang/String;)V",
        "okio.-Util (a.B$C)                           | (La/B$C;)Lokio/-Util;",
      })
  void otherDeclarationsKeepTheirMeaning(String declaration, String expected) {
    assertEquals(expected, descriptor(declaration));
    assertEquals(expected, TypeUtils.declarationToDescriptor(declaration));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "void",
        "void (int",
        "(int)",
        "void (int, )",
        "void name(int)",
        "void (int count)",
        "void (java.util.List<java.lang.String>)",
        "void (java.lang.Object..., int)",
        "void (...)",
        "void (int[)",
        "void (void)",
        "void (void...)",
        "void[] ()",
        "void ((int)",
        "void (a..B)",
        "void (a;[)",
        "void (Ljava/lang/String;)",
      })
  void malformedDeclarationsMatchNothing(String declaration) {
    assertNull(descriptor(declaration));
  }

  /** Descriptors name exactly one method type; a regular expression must cover the descriptor. */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "(I)V                     | (I)V                     | true",
        "(I[[JLa/b/C$D;)[La/E;    | (I[[JLa/b/C$D;)[La/E;    | true",
        "(I)V                     | (J)V                     | false",
        "(Ljava/lang/Object;)V    | (Ljava/lang/String;)V    | false",
        "/\\(I.*\\)V/               | (IJ)V                    | true",
        "/\\(I.*/                  | (J)V                     | false",
        "/I/                      | (I)V                     | false",
        "/(/                      | (I)V                     | false",
        "/                        | (I)V                     | false",
        "(int)                    | (I)V                     | false",
        "(I                       | (I)V                     | false",
        "void (java.lang.Object)  | (Ljava/lang/String;)V    | true",
      })
  void descriptorsAndPatterns(String declaration, String descriptor, boolean expected) {
    OnMethod handler = new OnMethod();
    ClassLoader loader = getClass().getClassLoader();
    assertEquals(expected, ProbeTypeDeclarations.matches(handler, declaration, descriptor, loader));
  }

  @Test
  void handlerWithoutNameDoesNotThrow() {
    assertNull(ProbeTypeDeclarations.toDescriptorOrNull(new OnMethod(), "void"));
  }
}
