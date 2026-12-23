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

import io.btrace.core.extensions.Extension;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.regex.Pattern;

/** Implementation of {@link TextService}. */
public final class TextServiceImpl extends Extension implements TextService {
  @Override
  public int compareTo(String a, String b) {
    return a.compareTo(b);
  }

  @Override
  public int compareToIgnoreCase(String a, String b) {
    return a.compareToIgnoreCase(b);
  }

  @Override
  public int strcmp(String a, String b) {
    return a.compareTo(b);
  }

  @Override
  public int stricmp(String a, String b) {
    return a.compareToIgnoreCase(b);
  }

  @Override
  public int indexOf(String s, String part) {
    return s.indexOf(part);
  }

  @Override
  public int lastIndexOf(String s, String part) {
    return s.lastIndexOf(part);
  }

  @Override
  public int strstr(String s, String part) {
    return s.indexOf(part);
  }

  @Override
  public Pattern pattern(String regex) {
    return Pattern.compile(regex);
  }

  @Override
  public Pattern pattern(String regex, int flags) {
    return Pattern.compile(regex, flags);
  }

  @Override
  public Pattern regexp(String regex) {
    return Pattern.compile(regex);
  }

  @Override
  public Pattern regexp(String regex, int flags) {
    return Pattern.compile(regex, flags);
  }

  @Override
  public boolean matches(Pattern pattern, String input) {
    return pattern.matcher(input).matches();
  }

  @Override
  public String toHexString(int i) {
    return Integer.toHexString(i);
  }

  @Override
  public String toHexString(long l) {
    return Long.toHexString(l);
  }

  @Override
  public Appendable newStringBuilder() {
    return new StringBuilder();
  }

  @Override
  public Appendable newStringBuilder(boolean threadSafe) {
    return threadSafe ? new StringBuffer() : new StringBuilder();
  }

  @Override
  public Appendable append(Appendable buffer, String text) {
    // only the JDK's own buffers: an application Appendable would run its own code
    if (buffer == null || text == null || buffer.getClass().getClassLoader() != null) {
      throw new IllegalArgumentException("not a JDK buffer or no text");
    }
    try {
      return buffer.append(text);
    } catch (IOException e) {
      throw new IllegalArgumentException(e);
    }
  }

  @Override
  public int length(Appendable buffer) {
    if (buffer instanceof CharSequence && buffer.getClass().getClassLoader() == null) {
      return ((CharSequence) buffer).length();
    }
    throw new IllegalArgumentException("not a JDK character buffer");
  }

  @Override
  public String formatTimestamp() {
    return new SimpleDateFormat().format(new Date());
  }

  @Override
  public String formatTimestamp(String format) {
    return new SimpleDateFormat(format).format(new Date());
  }

  // Test hook of the extension lifecycle integration tests; moved here from the removed
  // PrinterServiceImpl, because their probes now use this service.
  @Override
  public void close() {
    if (getContext().getArgs().containsKey("extensionCloseTest")) {
      getContext().send("extension close: btrace-utils");
    }
  }
}
