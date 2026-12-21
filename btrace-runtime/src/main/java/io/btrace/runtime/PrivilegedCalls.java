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

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.security.AccessController;
import java.security.PrivilegedActionException;
import java.security.PrivilegedExceptionAction;

/**
 * Runs extension service calls in a privileged block, for traced JVMs with a security manager.
 *
 * <p>A probe runs inside the traced application's code, so the application's frames are on the
 * stack when an extension reads a field reflectively or asks a management bean. Under a security
 * manager the application's protection domain would then decide, and the call could fail where the
 * extension itself is allowed. The block stops the permission check at the extension call. The
 * extension's own code must still be granted the permissions it uses, as BTrace's own jar is.
 */
final class PrivilegedCalls {
  private static final MethodHandle INVOKE;

  static {
    try {
      INVOKE =
          MethodHandles.lookup()
              .findStatic(
                  PrivilegedCalls.class,
                  "invoke",
                  MethodType.methodType(Object.class, MethodHandle.class, Object[].class));
    } catch (ReflectiveOperationException e) {
      throw new ExceptionInInitializerError(e);
    }
  }

  private PrivilegedCalls() {}

  /** {@code target} wrapped so that every call runs in a privileged block; same type. */
  static MethodHandle wrap(MethodHandle target) {
    MethodType type = target.type();
    int arity = type.parameterCount();
    MethodHandle spread =
        target
            .asSpreader(Object[].class, arity)
            .asType(MethodType.methodType(Object.class, Object[].class));
    return INVOKE.bindTo(spread).asCollector(Object[].class, arity).asType(type);
  }

  @SuppressWarnings("removal")
  private static Object invoke(MethodHandle spread, Object[] args) throws Throwable {
    try {
      return AccessController.doPrivileged(
          (PrivilegedExceptionAction<Object>)
              () -> {
                try {
                  return (Object) spread.invokeExact(args);
                } catch (Exception | Error e) {
                  throw e;
                } catch (Throwable t) {
                  throw new UndeclaredThrowable(t);
                }
              });
    } catch (PrivilegedActionException e) {
      throw e.getCause();
    } catch (UndeclaredThrowable e) {
      throw e.getCause();
    }
  }

  /** Carries a {@code Throwable} that is neither an exception nor an error out of the action. */
  private static final class UndeclaredThrowable extends RuntimeException {
    private static final long serialVersionUID = 1L;

    UndeclaredThrowable(Throwable cause) {
      super(cause);
    }
  }
}
