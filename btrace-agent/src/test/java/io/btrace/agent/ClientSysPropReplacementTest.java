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
package io.btrace.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * {@code Client.replaceSysProps} passes the matched property value and the unresolved placeholder
 * to {@code Matcher.appendReplacement}, whose second argument is a replacement pattern and not a
 * literal. A backslash or a {@code $} in a property value is therefore interpreted, and an
 * unresolved {@code ${...}} placeholder is read as named-group syntax and rejected.
 *
 * <p>{@code scriptOutputFile} is the only caller, and it expands {@code ${prop}} in the output file
 * name, so the failures are reachable from a plain agent argument.
 */
class ClientSysPropReplacementTest {
  private static final String HOME = "btrace.test.sysprops.home";
  private static final String DOLLAR = "btrace.test.sysprops.dollar";
  private static final String NAME = "btrace.test.sysprops.name";
  private static final String ALIAS = "btrace.test.sysprops.alias";
  private static final String MISSING = "btrace.test.sysprops.missing";

  @AfterEach
  void clearProperties() {
    System.clearProperty(HOME);
    System.clearProperty(DOLLAR);
    System.clearProperty(NAME);
    System.clearProperty(ALIAS);
    System.clearProperty(MISSING);
  }

  @Test
  void keepsBackslashesFromPropertyValues() {
    System.setProperty(HOME, "C:\\Users\\dev");

    assertEquals("C:\\Users\\dev/out.btrace", Client.replaceSysProps("${" + HOME + "}/out.btrace"));
  }

  @Test
  void keepsDollarSignsFromPropertyValues() {
    System.setProperty(DOLLAR, "a$b");

    assertEquals("a$b", Client.replaceSysProps("${" + DOLLAR + "}"));
  }

  @Test
  void keepsUnresolvedPlaceholdersLiteral() {
    assertEquals("${" + MISSING + "}/out", Client.replaceSysProps("${" + MISSING + "}/out"));
  }

  @Test
  void expandsPlainPropertyValues() {
    System.setProperty(NAME, "probe");

    assertEquals("/tmp/probe.btrace", Client.replaceSysProps("/tmp/${" + NAME + "}.btrace"));
  }

  @Test
  void expandsPlaceholdersProducedByAnotherProperty() {
    System.setProperty(ALIAS, "${" + NAME + "}");
    System.setProperty(NAME, "probe");

    assertEquals("probe", Client.replaceSysProps("${" + ALIAS + "}"));
  }
}
