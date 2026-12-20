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

import io.btrace.core.extensions.Permission;
import io.btrace.extension.PermissionPolicy;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.Locale;

final class PolicyFile {
  private Path target;
  private final Properties props = new Properties();

  static PolicyFile fromArgs(String[] args) throws IOException {
    Path t = null;
    Path classpathDir = null;
    boolean home = false;
    for (int i = 0; i < args.length; i++) {
      switch (args[i]) {
        case "--policy-file":
          t = Paths.get(optionValue(args, ++i));
          break;
        case "--home":
          home = true;
          break;
        case "--classpath":
          classpathDir = Paths.get(optionValue(args, ++i));
          break;
      }
    }
    if (t != null && (home || classpathDir != null))
      throw new IllegalArgumentException("Use only one of --policy-file, --home, --classpath");
    PolicyFile pf = new PolicyFile();
    if (t != null) pf.target = t;
    else if (home)
      pf.target = Paths.get(System.getProperty("user.home"), ".btrace", "permissions.properties");
    else if (classpathDir != null)
      pf.target = classpathDir.resolve("META-INF/btrace/permissions.properties");
    else
      pf.target = Paths.get(System.getProperty("user.home"), ".btrace", "permissions.properties");
    pf.loadIfExists();
    return pf;
  }

  private void loadIfExists() throws IOException {
    if (Files.exists(target))
      try (InputStream is = Files.newInputStream(target)) {
        props.load(is);
      }
  }

  /**
   * Applies {@code policy set} options. {@code --allowExtensions}/{@code --denyExtensions} replace
   * that list, and every id they name is also removed from the opposite list, so the newest
   * decision for an id wins instead of being shadowed by an older entry. {@code --grant}/{@code
   * --deny} replace the permission lists the same way. {@code --compat} sets the compatibility
   * level ({@code btrace2}, or {@code none} to remove it). Options not given keep their current
   * values.
   */
  void updateFromArgs(String[] args) {
    List<String> allow = null;
    List<String> deny = null;
    List<String> grant = null;
    List<String> denyPerms = null;
    for (int i = 0; i < args.length; i++) {
      switch (args[i]) {
        case "--allowExtensions":
          allow = splitCsv(optionValue(args, ++i));
          break;
        case "--denyExtensions":
          deny = splitCsv(optionValue(args, ++i));
          break;
        case "--allowPrivileged":
          props.setProperty("allowPrivileged", optionValue(args, ++i));
          break;
        case "--grant":
          grant = permissionList(optionValue(args, ++i));
          break;
        case "--deny":
          denyPerms = permissionList(optionValue(args, ++i));
          break;
        case "--compat":
          setCompat(optionValue(args, ++i));
          break;
      }
    }
    if (grant != null && denyPerms != null) {
      for (String p : grant) {
        if (denyPerms.contains(p)) {
          throw new IllegalArgumentException(
              "Permission '" + p + "' cannot be both granted and denied");
        }
      }
    }
    if (grant != null) {
      List<String> remainingDeny =
          denyPerms != null ? denyPerms : new ArrayList<>(splitCsv(props.getProperty("deny", "")));
      remainingDeny.removeAll(grant);
      props.setProperty("grant", String.join(",", grant));
      props.setProperty("deny", String.join(",", remainingDeny));
    }
    if (denyPerms != null) {
      List<String> remainingGrant = new ArrayList<>(splitCsv(props.getProperty("grant", "")));
      remainingGrant.removeAll(denyPerms);
      props.setProperty("deny", String.join(",", denyPerms));
      props.setProperty("grant", String.join(",", remainingGrant));
    }
    if (allow != null && deny != null) {
      for (String id : allow) {
        if (deny.contains(id)) {
          throw new IllegalArgumentException(
              "Extension '" + id + "' cannot be both allowed and denied");
        }
      }
    }
    if (allow != null) {
      List<String> remainingDeny = deny != null ? deny : new ArrayList<>(getDenyList());
      remainingDeny.removeAll(allow);
      props.setProperty("allowExtensions", String.join(",", allow));
      props.setProperty("denyExtensions", String.join(",", remainingDeny));
    }
    if (deny != null) {
      List<String> remainingAllow = new ArrayList<>(getAllowList());
      remainingAllow.removeAll(deny);
      props.setProperty("denyExtensions", String.join(",", deny));
      props.setProperty("allowExtensions", String.join(",", remainingAllow));
    }
  }

  private void setCompat(String value) {
    String v = value.trim().toLowerCase(Locale.ROOT);
    if (v.isEmpty() || "none".equals(v)) {
      props.remove("compat");
    } else if (PermissionPolicy.COMPAT_BTRACE2.equals(v)) {
      props.setProperty("compat", v);
    } else {
      throw new IllegalArgumentException(
          "Unknown compatibility level '"
              + value
              + "'; use "
              + PermissionPolicy.COMPAT_BTRACE2
              + " or none");
    }
  }

