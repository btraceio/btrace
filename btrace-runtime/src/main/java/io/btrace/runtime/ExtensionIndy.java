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
package io.btrace.runtime;

import io.btrace.core.BTraceRuntime;
import io.btrace.core.BTraceRuntimeAccess;
import io.btrace.core.SharedSettings;
import io.btrace.core.annotations.InjectionMode;
import io.btrace.core.extensions.Extension;
import io.btrace.core.extensions.ExtensionContext;
import io.btrace.core.extensions.PermissionSet;
import io.btrace.extension.ExtensionBridge;
import io.btrace.extension.RewrittenProbe;
import java.lang.invoke.CallSite;
import java.lang.invoke.ConstantCallSite;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Invokedynamic bootstrap methods for BTrace extension access. Provides classloader bridging
 * between BTrace scripts and extensions.
 */
public final class ExtensionIndy {
  private static final Logger logger = LoggerFactory.getLogger(ExtensionIndy.class);

  /**
   * Bridge to extension system. Set by ExtensionBridgeImpl during agent initialization. Must be
   * volatile for visibility across threads.
   */
  public static volatile ExtensionBridge bridge = null;

  static {
    logger.info("ExtensionIndy loaded");
  }

  /**
   * Bootstrap method for extension service field access. Called when a script accesses an @Injected
   * field for the first time.
   *
   * @param caller caller's lookup context
   * @param fieldName field name (for debugging)
   * @param type method type - should be {@code () -> ServiceInterface}
   * @param serviceClassName fully qualified service class name
   * @param serviceType legacy service type (ignored; retained for compatibility)
   * @param factoryMethod optional factory method name (empty string if none)
   * @return CallSite that returns the extension service instance
   */
  public static CallSite bootstrapFieldGet(
      MethodHandles.Lookup caller,
      String fieldName,
      MethodType type,
      String serviceClassName,
      String serviceType,
      String factoryMethod,
      Integer optionalFlag,
      String injectMode)
      throws Exception {
    MethodHandle mh;
    boolean isOptional = optionalFlag != 0;
    InjectionMode parsedMode = parseInjectionMode(injectMode);
    InjectionMode effectiveMode = resolveMode(parsedMode);
    logger.debug("linking: mode={}", effectiveMode);

    boolean linkLog = isLinkLogEnabled();
    try {
      Class<?> serviceClass =
          requireServiceClass(serviceClassName, isRewritten(caller.lookupClass()));
      Object instance =
          serviceInstanceFor(caller.lookupClass(), serviceClass, factoryMethod, serviceClassName);
      mh = MethodHandles.constant(type.returnType(), instance);
      if (linkLog)
        logger.info("Linked service '{}' to '{}'", serviceClassName, serviceClass.getName());

    } catch (Throwable t) {
      logger.debug("Bootstrap failed for '{}': {}", serviceClassName, t.toString());
      // Decide fallback behavior based on optional flag and injection mode.
      // In SHIM mode we allow shim fallback even for non-optional injections so scripts can run
      // with no-ops when implementations are blocked by permissions.
      boolean allowShim = (effectiveMode == InjectionMode.SHIM) || isOptional;
      if (allowShim) {
        // Fallback objects are intentionally not cached per probe: a pre-generated shim is a
        // stateless singleton and the proxy handlers keep no state, so call sites cannot observe
        // that they hold different instances.
        Object fallback = resolvePreGeneratedShim(type, caller, effectiveMode);
        if (fallback == null) {
          fallback = createFallbackInstance(effectiveMode, type, caller, t);
        }
        if (linkLog)
          logger.warn(
              "Service '{}' unavailable; using {} fallback",
              serviceClassName,
              (effectiveMode == InjectionMode.SHIM ? "SHIM" : "THROW"));
        mh = MethodHandles.constant(type.returnType(), fallback);
      } else {
        throw t instanceof Exception ? (Exception) t : new Exception(t);
      }
    }

    try {
      mh = mh.asType(type);
    } catch (java.lang.invoke.WrongMethodTypeException ignored) {
    }
    return new ConstantCallSite(mh);
  }

