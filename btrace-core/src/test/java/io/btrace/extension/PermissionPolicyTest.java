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
package io.btrace.extension;

import static io.btrace.core.extensions.Permission.CLASSLOADER;
import static io.btrace.core.extensions.Permission.ENVIRONMENT;
import static io.btrace.core.extensions.Permission.MESSAGING;
import static io.btrace.core.extensions.Permission.NETWORK;
import static io.btrace.core.extensions.Permission.REFLECTION;
import static io.btrace.core.extensions.Permission.SYSTEM_PROPS;
import static io.btrace.core.extensions.Permission.THREADS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.PermissionSet;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PermissionPolicyTest {
  private static final PermissionSet OTEL = PermissionSet.of(NETWORK, THREADS, SYSTEM_PROPS);

  private final PermissionPolicy policy = PermissionPolicy.get();

  @BeforeEach
  @AfterEach
  void reset() {
    policy.reset();
  }

  @Test
  void nonPrivilegedExtensionLinksWithoutRules() {
    assertNull(policy.blockReason("plain", PermissionSet.of(MESSAGING, SYSTEM_PROPS)));
    assertNull(policy.blockReason("none", PermissionSet.empty()));
  }

  @Test
  void privilegedExtensionIsBlockedWithoutRules() {
    String reason = policy.blockReason("btrace-otel", OTEL);
    assertTrue(reason.startsWith("Blocked privileged extension."), reason);
    assertTrue(reason.contains("allowExtensions=btrace-otel"), reason);
    assertTrue(reason.contains("grant=NETWORK,THREADS"), reason);
  }

  @Test
  void grantCoveringEveryPrivilegedPermissionAllowsTheExtension() {
    policy.grantPermissions(PermissionSet.of(NETWORK, THREADS));
    assertNull(policy.blockReason("btrace-otel", OTEL));
  }

  @Test
  void partialGrantKeepsTheExtensionBlocked() {
    policy.grantPermissions(PermissionSet.of(NETWORK));
    assertTrue(policy.blockReason("btrace-otel", OTEL).startsWith("Blocked privileged extension."));
    assertNull(policy.blockReason("btrace-statsd", PermissionSet.of(NETWORK)));
  }

  @Test
  void allowExtensionsAndAllowPrivilegedStillAllow() {
    policy.setAllowExtensionsCsv("btrace-otel");
    assertNull(policy.blockReason("btrace-otel", OTEL));
    assertTrue(policy.blockReason("other", PermissionSet.of(CLASSLOADER)) != null);
    policy.setAllowPrivileged(true);
    assertNull(policy.blockReason("other", PermissionSet.of(CLASSLOADER)));
  }

  @Test
  void denyWinsOverEveryAllow() {
    policy.setAllowExtensionsCsv("btrace-otel");
    policy.setAllowPrivileged(true);
    policy.grantPermissions(OTEL);
    policy.denyPermissions(PermissionSet.of(NETWORK));
    assertEquals("Blocked by policy (deny=NETWORK)", policy.blockReason("btrace-otel", OTEL));
    assertNull(policy.blockReason("btrace-metrics", PermissionSet.of(THREADS)));
  }

  @Test
  void standardPermissionCanBeDenied() {
    policy.denyPermissions(PermissionSet.of(SYSTEM_PROPS));
    assertEquals(
        "Blocked by policy (deny=SYSTEM_PROPS)",
        policy.blockReason("sysprops", PermissionSet.of(SYSTEM_PROPS)));
  }

  @Test
  void defaultPermissionCannotBeDenied() {
    policy.denyPermissions(PermissionSet.of(MESSAGING));
    assertNull(policy.blockReason("utils", PermissionSet.of(MESSAGING)));
  }

  @Test
  void denyExtensionsBlocksByIdWhateverItDeclares() {
    policy.setDenyExtensionsCsv("utils");
    policy.setAllowPrivileged(true);
    assertEquals(
        "Blocked by policy (denyExtensions)", policy.blockReason("utils", PermissionSet.empty()));
  }

  @Test
  void permissionListIsCaseInsensitiveAndSkipsUnknownNames() {
    assertEquals(
        PermissionSet.of(NETWORK, THREADS),
        PermissionPolicy.parsePermissionList("grant", " network , Threads,NO_SUCH,, "));
    assertTrue(PermissionPolicy.parsePermissionList("grant", null).isEmpty());
  }

  @Test
  void policyFileGrantAndDenyApply(@TempDir Path dir) throws Exception {
    Path file = dir.resolve("permissions.properties");
    Files.write(
        file, "grant=network,threads\ndeny=SYSTEM_PROPS\n".getBytes(StandardCharsets.UTF_8));
    String old = System.getProperty("btrace.permissions");
    System.setProperty("btrace.permissions", file.toString());
    try {
      policy.loadFromDefaults();
    } finally {
      if (old == null) {
        System.clearProperty("btrace.permissions");
      } else {
        System.setProperty("btrace.permissions", old);
      }
    }
    assertNull(policy.blockReason("btrace-statsd", PermissionSet.of(NETWORK)));
    assertEquals("Blocked by policy (deny=SYSTEM_PROPS)", policy.blockReason("btrace-otel", OTEL));
  }

  @Test
  void compatAllowsTheSplitExtensionsForRewrittenProbesOnly() {
    PermissionSet refl = PermissionSet.of(REFLECTION);
    policy.setCompat("btrace2");
    assertTrue(policy.isCompatBTrace2());
    assertNull(policy.blockReason("btrace-reflection", refl, true));
    assertNull(policy.blockReason("btrace-env", PermissionSet.of(ENVIRONMENT), true));
    assertTrue(policy.blockReason("btrace-reflection", refl, false) != null);
    assertTrue(policy.blockReason("btrace-reflection", refl) != null);
    assertTrue(policy.blockReason("btrace-otel", OTEL, true) != null, "not a split extension");
  }

  @Test
  void compatDoesNotOverrideDenials() {
    policy.setCompat("btrace2");
    policy.denyPermissions(PermissionSet.of(REFLECTION));
    assertEquals(
        "Blocked by policy (deny=REFLECTION)",
        policy.blockReason("btrace-reflection", PermissionSet.of(REFLECTION), true));
    policy.setDenyExtensionsCsv("btrace-env");
    assertEquals(
        "Blocked by policy (denyExtensions)",
        policy.blockReason("btrace-env", PermissionSet.of(ENVIRONMENT), true));
  }

  @Test
  void aRewrittenProbeIsPointedAtCompatWhenItIsOff() {
    String reason = policy.blockReason("btrace-reflection", PermissionSet.of(REFLECTION), true);
    assertTrue(reason.contains("grant=REFLECTION"), reason);
    assertTrue(reason.contains("compat=btrace2"), reason);
    assertFalse(
        policy.blockReason("btrace-reflection", PermissionSet.of(REFLECTION)).contains("compat"));
    assertFalse(policy.blockReason("btrace-otel", OTEL, true).contains("compat"));
  }

  @Test
  void allowedOnlyByCompatTellsWhatTheSwitchIsNeededFor() {
    policy.setCompat("btrace2");
    policy.grantPermissions(PermissionSet.of(CLASSLOADER, THREADS));
    assertTrue(policy.allowedOnlyByCompat("btrace-reflection", PermissionSet.of(REFLECTION)));
    assertTrue(
        policy.allowedOnlyByCompat(
            "btrace-appaccess", PermissionSet.of(Permission.APPLICATION_ACCESS)));
    assertFalse(
        policy.allowedOnlyByCompat("btrace-classloader", PermissionSet.of(CLASSLOADER, THREADS)));
    assertFalse(policy.allowedOnlyByCompat("btrace-utils", PermissionSet.of(MESSAGING)));
  }

  @Test
  void compatValuesAreCheckedAndCanBeCleared() {
    assertNull(policy.compatWarning());
    policy.setCompat("BTrace2");
    assertEquals("btrace2", policy.getCompat());
    assertTrue(policy.compatWarning().contains("btrace-reflection"));
    assertTrue(policy.compatWarning().contains("btrace-appaccess"));
    assertTrue(policy.compatWarning().contains("APPLICATION_ACCESS"));
    policy.setCompat("btrace9");
    assertEquals("btrace2", policy.getCompat(), "an unknown level is ignored");
    policy.setCompat("none");
    assertNull(policy.getCompat());
    policy.setCompat("btrace2");
    policy.reset();
    assertNull(policy.getCompat());
  }

  @Test
  void policyFileSetsCompat(@TempDir Path dir) throws Exception {
    Path file = dir.resolve("permissions.properties");
    Files.write(file, "compat=btrace2\n".getBytes(StandardCharsets.UTF_8));
    String old = System.getProperty("btrace.permissions");
    System.setProperty("btrace.permissions", file.toString());
    try {
      policy.loadFromDefaults();
    } finally {
      if (old == null) {
        System.clearProperty("btrace.permissions");
      } else {
        System.setProperty("btrace.permissions", old);
      }
    }
    assertTrue(policy.isCompatBTrace2());
  }
}
