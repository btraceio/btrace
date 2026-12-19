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
package io.btrace.runtime;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.RequiresExports;
import io.btrace.core.extensions.ServiceDescriptor;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Applies {@link RequiresExports} for an extension implementation. Written against the Java 8 API
 * and calling the module system reflectively, so it compiles into the Java 8 base of the runtime;
 * on Java 8 every call is a no-op.
 */
final class ModuleExports {
  private static final Logger log = LoggerFactory.getLogger(ModuleExports.class);

  private ModuleExports() {}

  /**
   * Exports the packages {@code implClass} declares in {@link RequiresExports} to the unnamed
   * module of its class loader.
   *
   * @param serviceInterface the service interface, whose {@link ServiceDescriptor} must declare
   *     {@link Permission#REFLECTION} for any export to be made
   * @param implClass the service implementation
   * @param inst the agent's instrumentation, or {@code null} when it is not available
   */
  static void apply(Class<?> serviceInterface, Class<?> implClass, Instrumentation inst) {
    RequiresExports req = implClass.getAnnotation(RequiresExports.class);
    if (req == null || req.value().length == 0) {
      return;
    }
    if (!declaresReflection(serviceInterface)) {
      log.warn(
          "{} requests JDK exports but {} does not declare the REFLECTION permission; not exporting",
          implClass.getName(),
          serviceInterface == null ? "its service" : serviceInterface.getName());
      return;
    }
    if (inst == null) {
      log.debug("Instrumentation not available; cannot export packages to {}", implClass.getName());
      return;
    }
    for (String entry : req.value()) {
      int slash = entry.indexOf('/');
      if (slash <= 0 || slash == entry.length() - 1) {
        log.warn("Ignoring malformed export '{}' requested by {}", entry, implClass.getName());
        continue;
      }
      exportTo(inst, entry.substring(0, slash), entry.substring(slash + 1), implClass);
    }
  }

  private static boolean declaresReflection(Class<?> serviceInterface) {
    if (serviceInterface == null) {
      return false;
    }
    ServiceDescriptor sd = serviceInterface.getAnnotation(ServiceDescriptor.class);
    if (sd == null) {
      return false;
    }
    for (Permission p : sd.permissions()) {
      if (p == Permission.REFLECTION) {
        return true;
      }
    }
    return false;
  }

  @SuppressWarnings("unchecked")
  private static void exportTo(
      Instrumentation inst, String moduleName, String pkg, Class<?> implClass) {
    try {
      Class<?> moduleClass = Class.forName("java.lang.Module");
      Class<?> layerClass = Class.forName("java.lang.ModuleLayer");
      Object bootLayer = layerClass.getMethod("boot").invoke(null);
      Optional<Object> found =
          (Optional<Object>)
              layerClass.getMethod("findModule", String.class).invoke(bootLayer, moduleName);
      if (!found.isPresent()) {
        log.debug("Module {} not present; not exporting {}", moduleName, pkg);
        return;
      }
      Object module = found.get();
      Set<String> packages = (Set<String>) moduleClass.getMethod("getPackages").invoke(module);
      if (!packages.contains(pkg)) {
        log.debug("Package {} not in module {}; not exporting", pkg, moduleName);
        return;
      }
      ClassLoader cl = implClass.getClassLoader();
      Object target =
          cl != null
              ? ClassLoader.class.getMethod("getUnnamedModule").invoke(cl)
              : Class.class.getMethod("getModule").invoke(implClass);
      Method redefine =
          Instrumentation.class.getMethod(
              "redefineModule", moduleClass, Set.class, Map.class, Map.class, Set.class, Map.class);
      redefine.invoke(
          inst,
          module,
          Collections.emptySet(),
          Collections.singletonMap(pkg, Collections.singleton(target)),
          Collections.emptyMap(),
          Collections.emptySet(),
          Collections.emptyMap());
      log.debug("Exported {}/{} to {}", moduleName, pkg, implClass.getName());
    } catch (ClassNotFoundException e) {
      // Java 8: no module system, everything is accessible already
    } catch (Throwable t) {
      log.warn(
          "Unable to export {}/{} to {}: {}", moduleName, pkg, implClass.getName(), t.toString());
    }
  }
}
