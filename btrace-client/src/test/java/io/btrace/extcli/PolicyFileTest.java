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
package io.btrace.extcli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PolicyFileTest {
  @TempDir Path tempDir;

  @Test
  void saveAndReloadPolicy() throws IOException {
    Path policy = tempDir.resolve("permissions.properties");
    PolicyFile pf = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    pf.updateFromArgs(
        new String[] {
          "--allowExtensions", "a,b", "--denyExtensions", "c", "--allowPrivileged", "true"
        });
    pf.save();

    PolicyFile reloaded = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    assertEquals(List.of("a", "b"), reloaded.getAllowList());
    assertEquals(List.of("c"), reloaded.getDenyList());
    assertTrue(reloaded.describe(true).contains("\"allowPrivileged\":\"true\""));
  }

  @Test
  void allowDenyAndClearUpdateLists() throws IOException {
    Path policy = tempDir.resolve("policy.properties");
    PolicyFile pf = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});

    pf.allow("ext-a");
    assertEquals(List.of("ext-a"), pf.getAllowList());
    assertEquals(List.of(), pf.getDenyList());

    pf.deny("ext-a");
    assertEquals(List.of(), pf.getAllowList());
    assertEquals(List.of("ext-a"), pf.getDenyList());

    pf.clear("ext-a");
    assertEquals(List.of(), pf.getAllowList());
    assertEquals(List.of(), pf.getDenyList());
  }

  @Test
  void setAllowRemovesIdFromDenyAndKeepsOtherSettings() throws IOException {
    Path policy = tempDir.resolve("permissions.properties");
    PolicyFile pf = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    pf.updateFromArgs(
        new String[] {
          "--denyExtensions", "btrace-metrics,btrace-otel", "--allowPrivileged", "true"
        });
    pf.save();

    PolicyFile next = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    next.updateFromArgs(new String[] {"--allowExtensions", "btrace-metrics"});
    next.save();

    PolicyFile reloaded = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    assertEquals(List.of("btrace-metrics"), reloaded.getAllowList());
    assertEquals(List.of("btrace-otel"), reloaded.getDenyList());
    assertTrue(reloaded.describe(true).contains("\"allowPrivileged\":\"true\""));
  }

  @Test
  void setDenyRemovesIdFromAllow() throws IOException {
    Path policy = tempDir.resolve("permissions.properties");
    PolicyFile pf = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    pf.updateFromArgs(new String[] {"--allowExtensions", "a,b"});
    pf.updateFromArgs(new String[] {"--denyExtensions", "a"});
    assertEquals(List.of("b"), pf.getAllowList());
    assertEquals(List.of("a"), pf.getDenyList());
  }

  @Test
  void setRejectsIdInBothAllowAndDeny() throws IOException {
    Path policy = tempDir.resolve("permissions.properties");
    PolicyFile pf = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    assertThrows(
        IllegalArgumentException.class,
        () -> pf.updateFromArgs(new String[] {"--allowExtensions", "a", "--denyExtensions", "a"}));
  }

  @Test
  void setRejectsOptionWithoutValue() throws IOException {
    Path policy = tempDir.resolve("permissions.properties");
    PolicyFile pf = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    IllegalArgumentException e =
        assertThrows(
            IllegalArgumentException.class,
            () -> pf.updateFromArgs(new String[] {"--allowExtensions"}));
    assertEquals("Missing value for --allowExtensions", e.getMessage());
  }

  @Test
  void targetOptionWithoutValueIsRejectedByName() {
    for (String option : new String[] {"--policy-file", "--classpath"}) {
      IllegalArgumentException e =
          assertThrows(
              IllegalArgumentException.class, () -> PolicyFile.fromArgs(new String[] {option}));
      assertEquals("Missing value for " + option, e.getMessage());
    }
  }

  @Test
  void rejectsMultipleTargets() {
    assertThrows(
        IllegalArgumentException.class,
        () -> PolicyFile.fromArgs(new String[] {"--policy-file", "a", "--home"}));
  }

  @Test
  void classpathTargetResolvesToMetaInf() throws IOException {
    PolicyFile pf = PolicyFile.fromArgs(new String[] {"--classpath", tempDir.toString()});
    Path expected = tempDir.resolve("META-INF/btrace/permissions.properties");
    assertEquals(expected, pf.getTarget());
  }

  @Test
  void grantAndDenyReplaceEachOtherAndAreNormalised() throws IOException {
    Path policy = tempDir.resolve("permissions.properties");
    PolicyFile pf = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    pf.updateFromArgs(new String[] {"--grant", "network,threads"});
    pf.updateFromArgs(new String[] {"--deny", "NETWORK,system_props"});
    pf.save();

    PolicyFile reloaded = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    String json = reloaded.describe(true);
    assertTrue(json.contains("\"grant\":\"THREADS\""), json);
    assertTrue(json.contains("\"deny\":\"NETWORK,SYSTEM_PROPS\""), json);
  }

  @Test
  void grantRejectsUnknownPermissionsAndConflicts() throws IOException {
    Path policy = tempDir.resolve("permissions.properties");
    PolicyFile pf = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    IllegalArgumentException unknown =
        assertThrows(
            IllegalArgumentException.class,
            () -> pf.updateFromArgs(new String[] {"--grant", "NETWROK"}));
    assertEquals("Unknown permission 'NETWROK'", unknown.getMessage());
    assertThrows(
        IllegalArgumentException.class,
        () -> pf.updateFromArgs(new String[] {"--grant", "NETWORK", "--deny", "network"}));
  }

  @Test
  void compatIsSetPrintedAndRemoved() throws IOException {
    Path policy = tempDir.resolve("compat.properties");
    PolicyFile pf = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    pf.updateFromArgs(new String[] {"--compat", "BTrace2"});
    pf.save();

    PolicyFile reloaded = PolicyFile.fromArgs(new String[] {"--policy-file", policy.toString()});
    assertTrue(reloaded.describe(true).contains("\"compat\":\"btrace2\""));
    assertTrue(reloaded.describe(false).contains("compat=btrace2"));
    assertThrows(
        IllegalArgumentException.class,
        () -> reloaded.updateFromArgs(new String[] {"--compat", "btrace9"}));
    reloaded.updateFromArgs(new String[] {"--compat", "none"});
    assertTrue(reloaded.describe(true).contains("\"compat\":\"\""));
  }
}
