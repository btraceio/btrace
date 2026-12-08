/*
 * Copyright (c) 2008, 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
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
package io.btrace.instr.bench;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A small application class used as instrumentation input. It is never loaded by the benchmark,
 * only read as bytes. Its methods cover the shapes the probes target: arguments and return values,
 * calls, field access, branches, exception handlers and a monitor.
 */
public class BenchTarget {
  private final Map<String, Long> cache = new HashMap<>();
  private final Object lock = new Object();
  private int field;

  public long args(String a, long b, String[] c, int[] d) {
    return a.length() + b + c.length + d.length;
  }

  public long callTopLevel(String a, long b) {
    return callTarget(a, b) + callTargetStatic(a, b);
  }

  private long callTarget(String a, long b) {
    return a.hashCode() ^ b;
  }

  public static long callTargetStatic(String a, long b) {
    return a.length() * b;
  }

  public int field() {
    field = field + 1;
    return field;
  }

  public long cached(String key) {
    Long value = cache.get(key);
    if (value == null) {
      value = (long) key.length();
      cache.put(key, value);
    }
    return value;
  }

  public List<String> split(String s, char separator) {
    List<String> parts = new ArrayList<>();
    int start = 0;
    for (int i = 0; i < s.length(); i++) {
      if (s.charAt(i) == separator) {
        parts.add(s.substring(start, i));
        start = i + 1;
      }
    }
    parts.add(s.substring(start));
    return parts;
  }

  public Object pick(boolean first, String a, Integer b) {
    Object result;
    if (first) {
      result = a;
    } else {
      result = b;
    }
    return result;
  }

  public void exception() {
    try {
      throw new IOException("hello world");
    } catch (IOException e) {
      field = -1;
    }
  }

  public int sync() {
    synchronized (lock) {
      return field;
    }
  }
}
