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
package io.btrace.extension;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.PermissionSet;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The process-wide extension policy: the only permission gate in BTrace. It decides, per extension,
 * whether the extension's implementation may be linked; API classes stay available for fallbacks
 * when it is blocked. Nothing is granted per probe.
 *
 * <p>An extension is blocked when {@code denyExtensions} names it, or when it declares a permission
 * listed in {@code deny}. Otherwise a non-privileged extension links. A privileged extension (one
 * that declares any privileged permission) links only when {@code allowExtensions} names it, when
 * {@code allowPrivileged} (alias {@code grantAll}) is true, or when {@code grant} lists every
 * privileged permission it declares. A deny always wins over an allow.
 */
public final class PermissionPolicy {
  private static final Logger log = LoggerFactory.getLogger(PermissionPolicy.class);
  private static final PermissionPolicy INSTANCE = new PermissionPolicy();

  public static PermissionPolicy get() {
    return INSTANCE;
  }

  // allow/deny lists (extension IDs) - use thread-safe sets
  private final Set<String> allowExtIds = ConcurrentHashMap.newKeySet();
  private final Set<String> denyExtIds = ConcurrentHashMap.newKeySet();

  // permission-level rules
  private volatile PermissionSet granted = PermissionSet.empty();
  private volatile PermissionSet denied = PermissionSet.empty();

  // global switch to allow all privileged extensions
  private volatile boolean allowPrivileged = false;

  private PermissionPolicy() {}

  public void setAllowExtensionsCsv(String csv) {
    parseCsvInto(csv, allowExtIds);
  }

  public void setDenyExtensionsCsv(String csv) {
    parseCsvInto(csv, denyExtIds);
  }

  public void setAllowPrivileged(boolean allow) {
    this.allowPrivileged = allow;
  }

  /** Adds permissions to the {@code grant} list (agent option {@code grant=}). */
  public synchronized void grantPermissions(PermissionSet permissions) {
    for (Permission p : permissions) {
      granted = granted.with(p);
    }
  }

  /**
   * Adds permissions to the {@code deny} list (agent option {@code deny=}). Default-tier
   * permissions are always granted and cannot be denied; they are skipped with a warning.
   */
  public synchronized void denyPermissions(PermissionSet permissions) {
    for (Permission p : permissions) {
      if (p.isDefault()) {
        log.warn("deny={} ignored: {} is a default permission and is always granted", p, p);
        continue;
      }
      denied = denied.with(p);
    }
  }

  /** Clears every rule. For tests. */
  public synchronized void reset() {
    allowExtIds.clear();
    denyExtIds.clear();
    granted = PermissionSet.empty();
    denied = PermissionSet.empty();
    allowPrivileged = false;
  }

  /**
   * Decides whether an extension may link.
   *
   * @param extensionId the extension ID
   * @param required the permissions the extension declares
   * @return {@code null} if the extension may link, otherwise why it is blocked
   */
  public String blockReason(String extensionId, PermissionSet required) {
    if (isExplicitlyDenied(extensionId)) {
      return "Blocked by policy (denyExtensions)";
    }
    PermissionSet req = required != null ? required : PermissionSet.empty();
    PermissionSet deniedHere = PermissionSet.empty();
    PermissionSet privileged = PermissionSet.empty();
    for (Permission p : req) {
      if (denied.has(p)) {
        deniedHere = deniedHere.with(p);
      }
      if (p.isPrivileged()) {
        privileged = privileged.with(p);
      }
    }
    if (!deniedHere.isEmpty()) {
      return "Blocked by policy (deny=" + names(deniedHere) + ")";
    }
    if (privileged.isEmpty()
        || allowPrivileged
        || isExplicitlyAllowed(extensionId)
        || granted.hasAll(privileged)) {
      return null;
    }
    return "Blocked privileged extension. Required="
        + req
        + "; allow it with allowExtensions="
        + extensionId
        + " or grant="
        + names(privileged);
  }

