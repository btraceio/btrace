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
package io.btrace.gradle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.extension.scan.BytecodePermissionRules;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * The build-time scan and the agent's load-time check must apply the same rules. They do because
 * the plugin compiles the agent's rule source into itself rather than keeping a copy; these tests
 * pin that arrangement.
 */
class PermissionScannerTest {
    @TempDir Path tempDir;

    @Test
    void scanAppliesTheSharedRules() throws IOException {
        File impl = jar("impl.jar", "ext/Impl", calling("ext/Impl", "ext/dep/Helper"));
        File dependency = jar("dep.jar", "ext/dep/Helper", calling("ext/dep/Helper", "java/net/Socket"));

        // Nothing in the implementation JAR itself needs a permission; the class it calls on the
        // class path does, and the traversal that finds it is the plugin's own.
        assertEquals(Collections.emptySet(), PermissionScanner.scan(impl));
        assertEquals(
                new HashSet<>(Arrays.asList("NETWORK")),
                PermissionScanner.scan(impl, Collections.singletonList(dependency)));
    }

    @Test
    void btraceModulesOnTheClassPathAreNotScanned() throws IOException {
        // btrace-core's own classes are provided by the agent, not part of the extension; the
        // check must match whatever separator the platform's paths use
        Path coreLibs = Files.createDirectories(tempDir.resolve("btrace-core").resolve("libs"));
        File impl = jar("impl.jar", "ext/Impl", calling("ext/Impl", "ext/dep/Helper"));
        File core =
                jar(
                        "btrace-core/libs/core.jar",
                        "ext/dep/Helper",
                        calling("ext/dep/Helper", "java/net/Socket"));
        assertTrue(PermissionScanner.isProvidedByAgent(core), core.getPath());
        assertEquals(
                Collections.emptySet(), PermissionScanner.scan(impl, Collections.singletonList(core)));
    }

    @Test
    void theRulesAreNotCopiedIntoThePlugin() throws IOException {
        // The shared class must come from btrace-core's source tree, compiled into this build.
        Path pluginSources = Path.of(System.getProperty("btrace.test.pluginBuildFile")).getParent();
        Path shared =
                pluginSources
                        .getParent()
                        .resolve("btrace-core/src/main/java")
                        .resolve(BytecodePermissionRules.class.getName().replace('.', '/') + ".java");
        assertTrue(Files.isRegularFile(shared), "shared rule source not found: " + shared);
        try (var files = Files.walk(pluginSources.resolve("src/main"))) {
            assertFalse(
                    files.anyMatch(f -> f.getFileName().toString().startsWith("BytecodePermissionRules")),
                    "the plugin must not keep its own copy of the scan rules");
        }
        String scanner =
                new String(
                        Files.readAllBytes(
                                pluginSources.resolve(
                                        "src/main/groovy/io/btrace/gradle/PermissionScanner.groovy")),
                        StandardCharsets.UTF_8);
        assertTrue(scanner.contains("BytecodePermissionRules.scanClass("), scanner);
        assertFalse(
                scanner.contains("perms.add("),
                "PermissionScanner must not decide permissions itself; add the rule to"
                        + " BytecodePermissionRules so the agent applies it too");
    }

    private File jar(String name, String internalName, byte[] classBytes) throws IOException {
        Path jar = tempDir.resolve(name);
        try (OutputStream out = Files.newOutputStream(jar);
                JarOutputStream jarOut = new JarOutputStream(out)) {
            jarOut.putNextEntry(new JarEntry(internalName + ".class"));
            jarOut.write(classBytes);
            jarOut.closeEntry();
        }
        return jar.toFile();
    }

    /** A class whose only method instantiates {@code target}. */
    private static byte[] calling(String internalName, String target) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, internalName, null, "java/lang/Object", null);
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "run", "()V", null, null);
        mv.visitCode();
        mv.visitTypeInsn(Opcodes.NEW, target);
        mv.visitInsn(Opcodes.DUP);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, target, "<init>", "()V", false);
        mv.visitInsn(Opcodes.POP);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }
}