  String describe(boolean json) {
    Map<String, Object> fields = new LinkedHashMap<>();
    fields.put("target", String.valueOf(target));
    fields.put("allowExtensions", props.getProperty("allowExtensions", ""));
    fields.put("denyExtensions", props.getProperty("denyExtensions", ""));
    fields.put("allowPrivileged", props.getProperty("allowPrivileged", "false"));
    fields.put("grant", props.getProperty("grant", ""));
    fields.put("deny", props.getProperty("deny", ""));
    fields.put("compat", props.getProperty("compat", ""));
    Map<String, Object> m = Collections.unmodifiableMap(fields);
    if (json) return toJson(m);
    return String.format(
        "Policy: %s\n  allowExtensions=%s\n  denyExtensions=%s\n  allowPrivileged=%s\n  grant=%s\n"
            + "  deny=%s\n  compat=%s",
        target,
        m.get("allowExtensions"),
        m.get("denyExtensions"),
        m.get("allowPrivileged"),
        m.get("grant"),
        m.get("deny"),
        m.get("compat"));
  }

  void save() throws IOException {
    // A bare relative filename (e.g. --policy-file perms.properties) has a null parent; only
    // create directories when there actually is a parent path.
    Path parent = target.getParent();
    if (parent != null) {
      Files.createDirectories(parent);
    }
    Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
    try (OutputStream os = Files.newOutputStream(tmp)) {
      props.store(os, "BTrace permissions policy");
    }
    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
  }

  Path getTarget() {
    return target;
  }

  static String toJson(Object o) {
    return ExtensionReport.toJson(o);
  }

  List<String> getAllowList() {
    return splitCsv(props.getProperty("allowExtensions", ""));
  }

  List<String> getDenyList() {
    return splitCsv(props.getProperty("denyExtensions", ""));
  }

  boolean isAllowed(String id) {
    return getAllowList().contains(id);
  }

  boolean isDenied(String id) {
    return getDenyList().contains(id);
  }

  void allow(String id) {
    List<String> allow = new ArrayList<>(getAllowList());
    if (!allow.contains(id)) allow.add(id);
    props.setProperty("allowExtensions", String.join(",", allow));
    // remove from deny if present
    List<String> deny = new ArrayList<>(getDenyList());
    deny.remove(id);
    props.setProperty("denyExtensions", String.join(",", deny));
  }

  void deny(String id) {
    List<String> deny = new ArrayList<>(getDenyList());
    if (!deny.contains(id)) deny.add(id);
    props.setProperty("denyExtensions", String.join(",", deny));
    // remove from allow if present
    List<String> allow = new ArrayList<>(getAllowList());
    allow.remove(id);
    props.setProperty("allowExtensions", String.join(",", allow));
  }

  void clear(String id) {
    List<String> allow = new ArrayList<>(getAllowList());
    allow.remove(id);
    props.setProperty("allowExtensions", String.join(",", allow));
    List<String> deny = new ArrayList<>(getDenyList());
    deny.remove(id);
    props.setProperty("denyExtensions", String.join(",", deny));
  }

  String headerSummary() {
    String allowPriv = props.getProperty("allowPrivileged", "false");
    return String.format(
        "Policy: %s | allowExtensions=%s | denyExtensions=%s | allowPrivileged=%s | grant=%s"
            + " | deny=%s | compat=%s",
        String.valueOf(target),
        props.getProperty("allowExtensions", ""),
        props.getProperty("denyExtensions", ""),
        allowPriv,
        props.getProperty("grant", ""),
        props.getProperty("deny", ""),
        props.getProperty("compat", ""));
  }

  /** Parses a {@code --grant}/{@code --deny} value; unknown permission names are rejected. */
  private static List<String> permissionList(String csv) {
    List<String> out = new ArrayList<>();
    for (String name : splitCsv(csv)) {
      String up = name.toUpperCase(Locale.ROOT);
      try {
        Permission.valueOf(up);
      } catch (IllegalArgumentException e) {
        throw new IllegalArgumentException("Unknown permission '" + name + "'");
      }
      if (!out.contains(up)) {
        out.add(up);
      }
    }
    return out;
  }

  private static String optionValue(String[] args, int i) {
    if (i >= args.length) {
      throw new IllegalArgumentException("Missing value for " + args[i - 1]);
    }
    return args[i];
  }

  private static List<String> splitCsv(String csv) {
    List<String> res = new ArrayList<>();
    if (csv == null || csv.trim().isEmpty()) return res;
    for (String s : csv.split(",")) {
      String t = s.trim();
      if (!t.isEmpty()) res.add(t);
    }
    return res;
  }
}
