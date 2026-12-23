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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.btrace.core.ArgsMap;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.junit.jupiter.api.Test;

class TextServiceImplTest {
  private final TextServiceImpl t = new TextServiceImpl();

  /** An application buffer that is also a CharSequence: must be refused without running it. */
  static final class AppSequence implements Appendable, CharSequence {
    @Override
    public Appendable append(CharSequence csq) {
      throw new AssertionError("application code ran");
    }

    @Override
    public Appendable append(CharSequence csq, int start, int end) {
      throw new AssertionError("application code ran");
    }

    @Override
    public Appendable append(char c) {
      throw new AssertionError("application code ran");
    }

    @Override
    public int length() {
      throw new AssertionError("application code ran");
    }

    @Override
    public char charAt(int index) {
      throw new AssertionError("application code ran");
    }

    @Override
    public CharSequence subSequence(int start, int end) {
      throw new AssertionError("application code ran");
    }
  }

  @Test
  void comparesLikeString() {
    assertTrue(t.compareTo("a", "b") < 0);
    assertTrue(t.compareTo("b", "a") > 0);
    assertEquals(0, t.compareTo("same", "same"));
    assertTrue(t.compareTo("A", "a") < 0, "case matters");
    assertEquals(0, t.compareToIgnoreCase("ABC", "abc"));
    assertTrue(t.compareToIgnoreCase("abc", "ABD") < 0);
    assertEquals(t.compareTo("x", "y"), t.strcmp("x", "y"));
    assertEquals(0, t.strcmp("x", "x"));
    assertTrue(t.stricmp("b", "A") > 0);
  }

  @Test
  void findsSubstrings() {
    assertEquals(0, t.indexOf("abcabc", "abc"));
    assertEquals(3, t.lastIndexOf("abcabc", "abc"));
    assertEquals(-1, t.indexOf("abc", "z"));
    assertEquals(-1, t.lastIndexOf("abc", "z"));
    assertEquals(1, t.strstr("abcabc", "bc"));
    assertEquals(-1, t.strstr("abc", "cb"));
  }

  @Test
  void compilesPatternsWithAndWithoutFlags() {
    Pattern plain = t.pattern("ab+");
    assertEquals("ab+", plain.pattern());
    assertTrue(t.matches(plain, "abbb"));
    assertFalse(t.matches(plain, "ABBB"));
    assertFalse(t.matches(plain, "xabb"), "the whole input must match");
    Pattern caseless = t.pattern("ab+", Pattern.CASE_INSENSITIVE);
    assertEquals(Pattern.CASE_INSENSITIVE, caseless.flags());
    assertTrue(t.matches(caseless, "ABBB"));
    assertTrue(t.matches(t.regexp("a.c"), "abc"));
    Pattern dotAll = t.regexp("a.c", Pattern.DOTALL);
    assertEquals(Pattern.DOTALL, dotAll.flags());
    assertTrue(t.matches(dotAll, "a\nc"));
    assertFalse(t.matches(t.regexp("a.c"), "a\nc"));
    assertThrows(PatternSyntaxException.class, () -> t.pattern("("));
  }

  @Test
  void formatsHex() {
    assertEquals("0", t.toHexString(0));
    assertEquals("ffffffff", t.toHexString(-1));
    assertEquals("ffffffffffffffff", t.toHexString(-1L));
    assertEquals("10000000000", t.toHexString(1L << 40));
  }

  @Test
  void buildsJdkBuffers() {
    Appendable plain = t.newStringBuilder();
    assertSame(StringBuilder.class, plain.getClass());
    assertSame(StringBuilder.class, t.newStringBuilder(false).getClass());
    Appendable safe = t.newStringBuilder(true);
    assertSame(StringBuffer.class, safe.getClass());
    assertSame(safe, t.append(t.append(safe, "ab"), "cd"));
    assertEquals("abcd", safe.toString());
    assertEquals(4, t.length(safe));
    assertEquals(0, t.length(plain));
  }

  @Test
  void refusesWhatIsNotAJdkBuffer() {
    IllegalArgumentException noBuffer =
        assertThrows(IllegalArgumentException.class, () -> t.append(null, "x"));
    assertEquals("not a JDK buffer or no text", noBuffer.getMessage());
    assertThrows(IllegalArgumentException.class, () -> t.append(new StringBuilder(), null));
    assertThrows(IllegalArgumentException.class, () -> t.append(new AppSequence(), "x"));
    IllegalArgumentException app =
        assertThrows(IllegalArgumentException.class, () -> t.length(new AppSequence()));
    assertEquals("not a JDK character buffer", app.getMessage());
    assertThrows(IllegalArgumentException.class, () -> t.length(new StringWriter()));
    assertThrows(IllegalArgumentException.class, () -> t.length(null));
  }

  @Test
  void aFailingJdkBufferIsReportedAsIllegalArgument() throws Exception {
    BufferedWriter closed = new BufferedWriter(new StringWriter());
    closed.close();
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> t.append(closed, "x"));
    assertTrue(e.getCause() instanceof IOException, String.valueOf(e.getCause()));
  }

  @Test
  void formatsTheCurrentTime() {
    String before = new SimpleDateFormat().format(new Date());
    String now = t.formatTimestamp();
    String after = new SimpleDateFormat().format(new Date());
    assertTrue(Arrays.asList(before, after).contains(now), now);
    String yb = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
    String day = t.formatTimestamp("yyyy-MM-dd");
    String ya = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
    assertTrue(Arrays.asList(yb, ya).contains(day), day);
    assertThrows(IllegalArgumentException.class, () -> t.formatTimestamp("'unterminated"));
  }

  @Test
  void closeReportsOnlyWhenTheLifecycleTestAsks() throws Exception {
    RecordingContext quiet = new RecordingContext();
    TextServiceImpl a = new TextServiceImpl();
    a.initialize(quiet);
    a.close();
    assertTrue(quiet.sent.isEmpty(), String.valueOf(quiet.sent));

    RecordingContext asked = new RecordingContext();
    asked.args = new ArgsMap(new String[] {"extensionCloseTest=true"});
    TextServiceImpl b = new TextServiceImpl();
    b.initialize(asked);
    b.close();
    assertEquals(Arrays.<Object>asList("extension close: btrace-utils"), asked.sent);
  }
}
