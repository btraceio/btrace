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
package io.btrace.extension.impl;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.PermissionSet;
import io.btrace.extension.ExtensionBridge;
import io.btrace.extension.ExtensionDescriptorDTO;
import io.btrace.extension.ExtensionLoader;
import io.btrace.extension.ExtensionRegistry;
import io.btrace.extension.ImplementationPermissions;
import io.btrace.extension.PermissionPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Implementation of ExtensionBridge for agent-side extension access. Provides class loading for
 * extension services accessed via invokedynamic.
 */
public final class ExtensionBridgeImpl implements ExtensionBridge {
  private static final Logger log = LoggerFactory.getLogger(ExtensionBridgeImpl.class);

  private final ExtensionLoader loader;

  public ExtensionBridgeImpl(ExtensionLoader loader) {
    this.loader = loader;
  }

  /** Initialize the invokedynamic bridge with a live ExtensionLoader. */
  public static void initialize(ExtensionLoader loader) {
    try {
      Class<?> indyClz = Class.forName("io.btrace.runtime.ExtensionIndy", false, null);
      ExtensionBridge bridge = new ExtensionBridgeImpl(loader);
      indyClz.getField("bridge").set(null, bridge);
      log.debug("ExtensionIndy.bridge initialized");
    } catch (ClassNotFoundException e) {
      log.debug("ExtensionIndy not available (expected for older Java versions)");
    } catch (Throwable t) {
      log.warn("Unable to initialize ExtensionIndy.bridge", t);
    }
  }

  @Override
  public Class<?> getExtensionClass(String serviceClassName) throws Exception {
    return getExtensionClass(serviceClassName, false);
  }

  @Override
  public Class<?> getExtensionClass(String serviceClassName, boolean rewrittenProbe)
      throws Exception {
    // 1) Locate the providing extension
    ExtensionDescriptorDTO ext = loader.findExtensionForService(serviceClassName);
    if (ext == null) {
      log.error("No extension found providing service: {}", serviceClassName);
      ExtensionRegistry.registerFailedExtension(serviceClassName, "No providing extension found");
      return null;
    }
    if (log.isDebugEnabled()) {
      log.debug(
          "ExtensionBridge: service {} provided by extension {} at {} (loaded={})",
          serviceClassName,
          ext.getId(),
          ext.getJarPath(),
          ext.isLoaded());
    }

    // 2) Enforce the extension policy, the only permission gate, against what the extension
    // declares and what its code is found to need
    String blocked = linkBlockReason(loader, ext, rewrittenProbe);
    if (blocked != null) {
      return fallbackInterface(ext, serviceClassName, blocked);
    }

    // 3) Load extension if needed
    if (!ext.isLoaded()) {
      if (!loader.load(ext)) {
        log.error("Failed to load extension {} for service {}", ext.getId(), serviceClassName);
        ExtensionRegistry.registerFailedExtension(ext.getId(), "Failed to load extension");
        return null;
      }
    }

    // 4) Resolve implementation class from extension classloader
    ClassLoader extCl = ext.getClassLoader();
    if (extCl == null) {
      log.error("Extension {} has no classloader", ext.getId());
      return null;
    }
    Class<?> serviceInterface = extCl.loadClass(serviceClassName);
    Class<?> impl = findImplementationClass(serviceInterface, extCl);
    if (impl != null) return impl;

    // 5) Try context classloader as a relaxed fallback (useful in tests)
    try {
      ClassLoader tccl = Thread.currentThread().getContextClassLoader();
      if (tccl != null && tccl != extCl) {
        Class<?> altIface = tccl.loadClass(serviceInterface.getName());
        Class<?> altImpl = findImplementationClass(altIface, tccl);
        if (altImpl != null) return altImpl;
      }
    } catch (Throwable ignore) {
      // ignore and fall back to interface
    }

    // 6) Fallback to service interface (runtime will shim as needed)
    if (log.isDebugEnabled()) {
      log.debug(
          "ExtensionBridge: falling back to interface {} for service {}",
          serviceInterface.getName(),
          serviceClassName);
    }
    return serviceInterface;
  }

  /**
   * Decides whether the permission policy lets an extension's implementation be linked.
   *
   * <p>The manifest declaration is the packager's word, so before an extension links on it the
   * implementation bytecode is read (once per extension, see {@link
   * ExtensionLoader#implementationPermissions}) and the extension is held to what its code needs:
   * the policy is applied again to the declared permissions together with those the code uses, so
   * {@code deny=} and {@code grant=} cover undeclared permissions too. An extension whose code
   * cannot be read needs {@code allowExtensions} or {@code allowPrivileged}, since no {@code
   * grant=} can be known to cover it. A refusal is recorded in {@link ExtensionRegistry}, and so is
   * a warning for a mismatched extension the policy allows anyway; both reach the client.
   *
   * @return why the implementation must not be linked, or {@code null} if it may be
   */
  public static String linkBlockReason(ExtensionLoader loader, ExtensionDescriptorDTO ext) {
    return linkBlockReason(loader, ext, false);
  }

