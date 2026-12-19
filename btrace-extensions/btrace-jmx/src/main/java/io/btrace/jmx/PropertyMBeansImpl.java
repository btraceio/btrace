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

import io.btrace.core.extensions.Extension;
import java.util.ArrayList;
import java.util.List;

/**
 * Registers {@link BTraceMBean}s for probe classes and unregisters them when the probe exits.
 *
 * @author A. Sundararajan
 */
public final class PropertyMBeansImpl extends Extension implements PropertyMBeans {
  private final List<BTraceMBean.Registration> registrations = new ArrayList<>();

  public PropertyMBeansImpl() {}

  @Override
  public void register(Class<?> probeClass) {
    BTraceMBean.Registration registration = BTraceMBean.registerMBean(probeClass);
    if (registration != null) {
      synchronized (registrations) {
        registrations.add(registration);
      }
    }
  }

  @Override
  public void close() {
    List<BTraceMBean.Registration> toClose;
    synchronized (registrations) {
      toClose = new ArrayList<>(registrations);
      registrations.clear();
    }
    for (BTraceMBean.Registration registration : toClose) {
      registration.close();
    }
  }
}
