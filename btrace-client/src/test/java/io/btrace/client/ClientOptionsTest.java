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
package io.btrace.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;
import org.junit.jupiter.api.Test;

/**
 * Calls {@link ClientOptions#parse} directly, in the test JVM, for the cases that {@link
 * ClientCommandLineCharacterizationTest} checks through a child JVM, and checks the values it
 * reads.
 */
class ClientOptionsTest {

  private static final String VM = "1234";

  private static ClientOptions parse(String... args) throws ClientOptions.Invalid {
    return ClientOptions.parse(args);
  }

  /** The arguments are refused with the usage text, that is with no message. */
  private static void assertUsage(String... args) {
    ClientOptions.Invalid e = assertThrows(ClientOptions.Invalid.class, () -> parse(args));
    assertNull(e.getMessage());
  }

  @Test
  void fewerThanTwoArgumentsPrintUsage() {
    assertUsage((String[]) null);
    assertUsage();
    assertUsage(VM);
  }

  @Test
  void theDefaultsApplyWhenNoOptionIsGiven() throws Exception {
    ClientOptions o = parse(VM, "Probe.java");
    assertEquals(0, o.targetIndex);
    assertEquals(2020, o.port);
    assertFalse(o.portGiven);
    assertEquals("localhost", o.host);
    assertFalse(o.hostGiven);
    assertEquals(".", o.classPath);
    assertFalse(o.classPathGiven);
    assertFalse(o.trusted);
    assertNull(o.outputFile);
    assertNull(o.dumpDir);
    assertEquals("", o.statsd);
    assertNull(o.compat);
    assertNull(o.resumeProbe);
    assertNull(o.probeCommand);
    assertNull(o.probeCommandArg);
    assertFalse(o.listProbes);
    assertFalse(o.listFailedExtensions);
    assertFalse(o.unattended);
    assertNull(o.oneliner);
  }

  @Test
  void everyOptionIsReadUpToTheTarget() throws Exception {
    ClientOptions o =
        parse(
            "-p",
            "2021",
            "-cp",
            "lib",
            "-u",
            "-o",
            "out.txt",
            "-d",
            "dump",
            "-statsd",
            "h:1",
            "-host",
            "remote",
            "-x",
            "-v",
            "-lp",
            "-le",
            "--compat",
            "BTrace2",
            VM,
            "Probe.java",
            "a1");
    assertEquals(19, o.targetIndex);
    assertEquals(2021, o.port);
    assertTrue(o.portGiven);
    assertEquals("remote", o.host);
    assertTrue(o.hostGiven);
    assertEquals("lib", o.classPath);
    assertTrue(o.classPathGiven);
    assertTrue(o.trusted);
    assertEquals("out.txt", o.outputFile);
    assertEquals("dump", o.dumpDir);
    assertEquals("h:1", o.statsd);
    assertEquals("btrace2", o.compat);
    assertTrue(o.unattended);
    assertTrue(o.listProbes);
    assertTrue(o.listFailedExtensions);
  }

  @Test
  void classpathHasALongForm() throws Exception {
    ClientOptions o = parse("-classpath", "lib", VM, "Probe.java");
    assertEquals("lib", o.classPath);
    assertTrue(o.classPathGiven);
    assertEquals(2, o.targetIndex);
  }

  @Test
  void theFirstNonOptionIsTheTargetAndTheRestIsNotRead() throws Exception {
    // what follows the target is the script and its arguments, even when it looks like an option
    ClientOptions o = parse("-u", VM, "Probe.java", "-p", "x", "-zz");
    assertEquals(1, o.targetIndex);
    assertEquals(2020, o.port);
    assertFalse(o.portGiven);
  }

  @Test
  void emptyArgumentsAreSkipped() throws Exception {
    ClientOptions o = parse("", "-u", "", VM, "Probe.java");
    assertEquals(3, o.targetIndex);
    assertTrue(o.trusted);
  }

  @Test
  void onlyEmptyArgumentsAndOptionsLeaveNoTarget() {
    assertUsage("", "");
    assertUsage("-u", "", "");
  }

  @Test
  void anOptionAsTheLastArgumentPrintsUsage() {
    assertUsage("-u", "-p");
    assertUsage("-p", "2021", "-u");
    assertUsage("-p", "2021", "-x");
  }

  @Test
  void aPortThatIsNotANumberPrintsUsage() {
    assertUsage("-p", "x", VM, "Probe.java");
    assertUsage("-p", "", VM, "Probe.java");
  }

  @Test
  void portClasspathAndHostAreAllowedOnce() {
    assertUsage("-p", "1", "-p", "2", VM, "Probe.java");
    assertUsage("-cp", "a", "-classpath", "b", VM, "Probe.java");
    assertUsage("-cp", "a", "-cp", "b", VM, "Probe.java");
    assertUsage("-host", "a", "-host", "b", VM, "Probe.java");
  }

