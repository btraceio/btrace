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
package io.btrace.instr;

import static org.junit.jupiter.api.Assertions.*;

import io.btrace.core.ArgsMap;
import io.btrace.core.BTraceRuntime;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Sampled;
import io.btrace.core.annotations.Where;
import io.btrace.core.extensions.Permission;
import java.lang.reflect.Method;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledForJreRange;
import org.junit.jupiter.api.condition.JRE;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Tests for ClassFileApiBackend. All tests are enabled only on JDK 24+ where java.lang.classfile is
 * available (and the backend class is loadable).
 */
@EnabledForJreRange(min = JRE.JAVA_24)
class ClassFileApiBackendTest {

  @BeforeAll
  static void installRuntime() throws Throwable {
    // ClassInfo.isBootstrap() consults the installed BTrace runtime (same setup as ClassInfoTest)
    Class<?> accessImpl = Class.forName("io.btrace.runtime.BTraceRuntimeAccessImpl");
    Method m = accessImpl.getDeclaredMethod("install");
    m.setAccessible(true);
    m.invoke(null);
  }

  @Test
  void classFileApiReadsClassHeaders() {
    // forced ClassFile API path on a class file ASM could also read: proves the reader itself
    ClassHeader header =
        ClassHeaderReader.readWithClassFileApi(
            ClassHeaderReaderTest.classBytes(org.objectweb.asm.Opcodes.V17));
    assertEquals(ClassHeaderReaderTest.CLASS_NAME, header.getClassName());
    assertEquals("java/util/AbstractList", header.getSuperName());
    assertArrayEquals(new String[] {"java/io/Serializable"}, header.getInterfaces());
    assertFalse(header.isInterface());
  }

  @Test
  void classInfoResolvesHierarchyOfClassFilesNewerThanAsm() {
    requireJdk28ForVersion72();
    // The failing CI case in a nutshell: type-assignability checks on a JDK 28 target read the
    // JDK's own (major 72) classes, which ASM rejects; the ClassFile API must serve them instead.
    byte[] bytes = ClassHeaderReaderTest.classBytes(ClassHeaderReaderTest.NEWER_THAN_ASM);
    ClassCache cache = ClassCache.getInstance();
    ClassInfo info =
        cache.get(ClassHeaderReaderTest.loaderServing(bytes), ClassHeaderReaderTest.CLASS_NAME);
    assertTrue(info.isAvailable(), "hierarchy of a newer-than-ASM class must be loadable");
    assertTrue(
        info.getSupertypes(false).contains(cache.get(AbstractList.class)),
        "supertypes must include java.util.AbstractList: " + info.getSupertypes(false));
  }

  @Test
  void supportsVersionAbove71() {
    InstrumentationBackend backend = BackendSelector.select(72);
    assertFalse(
        backend instanceof AsmInstrumentationBackend,
        "Expected ClassFile API backend for version 72 on JDK 24+");
    assertTrue(backend.supports(72));
    assertTrue(backend.supports(80));
    assertFalse(backend.supports(71));
  }

  @Test
  void returnsNullWhenNoProbesMatch() {
    InstrumentationBackend backend = BackendSelector.select(72);
    // Pass empty probe list — no match possible
    byte[] result = backend.instrument(null, buildMinimalClass(72), Collections.emptyList());
    assertNull(result);
  }

