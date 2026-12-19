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
package io.btrace.extension.impl;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.PermissionSet;
import io.btrace.extension.ImplementationPermissions;
import io.btrace.extension.scan.BytecodePermissionRules;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

/**
 * Reads the implementation classes an extension is about to be linked from and reports the
 * permissions they need, using the same {@link BytecodePermissionRules} the Gradle plugin applies
 * at build time.
 *
 * <p>Every class the implementation class loader could define is read, whether or not anything
 * reaches it: the whole implementation JAR of a filesystem extension, the whole {@code .classdata}
 * tree of an embedded one. Dependencies shaded into the implementation are therefore covered, and a
 * relocated package makes no difference because the rules match the JDK classes being called, not
 * the caller. This is a subset of what the plugin scans (it also follows references into the
 * unshaded class path), so an extension packaged with permission scanning on is never reported.
 *
 * <p>Anything that prevents a complete reading yields {@link ImplementationPermissions#unverified},
 * never an empty result.
 */
final class ImplementationPermissionScanner {
  private static final String CLASS_SUFFIX = ".class";
  private static final String CLASSDATA_SUFFIX = ".classdata";

  private ImplementationPermissionScanner() {}

  /** Scans the implementation JAR of a filesystem extension. */
  static ImplementationPermissions scanJar(Path implJar, PermissionSet declared) {
    Set<String> names = new HashSet<>();
    try (JarFile jar = new JarFile(implJar.toFile())) {
      Manifest manifest = jar.getManifest();
      if (manifest != null) {
        String classPath = manifest.getMainAttributes().getValue(Attributes.Name.CLASS_PATH);
        if (classPath != null && !classPath.trim().isEmpty()) {
          // The implementation class loader would follow it to JARs that are not read here.
          return ImplementationPermissions.unverified(
              implJar.getFileName() + " has a Class-Path manifest attribute");
        }
      }
      Enumeration<JarEntry> entries = jar.entries();
      while (entries.hasMoreElements()) {
        JarEntry entry = entries.nextElement();
        // Every class entry, wherever it sits: multi-release versions are loadable too.
        if (entry.isDirectory() || !entry.getName().endsWith(CLASS_SUFFIX)) {
          continue;
        }
        String problem = scanEntry(entry.getName(), jar.getInputStream(entry), names);
        if (problem != null) {
          return ImplementationPermissions.unverified(problem);
        }
      }
    } catch (IOException e) {
      return ImplementationPermissions.unverified("cannot read " + implJar + ": " + e);
    }
    return ImplementationPermissions.verified(declared, toPermissions(names));
  }

  /**
   * Scans the {@code .classdata} tree of an embedded extension.
   *
   * @param resourceBase the extension's resource directory, {@code META-INF/btrace-extensions/<id>}
   * @param resourceLoader the loader {@link ClassDataLoader} reads the class data through
   */
  static ImplementationPermissions scanEmbedded(
      String resourceBase, ClassLoader resourceLoader, PermissionSet declared) {
    String prefix = resourceBase.endsWith("/") ? resourceBase : resourceBase + "/";
    Set<String> entries = new LinkedHashSet<>();
    try {
      // The directory itself need not be an entry of the JAR, but its descriptor always is.
      Enumeration<URL> roots = resourceLoader.getResources(prefix + "extension.properties");
      if (!roots.hasMoreElements()) {
        return ImplementationPermissions.unverified("no resources found under " + prefix);
      }
      while (roots.hasMoreElements()) {
        URL root = roots.nextElement();
        String problem = listClassData(root, prefix, entries);
        if (problem != null) {
          return ImplementationPermissions.unverified(problem);
        }
      }
      Set<String> names = new HashSet<>();
      for (String entry : entries) {
        // Read through the same loader, by the same name, as ClassDataLoader will.
        InputStream in = resourceLoader.getResourceAsStream(entry);
        if (in == null) {
          return ImplementationPermissions.unverified("cannot open " + entry);
        }
        String problem = scanEntry(entry, in, names);
        if (problem != null) {
          return ImplementationPermissions.unverified(problem);
        }
      }
      return ImplementationPermissions.verified(declared, toPermissions(names));
    } catch (IOException e) {
      return ImplementationPermissions.unverified("cannot read " + prefix + ": " + e);
    }
  }

  /**
   * Collects the {@code .classdata} entries below {@code prefix} in the JAR or directory that
   * {@code descriptor} was found in.
   *
   * @return a problem, or {@code null}
   */
  private static String listClassData(URL descriptor, String prefix, Set<String> entries)
      throws IOException {
    String form = descriptor.toExternalForm();
    try {
      if (form.startsWith("jar:")) {
        int sep = form.indexOf("!/");
        if (sep < 0 || !form.startsWith("jar:file:")) {
          return "unsupported resource location " + form;
        }
        File jarPath = new File(new URI(form.substring("jar:".length(), sep)));
        // The class data may sit below a section directory of a masked JAR; keep the entries
        // addressable by the name the loader resolves, which starts at the prefix.
        String inJar = form.substring(sep + 2);
        String section = inJar.substring(0, inJar.length() - "extension.properties".length());
        try (JarFile jar = new JarFile(jarPath)) {
          Enumeration<JarEntry> all = jar.entries();
          while (all.hasMoreElements()) {
            String name = all.nextElement().getName();
            if (name.startsWith(section) && name.endsWith(CLASSDATA_SUFFIX)) {
              entries.add(prefix + name.substring(section.length()));
            }
          }
        }
        return null;
      }
      if (form.startsWith("file:")) {
        Path dir = new File(new URI(form)).toPath().getParent();
        // No lambda or stream: this can run while the agent is still starting, where linking an
        // invokedynamic call site is not safe (see ExtensionLoader.initialize).
        Files.walkFileTree(
            dir,
            new SimpleFileVisitor<Path>() {
              @Override
              public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.toString().endsWith(CLASSDATA_SUFFIX)) {
                  entries.add(
                      prefix + dir.relativize(file).toString().replace(File.separatorChar, '/'));
                }
                return FileVisitResult.CONTINUE;
              }
            });
        return null;
      }
    } catch (URISyntaxException | IllegalArgumentException e) {
      return "unsupported resource location " + form + ": " + e;
    }
    return "unsupported resource location " + form;
  }

  /**
   * @return a problem, or {@code null}
   */
  private static String scanEntry(String entryName, InputStream in, Set<String> names)
      throws IOException {
    byte[] bytes;
    try (InputStream is = in) {
      bytes = ClassDataLoader.readAllBytes(is);
    }
    try {
      BytecodePermissionRules.scanClass(bytes, names, null);
      return null;
    } catch (RuntimeException e) {
      // Not a class file this ASM version can read. What it would do when defined is unknown.
      return "cannot parse " + entryName + ": " + e;
    }
  }

  private static PermissionSet toPermissions(Set<String> names) {
    List<Permission> permissions = new ArrayList<>(names.size());
    for (String name : names) {
      // BytecodePermissionRulesTest pins that every reported name is a Permission constant.
      permissions.add(Permission.valueOf(name));
    }
    return PermissionSet.of(permissions.toArray(new Permission[0]));
  }
}
