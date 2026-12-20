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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.PermissionSet;
import io.btrace.extension.ExtensionDescriptorDTO;
import io.btrace.extension.ExtensionRegistry;
import io.btrace.extension.ImplementationPermissions;
import io.btrace.extension.PermissionPolicy;
import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * An extension whose manifest declares fewer privileged permissions than its implementation code
 * uses must not link as if it were unprivileged. Every case goes through the real {@link
 * ExtensionLoaderImpl} and {@link ExtensionBridgeImpl}, over extension directories and fat-agent
 * JARs written here.
 */
class UnderDeclaredExtensionTest {
  private static final String SERVICE = "underdeclared.ext.NetService";
  private static final String SERVICE_INTERNAL = "underdeclared/ext/NetService";
  private static final String IMPL_INTERNAL = "underdeclared/ext/NetServiceImpl";
  private static final String SHADED_INTERNAL = "underdeclared/shaded/okhttp/Dialer";

  @TempDir Path tempDir;

  private final List<Closeable> toClose = new ArrayList<>();

  @BeforeEach
  void resetPolicy() {
    PermissionPolicy.get().reset();
  }

  @AfterEach
  void releaseJars() throws IOException {
    // The loader keeps the API jar and the implementation class loader open; Windows cannot
    // delete the @TempDir until they are closed.
    for (Closeable c : toClose) {
      c.close();
    }
  }

  @Test
  void undeclaredPrivilegedUseIsBlockedByDefault() throws Exception {
    String id = "underdeclared-fs";
    ExtensionLoaderImpl loader = filesystemLoader(id, "", socketAndThreadImpl());

    Class<?> linked = new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE);

