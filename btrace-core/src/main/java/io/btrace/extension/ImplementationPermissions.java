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

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.PermissionSet;
import java.util.ArrayList;
import java.util.List;

/**
 * What an extension's implementation bytecode needs, compared with what its manifest declares.
 *
 * <p>The manifest declaration is written by whoever packaged the extension. This is the agent's own
 * reading of the code it is about to link, and it is what keeps an under-declared extension from
 * linking as if it were unprivileged.
 */
public final class ImplementationPermissions {
  private final PermissionSet detected;
  private final PermissionSet undeclared;
  private final String failure;

  private ImplementationPermissions(
      PermissionSet detected, PermissionSet undeclared, String failure) {
    this.detected = detected;
    this.undeclared = undeclared;
    this.failure = failure;
  }

  /**
   * The implementation was read in full.
   *
   * @param declared the permissions the extension declares
   * @param detected the permissions its bytecode needs
   */
  public static ImplementationPermissions verified(PermissionSet declared, PermissionSet detected) {
    List<Permission> missing = new ArrayList<>();
    for (Permission p : detected) {
      if (p.isPrivileged() && !declared.has(p)) {
        missing.add(p);
      }
    }
    return new ImplementationPermissions(
        detected, PermissionSet.of(missing.toArray(new Permission[0])), null);
  }

  /**
   * The implementation could not be read in full, so nothing is known about what it needs.
   *
   * @param failure why, for the operator
   */
  public static ImplementationPermissions unverified(String failure) {
    return new ImplementationPermissions(
        PermissionSet.empty(), PermissionSet.empty(), failure != null ? failure : "unknown");
  }

  /** Whether the implementation was read in full. */
  public boolean isVerified() {
    return failure == null;
  }

  /** Why the implementation could not be read, or {@code null} if it was. */
  public String failure() {
    return failure;
  }

  /** The permissions the bytecode needs; empty when {@link #isVerified()} is false. */
  public PermissionSet detected() {
    return detected;
  }

  /** The privileged permissions the bytecode needs that the extension does not declare. */
  public PermissionSet undeclared() {
    return undeclared;
  }

  /**
   * Describes how the code disagrees with the declaration.
   *
   * @return the mismatch, or {@code null} when the declaration covers the code
   */
  public String mismatch() {
    if (failure != null) {
      return "Implementation code could not be verified against the declared permissions ("
          + failure
          + ")";
    }
    if (!undeclared.isEmpty()) {
      return "Implementation code uses privileged permissions not declared by the extension: "
          + undeclared;
    }
    return null;
  }

  @Override
  public String toString() {
    return failure != null
        ? "ImplementationPermissions{unverified: " + failure + "}"
        : "ImplementationPermissions{detected=" + detected + ", undeclared=" + undeclared + "}";
  }
}
