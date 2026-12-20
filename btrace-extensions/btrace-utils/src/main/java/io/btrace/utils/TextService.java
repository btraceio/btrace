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

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import java.util.regex.Pattern;
import org.jetbrains.annotations.Nullable;

/**
 * String and text-buffer functions for BTrace scripts. Buffers are the JDK's own {@code
 * StringBuilder} and {@code StringBuffer}; application classes are never called.
 */
@ServiceDescriptor(permissions = {Permission.MESSAGING})
public interface TextService {
  /** {@link String#compareTo}. */
  int compareTo(String a, String b);

  /** {@link String#compareToIgnoreCase}. */
  int compareToIgnoreCase(String a, String b);

  /** Same as {@link #compareTo}. */
  int strcmp(String a, String b);

  /** Same as {@link #compareToIgnoreCase}. */
  int stricmp(String a, String b);

  /** {@link String#indexOf(String)}. */
  int indexOf(String s, String part);

  /** {@link String#lastIndexOf(String)}. */
  int lastIndexOf(String s, String part);

  /** Same as {@link #indexOf}. */
  int strstr(String s, String part);

  /** Compiles a regular expression. */
  @Nullable Pattern pattern(String regex);

  /** Compiles a regular expression with {@link Pattern} flags. */
  @Nullable Pattern pattern(String regex, int flags);

  /** Same as {@link #pattern(String)}. */
  @Nullable Pattern regexp(String regex);

  /** Same as {@link #pattern(String, int)}. */
  @Nullable Pattern regexp(String regex, int flags);

  /** Whether the whole input matches the pattern. */
  boolean matches(Pattern pattern, String input);

  /** {@link Integer#toHexString}. */
  String toHexString(int i);

  /** {@link Long#toHexString}. */
  String toHexString(long l);

  /** A new {@code StringBuilder}. */
  @Nullable Appendable newStringBuilder();

  /** A new {@code StringBuffer} if {@code threadSafe}, else a {@code StringBuilder}. */
  @Nullable Appendable newStringBuilder(boolean threadSafe);

  /**
   * Appends text to a JDK buffer and returns the buffer; other buffers are refused with {@link
   * IllegalArgumentException}.
   */
  @Nullable Appendable append(Appendable buffer, String text);

  /**
   * The length of a buffer that is a {@link CharSequence}; others are refused with {@link
   * IllegalArgumentException}.
   */
  int length(Appendable buffer);

  /** The current time in the default {@link java.text.SimpleDateFormat} pattern. */
  String formatTimestamp();

  /** The current time in the given {@link java.text.SimpleDateFormat} pattern. */
  String formatTimestamp(String format);
}
