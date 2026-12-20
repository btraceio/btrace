/*
 * Copyright (c) 2008, 2024, Jaroslav Bachorik <j.bachorik@btrace.io>.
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

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class StartupScriptReportTest {
  @Test
  void splitsOnColons() {
    assertEquals(
        Arrays.asList("/opt/a.class", "b.class"),
        StartupScriptReport.splitScripts("/opt/a.class:b.class", false));
    assertEquals(
        Arrays.asList("a.class", "b.class"),
        StartupScriptReport.splitScripts("::a.class::b.class:", false));
    assertEquals(Collections.emptyList(), StartupScriptReport.splitScripts(null, false));
  }

  /** On Windows an absolute path starts with a drive; its colon does not end the path. */
  @Test
  void keepsWindowsDrivesWithTheirPaths() {
    assertEquals(
        Arrays.asList("C:\\probes\\A.class", "d:/probes/B.class", "rel.class"),
        StartupScriptReport.splitScripts("C:\\probes\\A.class:d:/probes/B.class:rel.class", true));
    // a one-letter relative name followed by a relative one is still two scripts
    assertEquals(
        Arrays.asList("a", "b.class"), StartupScriptReport.splitScripts("a:b.class", true));
  }

  /** Elsewhere the same text is a script "C" and a script "/probes/A.class", as before. */
  @Test
  void drivesAreOnlyRecognisedOnWindows() {
    assertEquals(
        Arrays.asList("C", "/probes/A.class"),
        StartupScriptReport.splitScripts("C:/probes/A.class", false));
  }
}