  /**
   * Bootstrap method for a direct call to a method of an extension service. The agent emits these
   * call sites when it rewrites a feature that used to live in the BTrace core and now lives in an
   * extension (perf counters, the {@code @Property} MBean), so that the probe calls the extension
   * without declaring an {@code @Injected} field.
   *
   * <p>The call site's arguments are the service method's arguments, optionally preceded by {@code
   * dropLeading} arguments that are discarded: a rewritten instance call on the old runtime object
   * keeps that object on the stack, and dropping it leaves the stack shape of the original call
   * intact. The service instance is shared with {@code @Injected} fields of the same probe.
   *
   * @param caller caller's lookup context
   * @param methodName the service method to call
   * @param type the call site type: {@code dropLeading} discarded parameters, then the service
   *     method's parameters, and its return type
   * @param serviceClassName fully qualified name of the service interface
   * @param dropLeading how many leading call site arguments to discard
   * @return CallSite bound to the service method of this probe's service instance
   */
  public static CallSite bootstrapServiceCall(
      MethodHandles.Lookup caller,
      String methodName,
      MethodType type,
      String serviceClassName,
      Integer dropLeading)
      throws Exception {
    int drop = dropLeading == null ? 0 : dropLeading;
    Class<?> serviceClass =
        requireServiceClass(serviceClassName, isRewritten(caller.lookupClass()));
    Class<?> iface = serviceInterfaceOf(serviceClass, serviceClassName);
    if (iface == null) {
      throw new ClassNotFoundException(
          "Extension service interface not found: " + serviceClassName);
    }
    Object instance = serviceInstanceFor(caller.lookupClass(), serviceClass, "", serviceClassName);
    MethodType target = type.dropParameterTypes(0, drop);
    MethodHandle mh =
        MethodHandles.publicLookup().findVirtual(iface, methodName, target).bindTo(instance);
    if (drop > 0) {
      mh = MethodHandles.dropArguments(mh, 0, type.parameterList().subList(0, drop));
    }
    if (securityManagerInstalled()) {
      mh = PrivilegedCalls.wrap(mh);
    }
    if (isLinkLogEnabled()) {
      logger.info("Linked call '{}.{}{}'", serviceClassName, methodName, target);
    }
    return new ConstantCallSite(mh.asType(type));
  }

  @SuppressWarnings("removal")
  private static boolean securityManagerInstalled() {
    try {
      return System.getSecurityManager() != null;
    } catch (Throwable t) { // swallow: a JDK without security managers has none installed
      return false;
    }
  }

  /** The service interface named {@code serviceClassName}, as seen by its implementation. */
  private static Class<?> serviceInterfaceOf(Class<?> serviceClass, String serviceClassName) {
    if (serviceClass.getName().equals(serviceClassName)) {
      return serviceClass;
    }
    try {
      return Class.forName(serviceClassName, false, serviceClass.getClassLoader());
    } catch (ClassNotFoundException | LinkageError e) {
      return null;
    }
  }

  /**
   * Checks ahead of linking whether an {@code @Injected} field would fail to link, so that a probe
   * with an unavailable required service can be refused at deploy time instead of throwing a {@link
   * BootstrapMethodError} at every call site. Applies the same rules as {@link #bootstrapFieldGet}:
   * optional fields and fields in SHIM mode (per field or through {@code
   * btrace.extension.shimMode}) fall back and are never reported.
   *
   * @param serviceClassName fully qualified service class name
   * @param optionalFlag non-zero if the field is optional
   * @param injectMode the field's injection mode name, may be empty
   * @return why the required service is unavailable, or {@code null} if it would link or fall back
   */
  public static String requiredServiceProblem(
      String serviceClassName, int optionalFlag, String injectMode) {
    return requiredServiceProblem(serviceClassName, optionalFlag, injectMode, false);
  }

