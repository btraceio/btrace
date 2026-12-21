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

import io.btrace.core.comm.Command;
import io.btrace.core.comm.MessageCommand;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.jctools.queues.atomic.MpmcAtomicArrayQueue;

/**
 * Holds back the commands a tracing script reports while it speculates, until the speculation is
 * committed (and the commands go to the client) or discarded (and the commands are dropped).
 */
final class SpeculativeQueueManager {
  /** Hook called by the guarded operations after they find the manager open; for tests. */
  interface TestHook {
    void afterOpenCheck(String operation);
  }

  private static final int MAX_SPECULATIVE_BUFFERS = 32767;
  private static final int MAX_SPECULATIVE_QUEUE_SIZE = 32768;

  private final Map<Integer, MpmcAtomicArrayQueue<Command>> speculativeQueues =
      new ConcurrentHashMap<>();
  private final ThreadLocal<Integer> speculativeId = new ThreadLocal<>();
  private final AtomicInteger nextSpeculationId = new AtomicInteger(0);
  private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
  private volatile boolean closed = false;
  private volatile TestHook testHook = null;

  SpeculativeQueueManager() {}

  void clear(CommandQueue result) {
    lock.writeLock().lock();
    try {
      closed = true;
      speculativeQueues.clear();
      result.clear();
    } finally {
      lock.writeLock().unlock();
    }
  }

  int speculation() {
    lock.readLock().lock();
    try {
      if (closed) {
        return -1;
      }
      callHook("speculation");
      while (true) {
        int current = nextSpeculationId.get();
        if (current >= MAX_SPECULATIVE_BUFFERS) {
          return -1;
        }
        if (nextSpeculationId.compareAndSet(current, current + 1)) {
          speculativeQueues.put(
              current, new MpmcAtomicArrayQueue<Command>(MAX_SPECULATIVE_QUEUE_SIZE));
          return current;
        }
      }
    } finally {
      lock.readLock().unlock();
    }
  }

  void send(Command cmd, CommandQueue result) {
    lock.readLock().lock();
    try {
      if (closed) {
        return;
      }
      callHook("send");
      Integer id = speculativeId.get();
      if (id != null && cmd.getType() != Command.EXIT) {
        MpmcAtomicArrayQueue<Command> queue = speculativeQueues.get(id);
        if (queue != null) {
          if (!queue.offer(cmd)) {
            queue.clear();
            queue.offer(MessageCommand.line("speculative buffer overflow: " + id));
          }
          return;
        }
      }
      result.enqueue(cmd);
    } finally {
      lock.readLock().unlock();
    }
  }

  void speculate(int id) {
    lock.readLock().lock();
    try {
      if (closed) {
        return;
      }
      callHook("speculate");
      validateId(id);
      speculativeId.set(id);
    } finally {
      lock.readLock().unlock();
    }
  }

  void commit(int id, CommandQueue result) {
    lock.readLock().lock();
    try {
      if (closed) {
        return;
      }
      callHook("commit");
      validateId(id);
      speculativeId.remove();
      MpmcAtomicArrayQueue<Command> queue = speculativeQueues.remove(id);
      if (queue != null) {
        result.addAll(queue);
      }
    } finally {
      lock.readLock().unlock();
    }
  }

  void discard(int id) {
    lock.readLock().lock();
    try {
      if (closed) {
        return;
      }
      callHook("discard");
      validateId(id);
      speculativeId.remove();
      MpmcAtomicArrayQueue<Command> queue = speculativeQueues.remove(id);
      if (queue != null) {
        queue.clear();
      }
    } finally {
      lock.readLock().unlock();
    }
  }

  void setTestHook(TestHook testHook) {
    this.testHook = testHook;
  }

  int speculativeQueueCountForTest() {
    return speculativeQueues.size();
  }

  private void validateId(int id) {
    if (!speculativeQueues.containsKey(id)) {
      throw new RuntimeException("invalid speculative buffer id: " + id);
    }
  }

  private void callHook(String operation) {
    TestHook hook = testHook;
    if (hook != null) {
      hook.afterOpenCheck(operation);
    }
  }
}