  /**
   * Parses a user-written permission list ({@code grant=}, {@code deny=}): comma-separated,
   * case-insensitive. Unknown names are logged and skipped, so a typo does not go unnoticed.
   *
   * @param option the option name, for the warning
   * @param csv the list; may be {@code null} or blank
   * @return the recognised permissions
   */
  public static PermissionSet parsePermissionList(String option, String csv) {
    PermissionSet result = PermissionSet.empty();
    if (csv == null) {
      return result;
    }
    for (String name : csv.split(",")) {
      String trimmed = name.trim().toUpperCase(Locale.ROOT);
      if (trimmed.isEmpty()) {
        continue;
      }
      try {
        result = result.with(Permission.valueOf(trimmed));
      } catch (IllegalArgumentException e) {
        log.warn("Ignoring unknown permission '{}' in {}=", name.trim(), option);
      }
    }
    return result;
  }

  private static String names(PermissionSet set) {
    StringBuilder sb = new StringBuilder();
    for (Permission p : set) {
      if (sb.length() > 0) sb.append(',');
      sb.append(p.name());
    }
    return sb.toString();
  }

  private static void parseCsvInto(String csv, Set<String> target) {
    if (csv == null || csv.trim().isEmpty()) return;
    for (String s : csv.split(",")) {
      String v = s.trim();
      if (!v.isEmpty()) target.add(v);
    }
  }

  public void loadFromDefaults() {
    String source = null;
    try {
      Properties props = new Properties();

      // 1) explicit system property path
      String path = System.getProperty("btrace.permissions");
      if (path != null && !path.isEmpty()) {
        File f = new File(path);
        if (f.exists()) {
          try (InputStream is = new FileInputStream(f)) {
            props.load(is);
            source = f.getAbsolutePath();
          }
        }
      }

      // 2) user home locations
      if (source == null) {
        String home = System.getProperty("user.home");
        if (home != null) {
          File f1 = new File(home, ".btrace/permissions.properties");
          File f2 = new File(home, ".config/btrace/permissions.properties");
          File fx = f1.exists() ? f1 : (f2.exists() ? f2 : null);
          if (fx != null) {
            try (InputStream is = new FileInputStream(fx)) {
              props.load(is);
              source = fx.getAbsolutePath();
            }
          }
        }
      }

      // 3) classpath resource
      if (source == null) {
        InputStream is =
            ClassLoader.getSystemResourceAsStream("META-INF/btrace/permissions.properties");
        if (is != null) {
          try (InputStream ris = is) {
            props.load(ris);
            source = "classpath:META-INF/btrace/permissions.properties";
          }
        }
      }

      if (source != null) {
        parseProperties(props);
        if (log.isInfoEnabled()) {
          log.info("Loaded BTrace permission policy from {}", source);
        }
      } else {
        if (log.isDebugEnabled()) {
          log.debug("No BTrace permission policy found; using defaults");
        }
      }
    } catch (Exception e) {
      log.warn("Failed to load BTrace permission policy: {}", e.getMessage());
    }
  }

  private void parseProperties(Properties props) {
    setAllowExtensionsCsv(props.getProperty("allowExtensions", ""));
    setDenyExtensionsCsv(props.getProperty("denyExtensions", ""));
    String ap = props.getProperty("allowPrivileged", "false");
    setAllowPrivileged(Boolean.parseBoolean(ap));
    grantPermissions(parsePermissionList("grant", props.getProperty("grant", "")));
    denyPermissions(parsePermissionList("deny", props.getProperty("deny", "")));
  }

  public boolean isExplicitlyDenied(String extensionId) {
    return extensionId != null && denyExtIds.contains(extensionId);
  }

  public boolean isExplicitlyAllowed(String extensionId) {
    return extensionId != null && allowExtIds.contains(extensionId);
  }

  public boolean isAllowPrivileged() {
    return allowPrivileged;
  }
}