  /**
   * Like {@link #requiredServiceProblem(String, int, String)}, for a probe that may be a rewritten
   * {@code BTraceUtils} probe ({@link RewrittenProbe}), which {@code compat=btrace2} treats
   * differently.
   */
  public static String requiredServiceProblem(
      String serviceClassName, int optionalFlag, String injectMode, boolean rewrittenProbe) {
    if (optionalFlag != 0 || resolveMode(parseInjectionMode(injectMode)) == InjectionMode.SHIM) {
      return null;
    }
    try {
      requireServiceClass(serviceClassName, rewrittenProbe);
      return null;
    } catch (Throwable t) {
      String msg = t.getMessage();
      return msg != null ? msg : t.toString();
    }
  }

  /**
   * Service instances created for {@code @Injected} fields, per probe class. {@code
   * bootstrapFieldGet} runs once per call site, so without this cache every handler reading the
   * same field would get its own instance. Keyed weakly on the caller (probe) {@code Class}: probe
   * classes live in per-probe loaders and may be redefined or renamed, so identity of the {@code
   * Class} - not its simple name - is what scopes an instance to one probe deployment. Guarded by
   * its own monitor.
   */
  private static final java.util.Map<Class<?>, java.util.Map<String, Object>> INSTANCES =
      new java.util.WeakHashMap<>();

  /**
   * Drops the cached service instances of a probe so that a redeployed probe gets fresh ones and
   * nothing is retained after unregistration. Called from the agent when a probe is unregistered.
   *
   * @param probeClassName the probe class name in either internal ({@code a/b/C}) or binary form
   */
  public static void invalidateProbe(String probeClassName) {
    if (probeClassName == null) return;
    String wanted = probeClassName.replace('/', '.');
    synchronized (INSTANCES) {
      INSTANCES.keySet().removeIf(c -> wanted.equals(c.getName()));
    }
  }

  private static Object serviceInstanceFor(
      Class<?> probe, Class<?> serviceClass, String factoryMethod, String serviceClassName)
      throws Exception {
    String key = serviceClassName + '#' + (factoryMethod == null ? "" : factoryMethod);
    synchronized (INSTANCES) {
      java.util.Map<String, Object> perProbe =
          INSTANCES.computeIfAbsent(probe, k -> new java.util.HashMap<>());
      Object instance = perProbe.get(key);
      if (instance == null) {
        instance = createServiceInstance(serviceClass, factoryMethod, serviceClassName);
        perProbe.put(key, instance);
      }
      return instance;
    }
  }

  private static Object resolvePreGeneratedShim(
      MethodType type, MethodHandles.Lookup caller, InjectionMode mode) {
    try {
      Class<?> iface = type.returnType();
      ClassLoader cl = iface.getClassLoader();
      ShimTarget target = ShimIndex.resolve(iface, cl);
      if (target == null) return null;
      String fqcn = (mode == InjectionMode.SHIM ? target.noopFqcn : target.throwFqcn);
      if (fqcn == null || fqcn.isEmpty()) return null;
      ClassLoader loader = (cl != null ? cl : ClassLoader.getSystemClassLoader());
      Class<?> shim = loader.loadClass(fqcn);
      java.lang.reflect.Field f = shim.getField("INSTANCE");
      Object inst = f.get(null);
      if (iface.isInstance(inst)) return inst;
    } catch (Throwable ignore) {
    }
    return null;
  }

  private static InjectionMode resolveMode(InjectionMode fieldMode) {
    if (fieldMode != null && fieldMode != InjectionMode.UNSPECIFIED) {
      return fieldMode;
    }
    String prop = System.getProperty("btrace.extension.shimMode", "throw");
    if ("shim".equalsIgnoreCase(prop)) return InjectionMode.SHIM;
    return InjectionMode.THROW;
  }

  private static InjectionMode parseInjectionMode(String injectMode) {
    if (injectMode == null || injectMode.isEmpty()) return InjectionMode.UNSPECIFIED;
    if ("THROW".equalsIgnoreCase(injectMode)) return InjectionMode.THROW;
    if ("SHIM".equalsIgnoreCase(injectMode)) return InjectionMode.SHIM;
    return InjectionMode.UNSPECIFIED;
  }

