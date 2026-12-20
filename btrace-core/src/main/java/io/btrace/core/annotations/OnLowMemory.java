/*
 * Copyright (c) 2008, 2015, Oracle and/or its affiliates. All rights reserved.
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
package io.btrace.core.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * BTrace methods annotated by this annotation are called when the traced JVM's specified memory
 * pool exceeds specified threshold size.
 *
 * <p>The handler takes no parameter, or one {@code MemoryUsage} that receives the pool's usage when
 * the threshold was crossed; any other signature fails probe verification. It runs on the probe's
 * "BTrace Worker" thread, not on the JVM's notification thread, and an exception it throws goes to
 * the probe's {@link OnError} handlers, or to the client when there are none. Pool names depend on
 * the garbage collector: for example {@code Tenured Gen} with Serial GC, {@code G1 Old Gen} with
 * G1; {@code Metaspace} exists with every collector. When no pool has the name, or the pool does
 * not support usage thresholds, the agent logs a warning and tells the client, listing the pools it
 * can watch.
 *
 * <p>Several handlers may watch the same pool. The pool has one usage threshold, so it is armed
 * with the lowest of theirs, and a notification runs each handler whose own threshold the reported
 * usage has reached. The JVM notifies once each time usage crosses the armed threshold. The
 * threshold is JVM-wide state: when the last probe watching the pool exits, the pool gets back the
 * threshold it had before, unless the application changed it in the meantime.
 *
 * @author A. Sundararajan
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OnLowMemory {
  /** The memory pool name. */
  String pool();

  /** The usage threshold, in bytes, to watch for. */
  long threshold();
}
