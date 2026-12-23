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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.ArgsMap;
import org.junit.jupiter.api.Test;

/**
 * Pins down the edge cases of {@code Main.parseAgentArgs} that {@code MainTest} and {@code
 * AgentArgsPropertyTest} leave open: trimming, empty keys and values, repeated keys. Written
 * against the code as it stands, ahead of the clean-room rewrite recorded in
 * internal/cleanroom/cli-args.
 */
class AgentArgsParsingCharacterizationTest {

  @Test
  void keysAndValuesAroundTheEqualsSignAreTrimmed() {
    ArgsMap m = Main.parseAgentArgs(" port = 2020 ,debug=  true");
    assertEquals("2020", m.get("port"));
    assertEquals("true", m.get("debug"));
  }

  @Test
  void aBareKeyIsKeptAsWritten() {
    ArgsMap m = Main.parseAgentArgs("port=1, noisy ");
    assertEquals("", m.get(" noisy "));
    assertNull(m.get("noisy"));
  }

  @Test
  void anEmptyValueIsTheEmptyString() {
    assertEquals("", Main.parseAgentArgs("script=").get("script"));
    assertEquals("", Main.parseAgentArgs("script=   ").get("script"));
  }

  @Test
  void anEmptyKeyIsKept() {
    assertEquals("x", Main.parseAgentArgs("=x").get(""));
  }

  @Test
  void theEmptyArgumentStringGivesOneEmptyKey() {
    ArgsMap m = Main.parseAgentArgs("");
    assertEquals(1, m.size());
    assertEquals("", m.get(""));
    assertEquals(1, Main.parseAgentArgs(null).size());
  }

  @Test
  void onlyTheFirstEqualsSignSplits() {
    assertEquals("a=b", Main.parseAgentArgs("k=a=b").get("k"));
  }

  @Test
  void aRepeatedKeyKeepsTheLastValue() {
    assertEquals("2", Main.parseAgentArgs("port=1,port=2").get("port"));
  }

  @Test
  void listContinuationsAreTrimmed() {
    assertEquals("NETWORK,THREADS", Main.parseAgentArgs("grant=NETWORK, THREADS ").get("grant"));
  }

  @Test
  void anEmptyListValueStillTakesContinuations() {
    assertEquals(",THREADS", Main.parseAgentArgs("grant=,THREADS").get("grant"));
  }

  @Test
  void aKeyValuePairEndsTheList() {
    ArgsMap m = Main.parseAgentArgs("grant=A,debug=true,B");
    assertEquals("A", m.get("grant"));
    assertEquals("", m.get("B"));
  }

  @Test
  void aRepeatedListKeyStartsOver() {
    assertEquals("C,D", Main.parseAgentArgs("grant=A,B,grant=C,D").get("grant"));
  }

  @Test
  void helpWithSpacesAfterAListStaysItsOwnKey() {
    ArgsMap m = Main.parseAgentArgs("grant=A, help ");
    assertEquals("A", m.get("grant"));
    assertTrue(m.containsKey(" help "));
  }
}