  /**
   * Like {@link #linkBlockReason(ExtensionLoader, ExtensionDescriptorDTO)}, for a given probe.
   *
   * <p>Under {@code compat=btrace2} an extension whose manifest was written by permission rules
   * older than 3.1.0 is not refused because its code reads environment variables or triggers GC:
   * those rules did not report {@code ENVIRONMENT} or {@code JVM_CONTROL}. It links with a warning
   * instead.
   *
   * @param rewrittenProbe whether the probe linking the extension carries {@link
   *     io.btrace.extension.RewrittenProbe}
   * @return why the implementation must not be linked, or {@code null} if it may be
   */
  public static String linkBlockReason(
      ExtensionLoader loader, ExtensionDescriptorDTO ext, boolean rewrittenProbe) {
    String id = ext.getId();
    PermissionPolicy policy = PermissionPolicy.get();
    PermissionSet declared =
        ext.getRequiredPermissions() != null ? ext.getRequiredPermissions() : PermissionSet.empty();
    String reason = policy.blockReason(id, declared, rewrittenProbe);
    if (reason != null) {
      // Blocked on its own declaration; what the code needs cannot change that, so the
      // implementation is not read.
      return blocked(id, reason);
    }
    ImplementationPermissions impl = loader.implementationPermissions(ext);
    String mismatch = impl.mismatch();
    if (mismatch == null) {
      return null;
    }
    if (impl.isVerified()) {
      PermissionSet excused = excusedUnderCompat(policy, ext, impl);
      PermissionSet effective = declared;
      for (Permission p : impl.detected()) {
        if (!excused.has(p)) {
          effective = effective.with(p);
        }
      }
      if (!excused.isEmpty()) {
        warnOnce(
            id,
            "built before 3.1.0, its code uses "
                + excused
                + ", which its manifest could not declare; linked because compat="
                + PermissionPolicy.COMPAT_BTRACE2
                + " is on. Rebuild it with the 3.1.0 extension plugin");
      }
      reason = policy.blockReason(id, effective, rewrittenProbe);
      if (reason == null && excused.size() == impl.undeclared().size()) {
        return null;
      }
    } else if (!policy.isAllowPrivileged() && !policy.isExplicitlyAllowed(id)) {
      reason =
          "Blocked privileged extension. Required="
              + declared
              + "; allow it with allowExtensions="
              + id;
    }
    if (reason != null) {
      return blocked(id, reason + ". " + mismatch);
    }
    String warning = mismatch + "; linked because the permission policy allows it";
    if (!warning.equals(ExtensionRegistry.getExtensionWarnings().get(id))) {
      log.warn("Extension {}: {}. Declared={}", id, warning, declared);
      ExtensionRegistry.registerExtensionWarning(id, warning);
    }
    return null;
  }

  /**
   * The undeclared permissions that {@code compat=btrace2} excuses: {@code ENVIRONMENT} and {@code
   * JVM_CONTROL} of an extension whose manifest predates the rules that report them.
   */
  private static PermissionSet excusedUnderCompat(
      PermissionPolicy policy, ExtensionDescriptorDTO ext, ImplementationPermissions impl) {
    PermissionSet excused = PermissionSet.empty();
    if (!policy.isCompatBTrace2() || ext.getPermissionRules() >= 2) {
      return excused;
    }
    for (Permission p : impl.undeclared()) {
      if (p == Permission.ENVIRONMENT || p == Permission.JVM_CONTROL) {
        excused = excused.with(p);
      }
    }
    return excused;
  }

  private static void warnOnce(String extensionId, String warning) {
    if (!warning.equals(ExtensionRegistry.getExtensionWarnings().get(extensionId))) {
      log.warn("Extension {}: {}", extensionId, warning);
      ExtensionRegistry.registerExtensionWarning(extensionId, warning);
    }
  }

  private static String blocked(String extensionId, String reason) {
    // Called for every call site that links the extension; report a given refusal once.
    if (!reason.equals(ExtensionRegistry.getFailedExtensions().get(extensionId))) {
      log.warn("Not linking extension {}: {}", extensionId, reason);
      ExtensionRegistry.registerFailedExtension(extensionId, reason);
    }
    return reason;
  }

  @Override
  public PermissionSet getExtensionPermissions(String serviceClassName) {
    ExtensionDescriptorDTO ext = loader.findExtensionForService(serviceClassName);
    return ext != null ? ext.getRequiredPermissions() : PermissionSet.empty();
  }

  private Class<?> fallbackInterface(
      ExtensionDescriptorDTO ext, String serviceClassName, String reason) {
    try {
      loader.ensureApiOnBootstrap(ext);
      Class<?> intf = Class.forName(serviceClassName, false, null);
      ExtensionRegistry.registerFailedExtension(ext.getId(), reason);
      return intf;
    } catch (ClassNotFoundException cnfe) {
      // Even if API interface is not on bootstrap in this environment, keep the original reason
      // to accurately reflect why the implementation was not linked.
      ExtensionRegistry.registerFailedExtension(ext.getId(), reason);
      return null;
    }
  }

  private Class<?> findImplementationClass(Class<?> serviceInterface, ClassLoader cl) {
    String ifaceName = serviceInterface.getName();
    // Prefer ServiceLoader to allow multiple providers and custom impl names
    try {
      java.util.ServiceLoader<?> sl = java.util.ServiceLoader.load(serviceInterface, cl);
      for (Object prov : sl) {
        Class<?> impl = prov.getClass();
        if (serviceInterface.isAssignableFrom(impl)) {
          if (log.isDebugEnabled()) {
            log.debug(
                "ExtensionBridge: using ServiceLoader provider {} for service {}",
                impl.getName(),
                ifaceName);
          }
          return impl;
        }
      }
    } catch (Throwable t) {
      // ignore and continue
    }

    // Conventional Impl naming: FooService -> FooServiceImpl
    String implCandidate = ifaceName + "Impl";
    try {
      Class<?> impl = cl.loadClass(implCandidate);
      if (serviceInterface.isAssignableFrom(impl)) {
        if (log.isDebugEnabled()) {
          log.debug(
              "ExtensionBridge: using Impl candidate {} for service {}", implCandidate, ifaceName);
        }
        return impl;
      }
    } catch (ClassNotFoundException ignore) {
      // no-op
    }
    return null;
  }
}