  private static boolean isLinkLogEnabled() {
    return SharedSettings.GLOBAL.isDebug() || Boolean.getBoolean("btrace.extension.linkLog");
  }

  /** Whether the probe class is one whose {@code BTraceUtils} calls the agent rewrote. */
  static boolean isRewritten(Class<?> probe) {
    return probe != null && probe.isAnnotationPresent(RewrittenProbe.class);
  }

  private static Class<?> requireServiceClass(String serviceClassName, boolean rewrittenProbe)
      throws Exception {
    if (bridge == null) {
      throw new IllegalStateException("ExtensionIndy.bridge not initialized");
    }
    Class<?> serviceClass = bridge.getExtensionClass(serviceClassName, rewrittenProbe);
    if (serviceClass == null) {
      throw new ClassNotFoundException("Extension service not found: " + serviceClassName);
    }
    if (serviceClass.isInterface()) {
      throw new IllegalStateException(
          "No implementation available for service (interface returned): " + serviceClassName);
    }
    logger.debug("Resolved service '{}' to '{}'", serviceClassName, serviceClass.getName());
    return serviceClass;
  }

  private static MethodHandle findInstantiationHandle(Class<?> serviceClass, String factoryMethod)
      throws Exception {
    MethodHandles.Lookup lookup = MethodHandles.publicLookup();
    boolean useFactory = factoryMethod != null && !factoryMethod.isEmpty();
    try {
      if (useFactory) {
        return lookup.findStatic(serviceClass, factoryMethod, MethodType.methodType(serviceClass));
      }
      return lookup.findConstructor(serviceClass, MethodType.methodType(void.class));
    } catch (Throwable t) {
      logger.debug(
          "Instantiation handle resolution failed for '{}': {}",
          serviceClass.getName(),
          t.toString());
      throw new IllegalStateException(
          "Unable to create service instance for " + serviceClass.getName(), t);
    }
  }

  private static Object createServiceInstance(
      Class<?> serviceClass, String factoryMethod, String serviceClassName) throws Exception {
    ModuleExports.apply(
        serviceInterfaceOf(serviceClass, serviceClassName),
        serviceClass,
        BTraceRuntime.instrumentation);
    MethodHandle mh = findInstantiationHandle(serviceClass, factoryMethod);
    Object instance;
    try {
      instance = mh.invokeWithArguments();
    } catch (Throwable t) {
      throw new IllegalStateException("Unable to instantiate service " + serviceClassName, t);
    }
    if (instance instanceof Extension) {
      Extension ext = (Extension) instance;
      // the extension sees its own declared permissions, which the policy allowed
      ExtensionContext ctx =
          BTraceRuntimeAccess.currentContext(
              bridge != null
                  ? bridge.getExtensionPermissions(serviceClassName)
                  : PermissionSet.empty());
      if (ctx == null) {
        throw new IllegalStateException("Extension context not available for " + serviceClassName);
      }
      ext.initialize(ctx);
      tryRegisterExtension(ctx, ext);
    }
    return instance;
  }

  private static void tryRegisterExtension(ExtensionContext ctx, Extension ext) {
    try {
      Method m = ctx.getClass().getDeclaredMethod("registerExtension", Extension.class);
      m.setAccessible(true);
      m.invoke(ctx, ext);
    } catch (Throwable ignore) {
      // best effort; closing will be skipped if registration fails
    }
  }

  private static Object createFallbackInstance(
      InjectionMode mode, MethodType type, MethodHandles.Lookup caller, Throwable cause)
      throws Exception {
    Class<?> iface = type.returnType();
    if (!iface.isInterface()) {
      return null;
    }
    ClassLoader loader = iface.getClassLoader();
    if (loader == null) {
      loader = ClassLoader.getSystemClassLoader();
    }
    InvocationHandler handler;
    if (mode == InjectionMode.SHIM) {
      handler = new NoOpHandler();
    } else {
      handler = new ThrowingHandler(iface.getName(), cause);
    }
    Object proxy = Proxy.newProxyInstance(loader, new Class<?>[] {iface}, handler);
    return proxy;
  }

