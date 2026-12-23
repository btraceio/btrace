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
package io.btrace.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.extensions.SafeValues;
import java.security.PrivilegedActionException;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;
import stackcaller.Caller;

class StackServiceImplTest {
  private final RecordingContext ctx = new RecordingContext();

  private StackServiceImpl service() throws Exception {
    StackServiceImpl s = new StackServiceImpl();
    s.initialize(ctx);
    return s;
  }

  @Test
  void stackStartsAtTheCaller() throws Exception {
    String stack = new Caller().stack(service());
    String first = stack.split(System.lineSeparator())[0];
    assertTrue(first.startsWith("\t" + Caller.class.getName() + ".stack("), first);
    assertEquals(2, stack.split(System.lineSeparator()).length);
  }

  @Test
  void zeroFramesIsNothing() throws Exception {
    StackServiceImpl s = service();
    assertEquals("", s.jstackStr(0));
    s.jstack(0);
    assertTrue(ctx.sent.isEmpty());
  }

  @Test
  void printsThrowableWithCauses() throws Exception {
    StackServiceImpl s = service();
    Exception cause = new IllegalStateException("inner");
    Exception top = new RuntimeException("outer", cause);
    String text = s.jstackStr(top);
    assertTrue(text.startsWith(top.toString() + System.lineSeparator()));
    assertTrue(text.contains("Caused by: " + cause));
    assertFalse(text.contains("more frame(s)"));
    s.jstack(top, 1);
    String sent = (String) ctx.sent.get(0);
    assertTrue(sent.contains("more frame(s) ..."));
    assertFalse(sent.endsWith(System.lineSeparator()));
    assertNull(s.jstackStr((Throwable) null));
  }

  @Test
  void threadState() throws Exception {
    StackServiceImpl s = service();
    assertEquals(Thread.State.RUNNABLE, s.threadState(Thread.currentThread()));
    Object lock = new Object();
    synchronized (lock) {
      assertTrue(s.holdsLock(lock));
    }
    assertFalse(s.holdsLock(null));
    assertFalse(s.isInteruppted());
  }

  /** An application exception that overrides nothing: Throwable's own methods describe it. */
  public static class PlainAppException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public PlainAppException(String message, Throwable cause) {
      super(message, cause);
    }
  }

  /** Overrides how it describes itself; calling any of these would run application code. */
  public static class TalkativeException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    @Override
    public String getMessage() {
      throw new AssertionError("application code must not run");
    }
  }

  /** Overrides where its frames and cause come from. */
  public static class SecretiveException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public SecretiveException(Throwable cause) {
      super("secretive", cause);
    }

    @Override
    public StackTraceElement[] getStackTrace() {
      throw new AssertionError("application code must not run");
    }

    @Override
    public synchronized Throwable getCause() {
      throw new AssertionError("application code must not run");
    }
  }

  @Test
  void anApplicationExceptionUsingThrowablesOwnMethodsIsShownInFull() throws Exception {
    Exception cause = new IllegalStateException("inner");
    PlainAppException top = new PlainAppException("outer", cause);
    String text = service().jstackStr(top);
    assertTrue(text.startsWith(top.toString() + System.lineSeparator()), text);
    assertTrue(text.contains("\t" + getClass().getName()), text);
    assertTrue(text.contains("Caused by: " + cause), text);
  }

  @Test
  void anOverriddenMessageIsNotRead() throws Exception {
    TalkativeException e = new TalkativeException();
    String text = service().jstackStr(e);
    assertTrue(text.startsWith(SafeValues.identityStr(e)), text);
    assertTrue(text.contains("btrace-appaccess"), text);
    assertTrue(text.contains("\t" + getClass().getName()), text);
  }

  @Test
  void overriddenFramesAndCausesAreNotRead() throws Exception {
    SecretiveException e = new SecretiveException(new IllegalStateException("hidden"));
    String text = service().jstackStr(e);
    assertTrue(text.startsWith(e.toString()), text);
    assertTrue(text.contains("frames not shown: " + SecretiveException.class.getName()), text);
    assertFalse(text.contains("hidden"), text);
  }

  /**
   * A JDK exception that builds its text from the one it wraps is named by identity, like an
   * application exception that overrides its message, and so is an application subclass of it.
   */
  @Test
  void aJdkExceptionPrintingAWrappedApplicationExceptionIsNotRead() throws Exception {
    TalkativeException app = new TalkativeException();
    PrivilegedActionException jdk = new PrivilegedActionException(app);
    String text = service().jstackStr(jdk);
    assertTrue(text.startsWith(SafeValues.identityStr(jdk)), text);
    WrappingAppException sub = new WrappingAppException(app);
    text = service().jstackStr(sub);
    assertTrue(text.startsWith(SafeValues.identityStr(sub)), text);
  }

  /** An application subclass of a JDK exception whose getMessage reads the wrapped exception. */
  static final class WrappingAppException extends SAXException {
    WrappingAppException(Exception e) {
      super("wrapped", e);
    }
  }
}
