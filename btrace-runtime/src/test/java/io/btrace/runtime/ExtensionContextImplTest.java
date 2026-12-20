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
package io.btrace.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.PermissionSet;
import org.junit.jupiter.api.Test;

class ExtensionContextImplTest {
  @Test
  @SuppressWarnings("deprecation") // the deprecated accessors are what this test checks
  void extensionContextReportsTheExtensionsOwnPermissions() {
    PermissionSet declared = PermissionSet.of(Permission.NETWORK, Permission.THREADS);

    ExtensionContextImpl extContext = new ExtensionContextImpl(null, "Probe", declared);

    assertEquals(declared, extContext.getPermissions());
    assertTrue(extContext.hasPermission(Permission.NETWORK));
    assertFalse(extContext.hasPermission(Permission.REFLECTION));
    assertEquals("Probe", extContext.getScriptClassName());
  }
}