    assertNull(linked, "an implementation using undeclared NETWORK and THREADS must not link");
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason, "the block must be recorded so that it reaches the client");
    assertTrue(reason.startsWith("Blocked privileged extension."), reason);
    assertTrue(reason.contains("NETWORK") && reason.contains("THREADS"), reason);
    assertTrue(reason.contains("not declared"), reason);
  }

  @Test
  void undeclaredUseInAShadedDependencyIsBlocked() throws Exception {
    String id = "underdeclared-shaded";
    Map<String, byte[]> impl = new LinkedHashMap<>();
    impl.put(IMPL_INTERNAL, plainImpl());
    impl.put(SHADED_INTERNAL, classCalling(SHADED_INTERNAL, null, "java/net/Socket"));
    ExtensionLoaderImpl loader = filesystemLoader(id, "", impl);

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE));
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason);
    assertTrue(reason.contains("NETWORK"), reason);
  }

  @Test
  void declaredPrivilegedUseStillNeedsThePolicy() throws Exception {
    String id = "declared-fs";
    ExtensionLoaderImpl loader = filesystemLoader(id, "NETWORK,THREADS", socketAndThreadImpl());

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE));
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason);
    assertFalse(reason.contains("not declared"), reason);
  }

  @Test
  void accuratelyDeclaredUnprivilegedExtensionLinks() throws Exception {
    String id = "plain-fs";
    ExtensionLoaderImpl loader =
        filesystemLoader(id, "", Collections.singletonMap(IMPL_INTERNAL, plainImpl()));

    Class<?> linked = new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE);

    assertNotNull(linked);
    assertEquals(SERVICE + "Impl", linked.getName());
    assertNull(ExtensionRegistry.getFailedExtensions().get(id));
    assertNull(ExtensionRegistry.getExtensionWarnings().get(id));
  }

  @Test
  void allowedExtensionLinksButTheMismatchIsReported() throws Exception {
    String id = "underdeclared-allowed";
    PermissionPolicy.get().setAllowExtensionsCsv(id);
    ExtensionLoaderImpl loader = filesystemLoader(id, "", socketAndThreadImpl());

    Class<?> linked = new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE);

    assertNotNull(linked, "the operator allowed this extension by id");
    assertEquals(SERVICE + "Impl", linked.getName());
    String warning = ExtensionRegistry.getExtensionWarnings().get(id);
    assertNotNull(warning, "linking an under-declared extension must still warn the client");
    assertTrue(warning.contains("NETWORK") && warning.contains("THREADS"), warning);
  }

  @Test
  void grantCoveringWhatTheCodeUsesLinksButTheMismatchIsReported() throws Exception {
    String id = "underdeclared-granted";
    PermissionPolicy.get()
        .grantPermissions(PermissionSet.of(Permission.NETWORK, Permission.THREADS));
    ExtensionLoaderImpl loader = filesystemLoader(id, "", socketAndThreadImpl());

    Class<?> linked = new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE);

    assertNotNull(linked, "grant= lists every privileged permission the code uses");
    String warning = ExtensionRegistry.getExtensionWarnings().get(id);
    assertNotNull(warning);
    assertTrue(warning.contains("NETWORK") && warning.contains("THREADS"), warning);
  }

  @Test
  void grantMustCoverUndeclaredPermissionsToo() throws Exception {
    String id = "underdeclared-partly-granted";
    PermissionPolicy.get().grantPermissions(PermissionSet.of(Permission.NETWORK));
    ExtensionLoaderImpl loader = filesystemLoader(id, "NETWORK", socketAndThreadImpl());

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE));
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason);
    assertTrue(reason.contains("grant=NETWORK,THREADS"), reason);
    assertTrue(reason.contains("not declared"), reason);
  }

  @Test
  void denyAppliesToUndeclaredPermissions() throws Exception {
    String id = "underdeclared-denied";
    PermissionPolicy policy = PermissionPolicy.get();
    policy.setAllowExtensionsCsv(id);
    policy.denyPermissions(PermissionSet.of(Permission.NETWORK));
    ExtensionLoaderImpl loader = filesystemLoader(id, "", socketAndThreadImpl());

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE));
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason);
    assertTrue(reason.startsWith("Blocked by policy (deny=NETWORK)"), reason);
  }

  @Test
  void grantCannotCoverAnUnreadableImplementation() throws Exception {
    String id = "garbage-granted";
    PermissionPolicy.get().grantPermissions(PermissionSet.all());
    byte[] notAClass = "not a class file".getBytes(StandardCharsets.ISO_8859_1);
    ExtensionLoaderImpl loader =
        filesystemLoader(id, "", Collections.singletonMap(IMPL_INTERNAL, notAClass));

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE));
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason);
    assertTrue(reason.contains("allowExtensions=" + id), reason);
    assertTrue(reason.contains("could not be verified"), reason);
  }

  @Test
  void unreadableImplementationIsTreatedAsPrivileged() throws Exception {
    String id = "garbage-fs";
    byte[] notAClass = "not a class file".getBytes(StandardCharsets.ISO_8859_1);
    ExtensionLoaderImpl loader =
        filesystemLoader(id, "", Collections.singletonMap(IMPL_INTERNAL, notAClass));

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE));
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason);
    assertTrue(reason.contains("could not be verified"), reason);
  }

  @Test
  void undeclaredPrivilegedUseInAnEmbeddedExtensionIsBlocked() throws Exception {
    String id = "underdeclared-embedded";
    ExtensionLoaderImpl loader = embeddedLoader(id, "", socketAndThreadImpl());

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE));
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason);
    assertTrue(reason.contains("NETWORK") && reason.contains("THREADS"), reason);
    assertTrue(reason.contains("not declared"), reason);
  }

  @Test
  void accuratelyDeclaredEmbeddedExtensionLinks() throws Exception {
    String id = "plain-embedded";
    ExtensionLoaderImpl loader =
        embeddedLoader(id, "", Collections.singletonMap(IMPL_INTERNAL, plainImpl()));

    Class<?> linked = new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE);

    assertNotNull(linked);
    assertEquals(SERVICE + "Impl", linked.getName());
  }

  @Test
  void scanResultIsComputedOncePerExtension() throws Exception {
    String id = "underdeclared-cached";
    ExtensionLoaderImpl loader = filesystemLoader(id, "", socketAndThreadImpl());
    ExtensionDescriptorDTO descriptor = loader.getExtension(id);

    ImplementationPermissions first = loader.implementationPermissions(descriptor);
    ImplementationPermissions second = loader.implementationPermissions(descriptor);

    assertTrue(first == second, "the implementation must be scanned once, not per call site");
    assertTrue(first.detected().has(Permission.NETWORK));
    assertTrue(first.undeclared().has(Permission.THREADS));
  }

  // ---- fixtures ----

  @Test
  void compatLinksASplitExtensionForRewrittenProbesOnly() throws Exception {
    String id = "btrace-reflection";
    PermissionPolicy.get().setCompat("btrace2");
    ExtensionLoaderImpl loader =
        filesystemLoader(id, "REFLECTION", Collections.singletonMap(IMPL_INTERNAL, plainImpl()));
    ExtensionBridgeImpl bridge = new ExtensionBridgeImpl(loader);

    assertNull(bridge.getExtensionClass(SERVICE, false), "a probe written against the new API");
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason);
    assertFalse(reason.contains("compat="), "no pointer for a probe the switch does not cover");
    assertNotNull(bridge.getExtensionClass(SERVICE, true), "a rewritten BTraceUtils probe");
  }

  @Test
  void withoutCompatARewrittenProbeIsPointedAtTheSwitch() throws Exception {
    String id = "btrace-env";
    ExtensionLoaderImpl loader =
        filesystemLoader(id, "ENVIRONMENT", Collections.singletonMap(IMPL_INTERNAL, plainImpl()));

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE, true));
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason);
    assertTrue(reason.contains("grant=ENVIRONMENT"), reason);
    assertTrue(reason.contains("compat=btrace2"), reason);
  }

  @Test
  void compatDoesNotAllowOtherPrivilegedExtensions() throws Exception {
    String id = "compat-other";
    PermissionPolicy.get().setCompat("btrace2");
    ExtensionLoaderImpl loader =
        filesystemLoader(id, "REFLECTION", Collections.singletonMap(IMPL_INTERNAL, plainImpl()));

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE, true));
  }

  @Test
  void extensionBuiltBeforeTheEnvironmentRuleIsBlockedWithoutCompat() throws Exception {
    String id = "old-env-blocked";
    ExtensionLoaderImpl loader = filesystemLoader(id, "", getenvImpl(), null);

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE));
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason);
    assertTrue(reason.contains("ENVIRONMENT"), reason);
  }

  @Test
  void compatLinksAnExtensionBuiltBeforeTheEnvironmentRuleWithAWarning() throws Exception {
    String id = "old-env-compat";
    PermissionPolicy.get().setCompat("btrace2");
    ExtensionLoaderImpl loader = filesystemLoader(id, "", getenvImpl(), null);

    Class<?> linked = new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE);

    assertNotNull(linked, "its manifest could not declare ENVIRONMENT");
    assertNull(ExtensionRegistry.getFailedExtensions().get(id));
    String warning = ExtensionRegistry.getExtensionWarnings().get(id);
    assertNotNull(warning);
    assertTrue(warning.contains("built before 3.1.0") && warning.contains("ENVIRONMENT"), warning);
  }

  @Test
  void compatDoesNotExcuseAnExtensionWrittenByTheCurrentRules() throws Exception {
    String id = "new-env-compat";
    PermissionPolicy.get().setCompat("btrace2");
    ExtensionLoaderImpl loader = filesystemLoader(id, "", getenvImpl(), "2");

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE));
    assertNotNull(ExtensionRegistry.getFailedExtensions().get(id));
  }

  @Test
  void compatExcusesOnlyEnvironmentAndJvmControl() throws Exception {
    String id = "old-env-socket";
    PermissionPolicy.get().setCompat("btrace2");
    Map<String, byte[]> impl = new LinkedHashMap<>();
    impl.put(IMPL_INTERNAL, plainImpl());
    impl.put(SHADED_INTERNAL, classCalling(SHADED_INTERNAL, null, "java/net/Socket"));
    impl.put("underdeclared/ext/Env", getenvClass("underdeclared/ext/Env", null));
    ExtensionLoaderImpl loader = filesystemLoader(id, "", impl, null);

    assertNull(new ExtensionBridgeImpl(loader).getExtensionClass(SERVICE));
    String reason = ExtensionRegistry.getFailedExtensions().get(id);
    assertNotNull(reason);
    assertTrue(reason.contains("NETWORK"), reason);
  }

  /** An implementation whose {@code ping()} reads an environment variable. */
  private static Map<String, byte[]> getenvImpl() {
    return Collections.singletonMap(IMPL_INTERNAL, getenvClass(IMPL_INTERNAL, SERVICE_INTERNAL));
  }

  private static byte[] getenvClass(String internalName, String iface) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cw.visit(
        Opcodes.V1_8,
        Opcodes.ACC_PUBLIC,
        internalName,
        null,
        "java/lang/Object",
        iface != null ? new String[] {iface} : null);
    MethodVisitor init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
    init.visitCode();
    init.visitVarInsn(Opcodes.ALOAD, 0);
    init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
    init.visitInsn(Opcodes.RETURN);
    init.visitMaxs(0, 0);
    init.visitEnd();
    MethodVisitor ping = cw.visitMethod(Opcodes.ACC_PUBLIC, "ping", "()V", null, null);
    ping.visitCode();
    ping.visitLdcInsn("HOME");
    ping.visitMethodInsn(
        Opcodes.INVOKESTATIC,
        "java/lang/System",
        "getenv",
        "(Ljava/lang/String;)Ljava/lang/String;",
        false);
    ping.visitInsn(Opcodes.POP);
    ping.visitInsn(Opcodes.RETURN);
    ping.visitMaxs(0, 0);
    ping.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  private static Map<String, byte[]> socketAndThreadImpl() {
    return Collections.singletonMap(
        IMPL_INTERNAL,
        classCalling(IMPL_INTERNAL, SERVICE_INTERNAL, "java/net/Socket", "java/lang/Thread"));
  }

  private static byte[] plainImpl() {
    return classCalling(IMPL_INTERNAL, SERVICE_INTERNAL);
  }

  /** A class with a {@code ping()} method that instantiates each of the given JDK types. */
  private static byte[] classCalling(String internalName, String iface, String... jdkTypes) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cw.visit(
        Opcodes.V1_8,
        Opcodes.ACC_PUBLIC,
        internalName,
        null,
        "java/lang/Object",
        iface != null ? new String[] {iface} : null);
    MethodVisitor init = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
    init.visitCode();
    init.visitVarInsn(Opcodes.ALOAD, 0);
    init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
    init.visitInsn(Opcodes.RETURN);
    init.visitMaxs(0, 0);
    init.visitEnd();
    MethodVisitor ping = cw.visitMethod(Opcodes.ACC_PUBLIC, "ping", "()V", null, null);
    ping.visitCode();
    for (String type : jdkTypes) {
      ping.visitTypeInsn(Opcodes.NEW, type);
      ping.visitInsn(Opcodes.DUP);
      ping.visitMethodInsn(Opcodes.INVOKESPECIAL, type, "<init>", "()V", false);
      ping.visitInsn(Opcodes.POP);
    }
    ping.visitInsn(Opcodes.RETURN);
    ping.visitMaxs(0, 0);
    ping.visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  private static byte[] serviceInterface() {
    ClassWriter cw = new ClassWriter(0);
    cw.visit(
        Opcodes.V1_8,
        Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_INTERFACE,
        SERVICE_INTERNAL,
        null,
        "java/lang/Object",
        null);
    cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, "ping", "()V", null, null).visitEnd();
    cw.visitEnd();
    return cw.toByteArray();
  }

  private ExtensionLoaderImpl filesystemLoader(
      String id, String declaredPermissions, Map<String, byte[]> implClasses) throws Exception {
    return filesystemLoader(id, declaredPermissions, implClasses, "2");
  }

  /**
   * @param permissionRules the {@code BTrace-Permission-Rules} value, or {@code null} for a
   *     manifest written before 3.1.0
   */
  private ExtensionLoaderImpl filesystemLoader(
      String id,
      String declaredPermissions,
      Map<String, byte[]> implClasses,
      String permissionRules)
      throws Exception {
    Path repo = tempDir.resolve("repo-" + id);
    Path extDir = Files.createDirectories(repo.resolve(id));
    Path apiJar = extDir.resolve(id + "-api.jar");
    String implName = id + "-impl.jar";

    Manifest manifest = manifest();
    Attributes attrs = manifest.getMainAttributes();
    attrs.putValue("BTrace-Extension-Id", id);
    attrs.putValue("BTrace-Extension-Version", "1.0.0");
    attrs.putValue("BTrace-Extension-Services", SERVICE);
    attrs.putValue("BTrace-Extension-Impl", implName);
    attrs.putValue("BTrace-Extension-Permissions", declaredPermissions);
    if (permissionRules != null) {
      attrs.putValue("BTrace-Permission-Rules", permissionRules);
    }
    writeJar(
        apiJar,
        manifest,
        Collections.singletonMap(SERVICE_INTERNAL + ".class", serviceInterface()));

    Map<String, byte[]> implEntries = new LinkedHashMap<>();
    for (Map.Entry<String, byte[]> e : implClasses.entrySet()) {
      implEntries.put(e.getKey() + ".class", e.getValue());
    }
    writeJar(extDir.resolve(implName), manifest(), implEntries);

    // The test instrumentation cannot append to the bootstrap class path, so the API is made
    // visible through the parent class loader instead.
    URLClassLoader apiLoader =
        new URLClassLoader(new URL[] {apiJar.toUri().toURL()}, getClass().getClassLoader());
    toClose.add(apiLoader);
    ExtensionLoaderImpl loader =
        new ExtensionLoaderImpl(
            Collections.singletonList(new FileSystemExtensionRepository(repo, 0)),
            apiLoader,
            ExtensionConfig.createDefault(),
            instrumentation(),
            "3.0.0");
    return discover(loader, id);
  }

  private ExtensionLoaderImpl embeddedLoader(
      String id, String declaredPermissions, Map<String, byte[]> implClasses) throws Exception {
    Path fatJar = tempDir.resolve("fat-" + id + ".jar");
    String base = "META-INF/btrace-extensions/" + id + "/";
    Manifest manifest = manifest();
    manifest.getMainAttributes().putValue("BTrace-Embedded-Extensions", id);

    Map<String, byte[]> entries = new LinkedHashMap<>();
    String properties =
        "id="
            + id
            + "\nversion=1.0.0\nservices="
            + SERVICE
            + "\npermissions="
            + declaredPermissions;
    entries.put(base + "extension.properties", properties.getBytes(StandardCharsets.ISO_8859_1));
    // As in a fat agent: API classes flattened at the root, implementation as .classdata.
    entries.put(SERVICE_INTERNAL + ".class", serviceInterface());
    for (Map.Entry<String, byte[]> e : implClasses.entrySet()) {
      entries.put(base + e.getKey() + ".classdata", e.getValue());
    }
    writeJar(fatJar, manifest, entries);

    URLClassLoader fatLoader =
        new URLClassLoader(new URL[] {fatJar.toUri().toURL()}, getClass().getClassLoader());
    toClose.add(fatLoader);
    ExtensionLoaderImpl loader =
        new ExtensionLoaderImpl(
            Collections.singletonList(new EmbeddedExtensionRepository(fatLoader)),
            fatLoader,
            ExtensionConfig.createDefault(),
            instrumentation(),
            "3.0.0",
            fatLoader);
    return discover(loader, id);
  }

  private ExtensionLoaderImpl discover(ExtensionLoaderImpl loader, String id) {
    loader.discoverExtensions();
    ExtensionDescriptorDTO descriptor = loader.getExtension(id);
    assertNotNull(descriptor, "extension was not discovered: " + id);
    if (descriptor.getClassLoader() instanceof Closeable) {
      toClose.add((Closeable) descriptor.getClassLoader());
    }
    return loader;
  }

  private Instrumentation instrumentation() {
    return (Instrumentation)
        Proxy.newProxyInstance(
            getClass().getClassLoader(),
            new Class<?>[] {Instrumentation.class},
            (proxy, method, args) -> {
              if (method.getName().equals("appendToBootstrapClassLoaderSearch")) {
                toClose.add((JarFile) args[0]);
              }
              return method.getReturnType() == boolean.class ? Boolean.FALSE : null;
            });
  }

  private static Manifest manifest() {
    Manifest manifest = new Manifest();
    manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
    return manifest;
  }

  private static void writeJar(Path jar, Manifest manifest, Map<String, byte[]> entries)
      throws IOException {
    try (OutputStream output = Files.newOutputStream(jar);
        JarOutputStream jarOutput = new JarOutputStream(output, manifest)) {
      for (Map.Entry<String, byte[]> e : entries.entrySet()) {
        jarOutput.putNextEntry(new JarEntry(e.getKey()));
        jarOutput.write(e.getValue());
        jarOutput.closeEntry();
      }
    }
  }
}
