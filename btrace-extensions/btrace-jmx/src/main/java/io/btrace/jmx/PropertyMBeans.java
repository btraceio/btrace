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

package io.btrace.jmx;

import io.btrace.core.extensions.ServiceDescriptor;

/**
 * Exposes the static fields of a BTrace class annotated with {@link
 * io.btrace.core.annotations.Property @Property} as attributes of a JMX MBean named {@code
 * btrace:name=<probe name>}. The MBean is unregistered when the probe exits.
 *
 * <p>Scripts do not call this service: BTrace registers every probe class that has {@code Property}
 * fields when the probe starts.
 *
 * @author A. Sundararajan
 */
@ServiceDescriptor
public interface PropertyMBeans {
  /**
   * Registers the MBean of a probe class; does nothing if the class has no {@code @Property} fields
   * or an MBean of that name is already registered.
   *
   * @param probeClass the probe class
   */
  void register(Class<?> probeClass);
}