  @Test
  void otherOptionsMayRepeatAndTheLastValueWins() throws Exception {
    ClientOptions o =
        parse(
            "-u",
            "-u",
            "-o",
            "a",
            "-o",
            "b",
            "-d",
            "d1",
            "-d",
            "d2",
            "-statsd",
            "s1",
            "-statsd",
            "s2",
            "-n",
            "n1",
            "--oneliner",
            "n2",
            VM,
            "Probe.java");
    assertTrue(o.trusted);
    assertEquals("b", o.outputFile);
    assertEquals("d2", o.dumpDir);
    assertEquals("s2", o.statsd);
    assertEquals("n2", o.oneliner);
  }

  @Test
  void anUnknownOptionPrintsUsage() {
    assertUsage("-zz", VM, "Probe.java");
    // option names are case sensitive
    assertUsage("-P", "2021", VM, "Probe.java");
  }

  @Test
  void anUnknownCompatibilityLevelIsReported() throws Exception {
    ClientOptions.Invalid e =
        assertThrows(
            ClientOptions.Invalid.class, () -> parse("--compat", "BTrace1", VM, "Probe.java"));
    assertEquals(
        "Unknown compatibility level 'btrace1' for --compat; the only known level is btrace2",
        e.getMessage());
    assertEquals("btrace2", parse("--compat", "BTrace2", VM, "Probe.java").compat);
  }

  @Test
  void aTargetWithNoScriptIsAccepted() throws Exception {
    // the missing script is Main's to report, not the parser's
    ClientOptions o = parse("-p", "2021", VM);
    assertEquals(2, o.targetIndex);
  }

  @Test
  void listingAndOnelinersNeedNoScript() throws Exception {
    assertTrue(parse("-lp", VM).listProbes);
    assertTrue(parse("-le", VM).listFailedExtensions);
    String script = "m:a.B::c @entry { print(method) }";
    ClientOptions n = parse("-n", script, VM);
    assertEquals(script, n.oneliner);
    assertEquals(2, n.targetIndex);
    assertEquals(script, parse("--oneliner", script, VM).oneliner);
  }

  @Test
  void reconnectTakesAProbe() throws Exception {
    ClientOptions o = parse("-r", "probe1", VM);
    assertEquals("probe1", o.resumeProbe);
    assertNull(o.probeCommand);
    assertNull(o.probeCommandArg);
    assertEquals(2, o.targetIndex);
  }

  @Test
  void reconnectTakesAnOptionalCommandInLowerCase() throws Exception {
    ClientOptions o = parse("-r", "probe1", "EXIT", VM);
    assertEquals("probe1", o.resumeProbe);
    assertEquals("exit", o.probeCommand);
    assertNull(o.probeCommandArg);
    assertEquals(3, o.targetIndex);
  }

  @Test
  void reconnectCommandIsLowerCasedTheSameInATurkishLocale() throws Exception {
    Locale saved = Locale.getDefault();
    Locale.setDefault(new Locale("tr", "TR"));
    try {
      assertEquals("exit", parse("-r", "probe1", "EXIT", VM).probeCommand);
    } finally {
      Locale.setDefault(saved);
    }
  }

  @Test
  void anEventCommandTakesAnOptionalEventName() throws Exception {
    ClientOptions bare = parse("-r", "probe1", "event", VM);
    assertEquals("event", bare.probeCommand);
    assertNull(bare.probeCommandArg);
    assertEquals(3, bare.targetIndex);

    ClientOptions named = parse("-r", "probe1", "Event", "e1", VM);
    assertEquals("event", named.probeCommand);
    assertEquals("e1", named.probeCommandArg);
    assertEquals(4, named.targetIndex);
  }

  @Test
  void onlyAnEventCommandTakesAnArgument() throws Exception {
    // after another command the next word is the target
    ClientOptions o = parse("-r", "probe1", "exit", "e1", VM);
    assertEquals("exit", o.probeCommand);
    assertNull(o.probeCommandArg);
    assertEquals(3, o.targetIndex);
  }

  @Test
  void aCommandWordNeedsMoreThanTheTargetAfterIt() throws Exception {
    ClientOptions o = parse("-r", "probe1", "exit");
    assertNull(o.probeCommand);
    assertEquals(2, o.targetIndex);
  }

  @Test
  void anOptionAfterTheProbeIsReadAsAnOption() throws Exception {
    ClientOptions o = parse("-r", "probe1", "-u", VM);
    assertEquals("probe1", o.resumeProbe);
    assertNull(o.probeCommand);
    assertTrue(o.trusted);
    assertEquals(3, o.targetIndex);
  }
}
