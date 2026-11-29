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
package tests.harness;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The last lines a target JVM printed. A dynamic-attach test reads the target's stdout and stderr
 * only to find its pid, so the agent's log, which goes to the target's stdout, is lost when the
 * test fails. Keeping the tail lets the failure report show what the agent did.
 */
public final class OutputTail {
  private final int capacity;
  private final Deque<String> lines = new ArrayDeque<>();
  private long dropped;

  /**
   * @param capacity the number of lines kept; older lines are dropped and counted
   */
  public OutputTail(int capacity) {
    if (capacity < 1) {
      throw new IllegalArgumentException("capacity must be positive: " + capacity);
    }
    this.capacity = capacity;
  }

  /**
   * Records one line.
   *
   * @param stream which stream it came from, shown as the line's prefix ("out" or "err")
   */
  public synchronized void add(String stream, String line) {
    if (lines.size() == capacity) {
      lines.removeFirst();
      dropped++;
    }
    lines.addLast(stream + "| " + line);
  }

  /** The kept lines, oldest first, under a header that says how many earlier lines were dropped. */
  public synchronized String render() {
    StringBuilder sb = new StringBuilder("target JVM output (last ").append(lines.size());
    sb.append(lines.size() == 1 ? " line" : " lines");
    if (dropped > 0) {
      sb.append("; ").append(dropped).append(" earlier dropped");
    }
    sb.append("):");
    if (lines.isEmpty()) {
      sb.append("\n(no output)");
    }
    for (String line : lines) {
      sb.append('\n').append(line);
    }
    return sb.toString();
  }

  /**
   * Attaches the kept lines to a test failure as a suppressed exception, so the report shows them
   * under the failure without changing its type or message.
   */
  public void attachTo(Throwable failure) {
    failure.addSuppressed(new TargetOutput(render()));
  }

  /** Carries the target's output in a failure report; it has no stack trace of its own. */
  static final class TargetOutput extends Throwable {
    private static final long serialVersionUID = 1L;

    TargetOutput(String output) {
      super(output, null, false, false);
    }
  }
}
