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

import io.btrace.extension.impl.EmbeddedExtensionRepository;
import io.btrace.extension.impl.ExtensionConfig;
import io.btrace.extension.impl.ExtensionLoaderImpl;
import io.btrace.extension.impl.FileSystemExtensionRepository;
import java.io.File;
import java.lang.instrument.Instrumentation;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class ExtensionLoader {
  private static Logger log = LoggerFactory.getLogger(ExtensionLoader.class);

  private static final AtomicReference<ExtensionLoaderImpl> implRef = new AtomicReference<>(null);

  public static ExtensionLoader instance() {
    return implRef.get();
  }

  public static ExtensionLoader initialize(
      String btraceHome,
      ClassLoader parentClassLoader,
      Instrumentation instrumentation,
      String btraceVersion) {
    // Create extension repositories in priority order
    List<ExtensionRepository> repositories = new ArrayList<>();

    // 0. Embedded extensions (lowest priority - can be overridden by any filesystem extension)
    repositories.add(new EmbeddedExtensionRepository(ExtensionLoader.class.getClassLoader()));

    // Skip filesystem repositories if btraceHome is null (embedded-only mode)
    if (btraceHome != null) {
      // 1. Built-in extensions
      Path builtinExtPath = new File(btraceHome, "extensions").toPath();
      repositories.add(
          new FileSystemExtensionRepository(builtinExtPath, ExtensionRepository.Priority.BUILTIN));

      // 2. User extensions (~/.btrace/extensions/)
      String userHome = System.getProperty("user.home");
      if (userHome != null) {
        Path userExtPath = new File(userHome, ".btrace/extensions").toPath();
        repositories.add(
            new FileSystemExtensionRepository(userExtPath, ExtensionRepository.Priority.USER));
      }

      // 3. Environment variable BTRACE_EXT_PATH
      String extPath = System.getenv("BTRACE_EXT_PATH");
      if (extPath != null && !extPath.isEmpty()) {
        String[] paths = extPath.split(File.pathSeparator);
        for (String path : paths) {
          repositories.add(
              new FileSystemExtensionRepository(
                  new File(path).toPath(), ExtensionRepository.Priority.ENVIRONMENT));
        }
      }
    } else {
      log.info("BTRACE_HOME not set; using embedded extensions only");
    }

    // Load extension configuration
    if (log.isDebugEnabled()) {
      log.debug("Loading extension config from: {}", btraceHome);
    }
    ExtensionConfig config = ExtensionConfig.load(btraceHome);

    ExtensionLoader instance =
        new ExtensionLoaderImpl(
            repositories, parentClassLoader, config, instrumentation, btraceVersion);
    // Register service declaration resolver for bytecode-level validation.
    // Bytecode verifier (instr) uses this to check @Injected fields without loading classes.
    // Runtime reflection in Client#validateDeclaredServices complements this by checking
    // actual loadability and module/classloader access in the target JVM.
    //
    // Deliberately an anonymous class, not a lambda: this runs during -javaagent premain(),
    // before the JVM's own java.lang.invoke bootstrap is guaranteed complete. A lambda here
    // triggers invokedynamic linkage this early, which can race the agent's own server thread
    // doing the same and throw ClassCircularityError (java/lang/invoke/MethodHandle$1). See
    // io.btrace.instr.InvokeBootstrapWarmup, which forces that bootstrap to finish
    // single-threaded before this method runs; this anonymous class is defense-in-depth for
    // this specific known-hot call site.
    ServiceDeclarationRegistry.setResolver(
        new ServiceDeclarationRegistry.Resolver() {
          @Override
          public boolean isDeclaredService(String fqcn) {
            return instance.findExtensionForService(fqcn) != null;
          }
        });

    // Discover all available extensions
    if (log.isDebugEnabled()) {
      log.debug("Discovering extensions...");
    }
    instance.discoverExtensions();

    if (log.isDebugEnabled()) {
      log.debug(
          "Extension system initialized with {} available extension(s)",
          instance.getAvailableExtensions().size());
    }
    log.info(
        "Extension system initialized with {} available extension(s)",
        instance.getAvailableExtensions().size());
    implRef.set((ExtensionLoaderImpl) instance);
    return instance;
  }

  /**
   * Find an extension that provides the given service class.
   *
   * @param serviceClassName fully qualified service class name
   * @return extension descriptor, or null if not found
   */
  public abstract ExtensionDescriptorDTO findExtensionForService(String serviceClassName);

  /**
   * Discover all available extensions from configured repositories. This should be called once
   * during agent startup.
   *
   * @return list of discovered extensions
   */
  public abstract List<ExtensionDescriptorDTO> discoverExtensions();

  /**
   * Get all available (discovered) extensions.
   *
   * @return collection of available extension descriptors
   */
  public abstract Collection<ExtensionDescriptorDTO> getAvailableExtensions();

  /**
   * Ensure the extension API JAR is appended to the bootstrap classpath without attempting to load
   * the implementation JAR. This enables BTrace to generate shims against the API when
   * implementation use is blocked (e.g., permissions).
   *
   * @param descriptor the extension descriptor
   * @return true if the API JAR was found and appended; false otherwise
   */
  public abstract boolean ensureApiOnBootstrap(ExtensionDescriptorDTO descriptor);

  /**
   * Load an extension and make its classes available. This is idempotent - loading an
   * already-loaded extension is a no-op.
   *
   * @param descriptor extension to load
   * @return true if loaded successfully, false otherwise
   */
  public abstract boolean load(ExtensionDescriptorDTO descriptor);

  /**
   * Reads the implementation bytecode of an extension and compares the permissions it needs with
   * the ones the extension declares. The result decides, together with the permission policy,
   * whether the implementation may be linked; a loader computes it at most once per extension.
   *
   * <p>A loader that cannot read the implementation must say so rather than report that nothing is
   * needed, which is what this default does.
   *
   * @param descriptor the extension
   * @return the comparison, never {@code null}
   */
  public ImplementationPermissions implementationPermissions(ExtensionDescriptorDTO descriptor) {
    return ImplementationPermissions.unverified(
        getClass().getName() + " cannot read extension implementations");
  }
}
