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
package io.btrace.core.extensions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The 3.1.0 permissions are privileged and readable from a manifest permission list. */
class PermissionTiersTest {

  @ParameterizedTest
  @EnumSource(
      value = Permission.class,
      names = {"ENVIRONMENT", "JVM_CONTROL", "APPLICATION_ACCESS"})
  void newPermissionsArePrivileged(Permission p) {
    assertTrue(p.isPrivileged());
    assertFalse(p.isDefault());
    assertFalse(p.isStandard());
    assertFalse(PermissionSet.standard().has(p));
    assertFalse(p.getRiskDescription().startsWith("Unknown"));
  }

  @ParameterizedTest
  @EnumSource(
      value = Permission.class,
      names = {"ENVIRONMENT", "JVM_CONTROL", "APPLICATION_ACCESS"})
  void newPermissionsParse(Permission p) {
    assertEquals(PermissionSet.of(p), PermissionSet.parse(p.name()));
  }

  @ParameterizedTest
  @EnumSource(Permission.class)
  void everyPermissionIsInExactlyOneTier(Permission p) {
    int tiers = (p.isDefault() ? 1 : 0) + (p.isStandard() ? 1 : 0) + (p.isPrivileged() ? 1 : 0);
    assertEquals(1, tiers, p.name());
  }
}
