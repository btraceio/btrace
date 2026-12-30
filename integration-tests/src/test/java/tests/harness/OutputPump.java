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

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Single shared implementation of the "read a BTrace client process's stdout/stderr, wait until a
 * {@link Completion} is satisfied (or timeout)" logic. Replaces the near-identical reader loops
 * that used to live in {@code RuntimeTest} (attach, attachOneliner, and on-startup's {@code
 * testStartup}). {@code testStartup} has no separate client process -- the target process itself
 * emits both the agent's script output and a {@code ready:<pid>} bootstrap line -- so it layers a
 * small {@link Completion} decorator on top of this utility to intercept that line as a side
 * channel without letting it count toward the caller's completion condition.
 *
 * <p>The provided {@code stdout}/{@code stderr} builders are live references: the reader threads
 * keep appending to them after {@link #run} returns, so output that arrives slightly after the
 * completion condition is met (or after a timeout) is still captured for the caller's assertions.
 * The caller may read them meanwhile, hence {@link StringBuffer} and not {@code StringBuilder}.
 */
public final class OutputPump {

  private OutputPump() {}

  public static boolean run(
      final Process p,
      final Completion completion,
      final long timeoutMs,
      final boolean skipDebugLines,
      final List<String> stderrSkipSubstrings,
      final List<String> stderrSkipPrefixes,
      final StringBuffer stdout,
      final StringBuffer stderr)
      throws InterruptedException {

    final CountDownLatch done = new CountDownLatch(1);

    Thread outT =
        new Thread(
            new Runnable() {
              @Override
              public void run() {
                try (BufferedReader br =
                    new BufferedReader(
                        new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                  String line;
                  while ((line = br.readLine()) != null) {
                    stdout.append(line + '\n');
                    System.out.println("[btrace out] " + line);
                    if (skipDebugLines && line.contains("DEBUG")) {
                      continue;
                    }
                    if (completion.onStdout(line)) {
                      done.countDown();
                    }
                  }
                } catch (Exception e) {
                  done.countDown();
                }
              }
            },
            "Stdout Reader");

    Thread errT =
        new Thread(
            new Runnable() {
              @Override
              public void run() {
                try (BufferedReader br =
                    new BufferedReader(
                        new InputStreamReader(p.getErrorStream(), StandardCharsets.UTF_8))) {
                  String line;
                  while ((line = br.readLine()) != null) {
                    System.out.println("[btrace err] " + line);
                    if (isSkipped(line, stderrSkipSubstrings, stderrSkipPrefixes)) {
                      continue;
                    }
                    stderr.append(line + '\n');
                    if (completion.onStderr(line)) {
                      done.countDown();
                    }
                    if (line.contains("Exception") || line.contains("Error")) {
                      done.countDown();
                    }
                  }
                } catch (Exception e) {
                  done.countDown();
                }
              }
            },
            "Stderr Reader");

    outT.setDaemon(true);
    errT.setDaemon(true);
    outT.start();
    errT.start();

    return done.await(timeoutMs, TimeUnit.MILLISECONDS);
  }

  /**
   * Whether {@code line} is the note the {@code java} launcher prints on stderr when the
   * environment sets {@code JDK_JAVA_OPTIONS}, {@code JAVA_TOOL_OPTIONS} or {@code _JAVA_OPTIONS}.
   * It depends on the machine running the tests, not on BTrace.
   */
  public static boolean isLauncherNote(String line) {
    return line.startsWith("NOTE: Picked up JDK_JAVA_OPTIONS:")
        || line.startsWith("Picked up JAVA_TOOL_OPTIONS:")
        || line.startsWith("Picked up _JAVA_OPTIONS:");
  }

  private static boolean isSkipped(
      String line, List<String> skipSubstrings, List<String> skipPrefixes) {
    if (isLauncherNote(line)) {
      return true;
    }
    for (String s : skipSubstrings) {
      if (line.contains(s)) {
        return true;
      }
    }
    for (String pfx : skipPrefixes) {
      if (line.startsWith(pfx)) {
        return true;
      }
    }
    return false;
  }
}
