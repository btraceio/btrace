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
package io.btrace.core.extensions;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares JDK-internal packages an extension implementation needs, as {@code module/package}
 * entries such as {@code java.base/jdk.internal.perf}. Put it on the service implementation class.
 *
 * <p>Before the first instance is created, the runtime exports each listed package to the unnamed
 * module of the implementation's class loader. Because that opens JDK internals, the export is only
 * made when the service interface's {@link ServiceDescriptor} declares {@link
 * Permission#REFLECTION}, so the permission policy has already approved the extension. On Java 8,
 * where there are no modules, the annotation has no effect.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresExports {
  /** The packages to export, each as {@code module/package}. */
  String[] value();
}
