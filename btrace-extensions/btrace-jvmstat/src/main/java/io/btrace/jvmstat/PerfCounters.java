/*
 * Copyright (c) 2008, 2015, Oracle and/or its affiliates. All rights reserved.
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the Classpath exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */

package io.btrace.jvmstat;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;

/**
 * jvmstat (perf) counters of the traced JVM: reading any counter by name, and the counters that
 * back {@link io.btrace.core.annotations.Export @Export} fields.
 *
 * <p>Scripts read counters through an injected instance:
 *
 * <pre><code>
 * {@literal @}Injected private static PerfCounters perf;
 * ...
 * long loaded = perf.perfLong("java.cls.loadedClasses");
 * </code></pre>
 *
 * <p>The {@code newPerfCounter}, {@code getPerf*} and {@code putPerf*} methods are called by the
 * code BTrace generates for {@code @Export} fields; probes compiled against older BTrace versions
 * that used the built-in {@code perfInt}, {@code perfLong} and {@code perfString} functions are
 * rewritten to call this service when they are loaded.
 *
 * <p>{@link Permission#REFLECTION} is required because jvmstat and the perf counter API are JDK
 * internals that BTrace exports to this extension.
 *
 * @author A. Sundararajan
 */
@ServiceDescriptor(permissions = {Permission.REFLECTION})
public interface PerfCounters {
  /** Reads an int (or long) jvmstat counter of this JVM. */
  long perfInt(String name);

  /** Reads a long jvmstat counter of this JVM. */
  long perfLong(String name);

  /** Reads a String jvmstat counter of this JVM. */
  String perfString(String name);

  /**
   * Creates the perf counter backing an {@code @Export} field.
   *
   * @param value the initial value, boxed; {@code null} for the type's default
   * @param name the counter name
   * @param desc the field's type descriptor
   */
  void newPerfCounter(Object value, String name, String desc);

  int getPerfInt(String name);

  void putPerfInt(int value, String name);

  float getPerfFloat(String name);

  void putPerfFloat(float value, String name);

  double getPerfDouble(String name);

  void putPerfDouble(double value, String name);

  long getPerfLong(String name);

  void putPerfLong(long value, String name);

  String getPerfString(String name);

  void putPerfString(String value, String name);
}