  private static final class NoOpHandler implements InvocationHandler {
    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
      String name = method.getName();
      int paramCount = method.getParameterCount();
      if (name.equals("toString") && paramCount == 0)
        return "NoOp" + proxy.getClass().getInterfaces()[0].getSimpleName();
      if (name.equals("hashCode") && paramCount == 0) return System.identityHashCode(proxy);
      if (name.equals("equals") && paramCount == 1) return proxy == args[0];
      Class<?> rt = method.getReturnType();
      if (rt == void.class) return null;
      if (rt.isPrimitive()) {
        if (rt == boolean.class) return false;
        if (rt == byte.class) return (byte) 0;
        if (rt == short.class) return (short) 0;
        if (rt == char.class) return (char) 0;
        if (rt == int.class) return 0;
        if (rt == long.class) return 0L;
        if (rt == float.class) return 0f;
        if (rt == double.class) return 0d;
      }
      return null;
    }
  }

  private static final class ThrowingHandler implements InvocationHandler {
    private final String iface;
    private final Throwable cause;

    ThrowingHandler(String iface, Throwable cause) {
      this.iface = iface;
      this.cause = cause;
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
      String name = method.getName();
      int paramCount = method.getParameterCount();
      if (name.equals("toString") && paramCount == 0)
        return "Throwing" + proxy.getClass().getInterfaces()[0].getSimpleName();
      if (name.equals("hashCode") && paramCount == 0) return System.identityHashCode(proxy);
      if (name.equals("equals") && paramCount == 1) return proxy == args[0];
      IllegalStateException ex =
          new IllegalStateException("BTrace optional service unavailable: " + iface, cause);
      throw ex;
    }
  }

  private ExtensionIndy() {
    // Utility class, no instances
  }

  private static final class ShimTarget {
    final String noopFqcn;
    final String throwFqcn;

    ShimTarget(String noopFqcn, String throwFqcn) {
      this.noopFqcn = noopFqcn;
      this.throwFqcn = throwFqcn;
    }
  }

  private static final class ShimIndex {
    private static volatile java.util.Map<String, ShimTarget> cache;

    static ShimTarget resolve(Class<?> iface, ClassLoader cl) {
      String key = iface.getName();
      java.util.Map<String, ShimTarget> map = cache;
      if (map == null) {
        synchronized (ShimIndex.class) {
          if (cache == null) {
            cache = load(cl);
          }
          map = cache;
        }
      }
      return map.get(key);
    }

    private static java.util.Map<String, ShimTarget> load(ClassLoader cl) {
      java.util.Map<String, ShimTarget> map = new java.util.HashMap<>();
      ClassLoader loader = ExtensionIndy.class.getClassLoader();
      if (loader == null) loader = ClassLoader.getSystemClassLoader();
      java.io.InputStream is = loader.getResourceAsStream("META-INF/btrace/shims.index");
      if (is == null) return map;
      try (java.io.BufferedReader br =
          new java.io.BufferedReader(
              new java.io.InputStreamReader(is, java.nio.charset.StandardCharsets.UTF_8))) {
        String line;
        while ((line = br.readLine()) != null) {
          line = line.trim();
          if (line.isEmpty() || line.startsWith("#")) continue;
          int eq = line.indexOf('=');
          if (eq <= 0) continue;
          String k = line.substring(0, eq).trim();
          String rest = line.substring(eq + 1).trim();
          String noop = rest;
          String thrw = null;
          int comma = rest.indexOf(',');
          if (comma > 0) {
            noop = rest.substring(0, comma).trim();
            thrw = rest.substring(comma + 1).trim();
          }
          map.put(k, new ShimTarget(noop, thrw));
        }
      } catch (Throwable ignore) {
        // ignore; will fallback to dynamic proxy
      }
      return map;
    }
  }
}