  @Test
  void entryProbeInjectedIntoMatchingMethod() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "doWork");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "doWork", Kind.ENTRY, "()V");

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes when probe matches");
    // Patch back to ASM-readable version to inspect the result
    assertTrue(
        containsInvokeDynamic(patchVersion(result, 65), "doWork", "$btrace$"),
        "Expected INVOKEDYNAMIC for BTrace probe in doWork");
  }

  @Test
  void entryProbeNotInjectedWhenMethodNameMismatches() {
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "doWork");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "otherMethod", Kind.ENTRY, "()V");

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Expected null when no method name matches");
  }

  @Test
  void entryProbeInjectedWhenTypeConstraintMatches() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithStaticCall(72, "com/example/Target", "callTopLevel");
    BTraceProbe probe =
        buildStubProbeWithType(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            Kind.ENTRY,
            "()V",
            "long (java.lang.String, long)");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected type-constrained ENTRY probe to match method descriptor");
    assertTrue(containsInvokeDynamic(patchVersion(result, 65), "callTopLevel", "$btrace$"));
  }

  @Test
  void entryProbeSkippedWhenTypeConstraintMismatches() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithStaticCall(72, "com/example/Target", "callTopLevel");
    BTraceProbe probe =
        buildStubProbeWithType(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            Kind.ENTRY,
            "()V",
            "int (java.lang.String, long)");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Expected mismatched type-constrained ENTRY probe to be skipped");
  }

  // --- Task 1: ENTRY ordinary enclosing-method arguments ---

  @Test
  void entryProbePassesTypedMethodArgs() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            Kind.ENTRY,
            "(Ljava/lang/String;J)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected ENTRY probe capturing typed method args to be injected");
    byte[] readable = patchVersion(result, 65);
    assertLoadsWithoutVerifyError(readable, "com.example.Target");
    String desc = getInvokeDynamicDescriptor(readable, "callTopLevel", "$btrace$");
    assertEquals("(Ljava/lang/String;J)V", desc);
  }

  @Test
  void entryProbePassesTypedMethodArgsStatic() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithStaticCall(72, "com/example/Target", "callTopLevel");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            Kind.ENTRY,
            "(Ljava/lang/String;J)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected ENTRY probe on static method with typed args to be injected");
    byte[] readable = patchVersion(result, 65);
    assertLoadsWithoutVerifyError(readable, "com.example.Target");
    String desc = getInvokeDynamicDescriptor(readable, "callTopLevel", "$btrace$");
    assertEquals("(Ljava/lang/String;J)V", desc);
  }

  // --- Task 3 (ENTRY/RETURN share): AnyType[] aggregate packaging ---

  @Test
  void entryProbePackagesAnyTypeArrayArgs() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            Kind.ENTRY,
            "([Lio/btrace/core/types/AnyType;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected ENTRY AnyType[] probe to be injected");
    byte[] readable = patchVersion(result, 65);
    assertLoadsWithoutVerifyError(readable, "com.example.Target");
    String desc = getInvokeDynamicDescriptor(readable, "callTopLevel", "$btrace$");
    assertEquals("([Ljava/lang/Object;)V", desc);
    assertTrue(
        countOpcode(readable, "callTopLevel", Opcodes.ANEWARRAY) >= 1,
        "Expected anewarray for AnyType[] aggregate packaging");
  }

  // --- Task 2: RETURN ordinary enclosing-method arguments ---

  @Test
  void returnProbePassesTypedMethodArgs() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTarget",
            Kind.RETURN,
            "(Ljava/lang/String;J)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected RETURN probe capturing typed method args to be injected");
    byte[] readable = patchVersion(result, 65);
    assertLoadsWithoutVerifyError(readable, "com.example.Target");
    String desc = getInvokeDynamicDescriptor(readable, "callTarget", "$btrace$");
    assertEquals("(Ljava/lang/String;J)V", desc);
  }

  @Test
  void returnProbePackagesAnyTypeArrayArgs() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTarget",
            Kind.RETURN,
            "([Lio/btrace/core/types/AnyType;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected RETURN AnyType[] probe to be injected");
    byte[] readable = patchVersion(result, 65);
    assertLoadsWithoutVerifyError(readable, "com.example.Target");
    String desc = getInvokeDynamicDescriptor(readable, "callTarget", "$btrace$");
    assertEquals("([Ljava/lang/Object;)V", desc);
    assertTrue(
        countOpcode(readable, "callTarget", Opcodes.ANEWARRAY) >= 1,
        "Expected anewarray for AnyType[] aggregate packaging");
  }

  // --- Task 3 (CALL): AnyType[] aggregate packaging of call arguments ---

  @Test
  void callProbePackagesAnyTypeArrayArgs() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setMethod("callTarget");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "([Lio/btrace/core/types/AnyType;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected CALL AnyType[] probe to be injected");
    byte[] readable = patchVersion(result, 65);
    assertLoadsWithoutVerifyError(readable, "com.example.Target");
    String desc = getInvokeDynamicDescriptor(readable, "callTopLevel", "$btrace$");
    assertEquals("([Ljava/lang/Object;)V", desc);
    assertTrue(
        countOpcode(readable, "callTopLevel", Opcodes.ANEWARRAY) >= 1,
        "Expected anewarray for AnyType[] aggregate packaging of call args");
  }

  @Test
  void callProbePackagesAnyTypeArrayArgsEmpty() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithVoidCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setMethod("callTargetVoid");
    location.setType("()V");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "([Lio/btrace/core/types/AnyType;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected CALL AnyType[] probe on a no-arg call to be injected");
    byte[] readable = patchVersion(result, 65);
    assertLoadsWithoutVerifyError(readable, "com.example.Target");
    String desc = getInvokeDynamicDescriptor(readable, "callTopLevel", "$btrace$");
    assertEquals("([Ljava/lang/Object;)V", desc);
  }

  @Test
  void returnProbeInjectedBeforeReturn() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "compute");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "compute", Kind.RETURN, "()V");

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for RETURN probe");
    assertTrue(
        containsInvokeDynamic(patchVersion(result, 65), "compute", "$btrace$"),
        "Expected INVOKEDYNAMIC for BTrace probe in compute");
  }

  @Test
  void noInjectionWhenCallProbeHasNoCallSite() {
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "doWork");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "doWork", Kind.CALL, "()V");

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Expected null when CALL probe has no matching call site");
  }

  @Test
  void lineProbeInjectedBeforeMatchingLine() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithLineNumber(72, "com/example/Target", "doWork", 42);
    Location location = new Location();
    location.setValue(Kind.LINE);
    location.setLine(42);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "doWork", location, "(I)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for matching LINE probe");
    byte[] readable = patchVersion(result, 65);
    assertEquals("(I)V", getInvokeDynamicDescriptor(readable, "doWork", "$btrace$"));
    assertBTraceBeforeOpcode(readable, "doWork", Opcodes.RETURN);
  }

  @Test
  void lineProbeNotInjectedWhenLineMismatches() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithLineNumber(72, "com/example/Target", "doWork", 42);
    Location location = new Location();
    location.setValue(Kind.LINE);
    location.setLine(43);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "doWork", location, "(I)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Expected no instrumentation for a non-matching line");
  }

  @Test
  void lineProbePassesSelfClassAndMethod() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithLineNumber(72, "com/example/Target", "doWork", 42);
    Location location = new Location();
    location.setValue(Kind.LINE);
    location.setLine(42);
    BTraceProbe probe =
        buildStubProbeWithCoreParams(
            "com/example/MyTrace",
            "com.example.Target",
            "doWork",
            location,
            "(ILjava/lang/Object;Ljava/lang/String;Ljava/lang/String;)V",
            1,
            2,
            3);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(ILjava/lang/Object;Ljava/lang/String;Ljava/lang/String;)V",
        getInvokeDynamicDescriptor(readable, "doWork", "$btrace$"));
    assertTrue(containsLdc(readable, "doWork", "com.example.Target"));
    assertTrue(containsLdc(readable, "doWork", "doWork"));
  }

  @Test
  void lineProbeAfterInjectedAtNextLineBoundary() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithLineNumbers(72, "com/example/Target", "doWork", 42, 43);
    Location location = new Location();
    location.setValue(Kind.LINE);
    location.setWhere(Where.AFTER);
    location.setLine(42);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "doWork", location, "(I)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals("(I)V", getInvokeDynamicDescriptor(readable, "doWork", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "doWork", Opcodes.POP, Opcodes.RETURN);
  }

  @Test
  void lineProbeRepeatedLineOnlyEmitsAtExecutablePoint() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithRepeatedLineNumber(72, "com/example/Target", "doWork", 42);
    Location location = new Location();
    location.setValue(Kind.LINE);
    location.setLine(42);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "doWork", location, "(I)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(2, countInvokeDynamic(readable, "doWork", "$btrace$"));
    assertBTraceBeforeOpcode(readable, "doWork", Opcodes.ICONST_0);
  }

  @Test
  void lineProbeCombinesWithEntryReturnAndCallProbes() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithLineAndCall(72, "com/example/Target", "doWork", 42);

    Location lineLocation = new Location();
    lineLocation.setValue(Kind.LINE);
    lineLocation.setLine(42);
    BTraceProbe lineProbe =
        buildStubProbe(
            "com/example/LineTrace", "com.example.Target", "doWork", lineLocation, "(I)V");

    BTraceProbe entryProbe =
        buildStubProbe("com/example/EntryTrace", "com.example.Target", "doWork", Kind.ENTRY, "()V");
    BTraceProbe returnProbe =
        buildStubProbe(
            "com/example/ReturnTrace", "com.example.Target", "doWork", Kind.RETURN, "()V");

    Location callLocation = new Location();
    callLocation.setValue(Kind.CALL);
    callLocation.setWhere(Where.BEFORE);
    callLocation.setClazz("com.example.Target");
    callLocation.setMethod("callTargetVoid");
    callLocation.setType("()V");
    BTraceProbe callProbe =
        buildStubProbe(
            "com/example/CallTrace", "com.example.Target", "doWork", callLocation, "()V");

    byte[] result =
        BackendSelector.select(72)
            .instrument(
                null, classBytes, Arrays.asList(lineProbe, entryProbe, returnProbe, callProbe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(4, countInvokeDynamic(readable, "doWork", "$btrace$"));
    assertBTraceBeforeOpcode(readable, "doWork", Opcodes.RETURN);
    assertTrue(isBTraceCallBeforeTargetCall(readable, "doWork", "callTargetVoid"));
  }

  @Test
  void fieldGetBeforePassesTargetInstanceAndFieldName() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_GET);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setField("value");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "fields",
            location,
            "(Ljava/lang/Object;Ljava/lang/String;)V",
            -1,
            -1,
            0,
            1,
            true);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/Object;Ljava/lang/String;)V",
        getInvokeDynamicDescriptor(readable, "fields", "$btrace$"));
    assertTrue(containsLdc(readable, "fields", "field int com.example.Target#value"));
    assertBTracePrecedesOpcode(readable, "fields", Opcodes.GETFIELD);
  }

  @Test
  void fieldGetBeforeUsesNullTargetInstanceForStaticField() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_GET);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setField("staticValue");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "fields",
            location,
            "(Ljava/lang/Object;)V",
            -1,
            -1,
            0,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    assertTrue(loadsNullBeforeBTrace(patchVersion(result, 65), "fields"));
  }

  @Test
  void fieldGetAfterPassesReturnValue() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_GET);
    location.setWhere(Where.AFTER);
    location.setClazz("com.example.Target");
    location.setField("value");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "fields", location, "(I)V", 0, -1, -1, -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals("(I)V", getInvokeDynamicDescriptor(readable, "fields", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "fields", Opcodes.GETFIELD, Opcodes.POP);
  }

  @Test
  void fieldGetAfterBoxesPrimitiveReturnForObjectHandler() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_GET);
    location.setWhere(Where.AFTER);
    location.setClazz("com.example.Target");
    location.setField("value");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "fields",
            location,
            "(Ljava/lang/Object;)V",
            0,
            -1,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "fields", "$btrace$"));
    assertEquals(1, countMethodCalls(readable, "fields", "java/lang/Integer", "valueOf"));
  }

  @Test
  void fieldGetAfterPassesStaticLongReturnValue() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_GET);
    location.setWhere(Where.AFTER);
    location.setClazz("com.example.Target");
    location.setField("staticValue");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "fields", location, "(J)V", 0, -1, -1, -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals("(J)V", getInvokeDynamicDescriptor(readable, "fields", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "fields", Opcodes.GETSTATIC, Opcodes.LRETURN);
  }

  @Test
  void fieldGetAfterPassesReferenceReturnValue() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_GET);
    location.setWhere(Where.AFTER);
    location.setClazz("com.example.Target");
    location.setField("ref");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "fields",
            location,
            "(Ljava/lang/Object;)V",
            0,
            -1,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "fields", "$btrace$"));
    assertEquals(0, countMethodCalls(readable, "fields", "java/lang/String", "valueOf"));
  }

  @Test
  void fieldGetBeforePassesStaticFieldFqn() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_GET);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setField("staticValue");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "fields",
            location,
            "(Ljava/lang/String;)V",
            -1,
            -1,
            -1,
            0,
            true);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    assertTrue(
        containsLdc(
            patchVersion(result, 65),
            "fields",
            "static field long com.example.Target#staticValue"));
  }

  @Test
  void fieldGetSkipsWhenFieldNameMismatches() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_GET);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setField("missing");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "fields", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result);
  }

  @Test
  void fieldGetSkipsInvalidStaticTargetInstanceDescriptor() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_GET);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setField("staticValue");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "fields",
            location,
            "(Ljava/lang/Integer;)V",
            -1,
            -1,
            0,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(
        result, "Expected incompatible static field @TargetInstance descriptor to be skipped");
  }

  @Test
  void fieldSetBeforePassesValueTargetInstanceAndFieldName() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_SET);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setField("value");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "fields",
            location,
            "(ILjava/lang/Object;Ljava/lang/String;)V",
            -1,
            -1,
            1,
            2,
            true);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(ILjava/lang/Object;Ljava/lang/String;)V",
        getInvokeDynamicDescriptor(readable, "fields", "$btrace$"));
    assertTrue(containsLdc(readable, "fields", "field int com.example.Target#value"));
    assertBTracePrecedesOpcode(readable, "fields", Opcodes.PUTFIELD);
  }

  @Test
  void fieldSetBeforeUsesNullTargetInstanceForStaticField() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_SET);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setField("staticValue");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "fields",
            location,
            "(Ljava/lang/Object;)V",
            -1,
            -1,
            0,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    assertTrue(loadsNullBeforeBTrace(patchVersion(result, 65), "fields"));
  }

  @Test
  void fieldSetAfterPassesStaticLongValue() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_SET);
    location.setWhere(Where.AFTER);
    location.setClazz("com.example.Target");
    location.setField("staticValue");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "fields", location, "(J)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals("(J)V", getInvokeDynamicDescriptor(readable, "fields", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "fields", Opcodes.PUTSTATIC, Opcodes.GETSTATIC);
  }

  @Test
  void fieldSetBeforeBoxesPrimitiveValueForObjectHandler() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_SET);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setField("value");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "fields",
            location,
            "(Ljava/lang/Object;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "fields", "$btrace$"));
    assertEquals(1, countMethodCalls(readable, "fields", "java/lang/Integer", "valueOf"));
  }

  @Test
  void fieldSetSkipsWhenFieldNameMismatches() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_SET);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setField("missing");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "fields", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result);
  }

  @Test
  void fieldSetSkipsInvalidStaticTargetInstanceDescriptor() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithFieldAccesses(72, "com/example/Target", "fields");
    Location location = new Location();
    location.setValue(Kind.FIELD_SET);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setField("staticValue");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "fields",
            location,
            "(Ljava/lang/Integer;)V",
            -1,
            -1,
            0,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(
        result, "Expected incompatible static field @TargetInstance descriptor to be skipped");
  }

  @Test
  void arrayGetBeforePassesIndexAndTargetInstance() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAccesses(72, "com/example/Target", "arrays");
    Location location = new Location();
    location.setValue(Kind.ARRAY_GET);
    location.setWhere(Where.BEFORE);
    location.setType("int[]");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "arrays",
            location,
            "(ILjava/lang/Object;)V",
            -1,
            -1,
            1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(ILjava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "arrays", "$btrace$"));
    assertBTracePrecedesOpcode(readable, "arrays", Opcodes.IALOAD);
  }

  @Test
  void arrayGetAfterPassesPrimitiveReturnValue() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAccesses(72, "com/example/Target", "arrays");
    Location location = new Location();
    location.setValue(Kind.ARRAY_GET);
    location.setWhere(Where.AFTER);
    location.setType("int");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "arrays", location, "(I)V", 0, -1, -1, -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals("(I)V", getInvokeDynamicDescriptor(readable, "arrays", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "arrays", Opcodes.IALOAD, Opcodes.ISTORE);
  }

  @Test
  void arrayGetAfterBoxesPrimitiveReturnForObjectHandler() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAccesses(72, "com/example/Target", "arrays");
    Location location = new Location();
    location.setValue(Kind.ARRAY_GET);
    location.setWhere(Where.AFTER);
    location.setType("int[]");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "arrays",
            location,
            "(Ljava/lang/Object;)V",
            0,
            -1,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "arrays", "$btrace$"));
    assertEquals(1, countMethodCalls(readable, "arrays", "java/lang/Integer", "valueOf"));
  }

  @Test
  void arrayGetAfterPassesReferenceReturnValue() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAccesses(72, "com/example/Target", "arrays");
    Location location = new Location();
    location.setValue(Kind.ARRAY_GET);
    location.setWhere(Where.AFTER);
    location.setType("java.lang.Object[]");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "arrays",
            location,
            "(Ljava/lang/Object;)V",
            0,
            -1,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "arrays", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "arrays", Opcodes.AALOAD, Opcodes.POP);
    assertEquals(0, countMethodCalls(readable, "arrays", "java/lang/Object", "valueOf"));
  }

  @Test
  void arrayGetAfterPassesWidePrimitiveReturnValue() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithLongArrayLoad(72, "com/example/Target", "wideArrays");
    Location location = new Location();
    location.setValue(Kind.ARRAY_GET);
    location.setWhere(Where.AFTER);
    location.setType("long[]");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "wideArrays",
            location,
            "(J)V",
            0,
            -1,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals("(J)V", getInvokeDynamicDescriptor(readable, "wideArrays", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "wideArrays", Opcodes.LALOAD, Opcodes.LRETURN);
  }

  @Test
  void arrayGetAfterPassesDoubleReturnValue() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithDoubleArrayLoad(72, "com/example/Target", "doubleArrays");
    Location location = new Location();
    location.setValue(Kind.ARRAY_GET);
    location.setWhere(Where.AFTER);
    location.setType("double");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "doubleArrays",
            location,
            "(D)V",
            0,
            -1,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals("(D)V", getInvokeDynamicDescriptor(readable, "doubleArrays", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "doubleArrays", Opcodes.DALOAD, Opcodes.DRETURN);
  }

  @Test
  void arrayGetSkipsWhenTypeMismatches() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAccesses(72, "com/example/Target", "arrays");
    Location location = new Location();
    location.setValue(Kind.ARRAY_GET);
    location.setWhere(Where.BEFORE);
    location.setType("long");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "arrays", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result);
  }

  @Test
  void arraySetBeforePassesIndexValueAndTargetInstance() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAccesses(72, "com/example/Target", "arrays");
    Location location = new Location();
    location.setValue(Kind.ARRAY_SET);
    location.setWhere(Where.BEFORE);
    location.setType("int[]");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "arrays",
            location,
            "(ILjava/lang/Object;I)V",
            -1,
            -1,
            1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(ILjava/lang/Object;I)V", getInvokeDynamicDescriptor(readable, "arrays", "$btrace$"));
    assertBTracePrecedesOpcode(readable, "arrays", Opcodes.IASTORE);
  }

  @Test
  void arraySetAfterPassesObjectValue() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAccesses(72, "com/example/Target", "arrays");
    Location location = new Location();
    location.setValue(Kind.ARRAY_SET);
    location.setWhere(Where.AFTER);
    location.setType("java.lang.Object[]");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "arrays",
            location,
            "(ILjava/lang/Object;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(ILjava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "arrays", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "arrays", Opcodes.AASTORE, Opcodes.ILOAD);
  }

  @Test
  void arraySetBeforeBoxesPrimitiveValueForObjectHandler() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAccesses(72, "com/example/Target", "arrays");
    Location location = new Location();
    location.setValue(Kind.ARRAY_SET);
    location.setWhere(Where.BEFORE);
    location.setType("int");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "arrays",
            location,
            "(ILjava/lang/Object;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(ILjava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "arrays", "$btrace$"));
    assertEquals(1, countMethodCalls(readable, "arrays", "java/lang/Integer", "valueOf"));
  }

  @Test
  void arraySetAfterPassesWidePrimitiveValues() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithWideArrayStores(72, "com/example/Target", "wideArrayStores");
    Location location = new Location();
    location.setValue(Kind.ARRAY_SET);
    location.setWhere(Where.AFTER);
    location.setType("long[]");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "wideArrayStores", location, "(IJ)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals("(IJ)V", getInvokeDynamicDescriptor(readable, "wideArrayStores", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "wideArrayStores", Opcodes.LASTORE, Opcodes.ALOAD);
  }

  @Test
  void arraySetAfterPassesDoubleValue() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithWideArrayStores(72, "com/example/Target", "wideArrayStores");
    Location location = new Location();
    location.setValue(Kind.ARRAY_SET);
    location.setWhere(Where.AFTER);
    location.setType("double");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "wideArrayStores", location, "(ID)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals("(ID)V", getInvokeDynamicDescriptor(readable, "wideArrayStores", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "wideArrayStores", Opcodes.DASTORE, Opcodes.RETURN);
  }

  @Test
  void arraySetSkipsWhenTypeMismatches() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAccesses(72, "com/example/Target", "arrays");
    Location location = new Location();
    location.setValue(Kind.ARRAY_SET);
    location.setWhere(Where.BEFORE);
    location.setType("long");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "arrays", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result);
  }

  @Test
  void checkcastBeforePassesTypeNameAndTargetInstance() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithTypeChecks(72, "com/example/Target", "types");
    Location location = new Location();
    location.setValue(Kind.CHECKCAST);
    location.setWhere(Where.BEFORE);
    location.setClazz("java.lang.String");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "types",
            location,
            "(Ljava/lang/String;Ljava/lang/Object;)V",
            -1,
            -1,
            1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/String;Ljava/lang/Object;)V",
        getInvokeDynamicDescriptor(readable, "types", "$btrace$"));
    assertTrue(containsLdc(readable, "types", "java.lang.String"));
    assertBTracePrecedesOpcode(readable, "types", Opcodes.CHECKCAST);
  }

  @Test
  void checkcastAfterRunsAfterOriginalCast() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithTypeChecks(72, "com/example/Target", "types");
    Location location = new Location();
    location.setValue(Kind.CHECKCAST);
    location.setWhere(Where.AFTER);
    location.setClazz("java.lang.String");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "types",
            location,
            "(Ljava/lang/String;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/String;)V", getInvokeDynamicDescriptor(readable, "types", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "types", Opcodes.CHECKCAST, Opcodes.POP);
  }

  @Test
  void instanceofBeforePassesTypeName() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithTypeChecks(72, "com/example/Target", "types");
    Location location = new Location();
    location.setValue(Kind.INSTANCEOF);
    location.setWhere(Where.BEFORE);
    location.setClazz("java.util.List");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "types",
            location,
            "(Ljava/lang/String;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/String;)V", getInvokeDynamicDescriptor(readable, "types", "$btrace$"));
    assertTrue(containsLdc(readable, "types", "java.util.List"));
    assertBTracePrecedesOpcode(readable, "types", Opcodes.INSTANCEOF);
  }

  @Test
  void instanceofAfterPreservesBooleanResult() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithTypeChecks(72, "com/example/Target", "types");
    Location location = new Location();
    location.setValue(Kind.INSTANCEOF);
    location.setWhere(Where.AFTER);
    location.setClazz("java.util.List");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "types",
            location,
            "(Ljava/lang/String;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/String;)V", getInvokeDynamicDescriptor(readable, "types", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "types", Opcodes.INSTANCEOF, Opcodes.POP);
  }

  @Test
  void instanceofAfterPassesTargetInstanceCapturedBeforeTypeCheck() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithTypeChecks(72, "com/example/Target", "types");
    Location location = new Location();
    location.setValue(Kind.INSTANCEOF);
    location.setWhere(Where.AFTER);
    location.setClazz("java.util.List");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "types",
            location,
            "(Ljava/lang/String;Ljava/lang/Object;)V",
            -1,
            -1,
            1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/String;Ljava/lang/Object;)V",
        getInvokeDynamicDescriptor(readable, "types", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "types", Opcodes.INSTANCEOF, Opcodes.POP);
  }

  @Test
  void typeCheckSkipsWhenTargetTypeMismatches() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithTypeChecks(72, "com/example/Target", "types");
    Location location = new Location();
    location.setValue(Kind.INSTANCEOF);
    location.setWhere(Where.BEFORE);
    location.setClazz("java.util.Map");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "types",
            location,
            "(Ljava/lang/String;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result);
  }

  @Test
  void instanceofHandlesNullOperandShape() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithNullInstanceof(72, "com/example/Target", "nullType");
    Location location = new Location();
    location.setValue(Kind.INSTANCEOF);
    location.setWhere(Where.AFTER);
    location.setClazz("java.lang.String");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "nullType",
            location,
            "(Ljava/lang/String;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertBTraceBetweenOpcodes(readable, "nullType", Opcodes.INSTANCEOF, Opcodes.IRETURN);
  }

  @Test
  void throwProbeBeforeExplicitThrowPassesThrowableTarget() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithThrowAndCatch(72, "com/example/Target", "exceptions");
    Location location = new Location();
    location.setValue(Kind.THROW);
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "exceptions",
            location,
            "(Ljava/lang/Throwable;)V",
            -1,
            -1,
            0,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/Throwable;)V", getInvokeDynamicDescriptor(readable, "exceptions", "$btrace$"));
    assertBTracePrecedesOpcode(readable, "exceptions", Opcodes.ATHROW);
  }

  @Test
  void throwProbePassesSelfClassAndMethod() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithThrowAndCatch(72, "com/example/Target", "exceptions");
    Location location = new Location();
    location.setValue(Kind.THROW);
    BTraceProbe probe =
        buildStubProbeWithCoreParams(
            "com/example/MyTrace",
            "com.example.Target",
            "exceptions",
            location,
            "(Ljava/lang/Object;Ljava/lang/String;Ljava/lang/String;)V",
            0,
            1,
            2);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(
        "(Ljava/lang/Object;Ljava/lang/String;Ljava/lang/String;)V",
        getInvokeDynamicDescriptor(readable, "exceptions", "$btrace$"));
    assertTrue(containsLdc(readable, "exceptions", "com.example.Target"));
    assertTrue(containsLdc(readable, "exceptions", "exceptions"));
    assertBTracePrecedesOpcode(readable, "exceptions", Opcodes.ATHROW);
  }

  @Test
  void throwProbeInstrumentsRethrowSite() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMonitorBlock(72, "com/example/Target", "sync");
    Location location = new Location();
    location.setValue(Kind.THROW);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "sync", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(1, countInvokeDynamic(readable, "sync", "$btrace$"));
    assertBTracePrecedesOpcode(readable, "sync", Opcodes.ATHROW);
  }

  @Test
  void throwProbeSkipsInvalidOrdinaryArgument() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithThrowAndCatch(72, "com/example/Target", "exceptions");
    Location location = new Location();
    location.setValue(Kind.THROW);
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "exceptions",
            location,
            "(Ljava/lang/String;)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result);
  }

  @Test
  void phaseZeroFixturesContainExpectedBytecodeShapes() {
    byte[] lineFixture =
        patchVersion(buildClassWithLineNumber(72, "com/example/Target", "line", 42), 65);
    assertTrue(containsLineNumber(lineFixture, "line", 42));

    byte[] fieldFixture =
        patchVersion(buildClassWithFieldAccesses(72, "com/example/Target", "fields"), 65);
    assertEquals(
        1, countFieldInsn(fieldFixture, "fields", Opcodes.GETFIELD, "com/example/Target", "value"));
    assertEquals(
        1, countFieldInsn(fieldFixture, "fields", Opcodes.PUTFIELD, "com/example/Target", "value"));
    assertEquals(
        1,
        countFieldInsn(
            fieldFixture, "fields", Opcodes.GETSTATIC, "com/example/Target", "staticValue"));
    assertEquals(
        1,
        countFieldInsn(
            fieldFixture, "fields", Opcodes.PUTSTATIC, "com/example/Target", "staticValue"));

    byte[] arrayFixture =
        patchVersion(buildClassWithArrayAccesses(72, "com/example/Target", "arrays"), 65);
    assertEquals(1, countOpcode(arrayFixture, "arrays", Opcodes.IALOAD));
    assertEquals(1, countOpcode(arrayFixture, "arrays", Opcodes.IASTORE));
    assertEquals(1, countOpcode(arrayFixture, "arrays", Opcodes.AALOAD));
    assertEquals(1, countOpcode(arrayFixture, "arrays", Opcodes.AASTORE));

    byte[] typeFixture =
        patchVersion(buildClassWithTypeChecks(72, "com/example/Target", "types"), 65);
    assertEquals(1, countTypeInsn(typeFixture, "types", Opcodes.INSTANCEOF, "java/util/List"));
    assertEquals(1, countTypeInsn(typeFixture, "types", Opcodes.CHECKCAST, "java/lang/String"));

    byte[] allocationFixture =
        patchVersion(buildClassWithArrayAllocations(72, "com/example/Target", "allocations"), 65);
    assertEquals(
        1, countIntInsn(allocationFixture, "allocations", Opcodes.NEWARRAY, Opcodes.T_INT));
    assertEquals(
        1, countTypeInsn(allocationFixture, "allocations", Opcodes.ANEWARRAY, "java/lang/String"));
    assertEquals(1, countOpcode(allocationFixture, "allocations", Opcodes.MULTIANEWARRAY));

    byte[] objectAllocationFixture =
        patchVersion(buildClassWithObjectAllocation(72, "com/example/Target", "objects"), 65);
    assertEquals(
        1,
        countTypeInsn(objectAllocationFixture, "objects", Opcodes.NEW, "java/lang/StringBuilder"));

    byte[] exceptionFixture =
        patchVersion(buildClassWithThrowAndCatch(72, "com/example/Target", "exceptions"), 65);
    assertEquals(2, countOpcode(exceptionFixture, "exceptions", Opcodes.ATHROW));
    assertEquals(1, countTryCatchBlocks(exceptionFixture, "exceptions"));
    assertEquals(
        1,
        handlerStartsForCatchType(exceptionFixture, "exceptions", "java/lang/RuntimeException")
            .size());

    byte[] monitorFixture =
        patchVersion(buildClassWithMonitorBlock(72, "com/example/Target", "monitor"), 65);
    assertEquals(1, countOpcode(monitorFixture, "monitor", Opcodes.MONITORENTER));
    assertEquals(2, countOpcode(monitorFixture, "monitor", Opcodes.MONITOREXIT));
    assertEquals(2, countTryCatchBlocks(monitorFixture, "monitor"));
  }

  @Test
  void callProbeInjectedBeforeMatchingCall() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setMethod("callTarget");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "callTopLevel", location, "()V");

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for matching CALL probe");
    assertEquals(1, countInvokeDynamic(patchVersion(result, 65), "callTopLevel", "$btrace$"));
    assertTrue(
        isBTraceCallBeforeTargetCall(patchVersion(result, 65), "callTopLevel", "callTarget"),
        "Expected BTrace call before matched callTarget invocation");
  }

  @Test
  void callProbeBeforePassesCalledArguments() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setMethod("callTarget");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(Ljava/lang/String;J)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    String desc = getInvokeDynamicDescriptor(patchVersion(result, 65), "callTopLevel", "$btrace$");
    assertEquals("(Ljava/lang/String;J)V", desc);
    assertTrue(
        isBTraceCallBeforeTargetCall(patchVersion(result, 65), "callTopLevel", "callTarget"),
        "Expected BTrace call before matched callTarget invocation");
  }

  @Test
  void callProbeBeforeSkipsIncompatibleCalledArgumentDescriptor() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setMethod("callTarget");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(Ljava/lang/Integer;J)V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Expected incompatible call argument descriptor to be skipped");
  }

  @Test
  void callProbeBeforePassesTargetInstanceAndMethodName() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setMethod("callTarget");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(Ljava/lang/Object;Ljava/lang/String;)V",
            -1,
            -1,
            0,
            1,
            true);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    String desc = getInvokeDynamicDescriptor(readable, "callTopLevel", "$btrace$");
    assertEquals("(Ljava/lang/Object;Ljava/lang/String;)V", desc);
    String targetMethod = "virtual long com.example.Target#callTarget(java.lang.String, long)";
    assertTrue(
        containsLdc(readable, "callTopLevel", targetMethod),
        "Expected ASM-compatible FQN target method string");
    assertTrue(
        loadsReferenceBeforeLdcAndBTrace(readable, "callTopLevel", targetMethod),
        "Expected target receiver loaded before target method string");
  }

  @Test
  void callProbeBeforeUsesNullTargetInstanceForStaticCall() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithStaticCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setMethod("callTargetStatic");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(Ljava/lang/Object;)V",
            -1,
            -1,
            0,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    String desc = getInvokeDynamicDescriptor(readable, "callTopLevel", "$btrace$");
    assertEquals("(Ljava/lang/Object;)V", desc);
    assertTrue(
        loadsNullBeforeBTrace(readable, "callTopLevel"),
        "Expected static target instance argument to be null");
  }

  @Test
  void callProbeBeforeSkipsInvalidStaticTargetInstanceDescriptor() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithStaticCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setMethod("callTargetStatic");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(Ljava/lang/Integer;)V",
            -1,
            -1,
            0,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Expected incompatible static @TargetInstance descriptor to be skipped");
  }

  @Test
  void callProbeBeforeAllowsAssignableTargetInstanceAndMethodName() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayListCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("java.util.ArrayList");
    location.setMethod("size");
    location.setType("()I");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(Ljava/util/List;Ljava/lang/Object;)V",
            -1,
            -1,
            0,
            1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    String desc = getInvokeDynamicDescriptor(readable, "callTopLevel", "$btrace$");
    assertEquals("(Ljava/util/List;Ljava/lang/Object;)V", desc);
    assertTrue(
        loadsReferenceBeforeLdcAndBTrace(readable, "callTopLevel", "size"),
        "Expected assignable target metadata arguments before probe call");
  }

  @Test
  void callProbeBeforeSkipsInvalidTargetMethodDescriptor() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setMethod("callTarget");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(I)V",
            -1,
            -1,
            -1,
            0);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Expected non-String @TargetMethodOrField descriptor to be skipped");
  }

  @Test
  void callProbeBeforeSkipsInvalidTargetInstanceDescriptor() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setMethod("callTarget");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(Ljava/lang/Integer;)V",
            -1,
            -1,
            0,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Expected incompatible @TargetInstance descriptor to be skipped");
  }

  @Test
  void callProbeAfterPassesReturnValue() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.AFTER);
    location.setClazz("com.example.Target");
    location.setMethod("callTarget");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(J)V",
            0,
            -1,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    String desc = getInvokeDynamicDescriptor(readable, "callTopLevel", "$btrace$");
    assertEquals("(J)V", desc);
    assertTrue(
        isBTraceCallAfterTargetCall(readable, "callTopLevel", "callTarget"),
        "Expected return probe after target call");
  }

  @Test
  void callProbeAfterPassesDuration() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.AFTER);
    location.setClazz("com.example.Target");
    location.setMethod("callTarget");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(J)V",
            -1,
            0,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    String desc = getInvokeDynamicDescriptor(readable, "callTopLevel", "$btrace$");
    assertEquals("(J)V", desc);
    assertEquals(2, countMethodCalls(readable, "callTopLevel", "java/lang/System", "nanoTime"));
    assertTrue(
        isBTraceCallAfterTargetCall(readable, "callTopLevel", "callTarget"),
        "Expected duration probe after target call");
    assertTrue(
        loadsLongBeforeBTrace(readable, "callTopLevel"),
        "Expected computed duration loaded before probe call");
  }

  @Test
  void callProbeAfterBoxesPrimitiveReturnForObjectHandler() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.AFTER);
    location.setClazz("com.example.Target");
    location.setMethod("callTarget");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(Ljava/lang/Object;)V",
            0,
            -1,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    String desc = getInvokeDynamicDescriptor(readable, "callTopLevel", "$btrace$");
    assertEquals("(Ljava/lang/Object;)V", desc);
    assertEquals(1, countMethodCalls(readable, "callTopLevel", "java/lang/Long", "valueOf"));
  }

  @Test
  void callProbeAfterSkipsVoidReturnParameter() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithVoidCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.AFTER);
    location.setClazz("com.example.Target");
    location.setMethod("callTargetVoid");
    location.setType("()V");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "callTopLevel",
            location,
            "(Ljava/lang/Object;)V",
            0,
            -1,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Expected @Return on void call to be skipped");
  }

  @Test
  void callProbeInjectedAfterMatchingCall() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithInstanceCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.AFTER);
    location.setClazz("com.example.Target");
    location.setMethod("callTarget");
    location.setType("(Ljava/lang/String;J)J");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "callTopLevel", location, "()V");

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for matching CALL probe");
    assertEquals(1, countInvokeDynamic(patchVersion(result, 65), "callTopLevel", "$btrace$"));
    assertFalse(
        isBTraceCallBeforeTargetCall(patchVersion(result, 65), "callTopLevel", "callTarget"),
        "Expected BTrace call after matched callTarget invocation");
  }

  @Test
  void callProbeBeforeConstructorCallIsSkipped() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithConstructorCall(72, "com/example/Target", "callTopLevel");
    Location location = new Location();
    location.setValue(Kind.CALL);
    location.setWhere(Where.BEFORE);
    location.setClazz("com.example.Target");
    location.setMethod("<init>");
    location.setType("()V");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "callTopLevel", location, "()V");

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Expected no instrumentation before constructor call site");
  }

  // ---------------------------------------------------------------------------
  // Helpers
  // ---------------------------------------------------------------------------

  /**
   * Loads the bytes of a known class file on the classpath and patches bytes 6-7 to simulate a
   * future/EA JDK class version. This produces a syntactically valid class body (only the version
   * header is patched), which is sufficient for ClassFileApiBackend to parse.
   */
  private static byte[] buildMinimalClass(int majorVersion) {
    try {
      byte[] bytes;
      try (java.io.InputStream is =
          ClassFileApiBackendTest.class.getResourceAsStream(
              "/io/btrace/instr/AsmInstrumentationBackend.class")) {
        if (is == null)
          throw new IllegalStateException("AsmInstrumentationBackend.class not found on classpath");
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) != -1) baos.write(buf, 0, n);
        bytes = baos.toByteArray();
      }
      bytes[6] = (byte) (majorVersion >> 8);
      bytes[7] = (byte) (majorVersion & 0xFF);
      return bytes;
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  /**
   * Builds a class with a single static void method using ASM, then patches the class file major
   * version to the given value.
   */
  private static byte[] buildClassWithMethod(
      int majorVersion, String internalClassName, String methodName) {
    org.objectweb.asm.ClassWriter cw =
        new org.objectweb.asm.ClassWriter(org.objectweb.asm.ClassWriter.COMPUTE_FRAMES);
    cw.visit(
        org.objectweb.asm.Opcodes.V11,
        org.objectweb.asm.Opcodes.ACC_PUBLIC,
        internalClassName,
        null,
        "java/lang/Object",
        null);
    org.objectweb.asm.MethodVisitor mv =
        cw.visitMethod(
            org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_STATIC,
            methodName,
            "()V",
            null,
            null);
    mv.visitCode();
    mv.visitInsn(org.objectweb.asm.Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
    cw.visitEnd();
    byte[] bytes = cw.toByteArray();
    bytes[6] = (byte) (majorVersion >> 8);
    bytes[7] = (byte) (majorVersion & 0xFF);
    return bytes;
  }

  private static byte[] buildClassWithInstanceCall(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor ctor = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
    ctor.visitCode();
    ctor.visitVarInsn(Opcodes.ALOAD, 0);
    ctor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
    ctor.visitInsn(Opcodes.RETURN);
    ctor.visitMaxs(0, 0);
    ctor.visitEnd();

    MethodVisitor target =
        cw.visitMethod(Opcodes.ACC_PUBLIC, "callTarget", "(Ljava/lang/String;J)J", null, null);
    target.visitCode();
    target.visitVarInsn(Opcodes.LLOAD, 2);
    target.visitInsn(Opcodes.LRETURN);
    target.visitMaxs(0, 0);
    target.visitEnd();

    MethodVisitor caller =
        cw.visitMethod(Opcodes.ACC_PUBLIC, methodName, "(Ljava/lang/String;J)J", null, null);
    caller.visitCode();
    caller.visitVarInsn(Opcodes.ALOAD, 0);
    caller.visitVarInsn(Opcodes.ALOAD, 1);
    caller.visitVarInsn(Opcodes.LLOAD, 2);
    caller.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, internalClassName, "callTarget", "(Ljava/lang/String;J)J", false);
    caller.visitInsn(Opcodes.LRETURN);
    caller.visitMaxs(0, 0);
    caller.visitEnd();

    cw.visitEnd();
    byte[] bytes = cw.toByteArray();
    bytes[6] = (byte) (majorVersion >> 8);
    bytes[7] = (byte) (majorVersion & 0xFF);
    return bytes;
  }

  private static byte[] buildClassWithConstructorCall(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor ctor = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
    ctor.visitCode();
    ctor.visitVarInsn(Opcodes.ALOAD, 0);
    ctor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
    ctor.visitInsn(Opcodes.RETURN);
    ctor.visitMaxs(0, 0);
    ctor.visitEnd();

    MethodVisitor caller =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, "()V", null, null);
    caller.visitCode();
    caller.visitTypeInsn(Opcodes.NEW, internalClassName);
    caller.visitInsn(Opcodes.DUP);
    caller.visitMethodInsn(Opcodes.INVOKESPECIAL, internalClassName, "<init>", "()V", false);
    caller.visitInsn(Opcodes.POP);
    caller.visitInsn(Opcodes.RETURN);
    caller.visitMaxs(0, 0);
    caller.visitEnd();

    cw.visitEnd();
    byte[] bytes = cw.toByteArray();
    bytes[6] = (byte) (majorVersion >> 8);
    bytes[7] = (byte) (majorVersion & 0xFF);
    return bytes;
  }

  private static byte[] buildClassWithArrayListCall(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor caller = cw.visitMethod(Opcodes.ACC_PUBLIC, methodName, "()I", null, null);
    caller.visitCode();
    caller.visitTypeInsn(Opcodes.NEW, "java/util/ArrayList");
    caller.visitInsn(Opcodes.DUP);
    caller.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/util/ArrayList", "<init>", "()V", false);
    caller.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/util/ArrayList", "size", "()I", false);
    caller.visitInsn(Opcodes.IRETURN);
    caller.visitMaxs(0, 0);
    caller.visitEnd();

    cw.visitEnd();
    byte[] bytes = cw.toByteArray();
    bytes[6] = (byte) (majorVersion >> 8);
    bytes[7] = (byte) (majorVersion & 0xFF);
    return bytes;
  }

  private static byte[] buildClassWithStaticCall(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor target =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "callTargetStatic",
            "(Ljava/lang/String;J)J",
            null,
            null);
    target.visitCode();
    target.visitVarInsn(Opcodes.LLOAD, 1);
    target.visitInsn(Opcodes.LRETURN);
    target.visitMaxs(0, 0);
    target.visitEnd();

    MethodVisitor caller =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            methodName,
            "(Ljava/lang/String;J)J",
            null,
            null);
    caller.visitCode();
    caller.visitVarInsn(Opcodes.ALOAD, 0);
    caller.visitVarInsn(Opcodes.LLOAD, 1);
    caller.visitMethodInsn(
        Opcodes.INVOKESTATIC,
        internalClassName,
        "callTargetStatic",
        "(Ljava/lang/String;J)J",
        false);
    caller.visitInsn(Opcodes.LRETURN);
    caller.visitMaxs(0, 0);
    caller.visitEnd();

    cw.visitEnd();
    byte[] bytes = cw.toByteArray();
    bytes[6] = (byte) (majorVersion >> 8);
    bytes[7] = (byte) (majorVersion & 0xFF);
    return bytes;
  }

  private static byte[] buildClassWithVoidCall(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor target = cw.visitMethod(Opcodes.ACC_PUBLIC, "callTargetVoid", "()V", null, null);
    target.visitCode();
    target.visitInsn(Opcodes.RETURN);
    target.visitMaxs(0, 0);
    target.visitEnd();

    MethodVisitor caller = cw.visitMethod(Opcodes.ACC_PUBLIC, methodName, "()V", null, null);
    caller.visitCode();
    caller.visitVarInsn(Opcodes.ALOAD, 0);
    caller.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, internalClassName, "callTargetVoid", "()V", false);
    caller.visitInsn(Opcodes.RETURN);
    caller.visitMaxs(0, 0);
    caller.visitEnd();

    cw.visitEnd();
    byte[] bytes = cw.toByteArray();
    bytes[6] = (byte) (majorVersion >> 8);
    bytes[7] = (byte) (majorVersion & 0xFF);
    return bytes;
  }

  private static byte[] buildClassWithLineNumber(
      int majorVersion, String internalClassName, String methodName, int line) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, "()V", null, null);
    Label start = new Label();
    mv.visitCode();
    mv.visitLabel(start);
    mv.visitLineNumber(line, start);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithLineNumbers(
      int majorVersion,
      String internalClassName,
      String methodName,
      int firstLine,
      int secondLine) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, "()V", null, null);
    Label first = new Label();
    Label second = new Label();
    mv.visitCode();
    mv.visitLabel(first);
    mv.visitLineNumber(firstLine, first);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitInsn(Opcodes.POP);
    mv.visitLabel(second);
    mv.visitLineNumber(secondLine, second);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithRepeatedLineNumber(
      int majorVersion, String internalClassName, String methodName, int line) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, "()V", null, null);
    Label first = new Label();
    Label second = new Label();
    mv.visitCode();
    mv.visitLabel(first);
    mv.visitLineNumber(line, first);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitInsn(Opcodes.POP);
    mv.visitLabel(second);
    mv.visitLineNumber(line, second);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithLineAndCall(
      int majorVersion, String internalClassName, String methodName, int line) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor target =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "callTargetVoid", "()V", null, null);
    target.visitCode();
    target.visitInsn(Opcodes.RETURN);
    target.visitMaxs(0, 0);
    target.visitEnd();

    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, "()V", null, null);
    Label start = new Label();
    mv.visitCode();
    mv.visitLabel(start);
    mv.visitLineNumber(line, start);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, internalClassName, "callTargetVoid", "()V", false);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithFieldAccesses(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);
    cw.visitField(Opcodes.ACC_PUBLIC, "value", "I", null, null).visitEnd();
    cw.visitField(Opcodes.ACC_PUBLIC, "ref", "Ljava/lang/String;", null, null).visitEnd();
    cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "staticValue", "J", null, null)
        .visitEnd();

    MethodVisitor ctor = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
    ctor.visitCode();
    ctor.visitVarInsn(Opcodes.ALOAD, 0);
    ctor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
    ctor.visitInsn(Opcodes.RETURN);
    ctor.visitMaxs(0, 0);
    ctor.visitEnd();

    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            methodName,
            "(L" + internalClassName + ";)J",
            null,
            null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitFieldInsn(Opcodes.GETFIELD, internalClassName, "value", "I");
    mv.visitInsn(Opcodes.POP);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitFieldInsn(Opcodes.GETFIELD, internalClassName, "ref", "Ljava/lang/String;");
    mv.visitInsn(Opcodes.POP);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitFieldInsn(Opcodes.PUTFIELD, internalClassName, "value", "I");
    mv.visitInsn(Opcodes.LCONST_0);
    mv.visitFieldInsn(Opcodes.PUTSTATIC, internalClassName, "staticValue", "J");
    mv.visitFieldInsn(Opcodes.GETSTATIC, internalClassName, "staticValue", "J");
    mv.visitInsn(Opcodes.LRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithArrayAccesses(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            methodName,
            "([I[Ljava/lang/Object;)I",
            null,
            null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitInsn(Opcodes.IALOAD);
    mv.visitVarInsn(Opcodes.ISTORE, 2);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitVarInsn(Opcodes.ILOAD, 2);
    mv.visitInsn(Opcodes.IASTORE);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitInsn(Opcodes.AALOAD);
    mv.visitInsn(Opcodes.POP);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitInsn(Opcodes.ACONST_NULL);
    mv.visitInsn(Opcodes.AASTORE);
    mv.visitVarInsn(Opcodes.ILOAD, 2);
    mv.visitInsn(Opcodes.IRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithLongArrayLoad(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, "([J)J", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitInsn(Opcodes.LALOAD);
    mv.visitInsn(Opcodes.LRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithDoubleArrayLoad(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, "([D)D", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitInsn(Opcodes.DALOAD);
    mv.visitInsn(Opcodes.DRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithWideArrayStores(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, "([J[D)V", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitInsn(Opcodes.LCONST_0);
    mv.visitInsn(Opcodes.LASTORE);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitInsn(Opcodes.DCONST_0);
    mv.visitInsn(Opcodes.DASTORE);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithTypeChecks(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            methodName,
            "(Ljava/lang/Object;)Z",
            null,
            null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.INSTANCEOF, "java/util/List");
    mv.visitInsn(Opcodes.POP);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/String");
    mv.visitInsn(Opcodes.POP);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitInsn(Opcodes.IRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithNullInstanceof(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, "()Z", null, null);
    mv.visitCode();
    mv.visitInsn(Opcodes.ACONST_NULL);
    mv.visitTypeInsn(Opcodes.INSTANCEOF, "java/lang/String");
    mv.visitInsn(Opcodes.IRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithArrayAllocations(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            methodName,
            "()Ljava/lang/Object;",
            null,
            null);
    mv.visitCode();
    mv.visitIntInsn(Opcodes.BIPUSH, 3);
    mv.visitIntInsn(Opcodes.NEWARRAY, Opcodes.T_INT);
    mv.visitInsn(Opcodes.POP);
    mv.visitIntInsn(Opcodes.BIPUSH, 2);
    mv.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/String");
    mv.visitInsn(Opcodes.POP);
    mv.visitInsn(Opcodes.ICONST_2);
    mv.visitInsn(Opcodes.ICONST_3);
    mv.visitMultiANewArrayInsn("[[Ljava/lang/String;", 2);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithObjectAllocation(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            methodName,
            "()Ljava/lang/Object;",
            null,
            null);
    mv.visitCode();
    mv.visitTypeInsn(Opcodes.NEW, "java/lang/StringBuilder");
    mv.visitInsn(Opcodes.DUP);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithThrowAndCatch(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, "()V", null, null);
    Label start = new Label();
    Label end = new Label();
    Label handler = new Label();
    Label done = new Label();
    mv.visitTryCatchBlock(start, end, handler, "java/lang/RuntimeException");
    mv.visitCode();
    mv.visitLabel(start);
    mv.visitTypeInsn(Opcodes.NEW, "java/lang/RuntimeException");
    mv.visitInsn(Opcodes.DUP);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/RuntimeException", "<init>", "()V", false);
    mv.visitInsn(Opcodes.ATHROW);
    mv.visitLabel(end);
    mv.visitJumpInsn(Opcodes.GOTO, done);
    mv.visitLabel(handler);
    mv.visitVarInsn(Opcodes.ASTORE, 0);
    mv.visitLabel(done);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithMonitorBlock(
      int majorVersion, String internalClassName, String methodName) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, "()V", null, null);
    Label start = new Label();
    Label end = new Label();
    Label handler = new Label();
    Label done = new Label();
    mv.visitTryCatchBlock(start, end, handler, null);
    mv.visitTryCatchBlock(handler, done, handler, null);
    mv.visitCode();
    mv.visitTypeInsn(Opcodes.NEW, "java/lang/Object");
    mv.visitInsn(Opcodes.DUP);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
    mv.visitVarInsn(Opcodes.ASTORE, 0);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitInsn(Opcodes.DUP);
    mv.visitVarInsn(Opcodes.ASTORE, 1);
    mv.visitInsn(Opcodes.MONITORENTER);
    mv.visitLabel(start);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitInsn(Opcodes.MONITOREXIT);
    mv.visitLabel(end);
    mv.visitJumpInsn(Opcodes.GOTO, done);
    mv.visitLabel(handler);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitInsn(Opcodes.MONITOREXIT);
    mv.visitInsn(Opcodes.ATHROW);
    mv.visitLabel(done);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  private static byte[] buildClassWithSynchronizedMethod(
      int majorVersion,
      String internalClassName,
      String methodName,
      boolean isStatic,
      boolean throwsException) {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(Opcodes.V11, Opcodes.ACC_PUBLIC, internalClassName, null, "java/lang/Object", null);

    int access = Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNCHRONIZED;
    if (isStatic) {
      access |= Opcodes.ACC_STATIC;
    }
    MethodVisitor mv = cw.visitMethod(access, methodName, "()V", null, null);
    mv.visitCode();
    if (throwsException) {
      mv.visitTypeInsn(Opcodes.NEW, "java/lang/RuntimeException");
      mv.visitInsn(Opcodes.DUP);
      mv.visitMethodInsn(
          Opcodes.INVOKESPECIAL, "java/lang/RuntimeException", "<init>", "()V", false);
      mv.visitInsn(Opcodes.ATHROW);
    } else {
      mv.visitInsn(Opcodes.RETURN);
    }
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return patchVersion(cw.toByteArray(), majorVersion);
  }

  /** Patches bytes 6-7 of a class file to the given major version. */
  private static byte[] patchVersion(byte[] bytes, int majorVersion) {
    byte[] copy = Arrays.copyOf(bytes, bytes.length);
    copy[6] = (byte) (majorVersion >> 8);
    copy[7] = (byte) (majorVersion & 0xFF);
    return copy;
  }

  // Define the (version-65-patched) instrumented bytes via an isolated ClassLoader so the
  // JVM verifier runs over the generated bytecode — catches stack/frame corruption that
  // descriptor/opcode presence checks miss. The invokedynamic bootstrap (IndyDispatcher) is
  // not resolved during verification, so it need not be on the null-parent classloader.
  private static void assertLoadsWithoutVerifyError(byte[] readable, String className) {
    assertDoesNotThrow(
        () -> {
          ClassLoader cl =
              new ClassLoader(null) {
                @Override
                protected Class<?> findClass(String name) throws ClassNotFoundException {
                  if (name.equals(className)) {
                    return defineClass(name, readable, 0, readable.length);
                  }
                  throw new ClassNotFoundException(name);
                }
              };
          cl.loadClass(className);
        },
        "Instrumented class must load without VerifyError");
  }

  /**
   * Returns the running JDK's major version using only Java 8-compatible APIs. {@code
   * java.specification.version} is {@code "1.8"} on Java 8 and {@code "9"}, {@code "10"}, … {@code
   * "26"} on Java 9+.
   */
  private static int javaMajorVersion() {
    String spec = System.getProperty("java.specification.version", "8");
    try {
      if (spec.startsWith("1.")) {
        return Integer.parseInt(spec.substring(2));
      }
      return Integer.parseInt(spec);
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  /**
   * Skips the test on JDK versions that cannot parse class file version 72 (Java 28). The ClassFile
   * API only supports class files up to the running JDK's own major version (JDK 24 → v68, JDK 25 →
   * v69, ..., JDK 28 → v72). Tests that instrument version-72 class files require JDK 28+.
   */
  private static void requireJdk28ForVersion72() {
    int major = javaMajorVersion();
    Assumptions.assumeTrue(
        major >= 28,
        "ClassFile API on JDK "
            + major
            + " cannot parse class file version 72; test requires JDK 28+");
  }

  /**
   * Returns true if the named method in the class bytes contains an INVOKEDYNAMIC instruction whose
   * name contains the given substring.
   */
  private static boolean containsInvokeDynamic(
      byte[] classBytes, String methodName, String nameSubstring) {
    final boolean[] found = {false};
    ClassReader cr = new ClassReader(classBytes);
    cr.accept(
        new org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9) {
          @Override
          public org.objectweb.asm.MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exs) {
            if (!name.equals(methodName)) return null;
            return new org.objectweb.asm.MethodVisitor(org.objectweb.asm.Opcodes.ASM9) {
              @Override
              public void visitInvokeDynamicInsn(
                  String name, String desc, Handle bsm, Object... bsmArgs) {
                if (name.contains(nameSubstring)) found[0] = true;
              }
            };
          }
        },
        0);
    return found[0];
  }

  /**
   * Builds a minimal BTraceProbe stub that matches targetJavaClass#targetMethod and reports one
   * OnMethod handler for the given kind with the supplied descriptor. Uses -1 for both
   * returnParameter and durationParameter (absent).
   */
  private static BTraceProbe buildStubProbe(
      final String probeInternalName,
      final String targetJavaClass,
      final String targetMethod,
      final Kind kind,
      final String targetDescriptor) {
    return buildStubProbe(
        probeInternalName, targetJavaClass, targetMethod, kind, targetDescriptor, -1, -1);
  }

  /**
   * Builds a minimal BTraceProbe stub that matches targetJavaClass#targetMethod and reports one
   * OnMethod handler for the given kind with the supplied descriptor. {@code returnParameter} and
   * {@code durationParameter} specify the handler parameter index for {@code @Return} and
   * {@code @Duration} respectively; pass -1 if not used.
   */
  private static BTraceProbe buildStubProbe(
      final String probeInternalName,
      final String targetJavaClass,
      final String targetMethod,
      final Kind kind,
      final String targetDescriptor,
      final int returnParameter,
      final int durationParameter) {

    final Location loc = new Location();
    loc.setValue(kind);
    final OnMethod om = new OnMethod();
    om.setClazz(targetJavaClass);
    om.setMethod(targetMethod);
    om.setLocation(loc);
    om.setTargetName("onProbe");
    om.setTargetDescriptor(targetDescriptor);
    if (returnParameter != -1) {
      om.setReturnParameter(returnParameter);
    }
    if (durationParameter != -1) {
      om.setDurationParameter(durationParameter);
    }
    // All other special parameter indices default to -1 (absent) — no @Self etc.

    return buildStubProbe(probeInternalName, targetJavaClass, om);
  }

  private static BTraceProbe buildStubProbeWithType(
      final String probeInternalName,
      final String targetJavaClass,
      final String targetMethod,
      final Kind kind,
      final String targetDescriptor,
      final String typeDeclaration) {
    final Location loc = new Location();
    loc.setValue(kind);
    final OnMethod om = new OnMethod();
    om.setClazz(targetJavaClass);
    om.setMethod(targetMethod);
    om.setLocation(loc);
    om.setTargetName("onProbe");
    om.setTargetDescriptor(targetDescriptor);
    om.setType(typeDeclaration);
    return buildStubProbe(probeInternalName, targetJavaClass, om);
  }

  private static BTraceProbe buildStubProbeWithCoreParams(
      final String probeInternalName,
      final String targetJavaClass,
      final String targetMethod,
      final Location location,
      final String targetDescriptor,
      final int selfParameter,
      final int classNameParameter,
      final int methodParameter) {
    final OnMethod om = new OnMethod();
    om.setClazz(targetJavaClass);
    om.setMethod(targetMethod);
    om.setLocation(location);
    om.setTargetName("onProbe");
    om.setTargetDescriptor(targetDescriptor);
    if (selfParameter != -1) {
      om.setSelfParameter(selfParameter);
    }
    if (classNameParameter != -1) {
      om.setClassNameParameter(classNameParameter);
    }
    if (methodParameter != -1) {
      om.setMethodParameter(methodParameter);
    }
    return buildStubProbe(probeInternalName, targetJavaClass, om);
  }

  private static BTraceProbe buildStubProbe(
      final String probeInternalName,
      final String targetJavaClass,
      final String targetMethod,
      final Location location,
      final String targetDescriptor) {
    return buildStubProbe(
        probeInternalName,
        targetJavaClass,
        targetMethod,
        location,
        targetDescriptor,
        -1,
        -1,
        -1,
        -1);
  }

  private static BTraceProbe buildStubProbe(
      final String probeInternalName,
      final String targetJavaClass,
      final String targetMethod,
      final Location location,
      final String targetDescriptor,
      final int returnParameter,
      final int durationParameter,
      final int targetInstanceParameter,
      final int targetMethodOrFieldParameter) {
    return buildStubProbe(
        probeInternalName,
        targetJavaClass,
        targetMethod,
        location,
        targetDescriptor,
        returnParameter,
        durationParameter,
        targetInstanceParameter,
        targetMethodOrFieldParameter,
        false);
  }

  private static BTraceProbe buildStubProbe(
      final String probeInternalName,
      final String targetJavaClass,
      final String targetMethod,
      final Location location,
      final String targetDescriptor,
      final int returnParameter,
      final int durationParameter,
      final int targetInstanceParameter,
      final int targetMethodOrFieldParameter,
      final boolean targetMethodOrFieldFqn) {

    final OnMethod om = new OnMethod();
    om.setClazz(targetJavaClass);
    om.setMethod(targetMethod);
    om.setLocation(location);
    om.setTargetName("onProbe");
    om.setTargetDescriptor(targetDescriptor);
    if (returnParameter != -1) {
      om.setReturnParameter(returnParameter);
    }
    if (durationParameter != -1) {
      om.setDurationParameter(durationParameter);
    }
    if (targetInstanceParameter != -1) {
      om.setTargetInstanceParameter(targetInstanceParameter);
    }
    if (targetMethodOrFieldParameter != -1) {
      om.setTargetMethodOrFieldParameter(targetMethodOrFieldParameter);
      om.setTargetMethodOrFieldFqn(targetMethodOrFieldFqn);
    }

    return buildStubProbe(probeInternalName, targetJavaClass, om);
  }

  private static BTraceProbe buildStubProbe(
      final String probeInternalName, final String targetJavaClass, final OnMethod om) {
    return new BTraceProbe() {
      @Override
      public String getActionPrefix() {
        return InstrumentUtils.getActionPrefix(probeInternalName);
      }

      @Override
      public Collection<OnMethod> getApplicableHandlers(BTraceClassReader cr) {
        return getApplicableHandlers(
            new ClassMeta() {
              @Override
              public String getJavaClassName() {
                return cr.getJavaClassName();
              }

              @Override
              public String getInternalName() {
                return cr.getClassName();
              }

              @Override
              public Collection<String> getAnnotationTypes() {
                return cr.getAnnotationTypes();
              }

              @Override
              public ClassLoader getClassLoader() {
                return cr.getClassLoader();
              }
            });
      }

      @Override
      public Collection<OnMethod> getApplicableHandlers(ClassMeta meta) {
        if (targetJavaClass.equals(meta.getJavaClassName())) {
          return Collections.singletonList(om);
        }
        return Collections.emptyList();
      }

      @Override
      public byte[] getFullBytecode() {
        return new byte[0];
      }

      @Override
      public byte[] getDataHolderBytecode() {
        return new byte[0];
      }

      @Override
      public String getClassName() {
        return probeInternalName.replace('/', '.');
      }

      @Override
      public String getClassName(boolean internal) {
        return internal ? probeInternalName : probeInternalName.replace('/', '.');
      }

      @Override
      public boolean isClassRenamed() {
        return false;
      }

      @Override
      public boolean isTransforming() {
        return true;
      }

      @Override
      public boolean isVerified() {
        return true;
      }

      @Override
      public void notifyTransform(String className) {}

      @Override
      public Iterable<OnMethod> onmethods() {
        return Collections.singletonList(om);
      }

      @Override
      public Iterable<OnProbe> onprobes() {
        return Collections.emptyList();
      }

      @Override
      public Class<?> register(BTraceRuntime.Impl rt, BTraceTransformer t) {
        return null;
      }

      @Override
      public Class<?> getProbeClass() {
        return null;
      }

      @Override
      public void unregister() {}

      @Override
      public boolean willInstrument(Class<?> clz) {
        return true;
      }

      @Override
      public void checkVerified() {}

      @Override
      public void copyHandlers(ClassVisitor cv) {}

      @Override
      public void applyArgs(ArgsMap argsMap) {}

      @Override
      public BTraceRuntime.Impl getRuntime() {
        return null;
      }

      @Override
      public Set<Permission> getRequiredPermissions() {
        return Collections.emptySet();
      }
    };
  }

  // ---------------------------------------------------------------------------
  // @Return / @Duration helpers
  // ---------------------------------------------------------------------------

  /**
   * Builds a class with a single static method returning the given type using ASM, then patches the
   * class file major version to the given value.
   */
  private static byte[] buildClassWithNonVoidMethod(
      int majorVersion, String internalClassName, String methodName, String returnDescriptor) {
    org.objectweb.asm.ClassWriter cw =
        new org.objectweb.asm.ClassWriter(org.objectweb.asm.ClassWriter.COMPUTE_FRAMES);
    cw.visit(
        org.objectweb.asm.Opcodes.V11,
        org.objectweb.asm.Opcodes.ACC_PUBLIC,
        internalClassName,
        null,
        "java/lang/Object",
        null);
    String methodDesc = "()" + returnDescriptor;
    org.objectweb.asm.MethodVisitor mv =
        cw.visitMethod(
            org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_STATIC,
            methodName,
            methodDesc,
            null,
            null);
    mv.visitCode();
    // emit appropriate return for the type
    switch (returnDescriptor) {
      case "I":
      case "Z":
      case "B":
      case "S":
      case "C":
        mv.visitInsn(org.objectweb.asm.Opcodes.ICONST_0);
        mv.visitInsn(org.objectweb.asm.Opcodes.IRETURN);
        break;
      case "J":
        mv.visitInsn(org.objectweb.asm.Opcodes.LCONST_0);
        mv.visitInsn(org.objectweb.asm.Opcodes.LRETURN);
        break;
      case "F":
        mv.visitInsn(org.objectweb.asm.Opcodes.FCONST_0);
        mv.visitInsn(org.objectweb.asm.Opcodes.FRETURN);
        break;
      case "D":
        mv.visitInsn(org.objectweb.asm.Opcodes.DCONST_0);
        mv.visitInsn(org.objectweb.asm.Opcodes.DRETURN);
        break;
      default: // reference type
        mv.visitInsn(org.objectweb.asm.Opcodes.ACONST_NULL);
        mv.visitInsn(org.objectweb.asm.Opcodes.ARETURN);
        break;
    }
    mv.visitMaxs(0, 0);
    mv.visitEnd();
    cw.visitEnd();
    byte[] bytes = cw.toByteArray();
    bytes[6] = (byte) (majorVersion >> 8);
    bytes[7] = (byte) (majorVersion & 0xFF);
    return bytes;
  }

  /**
   * Returns the INVOKEDYNAMIC instruction descriptor for the first matching call site, or null if
   * not found.
   */
  private static String getInvokeDynamicDescriptor(
      byte[] classBytes, String methodName, String nameSubstring) {
    final String[] found = {null};
    org.objectweb.asm.ClassReader cr = new org.objectweb.asm.ClassReader(classBytes);
    cr.accept(
        new org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9) {
          @Override
          public org.objectweb.asm.MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exs) {
            if (!name.equals(methodName)) return null;
            return new org.objectweb.asm.MethodVisitor(org.objectweb.asm.Opcodes.ASM9) {
              @Override
              public void visitInvokeDynamicInsn(
                  String name, String desc, org.objectweb.asm.Handle bsm, Object... bsmArgs) {
                if (name.contains(nameSubstring) && found[0] == null) found[0] = desc;
              }
            };
          }
        },
        0);
    return found[0];
  }

  /** Counts INVOKEDYNAMIC instructions whose name contains the given substring. */
  private static int countInvokeDynamic(
      byte[] classBytes, String methodName, String nameSubstring) {
    int[] count = {0};
    org.objectweb.asm.ClassReader cr = new org.objectweb.asm.ClassReader(classBytes);
    cr.accept(
        new org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9) {
          @Override
          public org.objectweb.asm.MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exs) {
            if (!name.equals(methodName)) return null;
            return new org.objectweb.asm.MethodVisitor(org.objectweb.asm.Opcodes.ASM9) {
              @Override
              public void visitInvokeDynamicInsn(
                  String name, String desc, org.objectweb.asm.Handle bsm, Object... bsmArgs) {
                if (name.contains(nameSubstring)) count[0]++;
              }
            };
          }
        },
        0);
    return count[0];
  }

  private static List<InvokeDynamicInsnNode> btraceInvokeDynamics(
      byte[] classBytes, String methodName) {
    MethodNode method = treeMethod(classBytes, methodName);
    if (method == null) return Collections.emptyList();
    List<InvokeDynamicInsnNode> result = new ArrayList<>();
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction instanceof InvokeDynamicInsnNode
          && ((InvokeDynamicInsnNode) instruction).name.contains("$btrace$")) {
        result.add((InvokeDynamicInsnNode) instruction);
      }
    }
    return result;
  }

  private static List<Integer> instructionOpcodes(byte[] classBytes, String methodName) {
    MethodNode method = treeMethod(classBytes, methodName);
    if (method == null) return Collections.emptyList();
    List<Integer> opcodes = new ArrayList<>();
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction.getOpcode() != -1) {
        opcodes.add(instruction.getOpcode());
      }
    }
    return opcodes;
  }

  private static void assertBTraceBeforeOpcode(
      byte[] classBytes, String methodName, int targetOpcode) {
    MethodNode method = requireTreeMethod(classBytes, methodName);
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction instanceof InvokeDynamicInsnNode
          && ((InvokeDynamicInsnNode) instruction).name.contains("$btrace$")) {
        AbstractInsnNode next = nextExecutable(instruction);
        if (next != null && next.getOpcode() == targetOpcode) {
          return;
        }
      }
    }
    fail("Expected BTrace invokedynamic immediately before opcode " + targetOpcode);
  }

  private static void assertBTracePrecedesOpcode(
      byte[] classBytes, String methodName, int targetOpcode) {
    MethodNode method = requireTreeMethod(classBytes, methodName);
    boolean seenBtrace = false;
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction instanceof InvokeDynamicInsnNode
          && ((InvokeDynamicInsnNode) instruction).name.contains("$btrace$")) {
        seenBtrace = true;
      } else if (seenBtrace && instruction.getOpcode() == targetOpcode) {
        return;
      }
    }
    fail("Expected BTrace invokedynamic before opcode " + targetOpcode);
  }

  private static void assertBTraceAfterOpcode(
      byte[] classBytes, String methodName, int targetOpcode) {
    MethodNode method = requireTreeMethod(classBytes, methodName);
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction.getOpcode() == targetOpcode) {
        AbstractInsnNode next = nextExecutable(instruction);
        if (isBTraceInvokeDynamic(next)) {
          return;
        }
        if (isLinkingFlagGet(next)) {
          AbstractInsnNode guardJump = nextExecutable(next);
          AbstractInsnNode guardedCall = guardJump != null ? nextExecutable(guardJump) : null;
          if (guardJump != null
              && guardJump.getOpcode() == Opcodes.IFNE
              && isBTraceInvokeDynamic(guardedCall)) {
            return;
          }
        }
      }
    }
    fail(
        "Expected BTrace invokedynamic or guarded probe sequence immediately after opcode "
            + targetOpcode);
  }

  private static boolean isBTraceInvokeDynamic(AbstractInsnNode instruction) {
    return instruction instanceof InvokeDynamicInsnNode
        && ((InvokeDynamicInsnNode) instruction).name.contains("$btrace$");
  }

  private static boolean isLinkingFlagGet(AbstractInsnNode instruction) {
    if (!(instruction instanceof MethodInsnNode)) {
      return false;
    }
    MethodInsnNode method = (MethodInsnNode) instruction;
    return method.getOpcode() == Opcodes.INVOKESTATIC
        && "io/btrace/core/LinkingFlag".equals(method.owner)
        && "get".equals(method.name);
  }

  private static void assertBTraceBetweenOpcodes(
      byte[] classBytes, String methodName, int beforeOpcode, int afterOpcode) {
    MethodNode method = requireTreeMethod(classBytes, methodName);
    boolean seenBefore = false;
    boolean seenBtrace = false;
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction.getOpcode() == beforeOpcode) {
        seenBefore = true;
      } else if (seenBefore
          && instruction instanceof InvokeDynamicInsnNode
          && ((InvokeDynamicInsnNode) instruction).name.contains("$btrace$")) {
        seenBtrace = true;
      } else if (seenBtrace && instruction.getOpcode() == afterOpcode) {
        return;
      }
    }
    fail("Expected BTrace invokedynamic between opcodes " + beforeOpcode + " and " + afterOpcode);
  }

  private static void assertStoresBeforeOpcode(
      byte[] classBytes, String methodName, int targetOpcode, int... storeOpcodes) {
    MethodNode method = requireTreeMethod(classBytes, methodName);
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction.getOpcode() == targetOpcode) {
        AbstractInsnNode current = previousExecutable(instruction);
        for (int i = storeOpcodes.length - 1; i >= 0; i--) {
          assertNotNull(current, "Expected store opcode " + storeOpcodes[i]);
          assertEquals(storeOpcodes[i], current.getOpcode());
          current = previousExecutable(current);
        }
        return;
      }
    }
    fail("Expected target opcode " + targetOpcode);
  }

  private static void assertLoadsBeforeBTrace(
      byte[] classBytes, String methodName, int... loadOpcodes) {
    MethodNode method = requireTreeMethod(classBytes, methodName);
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction instanceof InvokeDynamicInsnNode
          && ((InvokeDynamicInsnNode) instruction).name.contains("$btrace$")) {
        AbstractInsnNode current = previousExecutable(instruction);
        for (int i = loadOpcodes.length - 1; i >= 0; i--) {
          assertNotNull(current, "Expected load opcode " + loadOpcodes[i]);
          assertEquals(loadOpcodes[i], current.getOpcode());
          current = previousExecutable(current);
        }
        return;
      }
    }
    fail("Expected BTrace invokedynamic in method " + methodName);
  }

  private static void assertNanoTimeBeforeOpcode(
      byte[] classBytes, String methodName, int targetOpcode) {
    MethodNode method = requireTreeMethod(classBytes, methodName);
    for (AbstractInsnNode instruction : method.instructions) {
      if (isNanoTimeCall(instruction)) {
        AbstractInsnNode next = nextExecutable(instruction);
        if (next != null && next.getOpcode() == targetOpcode) {
          return;
        }
      }
    }
    fail("Expected System.nanoTime call immediately before opcode " + targetOpcode);
  }

  private static void assertNanoTimeAfterOpcode(
      byte[] classBytes, String methodName, int targetOpcode) {
    MethodNode method = requireTreeMethod(classBytes, methodName);
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction.getOpcode() == targetOpcode) {
        AbstractInsnNode next = nextExecutable(instruction);
        if (isNanoTimeCall(next)) {
          return;
        }
      }
    }
    fail("Expected System.nanoTime call immediately after opcode " + targetOpcode);
  }

  private static int countTryCatchBlocks(byte[] classBytes, String methodName) {
    return requireTreeMethod(classBytes, methodName).tryCatchBlocks.size();
  }

  private static List<AbstractInsnNode> handlerStartsForCatchType(
      byte[] classBytes, String methodName, String internalCatchType) {
    MethodNode method = requireTreeMethod(classBytes, methodName);
    List<AbstractInsnNode> starts = new ArrayList<>();
    method.tryCatchBlocks.forEach(
        block -> {
          if (internalCatchType == null
              ? block.type == null
              : internalCatchType.equals(block.type)) {
            starts.add(nextExecutable(block.handler));
          }
        });
    return starts;
  }

  private static int countOpcode(byte[] classBytes, String methodName, int opcode) {
    int count = 0;
    for (int instructionOpcode : instructionOpcodes(classBytes, methodName)) {
      if (instructionOpcode == opcode) count++;
    }
    return count;
  }

  private static int countFieldInsn(
      byte[] classBytes, String methodName, int opcode, String owner, String fieldName) {
    int count = 0;
    MethodNode method = requireTreeMethod(classBytes, methodName);
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction instanceof FieldInsnNode && instruction.getOpcode() == opcode) {
        FieldInsnNode field = (FieldInsnNode) instruction;
        if (owner.equals(field.owner) && fieldName.equals(field.name)) count++;
      }
    }
    return count;
  }

  private static int countTypeInsn(
      byte[] classBytes, String methodName, int opcode, String descriptor) {
    int count = 0;
    MethodNode method = requireTreeMethod(classBytes, methodName);
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction instanceof TypeInsnNode && instruction.getOpcode() == opcode) {
        TypeInsnNode type = (TypeInsnNode) instruction;
        if (descriptor.equals(type.desc)) count++;
      }
    }
    return count;
  }

  private static int countIntInsn(byte[] classBytes, String methodName, int opcode, int operand) {
    int count = 0;
    MethodNode method = requireTreeMethod(classBytes, methodName);
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction instanceof IntInsnNode && instruction.getOpcode() == opcode) {
        IntInsnNode intInsn = (IntInsnNode) instruction;
        if (intInsn.operand == operand) count++;
      }
    }
    return count;
  }

  private static boolean containsLineNumber(byte[] classBytes, String methodName, int line) {
    MethodNode method = treeMethod(classBytes, methodName);
    if (method == null) return false;
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction instanceof LineNumberNode && ((LineNumberNode) instruction).line == line) {
        return true;
      }
    }
    return false;
  }

  private static boolean isNanoTimeCall(AbstractInsnNode instruction) {
    if (!(instruction instanceof MethodInsnNode)) return false;
    MethodInsnNode methodInsn = (MethodInsnNode) instruction;
    return "java/lang/System".equals(methodInsn.owner) && "nanoTime".equals(methodInsn.name);
  }

  private static boolean isBTraceCallBeforeTargetCall(
      byte[] classBytes, String methodName, String targetCallName) {
    List<String> calls = new ArrayList<>();
    ClassReader cr = new ClassReader(classBytes);
    cr.accept(
        new ClassVisitor(Opcodes.ASM9) {
          @Override
          public MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exs) {
            if (!name.equals(methodName)) return null;
            return new MethodVisitor(Opcodes.ASM9) {
              @Override
              public void visitInvokeDynamicInsn(
                  String name, String desc, Handle bsm, Object... bsmArgs) {
                if (name.contains("$btrace$")) calls.add("btrace");
              }

              @Override
              public void visitMethodInsn(
                  int opcode, String owner, String name, String desc, boolean isInterface) {
                if (name.equals(targetCallName)) calls.add("target");
              }
            };
          }
        },
        0);
    assertTrue(calls.contains("btrace"), "Expected BTrace invokedynamic marker in call sequence");
    assertTrue(calls.contains("target"), "Expected target call marker in call sequence");
    return calls.indexOf("btrace") < calls.indexOf("target");
  }

  private static boolean isBTraceCallAfterTargetCall(
      byte[] classBytes, String methodName, String targetCallName) {
    List<String> calls = new ArrayList<>();
    ClassReader cr = new ClassReader(classBytes);
    cr.accept(
        new ClassVisitor(Opcodes.ASM9) {
          @Override
          public MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exs) {
            if (!name.equals(methodName)) return null;
            return new MethodVisitor(Opcodes.ASM9) {
              @Override
              public void visitInvokeDynamicInsn(
                  String name, String desc, Handle bsm, Object... bsmArgs) {
                if (name.contains("$btrace$")) calls.add("btrace");
              }

              @Override
              public void visitMethodInsn(
                  int opcode, String owner, String name, String desc, boolean isInterface) {
                if (name.equals(targetCallName)) calls.add("target");
              }
            };
          }
        },
        0);
    assertTrue(calls.contains("btrace"), "Expected BTrace invokedynamic marker in call sequence");
    assertTrue(calls.contains("target"), "Expected target call marker in call sequence");
    return calls.indexOf("btrace") > calls.indexOf("target");
  }

  private static int countMethodCalls(
      byte[] classBytes, String methodName, String ownerName, String targetMethodName) {
    int[] count = {0};
    ClassReader cr = new ClassReader(classBytes);
    cr.accept(
        new ClassVisitor(Opcodes.ASM9) {
          @Override
          public MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exs) {
            if (!name.equals(methodName)) return null;
            return new MethodVisitor(Opcodes.ASM9) {
              @Override
              public void visitMethodInsn(
                  int opcode, String owner, String name, String desc, boolean isInterface) {
                if (ownerName.equals(owner) && targetMethodName.equals(name)) count[0]++;
              }
            };
          }
        },
        0);
    return count[0];
  }

  private static boolean containsLdc(byte[] classBytes, String methodName, String expectedValue) {
    boolean[] found = {false};
    ClassReader cr = new ClassReader(classBytes);
    cr.accept(
        new ClassVisitor(Opcodes.ASM9) {
          @Override
          public MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exs) {
            if (!name.equals(methodName)) return null;
            return new MethodVisitor(Opcodes.ASM9) {
              @Override
              public void visitLdcInsn(Object value) {
                if (expectedValue.equals(value)) found[0] = true;
              }
            };
          }
        },
        0);
    return found[0];
  }

  private static boolean loadsReferenceBeforeLdcAndBTrace(
      byte[] classBytes, String methodName, String expectedLdc) {
    MethodNode method = treeMethod(classBytes, methodName);
    if (method == null) return false;
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction instanceof InvokeDynamicInsnNode
          && ((InvokeDynamicInsnNode) instruction).name.contains("$btrace$")) {
        AbstractInsnNode previous = previousExecutable(instruction);
        if (!(previous instanceof LdcInsnNode)
            || !expectedLdc.equals(((LdcInsnNode) previous).cst)) {
          continue;
        }
        AbstractInsnNode beforeLdc = previousExecutable(previous);
        return beforeLdc instanceof VarInsnNode && beforeLdc.getOpcode() == Opcodes.ALOAD;
      }
    }
    return false;
  }

  private static boolean loadsNullBeforeBTrace(byte[] classBytes, String methodName) {
    MethodNode method = treeMethod(classBytes, methodName);
    if (method == null) return false;
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction instanceof InvokeDynamicInsnNode
          && ((InvokeDynamicInsnNode) instruction).name.contains("$btrace$")) {
        AbstractInsnNode previous = previousExecutable(instruction);
        return previous instanceof InsnNode && previous.getOpcode() == Opcodes.ACONST_NULL;
      }
    }
    return false;
  }

  private static boolean loadsLongBeforeBTrace(byte[] classBytes, String methodName) {
    MethodNode method = treeMethod(classBytes, methodName);
    if (method == null) return false;
    for (AbstractInsnNode instruction : method.instructions) {
      if (instruction instanceof InvokeDynamicInsnNode
          && ((InvokeDynamicInsnNode) instruction).name.contains("$btrace$")) {
        AbstractInsnNode previous = previousExecutable(instruction);
        return previous instanceof VarInsnNode && previous.getOpcode() == Opcodes.LLOAD;
      }
    }
    return false;
  }

  private static MethodNode treeMethod(byte[] classBytes, String methodName) {
    ClassNode cn = new ClassNode();
    ClassReader cr = new ClassReader(classBytes);
    cr.accept(cn, 0);
    for (MethodNode method : cn.methods) {
      if (method.name.equals(methodName)) return method;
    }
    return null;
  }

  private static MethodNode requireTreeMethod(byte[] classBytes, String methodName) {
    MethodNode method = treeMethod(classBytes, methodName);
    assertNotNull(method, "Expected method " + methodName);
    return method;
  }

  private static AbstractInsnNode previousExecutable(AbstractInsnNode instruction) {
    AbstractInsnNode current = instruction.getPrevious();
    while (current != null
        && (current.getType() == AbstractInsnNode.LABEL
            || current.getType() == AbstractInsnNode.LINE
            || current.getType() == AbstractInsnNode.FRAME)) {
      current = current.getPrevious();
    }
    return current;
  }

  private static AbstractInsnNode nextExecutable(AbstractInsnNode instruction) {
    AbstractInsnNode current = instruction.getNext();
    while (current != null
        && (current.getType() == AbstractInsnNode.LABEL
            || current.getType() == AbstractInsnNode.LINE
            || current.getType() == AbstractInsnNode.FRAME)) {
      current = current.getNext();
    }
    return current;
  }

  /**
   * Scans local variable store instructions in the named method and returns the set of slot indices
   * that are written to. Used to verify no slot collisions.
   */
  private static java.util.Set<Integer> getStoredLocalSlots(byte[] classBytes, String methodName) {
    java.util.Set<Integer> slots = new java.util.HashSet<>();
    org.objectweb.asm.ClassReader cr = new org.objectweb.asm.ClassReader(classBytes);
    cr.accept(
        new org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9) {
          @Override
          public org.objectweb.asm.MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exs) {
            if (!name.equals(methodName)) return null;
            return new org.objectweb.asm.MethodVisitor(org.objectweb.asm.Opcodes.ASM9) {
              @Override
              public void visitVarInsn(int opcode, int varIndex) {
                // All xSTORE opcodes
                if (opcode == org.objectweb.asm.Opcodes.ISTORE
                    || opcode == org.objectweb.asm.Opcodes.LSTORE
                    || opcode == org.objectweb.asm.Opcodes.FSTORE
                    || opcode == org.objectweb.asm.Opcodes.DSTORE
                    || opcode == org.objectweb.asm.Opcodes.ASTORE) {
                  slots.add(varIndex);
                }
              }
            };
          }
        },
        0);
    return slots;
  }

  // ---------------------------------------------------------------------------
  // @Return tests
  // The following tests instrument class file version 72 (Java 26+). Each test calls
  // requireJdk28ForVersion72() to skip on JDK < 26 — the ClassFile API can only parse
  // class files up to the running JDK's own major version (JDK 24→v68, JDK 25→v69, JDK 26→v70).
  // The class-level @EnabledForJreRange(min = JRE.JAVA_24) covers only basic parsing tests.
  // ---------------------------------------------------------------------------

  @Test
  void returnProbeInjectedWithReturnValueInt() {
    requireJdk28ForVersion72();
    // Build class with method returning int
    byte[] classBytes = buildClassWithNonVoidMethod(72, "com/example/Target", "compute", "I");
    // Handler descriptor: (I)V — index 0 is the return value
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "compute",
            Kind.RETURN,
            "(I)V",
            0, // returnParameter at index 0
            -1);

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for @Return probe on int method");
    byte[] readable = patchVersion(result, 65);
    String desc = getInvokeDynamicDescriptor(readable, "compute", "$btrace$");
    assertNotNull(desc, "Expected INVOKEDYNAMIC in instrumented compute method");
    // Descriptor must include int parameter at index 0
    assertTrue(
        desc.startsWith("(I"), "Expected int parameter at position 0 in descriptor, got: " + desc);
  }

  @Test
  void returnProbeInjectedWithReturnValueLong() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithNonVoidMethod(72, "com/example/Target", "compute", "J");
    // Handler descriptor: (J)V — index 0 is long return value (2 slots)
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "compute",
            Kind.RETURN,
            "(J)V",
            0, // returnParameter at index 0
            -1);

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    String desc = getInvokeDynamicDescriptor(patchVersion(result, 65), "compute", "$btrace$");
    assertNotNull(desc);
    assertTrue(desc.startsWith("(J"), "Expected long parameter in descriptor, got: " + desc);
  }

  @Test
  void returnProbeBoxesBooleanForObjectHandler() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithNonVoidMethod(72, "com/example/Target", "compute", "Z");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "compute",
            Kind.RETURN,
            "(Ljava/lang/Object;)V",
            0,
            -1);

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    String desc = getInvokeDynamicDescriptor(readable, "compute", "$btrace$");
    assertEquals("(Ljava/lang/Object;)V", desc);
    assertEquals(1, countMethodCalls(readable, "compute", "java/lang/Boolean", "valueOf"));
    assertEquals(0, countMethodCalls(readable, "compute", "java/lang/Integer", "valueOf"));
  }

  @Test
  void returnProbeSkippedForVoidMethod() {
    requireJdk28ForVersion72();
    // void method: @Return handler should be silently skipped (no INVOKEDYNAMIC emitted)
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "doWork");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "doWork",
            Kind.RETURN,
            "(I)V", // handler expects int return value, but method is void
            0, // returnParameter
            -1);

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    // Either null (nothing matched) or result with zero INVOKEDYNAMIC instructions
    if (result != null) {
      byte[] loadable = patchVersion(result, 65);
      int count = countInvokeDynamic(loadable, "doWork", "$btrace$");
      assertEquals(0, count, "Expected no INVOKEDYNAMIC for @Return on void method");

      // Load instrumented bytes to confirm no VerifyError from stack corruption
      assertDoesNotThrow(
          () -> {
            ClassLoader cl =
                new ClassLoader(null) {
                  @Override
                  protected Class<?> findClass(String name) throws ClassNotFoundException {
                    if ("com.example.Target".equals(name)) {
                      return defineClass(name, loadable, 0, loadable.length);
                    }
                    throw new ClassNotFoundException(name);
                  }
                };
            cl.loadClass("com.example.Target");
          },
          "Instrumented void-return class must load without VerifyError");
    }
  }

  // ---------------------------------------------------------------------------
  // @Duration tests
  // ---------------------------------------------------------------------------

  @Test
  void durationProbeInjectedOnNormalReturn() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "timed");
    // Handler descriptor: (J)V — index 0 is duration (long)
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "timed",
            Kind.RETURN,
            "(J)V",
            -1, // no @Return
            0); // durationParameter at index 0

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for @Duration probe");
    String desc = getInvokeDynamicDescriptor(patchVersion(result, 65), "timed", "$btrace$");
    assertNotNull(desc, "Expected INVOKEDYNAMIC in instrumented timed method");
    assertTrue(
        desc.startsWith("(J"), "Expected long (duration) parameter in descriptor, got: " + desc);
  }

  @Test
  void durationProbeInjectedOnExceptionExit() {
    requireJdk28ForVersion72();
    // Build a class whose method can throw (we'll verify the exception handler block exists)
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "risky");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "risky",
            Kind.RETURN,
            "(J)V",
            -1, // no @Return
            0); // durationParameter

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for @Duration probe");
    // The instrumented class must have an exception table entry (for the finally-block pattern).
    // We verify by checking that an exception handler INVOKEDYNAMIC exists
    // (the exception handler block contains its own INVOKEDYNAMIC for the duration probe).
    byte[] readable = patchVersion(result, 65);
    int indyCount = countInvokeDynamic(readable, "risky", "$btrace$");
    // There should be 2 INVOKEDYNAMIC calls: one for normal return, one in exception handler
    assertEquals(
        2,
        indyCount,
        "Expected 2 INVOKEDYNAMIC calls (normal exit + exception handler), got: " + indyCount);
  }

  // ---------------------------------------------------------------------------
  // @Return + @Duration combined test
  // ---------------------------------------------------------------------------

  @Test
  void returnAndDurationSlotsDoNotCollide() {
    requireJdk28ForVersion72();
    // Method returns int; handler has both @Return (int, index 0) and @Duration (long, index 1)
    byte[] classBytes = buildClassWithNonVoidMethod(72, "com/example/Target", "combined", "I");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "combined",
            Kind.RETURN,
            "(IJ)V", // @Return at 0, @Duration at 1
            0, // returnParameter
            1); // durationParameter

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes");
    byte[] readable = patchVersion(result, 65);

    // Verify INVOKEDYNAMIC is present
    assertTrue(containsInvokeDynamic(readable, "combined", "$btrace$"));

    // Verify no slot collision: @Return slot and @Duration slot must be distinct
    java.util.Set<Integer> storedSlots = getStoredLocalSlots(readable, "combined");
    // There must be at least 2 store instructions (one for retVal, one for duration)
    assertTrue(
        storedSlots.size() >= 2,
        "Expected at least 2 distinct local slots (retVal + duration), got: " + storedSlots);
  }

  // ---------------------------------------------------------------------------
  // Kind.CATCH tests
  // The following tests verify that CATCH probes are injected at exception handler entry points.
  // ---------------------------------------------------------------------------

  @Test
  void catchProbeInjectedAtHandlerEntry() {
    requireJdk28ForVersion72();
    // Build class with try { throw RuntimeException } catch (RuntimeException e) { }
    byte[] classBytes = buildClassWithThrowAndCatch(72, "com/example/Target", "run");
    // Simple CATCH probe with no special parameters: ()V
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "run", Kind.CATCH, "()V");

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for CATCH probe");
    byte[] readable = patchVersion(result, 65);
    int count = countInvokeDynamic(readable, "run", "$btrace$");
    assertEquals(1, count, "Expected exactly 1 INVOKEDYNAMIC at catch handler entry");
  }

  @Test
  void catchProbeCapturesCaughtThrowable() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithThrowAndCatch(72, "com/example/Target", "run");
    // CATCH probe with @TargetInstance at index 0 typed as RuntimeException
    Location catchLoc = new Location();
    catchLoc.setValue(Kind.CATCH);
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "run",
            catchLoc,
            "(Ljava/lang/RuntimeException;)V",
            -1, // returnParameter
            -1, // durationParameter
            0, // targetInstanceParameter = 0
            -1);

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for CATCH+@TargetInstance probe");
    byte[] readable = patchVersion(result, 65);
    String desc = getInvokeDynamicDescriptor(readable, "run", "$btrace$");
    assertNotNull(desc, "Expected INVOKEDYNAMIC in instrumented run method");
    assertTrue(
        desc.contains("Ljava/lang/RuntimeException;"),
        "Expected RuntimeException in descriptor, got: " + desc);
  }

  @Test
  void catchProbeSkippedForFinallyBlock() {
    requireJdk28ForVersion72();
    // Build class that has a catch-all (finally) block — CATCH probes must not fire for catch-all.
    // We reuse buildClassWithMonitorBlock which has a null-type catch-all handler.
    byte[] classBytes = buildClassWithMonitorBlock(72, "com/example/Target", "sync");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "sync", Kind.CATCH, "()V");

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    // Either no instrumentation or zero INVOKEDYNAMIC (catch-all must not trigger CATCH probes)
    if (result != null) {
      int count = countInvokeDynamic(patchVersion(result, 65), "sync", "$btrace$");
      assertEquals(0, count, "CATCH probe must not fire for catch-all (finally) handlers");
    }
  }

  @Test
  void catchProbeTypeMismatchSkipsHandler() {
    requireJdk28ForVersion72();
    // Catch block catches RuntimeException; probe @TargetInstance is IOException — incompatible.
    byte[] classBytes = buildClassWithThrowAndCatch(72, "com/example/Target", "run");
    Location catchLoc = new Location();
    catchLoc.setValue(Kind.CATCH);
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "run",
            catchLoc,
            "(Ljava/io/IOException;)V",
            -1,
            -1,
            0, // targetInstanceParameter
            -1);

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    if (result != null) {
      int count = countInvokeDynamic(patchVersion(result, 65), "run", "$btrace$");
      assertEquals(0, count, "CATCH probe with incompatible exception type must not be injected");
    }
  }

  // ---------------------------------------------------------------------------
  // Kind.ERROR tests
  // The following tests verify that ERROR probes are injected in the synthetic exception-exit
  // handler wrapping the entire method body.
  // ---------------------------------------------------------------------------

  @Test
  void errorProbeInjectedOnUncaughtExit() {
    requireJdk28ForVersion72();
    // Simple void method; an ERROR probe adds a synthetic Throwable handler.
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "run");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "run", Kind.ERROR, "()V");

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for ERROR probe");
    byte[] readable = patchVersion(result, 65);
    int count = countInvokeDynamic(readable, "run", "$btrace$");
    assertEquals(1, count, "Expected exactly 1 INVOKEDYNAMIC in the ERROR exception handler");
  }

  @Test
  void errorProbeCapturesEscapingThrowable() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "run");
    // ERROR probe with @TargetInstance at index 0 typed as Throwable
    Location errorLoc = new Location();
    errorLoc.setValue(Kind.ERROR);
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "run",
            errorLoc,
            "(Ljava/lang/Throwable;)V",
            -1,
            -1,
            0, // targetInstanceParameter
            -1);

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for ERROR+@TargetInstance probe");
    byte[] readable = patchVersion(result, 65);
    String desc = getInvokeDynamicDescriptor(readable, "run", "$btrace$");
    assertNotNull(desc, "Expected INVOKEDYNAMIC in instrumented run method");
    assertTrue(
        desc.contains("Ljava/lang/Throwable;"), "Expected Throwable in descriptor, got: " + desc);
  }

  // ---------------------------------------------------------------------------
  // Constructors: the exception-exit range must start after this(...)/super(...)
  // ---------------------------------------------------------------------------

  // A handler whose range covers code where 'this' is still uninitialized fails verification
  // ("Current frame's flags are not assignable to stack map frame's"). Version 68 fixtures need
  // no JDK 28: the backend processes any class file version the running JDK's ClassFile API reads.

  @Test
  void returnDurationProbeOnConstructorsPassesVerification() {
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "<init>", Kind.RETURN, "(J)V", -1, 0);

    byte[] result =
        BackendSelector.select(72)
            .instrument(null, buildClassWithConstructors(), Collections.singletonList(probe));

    assertNotNull(result, "Expected RETURN+@Duration probe on constructors to be injected");
    assertPassesVerification(result, "com.example.Target");
    for (String desc : CONSTRUCTOR_DESCRIPTORS) {
      // normal return + exception-exit handler: proves the handler was emitted, not skipped
      assertEquals(2, countConstructorInvokeDynamic(result, desc), "probe calls in <init>" + desc);
    }
  }

  @Test
  void errorProbeOnConstructorsPassesVerification() {
    Location errorLoc = new Location();
    errorLoc.setValue(Kind.ERROR);
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "<init>", errorLoc, "(J)V", -1, 0, -1, -1);

    byte[] result =
        BackendSelector.select(72)
            .instrument(null, buildClassWithConstructors(), Collections.singletonList(probe));

    assertNotNull(result, "Expected ERROR probe on constructors to be injected");
    assertPassesVerification(result, "com.example.Target");
    for (String desc : CONSTRUCTOR_DESCRIPTORS) {
      assertEquals(1, countConstructorInvokeDynamic(result, desc), "probe calls in <init>" + desc);
    }
  }

  @Test
  void entryProbeWithIncompatibleSelfIsSkipped() {
    Location entryLoc = new Location();
    entryLoc.setValue(Kind.ENTRY);
    // @Self String cannot receive a com.example.Target; ASM drops such a handler
    BTraceProbe probe =
        buildStubProbeWithCoreParams(
            "com/example/MyTrace",
            "com.example.Target",
            "take",
            entryLoc,
            "(Ljava/lang/String;)V",
            0,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72)
            .instrument(null, buildArgumentTypesTarget(), Collections.singletonList(probe));

    if (result != null) {
      assertPassesVerification(result, "com.example.Target");
      assertEquals(0, countInvokeDynamic(result, "take"), "no probe call for a mismatched @Self");
    }
  }

  @Test
  void entryProbeWithIncompatibleArgumentIsSkipped() {
    // The handler wants a java.util.Date where take() has a String; ASM drops such a handler
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "take", Kind.ENTRY, "(Ljava/util/Date;)V");

    byte[] result =
        BackendSelector.select(72)
            .instrument(null, buildArgumentTypesTarget(), Collections.singletonList(probe));

    if (result != null) {
      assertPassesVerification(result, "com.example.Target");
      assertEquals(
          0, countInvokeDynamic(result, "take"), "no probe call for a mismatched argument");
    }
  }

  @Test
  void newArrayAfterProbeReturnMatchesTheAllocatedArrayType() {
    Location loc = new Location();
    loc.setValue(Kind.NEWARRAY);
    loc.setClazz("int");
    loc.setWhere(Where.AFTER);
    // clazz = "int" matches new int[1] and new int[1][1]; @Return int[] fits only the first
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "arrays", loc, "([I)V", 0, -1, -1, -1);

    byte[] result =
        BackendSelector.select(72)
            .instrument(null, buildArgumentTypesTarget(), Collections.singletonList(probe));

    assertNotNull(result, "Expected the probe on new int[1] to be injected");
    assertPassesVerification(result, "com.example.Target");
    assertEquals(1, countInvokeDynamic(result, "arrays"), "probe calls in arrays()");
  }

  @Test
  void newArrayProbeWithIncompatibleSelfIsSkipped() {
    Location loc = new Location();
    loc.setValue(Kind.NEWARRAY);
    loc.setClazz("int");
    loc.setWhere(Where.BEFORE);
    // @Self String cannot receive a com.example.Target; ASM drops such a handler for every kind
    BTraceProbe probe =
        buildStubProbeWithCoreParams(
            "com/example/MyTrace",
            "com.example.Target",
            "arrays",
            loc,
            "(Ljava/lang/String;)V",
            0,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72)
            .instrument(null, buildArgumentTypesTarget(), Collections.singletonList(probe));

    if (result != null) {
      assertPassesVerification(result, "com.example.Target");
      assertEquals(0, countInvokeDynamic(result, "arrays"), "no probe call for a mismatched @Self");
    }
  }

  @Test
  void newArrayOfArraysIsReportedByItsComponentType() {
    Location loc = new Location();
    loc.setValue(Kind.NEWARRAY);
    loc.setClazz("int[]");
    loc.setWhere(Where.AFTER);
    // new int[2][] is anewarray [I: its component type is int[] and it allocates an int[][]
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace", "com.example.Target", "nested", loc, "([[I)V", 0, -1, -1, -1);

    for (InstrumentationBackend backend :
        Arrays.asList(BackendSelector.select(72), new AsmInstrumentationBackend())) {
      byte[] result =
          backend.instrument(null, buildArgumentTypesTarget(), Collections.singletonList(probe));

      String name = backend.getClass().getSimpleName();
      assertNotNull(result, name + ": expected the probe on new int[2][] to be injected");
      assertPassesVerification(result, "com.example.Target");
      assertEquals(1, countInvokeDynamic(result, "nested"), name + ": probe calls in nested()");
    }
  }

  /**
   * A version 68 class with {@code take(String)}, {@code arrays()}, which allocates {@code new
   * int[1]} and then {@code new int[1][1]}, and {@code nested()}, which allocates {@code new
   * int[2][]}.
   */
  private static byte[] buildArgumentTypesTarget() {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cw.visit(Opcodes.V24, Opcodes.ACC_PUBLIC, "com/example/Target", null, "java/lang/Object", null);

    MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "take", "(Ljava/lang/String;)V", null, null);
    mv.visitCode();
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "arrays", "()V", null, null);
    mv.visitCode();
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitIntInsn(Opcodes.NEWARRAY, Opcodes.T_INT);
    mv.visitInsn(Opcodes.POP);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitMultiANewArrayInsn("[[I", 2);
    mv.visitInsn(Opcodes.POP);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "nested", "()V", null, null);
    mv.visitCode();
    mv.visitInsn(Opcodes.ICONST_2);
    mv.visitTypeInsn(Opcodes.ANEWARRAY, "[I");
    mv.visitInsn(Opcodes.POP);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return cw.toByteArray();
  }

  private static int countInvokeDynamic(byte[] classBytes, String methodName) {
    ClassNode cn = new ClassNode();
    new ClassReader(classBytes).accept(cn, 0);
    int count = 0;
    for (MethodNode mn : cn.methods) {
      if (mn.name.equals(methodName)) {
        for (AbstractInsnNode insn : mn.instructions) {
          if (insn instanceof InvokeDynamicInsnNode
              && ((InvokeDynamicInsnNode) insn).name.contains("$btrace$")) {
            count++;
          }
        }
      }
    }
    return count;
  }

  @Test
  void entryProbeOnConstructorsRunsAfterDelegatingCallWithSelf() {
    Location entryLoc = new Location();
    entryLoc.setValue(Kind.ENTRY);
    BTraceProbe probe =
        buildStubProbeWithCoreParams(
            "com/example/MyTrace",
            "com.example.Target",
            "<init>",
            entryLoc,
            "(Ljava/lang/Object;)V",
            0,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72)
            .instrument(null, buildClassWithConstructors(), Collections.singletonList(probe));

    assertNotNull(result, "Expected ENTRY probe on constructors to be injected");
    assertPassesVerification(result, "com.example.Target");
    for (String desc : CONSTRUCTOR_DESCRIPTORS) {
      assertEquals(1, countConstructorInvokeDynamic(result, desc), "probe calls in <init>" + desc);
      // As in the ASM backend: the probe runs once this(...)/super(...) has returned, and
      // @Self is the initialized instance rather than null
      AbstractInsnNode probeCall = entryProbeAfterDelegatingCall(result, desc);
      AbstractInsnNode self = previousExecutable(probeCall);
      assertTrue(
          self instanceof VarInsnNode
              && self.getOpcode() == Opcodes.ALOAD
              && ((VarInsnNode) self).var == 0,
          "@Self in <init>" + desc + " must load 'this'");
    }
  }

  /** The probe call in a constructor, asserting it follows the this(...)/super(...) call. */
  private static AbstractInsnNode entryProbeAfterDelegatingCall(byte[] classBytes, String desc) {
    ClassNode cn = new ClassNode();
    new ClassReader(classBytes).accept(cn, 0);
    for (MethodNode mn : cn.methods) {
      if (!mn.name.equals("<init>") || !mn.desc.equals(desc)) {
        continue;
      }
      int pendingNews = 0;
      boolean delegated = false;
      for (AbstractInsnNode insn : mn.instructions) {
        if (insn instanceof InvokeDynamicInsnNode
            && ((InvokeDynamicInsnNode) insn).name.contains("$btrace$")) {
          assertTrue(delegated, "probe in <init>" + desc + " runs before this(...)/super(...)");
          return insn;
        }
        if (insn.getOpcode() == Opcodes.NEW) {
          pendingNews++;
        } else if (insn.getOpcode() == Opcodes.INVOKESPECIAL
            && ((MethodInsnNode) insn).name.equals("<init>")) {
          if (pendingNews > 0) {
            pendingNews--;
          } else {
            delegated = true;
          }
        }
      }
      throw new AssertionError("No probe call in <init>" + desc);
    }
    throw new AssertionError("No <init>" + desc);
  }

  // Defining a class does not verify it: HotSpot verifies when the class is linked, so this
  // initializes it. (assertLoadsWithoutVerifyError only defines the class.)
  private static void assertPassesVerification(byte[] code, String className) {
    ClassLoader cl =
        new ClassLoader(null) {
          @Override
          protected Class<?> findClass(String name) throws ClassNotFoundException {
            if (name.equals(className)) {
              return defineClass(name, code, 0, code.length);
            }
            throw new ClassNotFoundException(name);
          }
        };
    try {
      Class.forName(className, true, cl);
    } catch (ClassNotFoundException | LinkageError e) {
      throw new AssertionError("Instrumented class must pass verification", e);
    }
  }

  private static final String[] CONSTRUCTOR_DESCRIPTORS = {
    "()V", "(Ljava/lang/String;)V", "(Ljava/lang/Object;)V"
  };

  /**
   * A version 68 subclass of {@code java.util.ArrayList} with three constructor shapes:
   *
   * <ul>
   *   <li>{@code ()V} calls {@code super(new ArrayList())}: an {@code <init>} of the superclass
   *       itself runs, on a fresh allocation, before the delegating call;
   *   <li>{@code (String)V} delegates with {@code this()};
   *   <li>{@code (Object)V} calls {@code super()} and then allocates and stores a field.
   * </ul>
   */
  private static byte[] buildClassWithConstructors() {
    String self = "com/example/Target";
    String list = "java/util/ArrayList";
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
    cw.visit(Opcodes.V24, Opcodes.ACC_PUBLIC, self, null, list, null);
    cw.visitField(Opcodes.ACC_PRIVATE, "value", "Ljava/lang/Object;", null, null).visitEnd();

    MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.NEW, list);
    mv.visitInsn(Opcodes.DUP);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, list, "<init>", "()V", false);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, list, "<init>", "(Ljava/util/Collection;)V", false);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Ljava/lang/String;)V", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, self, "<init>", "()V", false);
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(Ljava/lang/Object;)V", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, list, "<init>", "()V", false);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.NEW, "java/lang/Object");
    mv.visitInsn(Opcodes.DUP);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
    mv.visitFieldInsn(Opcodes.PUTFIELD, self, "value", "Ljava/lang/Object;");
    mv.visitInsn(Opcodes.RETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    cw.visitEnd();
    return cw.toByteArray();
  }

  private static int countConstructorInvokeDynamic(byte[] classBytes, String descriptor) {
    ClassNode cn = new ClassNode();
    new ClassReader(classBytes).accept(cn, 0);
    for (MethodNode mn : cn.methods) {
      if (mn.name.equals("<init>") && mn.desc.equals(descriptor)) {
        int count = 0;
        for (AbstractInsnNode insn : mn.instructions) {
          if (insn instanceof InvokeDynamicInsnNode
              && ((InvokeDynamicInsnNode) insn).name.contains("$btrace$")) {
            count++;
          }
        }
        return count;
      }
    }
    throw new AssertionError("No <init>" + descriptor);
  }

  @Test
  void errorProbeWithDuration() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "timed");
    // ERROR probe with @Duration at index 0 (long)
    Location errorLoc = new Location();
    errorLoc.setValue(Kind.ERROR);
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "timed",
            errorLoc,
            "(J)V",
            -1, // returnParameter
            0, // durationParameter at index 0
            -1, // targetInstanceParameter
            -1);

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result, "Expected instrumented bytes for ERROR+@Duration probe");
    byte[] readable = patchVersion(result, 65);
    String desc = getInvokeDynamicDescriptor(readable, "timed", "$btrace$");
    assertNotNull(desc, "Expected INVOKEDYNAMIC in error handler");
    assertTrue(desc.startsWith("(J"), "Expected long (duration) as first parameter, got: " + desc);
    // Two nanoTime calls: one at method entry (capture start time) and one in the exception
    // handler (compute elapsed = now - start). The RETURN path needs no nanoTime because this
    // is an ERROR probe, not a RETURN probe.
    assertEquals(
        2,
        countMethodCalls(readable, "timed", "java/lang/System", "nanoTime"),
        "Expected 2 System.nanoTime calls: entry timestamp + exception-handler elapsed time");
  }

  @Test
  void errorProbeDoesNotFireForCaughtExceptions() {
    requireJdk28ForVersion72();
    // A method with a try-catch: the exception is caught, so it does NOT exit the method as
    // uncaught. The ERROR probe must NOT inject its INVOKEDYNAMIC inside the catch handler.
    byte[] classBytes = buildClassWithThrowAndCatch(72, "com/example/Target", "safe");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "safe", Kind.ERROR, "()V");

    InstrumentationBackend backend = BackendSelector.select(72);
    byte[] result = backend.instrument(null, classBytes, Collections.singletonList(probe));

    // The ERROR probe adds a synthetic handler, but the method already catches everything
    // internally. We verify only that the bytecode is structurally valid (loads without error).
    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    // There should be exactly 1 INVOKEDYNAMIC (in the synthetic ERROR handler, not in the catch)
    int count = countInvokeDynamic(readable, "safe", "$btrace$");
    assertEquals(1, count, "Expected 1 INVOKEDYNAMIC in synthetic ERROR handler, got: " + count);
    // The class must load and verify cleanly
    assertDoesNotThrow(
        () -> {
          ClassLoader cl =
              new ClassLoader(null) {
                @Override
                protected Class<?> findClass(String name) throws ClassNotFoundException {
                  if ("com.example.Target".equals(name)) {
                    return defineClass(name, readable, 0, readable.length);
                  }
                  throw new ClassNotFoundException(name);
                }
              };
          cl.loadClass("com.example.Target");
        },
        "Instrumented class with ERROR probe must load without VerifyError");
  }

  // ---------------------------------------------------------------------------
  // Kind.NEWARRAY tests
  // ---------------------------------------------------------------------------

  @Test
  void primitiveNewarrayProbeBeforeAllocation() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAllocations(72, "com/example/Target", "allocations");
    Location location = new Location();
    location.setValue(Kind.NEWARRAY);
    location.setWhere(Where.BEFORE);
    location.setClazz("int");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "allocations", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(1, countInvokeDynamic(readable, "allocations", "$btrace$"));
    assertBTracePrecedesOpcode(readable, "allocations", Opcodes.NEWARRAY);
  }

  @Test
  void referenceAnewarrayProbeBeforeAllocation() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAllocations(72, "com/example/Target", "allocations");
    Location location = new Location();
    location.setValue(Kind.NEWARRAY);
    location.setWhere(Where.BEFORE);
    location.setClazz("java.lang.String");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "allocations", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    // Matches anewarray String and multianewarray String[][] (both have extName "java.lang.String")
    assertEquals(2, countInvokeDynamic(readable, "allocations", "$btrace$"));
    assertBTracePrecedesOpcode(readable, "allocations", Opcodes.ANEWARRAY);
  }

  @Test
  void newarrayProbeMatchesAllTypesWhenClazzEmpty() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAllocations(72, "com/example/Target", "allocations");
    Location location = new Location();
    location.setValue(Kind.NEWARRAY);
    location.setWhere(Where.BEFORE);
    // empty clazz → matches all array allocations (newarray int, anewarray String, multianewarray)
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "allocations", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(3, countInvokeDynamic(readable, "allocations", "$btrace$"));
  }

  @Test
  void newarrayAfterProbeGetsArrayRef() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAllocations(72, "com/example/Target", "allocations");
    Location location = new Location();
    location.setValue(Kind.NEWARRAY);
    location.setWhere(Where.AFTER);
    location.setClazz("int");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "allocations",
            location,
            "(Ljava/lang/Object;)V",
            0,
            -1,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(1, countInvokeDynamic(readable, "allocations", "$btrace$"));
    // INVOKEDYNAMIC must appear after NEWARRAY and before POP
    assertBTraceBetweenOpcodes(readable, "allocations", Opcodes.NEWARRAY, Opcodes.POP);
    // Descriptor must carry the array reference arg
    assertEquals(
        "(Ljava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "allocations", "$btrace$"));
  }

  @Test
  void newarrayProbeTypeMismatchSkips() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAllocations(72, "com/example/Target", "allocations");
    Location location = new Location();
    location.setValue(Kind.NEWARRAY);
    location.setWhere(Where.BEFORE);
    location.setClazz("float"); // fixture only has int and String arrays
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "allocations", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Probe for float[] must not match int[] or String[] allocations");
  }

  @Test
  void newarrayProbeSkipsUnsupportedParameter() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithArrayAllocations(72, "com/example/Target", "allocations");
    Location location = new Location();
    location.setValue(Kind.NEWARRAY);
    location.setWhere(Where.BEFORE);
    // Handler declares @Duration — not supported for NEWARRAY; canEmit must reject it
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "allocations",
            location,
            "(J)V",
            -1,
            0,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Handler with @Duration must be rejected for NEWARRAY probes");
  }

  // Kind.NEW tests
  // ---------------------------------------------------------------------------

  @Test
  void newObjectProbeBeforeAllocation() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithObjectAllocation(72, "com/example/Target", "objects");
    Location location = new Location();
    location.setValue(Kind.NEW);
    location.setWhere(Where.BEFORE);
    location.setClazz("java.lang.StringBuilder");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "objects", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(1, countInvokeDynamic(readable, "objects", "$btrace$"));
    assertBTracePrecedesOpcode(readable, "objects", Opcodes.NEW);
  }

  @Test
  void newObjectAfterProbeFiresAfterInit() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithObjectAllocation(72, "com/example/Target", "objects");
    Location location = new Location();
    location.setValue(Kind.NEW);
    location.setWhere(Where.AFTER);
    location.setClazz("java.lang.StringBuilder");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "objects", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(1, countInvokeDynamic(readable, "objects", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "objects", Opcodes.INVOKESPECIAL, Opcodes.ARETURN);
  }

  @Test
  void newObjectAfterProbeGetsInitializedRef() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithObjectAllocation(72, "com/example/Target", "objects");
    Location location = new Location();
    location.setValue(Kind.NEW);
    location.setWhere(Where.AFTER);
    location.setClazz("java.lang.StringBuilder");
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "objects",
            location,
            "(Ljava/lang/Object;)V",
            0,
            -1,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(1, countInvokeDynamic(readable, "objects", "$btrace$"));
    assertBTraceBetweenOpcodes(readable, "objects", Opcodes.INVOKESPECIAL, Opcodes.ARETURN);
    assertEquals(
        "(Ljava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "objects", "$btrace$"));
  }

  @Test
  void newObjectProbeEmptyClazzMatchesAll() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithObjectAllocation(72, "com/example/Target", "objects");
    Location location = new Location();
    location.setValue(Kind.NEW);
    location.setWhere(Where.BEFORE);
    // empty clazz matches all NEW instructions; fixture has one (StringBuilder)
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "objects", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(1, countInvokeDynamic(readable, "objects", "$btrace$"));
  }

  @Test
  void newObjectProbeTypeMismatchSkips() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithObjectAllocation(72, "com/example/Target", "objects");
    Location location = new Location();
    location.setValue(Kind.NEW);
    location.setWhere(Where.BEFORE);
    location.setClazz("java.lang.String"); // fixture only allocates StringBuilder
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "objects", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(
        result, "Probe for java.lang.String must not match java.lang.StringBuilder allocation");
  }

  @Test
  void newObjectProbeSkipsUnsupportedParameter() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithObjectAllocation(72, "com/example/Target", "objects");
    Location location = new Location();
    location.setValue(Kind.NEW);
    location.setWhere(Where.BEFORE);
    // Handler declares @Duration — not supported for NEW probes; canEmit must reject it
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "objects",
            location,
            "(J)V",
            -1,
            0,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Handler with @Duration must be rejected for NEW probes");
  }

  // Kind.SYNC_ENTRY tests
  // ---------------------------------------------------------------------------

  @Test
  void syncEntryProbeBeforeMonitorenter() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMonitorBlock(72, "com/example/Target", "monitor");
    Location location = new Location();
    location.setValue(Kind.SYNC_ENTRY);
    location.setWhere(Where.BEFORE);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "monitor", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(1, countInvokeDynamic(readable, "monitor", "$btrace$"));
    assertBTracePrecedesOpcode(readable, "monitor", Opcodes.MONITORENTER);
  }

  @Test
  void syncEntryProbeAfterMonitorenter() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMonitorBlock(72, "com/example/Target", "monitor");
    Location location = new Location();
    location.setValue(Kind.SYNC_ENTRY);
    location.setWhere(Where.AFTER);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "monitor", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(1, countInvokeDynamic(readable, "monitor", "$btrace$"));
    assertBTraceAfterOpcode(readable, "monitor", Opcodes.MONITORENTER);
  }

  @Test
  void syncEntryAfterSynchronizedMethod() {
    requireJdk28ForVersion72();
    byte[] classBytes =
        buildClassWithSynchronizedMethod(72, "com/example/Target", "syncMethod", false, false);
    Location location = new Location();
    location.setValue(Kind.SYNC_ENTRY);
    location.setWhere(Where.AFTER);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "syncMethod", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(0, countOpcode(readable, "syncMethod", Opcodes.MONITORENTER));
    assertEquals(1, countInvokeDynamic(readable, "syncMethod", "$btrace$"));
    assertBTracePrecedesOpcode(readable, "syncMethod", Opcodes.RETURN);
  }

  @Test
  void syncEntryBeforeSynchronizedMethodIsNotEmitted() {
    requireJdk28ForVersion72();
    byte[] classBytes =
        buildClassWithSynchronizedMethod(72, "com/example/Target", "syncMethod", false, false);
    Location location = new Location();
    location.setValue(Kind.SYNC_ENTRY);
    location.setWhere(Where.BEFORE);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "syncMethod", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "BEFORE cannot be emitted for synchronized-method entry");
  }

  @Test
  void syncEntryProbeReceivesLockObject() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMonitorBlock(72, "com/example/Target", "monitor");
    Location location = new Location();
    location.setValue(Kind.SYNC_ENTRY);
    location.setWhere(Where.BEFORE);
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "monitor",
            location,
            "(Ljava/lang/Object;)V",
            -1,
            -1,
            0,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(1, countInvokeDynamic(readable, "monitor", "$btrace$"));
    assertBTracePrecedesOpcode(readable, "monitor", Opcodes.MONITORENTER);
    assertEquals(
        "(Ljava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "monitor", "$btrace$"));
  }

  @Test
  void syncEntryProbeSkipsUnsupportedParameter() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMonitorBlock(72, "com/example/Target", "monitor");
    Location location = new Location();
    location.setValue(Kind.SYNC_ENTRY);
    location.setWhere(Where.BEFORE);
    // @Duration is not supported for SYNC_ENTRY
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "monitor",
            location,
            "(J)V",
            -1,
            0,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Handler with @Duration must be rejected for SYNC_ENTRY probes");
  }

  // Kind.SYNC_EXIT tests
  // ---------------------------------------------------------------------------

  @Test
  void syncExitProbeBeforeMonitorexit() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMonitorBlock(72, "com/example/Target", "monitor");
    Location location = new Location();
    location.setValue(Kind.SYNC_EXIT);
    location.setWhere(Where.BEFORE);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "monitor", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    // The fixture has two MONITOREXIT instructions (normal and exceptional path)
    assertEquals(2, countInvokeDynamic(readable, "monitor", "$btrace$"));
    assertBTracePrecedesOpcode(readable, "monitor", Opcodes.MONITOREXIT);
  }

  @Test
  void syncExitBeforeSynchronizedMethodReturn() {
    requireJdk28ForVersion72();
    byte[] classBytes =
        buildClassWithSynchronizedMethod(72, "com/example/Target", "syncMethod", false, false);
    Location location = new Location();
    location.setValue(Kind.SYNC_EXIT);
    location.setWhere(Where.BEFORE);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "syncMethod", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(0, countOpcode(readable, "syncMethod", Opcodes.MONITOREXIT));
    assertEquals(2, countInvokeDynamic(readable, "syncMethod", "$btrace$"));
    assertTrue(countTryCatchBlocks(readable, "syncMethod") >= 1);
    assertBTracePrecedesOpcode(readable, "syncMethod", Opcodes.RETURN);
  }

  @Test
  void syncExitBeforeSynchronizedMethodException() {
    requireJdk28ForVersion72();
    byte[] classBytes =
        buildClassWithSynchronizedMethod(72, "com/example/Target", "syncThrow", false, true);
    Location location = new Location();
    location.setValue(Kind.SYNC_EXIT);
    location.setWhere(Where.BEFORE);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "syncThrow", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(0, countOpcode(readable, "syncThrow", Opcodes.MONITOREXIT));
    assertEquals(1, countInvokeDynamic(readable, "syncThrow", "$btrace$"));
    assertTrue(countTryCatchBlocks(readable, "syncThrow") >= 1);
  }

  @Test
  void syncExitAfterSynchronizedMethodIsNotEmitted() {
    requireJdk28ForVersion72();
    byte[] classBytes =
        buildClassWithSynchronizedMethod(72, "com/example/Target", "syncMethod", false, false);
    Location location = new Location();
    location.setValue(Kind.SYNC_EXIT);
    location.setWhere(Where.AFTER);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "syncMethod", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "AFTER cannot be emitted for synchronized-method exit");
  }

  @Test
  void syncExitStaticSynchronizedMethodReceivesClassLock() {
    requireJdk28ForVersion72();
    byte[] classBytes =
        buildClassWithSynchronizedMethod(72, "com/example/Target", "syncStatic", true, false);
    Location location = new Location();
    location.setValue(Kind.SYNC_EXIT);
    location.setWhere(Where.BEFORE);
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "syncStatic",
            location,
            "(Ljava/lang/Object;)V",
            -1,
            -1,
            0,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(2, countInvokeDynamic(readable, "syncStatic", "$btrace$"));
    assertTrue(countTryCatchBlocks(readable, "syncStatic") >= 1);
    assertEquals(
        "(Ljava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "syncStatic", "$btrace$"));
  }

  @Test
  void syncExitProbeAfterMonitorexit() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMonitorBlock(72, "com/example/Target", "monitor");
    Location location = new Location();
    location.setValue(Kind.SYNC_EXIT);
    location.setWhere(Where.AFTER);
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "monitor", location, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(2, countInvokeDynamic(readable, "monitor", "$btrace$"));
    assertBTraceAfterOpcode(readable, "monitor", Opcodes.MONITOREXIT);
  }

  @Test
  void syncExitProbeReceivesLockObject() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMonitorBlock(72, "com/example/Target", "monitor");
    Location location = new Location();
    location.setValue(Kind.SYNC_EXIT);
    location.setWhere(Where.BEFORE);
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "monitor",
            location,
            "(Ljava/lang/Object;)V",
            -1,
            -1,
            0,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertEquals(2, countInvokeDynamic(readable, "monitor", "$btrace$"));
    assertEquals(
        "(Ljava/lang/Object;)V", getInvokeDynamicDescriptor(readable, "monitor", "$btrace$"));
  }

  @Test
  void syncExitProbeSkipsUnsupportedDurationParameter() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMonitorBlock(72, "com/example/Target", "monitor");
    Location location = new Location();
    location.setValue(Kind.SYNC_EXIT);
    location.setWhere(Where.BEFORE);
    BTraceProbe probe =
        buildStubProbe(
            "com/example/MyTrace",
            "com.example.Target",
            "monitor",
            location,
            "(J)V",
            -1,
            0,
            -1,
            -1);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNull(result, "Handler with @Duration must be rejected for SYNC_EXIT probes");
  }

  // Phase 13: Sampled and Level Guard tests
  // ---------------------------------------------------------------------------

  @Test
  void sampledEntryProbeEmitsSamplingCheck() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "doWork");
    OnMethod om = new OnMethod();
    om.setClazz("com.example.Target");
    om.setMethod("doWork");
    Location loc = new Location();
    loc.setValue(Kind.ENTRY);
    om.setLocation(loc);
    om.setTargetName("onProbe");
    om.setTargetDescriptor("()V");
    om.setSamplerKind(Sampled.Sampler.Const);
    om.setSamplerMean(5);
    BTraceProbe probe = buildStubProbe("com/example/MyTrace", "com.example.Target", om);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertTrue(
        containsMethodTrackerHit(readable, "doWork"),
        "Sampled ENTRY probe must emit MethodTracker.hit call");
    assertTrue(
        containsInvokeDynamic(readable, "doWork", "$btrace$"),
        "Sampled ENTRY probe must still emit INVOKEDYNAMIC");
  }

  @Test
  void sampledReturnProbeEmitsSamplingCheck() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "compute");
    OnMethod om = new OnMethod();
    om.setClazz("com.example.Target");
    om.setMethod("compute");
    Location loc = new Location();
    loc.setValue(Kind.RETURN);
    om.setLocation(loc);
    om.setTargetName("onProbe");
    om.setTargetDescriptor("()V");
    om.setSamplerKind(Sampled.Sampler.Const);
    om.setSamplerMean(3);
    BTraceProbe probe = buildStubProbe("com/example/MyTrace", "com.example.Target", om);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertTrue(
        containsMethodTrackerHit(readable, "compute"),
        "Sampled RETURN probe must emit MethodTracker.hit call");
    assertTrue(
        containsInvokeDynamic(readable, "compute", "$btrace$"),
        "Sampled RETURN probe must still emit INVOKEDYNAMIC");
  }

  @Test
  void levelGuardedProbeStillEmitsInvokedynamic() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "doWork");
    OnMethod om = new OnMethod();
    om.setClazz("com.example.Target");
    om.setMethod("doWork");
    Location loc = new Location();
    loc.setValue(Kind.ENTRY);
    om.setLocation(loc);
    om.setTargetName("onProbe");
    om.setTargetDescriptor("()V");
    om.setLevel(Level.fromString(">0"));
    BTraceProbe probe = buildStubProbe("com/example/MyTrace", "com.example.Target", om);

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertTrue(
        containsInvokeDynamic(readable, "doWork", "$btrace$"),
        "Level-guarded probe must still emit INVOKEDYNAMIC (guard runs at MethodHandle layer)");
    assertFalse(
        containsMethodTrackerHit(readable, "doWork"),
        "Level-guarded probe must NOT emit MethodTracker.hit (no sampling requested)");
  }

  @Test
  void unsampledProbeDoesNotEmitSamplingCheck() {
    requireJdk28ForVersion72();
    byte[] classBytes = buildClassWithMethod(72, "com/example/Target", "doWork");
    BTraceProbe probe =
        buildStubProbe("com/example/MyTrace", "com.example.Target", "doWork", Kind.ENTRY, "()V");

    byte[] result =
        BackendSelector.select(72).instrument(null, classBytes, Collections.singletonList(probe));

    assertNotNull(result);
    byte[] readable = patchVersion(result, 65);
    assertTrue(containsInvokeDynamic(readable, "doWork", "$btrace$"));
    assertFalse(
        containsMethodTrackerHit(readable, "doWork"),
        "Non-sampled probe must not emit MethodTracker.hit");
  }

  // Helper: check for INVOKESTATIC io/btrace/instr/MethodTracker.hit in the given method
  private static boolean containsMethodTrackerHit(byte[] classBytes, String methodName) {
    final boolean[] found = {false};
    ClassReader cr = new ClassReader(classBytes);
    cr.accept(
        new org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9) {
          @Override
          public org.objectweb.asm.MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exs) {
            if (!name.equals(methodName)) return null;
            return new org.objectweb.asm.MethodVisitor(org.objectweb.asm.Opcodes.ASM9) {
              @Override
              public void visitMethodInsn(
                  int opcode, String owner, String mName, String mDesc, boolean itf) {
                if (opcode == Opcodes.INVOKESTATIC
                    && owner.equals("io/btrace/instr/MethodTracker")
                    && (mName.equals("hit") || mName.equals("hitAdaptive"))) {
                  found[0] = true;
                }
              }
            };
          }
        },
        0);
    return found[0];
  }
}
