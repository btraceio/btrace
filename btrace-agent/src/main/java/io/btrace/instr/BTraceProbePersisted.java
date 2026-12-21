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

import static org.objectweb.asm.Opcodes.ACC_PRIVATE;
import static org.objectweb.asm.Opcodes.ACC_STATIC;
import static org.objectweb.asm.Opcodes.ASM9;

import io.btrace.core.ArgsMap;
import io.btrace.core.BTraceRuntime;
import io.btrace.core.DebugSupport;
import io.btrace.core.VerifierException;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Sampled;
import io.btrace.core.annotations.Where;
import io.btrace.core.comm.RetransformClassNotification;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BTraceProbePersisted implements BTraceProbe {
  private static final Logger log = LoggerFactory.getLogger(BTraceProbePersisted.class);
  private static final String FIELD_DESC = "Ljava/lang/reflect/Field;";
  // what the reflection extension makes of Field (see BTraceUtilsCalls)
  private static final String FIELD_REF_DESC = "Lio/btrace/reflection/FieldRef;";

  static final int MAGIC = 0xbacecaca;

  private static final int VERSION = 3;

  final BTraceProbeSupport delegate;
  private final BTraceProbeFactory factory;
  private final DebugSupport debug;
  private volatile VerifierException verificationFailure;
  private final Map<String, Set<String>> calleeMap = new HashMap<>();
  private volatile BTraceRuntime.Impl rt = null;
  private BTraceTransformer transformer;
  private byte[] fullData = null;
  private byte[] dataHolder = null;
  private volatile boolean preverified;

  BTraceProbePersisted(BTraceProbeFactory f) {
    this(f, null);
  }

  private BTraceProbePersisted(BTraceProbeFactory f, BTraceProbeSupport delegate) {
    this.debug = new DebugSupport(f.getSettings());
    this.delegate = delegate != null ? delegate : new BTraceProbeSupport();
    factory = f;
    preverified = false;
  }

  private BTraceProbePersisted(BTraceProbeNode bpn) {
    this(bpn.factory, bpn.delegate);
    fullData = bpn.getFullBytecode();
    dataHolder = bpn.getDataHolderBytecode();
    loadCalleeMap(bpn, calleeMap);
    preverified = true;
  }

  public static BTraceProbePersisted from(BTraceProbe bp) {
    return bp instanceof BTraceProbePersisted
        ? (BTraceProbePersisted) bp
        : new BTraceProbePersisted((BTraceProbeNode) bp);
  }

  private static void loadCalleeMap(BTraceProbeNode bpn, Map<String, Set<String>> cMap) {
    Set<Handler> roots = new HashSet<>();
    for (OnMethod om : bpn.onmethods()) {
      roots.add(new Handler(om.getTargetName(), om.getTargetDescriptor()));
    }
    for (Handler h : roots) {
      String rootKey = CallGraph.methodId(h.name, h.desc);
      Set<String> cs = cMap.computeIfAbsent(rootKey, k -> new HashSet<>());
      for (BTraceMethodNode bmn : bpn.callees(h.name, h.desc)) {
        cs.add(CallGraph.methodId(bmn.name, bmn.desc));
      }
    }
  }

  private static String getClazz(OnMethod om) {
    String clzName = om.getClazz();

    if (om.isSubtypeMatcher()) {
      return "+" + om.getClazz();
    } else {
      if (om.isClassRegexMatcher()) {
        clzName = "/" + clzName + "/";
      }
      if (om.isClassAnnotationMatcher()) {
        clzName = "@" + clzName;
      }
    }

    return clzName;
  }

  private static String getMethod(OnMethod om) {
    String mName = om.getMethod();

    if (om.isMethodRegexMatcher()) {
      mName = "/" + mName + "/";
    }

    if (om.isMethodAnnotationMatcher()) {
      mName = "@" + mName;
    }

    return mName;
  }

  public void read(DataInputStream dis) throws IOException {
    int version = dis.readInt();
    switch (version) {
      case 1:
        {
          read_1(dis);
          break;
        }
      case 2:
        {
          read_2(dis);
          break;
        }
      case 3:
        {
          read_3(dis);
          break;
        }
      default:
        {
          throw new IOException("Unsupported version for persisted probe: " + version);
        }
    }
  }

  /**
   * Read in the structure for version 1
   *
   * @param dis data input stream
   * @throws IOException
   */
  private void read_1(DataInputStream dis) throws IOException {
    delegate.setClassName(ProbePackageMigrator.migrateClassName(dis.readUTF()));
    readServices(dis);
    readOnMethods(dis);
    readOnProbes(dis);
    readCallees(dis);
    readDataHolderClass(dis);
    readFullData(dis);
    upgradeBytecode();
    restoreHandlersInDataHolder();
  }

  /**
   * Read in the structure for version 2
   *
   * @param dis data input stream
   * @throws IOException
   */
  private void read_2(DataInputStream dis) throws IOException {
    delegate.setClassName(ProbePackageMigrator.migrateClassName(dis.readUTF()));
    readServices(dis);
    readOnMethods(dis);
    readOnProbes(dis);
    readCallees(dis);
    readDataHolderClass(dis);
    readFullData(dis);
    restoreHandlersInDataHolder();
  }

  /**
   * Read in the structure for version 3
   *
   * @param dis data input stream
   * @throws IOException
   */
  private void read_3(DataInputStream dis) throws IOException {
    delegate.setClassName(ProbePackageMigrator.migrateClassName(dis.readUTF()));
    readServices(dis);
    readOnMethods(dis);
    readOnProbes(dis);
    readCallees(dis);
    skipPermissions(dis);
    readDataHolderClass(dis);
    readFullData(dis);
  }

  public void write(DataOutputStream dos) {
    try {
      dos.writeInt(MAGIC);
      dos.writeInt(VERSION);
      dos.writeUTF(getClassName(true));
      writeServices(dos);
      writeOnMethods(dos);
      writeOnProbes(dos);
      writeCallees(dos);
      writePermissions(dos);
      writeDataHolderClass(dos);
      writeFullData(dos);
    } catch (IOException e) {
      log.debug("Failed to write probe {}", getClassName(), e);
    }
  }

  private void readServices(DataInputStream dis) throws IOException {
    int num = dis.readInt();
    for (int i = 0; i < num; i++) {
      delegate.addServiceField(dis.readUTF(), dis.readUTF());
    }
  }

  private void readOnMethods(DataInputStream dis) throws IOException {
    int num = dis.readInt();
    for (int i = 0; i < num; i++) {
      OnMethod om = new OnMethod();
      om.setClazz(dis.readUTF());
      om.setMethod(dis.readUTF());
      om.setExactTypeMatch(dis.readBoolean());
      om.setTargetDescriptor(dis.readUTF());
      om.setTargetName(dis.readUTF());
      om.setType(dis.readUTF());
      om.setClassNameParameter(dis.readInt());
      om.setDurationParameter(dis.readInt());
      om.setMethodParameter(dis.readInt());
      om.setReturnParameter(dis.readInt());
      om.setSelfParameter(dis.readInt());
      om.setTargetInstanceParameter(dis.readInt());
      om.setTargetMethodOrFieldParameter(dis.readInt());
      om.setMethodFqn(dis.readBoolean());
      om.setTargetMethodOrFieldFqn(dis.readBoolean());
      om.setSamplerKind(Sampled.Sampler.valueOf(dis.readUTF()));
      om.setSamplerMean(dis.readInt());
      om.setLevel(dis.readBoolean() ? Level.fromString(dis.readUTF()) : null);
      Location loc = new Location();
      loc.setValue(Kind.valueOf(dis.readUTF()));
      loc.setWhere(Where.valueOf(dis.readUTF()));
      loc.setClazz(dis.readBoolean() ? dis.readUTF() : null);
      loc.setField(dis.readBoolean() ? dis.readUTF() : null);
      loc.setMethod(dis.readBoolean() ? dis.readUTF() : null);
      loc.setType(dis.readBoolean() ? dis.readUTF() : null);
      loc.setLine(dis.readInt());
      om.setLocation(loc);
      delegate.addOnMethod(om);
    }
  }

  /**
   * Every pack version has a slot for {@code @OnProbe} handlers. {@code @OnProbe} was removed in
   * 3.1.0, so a pack that still carries any is refused instead of loading without them.
   */
  private void readOnProbes(DataInputStream dis) throws IOException {
    int num = dis.readInt();
    if (num != 0) {
      throw new IOException(
          "BTrace pack contains " + num + " @OnProbe handler(s); @OnProbe is no longer supported");
    }
  }

  private void readFullData(DataInputStream dis) throws IOException {
    int fullDataLen = dis.readInt();
    fullData = new byte[fullDataLen];
    dis.readFully(fullData);
    // 2.x packs reference org/openjdk/btrace; remap before the verifier sees the bytecode
    fullData = ProbePackageMigrator.migrate(fullData);
    // perf counters and @Property moved to extensions, DTrace was removed
    rewriteLegacyUsage();
    if (fullData.length > 0 && isClassRenamed()) {
      fullData = ProbeRenameVisitor.rename(getClassName(), fullData);
    }
    if (dataHolder.length > 0 && isClassRenamed()) {
      dataHolder = ProbeRenameVisitor.rename(getClassName(), dataHolder);
    }
  }

  /** Read before the full class, which decides how the data holder class is rewritten. */
  private void readDataHolderClass(DataInputStream dis) throws IOException {
    int holderLen = dis.readInt();
    dataHolder = new byte[holderLen];
    dis.readFully(dataHolder);
    dataHolder = ProbePackageMigrator.migrate(dataHolder);
  }

  /**
   * Rewrites the legacy usages of both classes of the probe. The full class decides whether {@code
   * Field} becomes {@code FieldRef}, so that the data holder class, which may hold the fields but
   * not the calls, agrees with it.
   */
  private void rewriteLegacyUsage() {
    boolean remapField = LegacyExtensionUsageRewriter.remapsFieldType(fullData);
    fullData = LegacyExtensionUsageRewriter.rewrite(fullData, true, remapField);
    // the full class reports what is dropped
    dataHolder = LegacyExtensionUsageRewriter.rewrite(dataHolder, false, remapField);
  }

  private void readCallees(DataInputStream dis) throws IOException {
    int cnt = dis.readInt();
    for (int i = 0; i < cnt; i++) {
      String from = dis.readUTF();
      Set<String> calleeSet = calleeMap.computeIfAbsent(from, k -> new HashSet<>());
      int callees = dis.readInt();
      for (int j = 0; j < callees; j++) {
        String to = dis.readUTF();
        calleeSet.add(to);
      }
    }
  }

  /**
   * Skips the permission block. Packs from 3.0 builds may list permission names; nothing enforces
   * them, because only the extension policy decides what a probe can link.
   */
  private static void skipPermissions(DataInputStream dis) throws IOException {
    int cnt = dis.readInt();
    for (int i = 0; i < cnt; i++) {
      dis.readUTF();
    }
  }

  private void writeServices(DataOutputStream dos) throws IOException {
    Map<String, String> svcFields = delegate.serviceFields();
    dos.writeInt(svcFields.size());
    for (Map.Entry<String, String> e : svcFields.entrySet()) {
      dos.writeUTF(e.getKey());
      dos.writeUTF(e.getValue());
    }
  }

  private void writeOnMethods(DataOutputStream dos) throws IOException {
    Collection<OnMethod> onMethods = delegate.getOnMethods();
    int cnt = onMethods.size();
    dos.writeInt(cnt);
    for (OnMethod om : onMethods) {
      dos.writeUTF(getClazz(om));
      dos.writeUTF(getMethod(om));
      dos.writeBoolean(om.isExactTypeMatch());
      dos.writeUTF(om.getTargetDescriptor());
      dos.writeUTF(om.getTargetName());
      dos.writeUTF(om.getType());
      dos.writeInt(om.getClassNameParameter());
      dos.writeInt(om.getDurationParameter());
      dos.writeInt(om.getMethodParameter());
      dos.writeInt(om.getReturnParameter());
      dos.writeInt(om.getSelfParameter());
      dos.writeInt(om.getTargetInstanceParameter());
      dos.writeInt(om.getTargetMethodOrFieldParameter());
      dos.writeBoolean(om.isMethodFqn());
      dos.writeBoolean(om.isTargetMethodOrFieldFqn());
      dos.writeUTF(om.getSamplerKind().name());
      dos.writeInt(om.getSamplerMean());
      dos.writeBoolean(om.getLevel() != null);
      if (om.getLevel() != null) {
        dos.writeUTF(om.getLevel().getValue().toString());
      }
      Location loc = om.getLocation();
      dos.writeUTF(loc.getValue().name());
      dos.writeUTF(loc.getWhere().name());
      dos.writeBoolean(loc.getClazz() != null);
      if (loc.getClazz() != null) {
        dos.writeUTF(loc.getClazz());
      }
      dos.writeBoolean(loc.getField() != null);
      if (loc.getField() != null) {
        dos.writeUTF(loc.getField());
      }
      dos.writeBoolean(loc.getMethod() != null);
      if (loc.getMethod() != null) {
        dos.writeUTF(loc.getMethod());
      }
      dos.writeBoolean(loc.getType() != null);
      if (loc.getType() != null) {
        dos.writeUTF(loc.getType());
      }
      dos.writeInt(loc.getLine());
    }
  }

  private void writeOnProbes(DataOutputStream dos) throws IOException {
    // the slot stays in the format; it is always empty now
    dos.writeInt(0);
  }

  private void writeFullData(DataOutputStream dos) throws IOException {
    dos.writeInt(fullData.length);
    dos.write(fullData);
  }

  private void writeDataHolderClass(DataOutputStream dos) throws IOException {
    dos.writeInt(dataHolder.length);
    dos.write(dataHolder);
  }

  private void writeCallees(DataOutputStream dos) throws IOException {
    int cnt = 0;
    for (Set<String> callees : calleeMap.values()) {
      if (!callees.isEmpty()) {
        cnt++;
      }
    }
    dos.writeInt(cnt);
    for (Map.Entry<String, Set<String>> e : calleeMap.entrySet()) {
      if (!e.getValue().isEmpty()) {
        dos.writeUTF(e.getKey());
        dos.writeInt(e.getValue().size());
        for (String c : e.getValue()) {
          dos.writeUTF(c);
        }
      }
    }
  }

  /** Writes an empty permission block, kept so the pack format stays the same. */
  private static void writePermissions(DataOutputStream dos) throws IOException {
    dos.writeInt(0);
  }

  @Override
  public Collection<OnMethod> getApplicableHandlers(BTraceClassReader cr) {
    return delegate.getApplicableHandlers(cr);
  }

  @Override
  public Collection<OnMethod> getApplicableHandlers(ClassMeta meta) {
    return delegate.getApplicableHandlers(meta);
  }

  @Override
  public byte[] getFullBytecode() {
    return fullData;
  }

  @Override
  public byte[] getDataHolderBytecode() {
    return dataHolder;
  }

  @Override
  public String getClassName() {
    return delegate.getClassName(false);
  }

  @Override
  public String getClassName(boolean internal) {
    return delegate.getClassName(internal);
  }

  @Override
  public String getDeclaredClassName() {
    return delegate.getOrigName().replace('/', '.');
  }

  @Override
  public boolean isClassRenamed() {
    return delegate.isClassRenamed();
  }

  @Override
  public boolean isTransforming() {
    return delegate.isTransforming();
  }

  @Override
  public boolean isVerified() {
    if (factory.getSettings().isTrusted()) {
      return true;
    }
    if (preverified) {
      return true;
    }
    synchronized (this) {
      if (preverified) {
        return true;
      }
      if (verificationFailure != null) {
        return false;
      }
      try {
        verifyBytecode();
        preverified = true;
        return true;
      } catch (VerifierException e) {
        verificationFailure = e;
        if (Boolean.getBoolean("btrace.verifier.dump")) {
          System.err.println("[BTRACE VERIFY] " + e.getMessage());
        }
        log.debug("Class '{}' verification failed", getClassName(), e);
        return false;
      }
    }
  }

  @Override
  public void notifyTransform(String className) {
    if (rt != null && factory.getSettings().isTrackRetransforms()) {
      rt.sendCommand(new RetransformClassNotification(className.replace('/', '.')));
    }
  }

  @Override
  public Iterable<OnMethod> onmethods() {
    return delegate.onmethods();
  }

  public Collection<OnMethod> getOnMethods() {
    return delegate.getOnMethods();
  }

  @Override
  public Class<?> register(BTraceRuntime.Impl rt, BTraceTransformer t) {
    byte[] code = dataHolder;
    if (debug.isDumpClasses()) {
      debug.dumpClass(delegate.getClassName(true) + "_bcp", code);
    }
    Class<?> clz = delegate.defineClass(rt, code);
    HandlerRepositoryImpl.registerProbe(this);
    // Before registering: a class loading right after may need the runtime to report to the client
    this.rt = rt;
    t.register(this);
    transformer = t;
    return clz;
  }

  @Override
  public Class<?> getProbeClass() {
    return delegate.getProbeClass();
  }

  @Override
  public java.lang.invoke.MethodHandle getCachedHandler(
      String handlerName, java.lang.invoke.MethodType type) {
    return delegate.getCachedHandler(handlerName, type);
  }

  @Override
  public void cacheHandler(
      String handlerName, java.lang.invoke.MethodType type, java.lang.invoke.MethodHandle mh) {
    delegate.cacheHandler(handlerName, type, mh);
  }

  @Override
  public void unregister() {
    HandlerRepositoryImpl.unregisterProbe(this);
    if (transformer != null && isTransforming()) {
      if (log.isDebugEnabled()) {
        log.debug("onExit: removing transformer for {}", getClassName());
      }
      transformer.unregister(this);
    }
    delegate.clearProbeClass();
    rt = null;
  }

  @Override
  public boolean willInstrument(Class<?> clz) {
    return delegate.willInstrument(clz);
  }

  @Override
  public void checkVerified() {
    if (!isVerified()) {
      throw verificationFailure;
    }
  }

  @Override
  public void copyHandlers(ClassVisitor copyingVisitor) {
    ClassReader cr = new ClassReader(fullData);
    Set<String> copiedMethods = new HashSet<>();
    for (OnMethod om : onmethods()) {
      if (om.isCalled()) {
        String mid = CallGraph.methodId(om.getTargetName(), om.getTargetDescriptor());
        copiedMethods.add(mid);
        Set<String> callees = calleeMap.get(mid);
        if (callees != null) {
          copiedMethods.addAll(calleeMap.get(mid));
        }
      }
    }
    cr.accept(
        new ClassVisitor(ASM9) {
          @Override
          public void visit(
              int version,
              int access,
              String name,
              String signature,
              String superName,
              String[] interfaces) {
            copyingVisitor.visit(version, access, name, signature, superName, interfaces);
          }

          @Override
          public MethodVisitor visitMethod(
              int access, String name, String desc, String signature, String[] exceptions) {
            String mid = CallGraph.methodId(name, desc);
            if (copiedMethods.contains(mid)) {
              return copyingVisitor.visitMethod(
                  ACC_PRIVATE | ACC_STATIC,
                  getActionPrefix() + name,
                  desc.replace(Constants.ANYTYPE_DESC, Constants.OBJECT_DESC),
                  signature != null
                      ? signature.replace(Constants.ANYTYPE_DESC, Constants.OBJECT_DESC)
                      : null,
                  exceptions);
            }
            return super.visitMethod(access, name, desc, signature, exceptions);
          }
        },
        0);
  }

  @Override
  public void applyArgs(ArgsMap argsMap) {
    delegate.applyArgs(argsMap);
  }

  @Override
  public BTraceRuntime.Impl getRuntime() {
    return rt;
  }

  @Override
  public String getActionPrefix() {
    return delegate.getActionPrefix();
  }

  /**
   * Packs written before the handlers were dispatched via invokedynamic (BTrace 2.x) keep the
   * handler methods out of the data holder class because they were copied straight into the
   * instrumented classes. The current runtime resolves the handlers in the probe class defined from
   * the data holder, so add the handler methods and everything they call to it.
   */
  private void restoreHandlersInDataHolder() {
    if (fullData == null || fullData.length == 0) {
      return;
    }
    Set<String> keep = new HashSet<>();
    Set<String> roots = new HashSet<>();
    for (OnMethod om : delegate.getOnMethods()) {
      roots.add(CallGraph.methodId(om.getTargetName(), om.getTargetDescriptor()));
    }
    keep.addAll(roots);
    for (String root : roots) {
      Set<String> callees = calleeMap.get(root);
      if (callees != null) {
        keep.addAll(callees);
      }
    }
    if (dataHolder != null && dataHolder.length > 0) {
      new ClassReader(dataHolder)
          .accept(
              new ClassVisitor(ASM9) {
                @Override
                public MethodVisitor visitMethod(
                    int access, String name, String desc, String sig, String[] exceptions) {
                  keep.add(CallGraph.methodId(name, desc));
                  return null;
                }
              },
              ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }
    ClassReader cr = new ClassReader(fullData);
    org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(0);
    cr.accept(
        new ClassVisitor(ASM9, cw) {
          @Override
          public MethodVisitor visitMethod(
              int access, String name, String desc, String sig, String[] exceptions) {
            String id = CallGraph.methodId(name, desc);
            if (name.startsWith("<")) {
              return super.visitMethod(access, name, desc, sig, exceptions);
            }
            if (inCallGraph(keep, name, desc)) {
              // handlers are invoked with Object in place of AnyType
              boolean handler = roots.contains(id);
              return super.visitMethod(
                  access,
                  name,
                  handler ? desc.replace(Constants.ANYTYPE_DESC, Constants.OBJECT_DESC) : desc,
                  handler && sig != null
                      ? sig.replace(Constants.ANYTYPE_DESC, Constants.OBJECT_DESC)
                      : sig,
                  exceptions);
            }
            return null;
          }
        },
        0);
    dataHolder = cw.toByteArray();
  }

  /**
   * Whether a method of the rewritten full class is among the method ids of a pack's call graph.
   * The call graph was written before {@code Field} became {@code FieldRef} in the descriptors.
   */
  static boolean inCallGraph(Set<String> ids, String name, String desc) {
    return ids.contains(CallGraph.methodId(name, desc))
        || ids.contains(CallGraph.methodId(name, desc.replace(FIELD_REF_DESC, FIELD_DESC)));
  }

  private void upgradeBytecode() throws IOException {
    try {
      upgradeBytecode0();
    } catch (VerifierException e) {
      // a removed API (see LegacyExtensionUsageRewriter); refused like an @OnProbe pack
      throw new IOException(e.getMessage(), e);
    }
  }

  private void upgradeBytecode0() {
    // Upgrade com/sun/btrace → org/openjdk/btrace first, then migrate org/openjdk/btrace →
    // io/btrace so that probes compiled against either legacy namespace are fully remapped.
    fullData =
        ProbePackageMigrator.migrate(ProbeUpgradeVisitor_1_2.upgrade(new ClassReader(fullData)));
    dataHolder =
        ProbePackageMigrator.migrate(
            ProbeUpgradeVisitor_1_2.upgrade(new ClassReader(dataHolder)));
    rewriteLegacyUsage();
  }

  private void verifyBytecode() throws VerifierException {
    PersistedProbeVerifier.verify(fullData, delegate::isServiceType);
  }

  private static final class Handler {
    private final String name;
    private final String desc;

    public Handler(String name, String desc) {
      this.name = name;
      this.desc = desc;
    }

    @Override
    public int hashCode() {
      int hash = 7;
      hash = 29 * hash + Objects.hashCode(name);
      hash = 29 * hash + Objects.hashCode(desc);
      return hash;
    }

    @Override
    public boolean equals(Object obj) {
      if (this == obj) {
        return true;
      }
      if (obj == null) {
        return false;
      }
      if (getClass() != obj.getClass()) {
        return false;
      }
      Handler other = (Handler) obj;
      if (!Objects.equals(name, other.name)) {
        return false;
      }
      return Objects.equals(desc, other.desc);
    }
  }
}
