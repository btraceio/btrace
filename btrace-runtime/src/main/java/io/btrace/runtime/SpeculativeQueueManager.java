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
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.jctools.queues.atomic.MpmcAtomicArrayQueue;

/**
 * Holds back commands reported by a tracing script while a thread speculates on an id, and either
 * passes them on to the client (commit) or drops them (discard).
 */
final class SpeculativeQueueManager {
  /** Hook called by the guarded operations once the manager is known to be open; for tests. */
  interface TestHook {
    void afterOpenCheck(String operation);
  }

  private static final int ID_LIMIT = 32767;
  private static final int BUFFER_CAPACITY = 32768;

  private final ConcurrentMap<Integer, Queue<Command>> buffers =
      new ConcurrentHashMap<Integer, Queue<Command>>();
  private final ThreadLocal<Integer> threadSpeculation = new ThreadLocal<Integer>();
  private final AtomicInteger idCounter = new AtomicInteger(0);
  private final ReentrantReadWriteLock guard = new ReentrantReadWriteLock();
  private volatile boolean shutDown = false;
  private volatile TestHook hookForTest = null;

  SpeculativeQueueManager() {}

  void clear(CommandQueue result) {
    Lock lock = guard.writeLock();
    lock.lock();
    try {
      shutDown = true;
      buffers.clear();
      result.clear();
    } finally {
      lock.unlock();
    }
  }

  int speculation() {
    Lock lock = guard.readLock();
    lock.lock();
    try {
      if (shutDown) {
        return -1;
      }
      notifyHook("speculation");
      while (true) {
        int current = idCounter.get();
        if (current >= ID_LIMIT) {
          return -1;
        }
        if (idCounter.compareAndSet(current, current + 1)) {
          buffers.put(current, new MpmcAtomicArrayQueue<Command>(BUFFER_CAPACITY));
          return current;
        }
      }
    } finally {
      lock.unlock();
    }
  }

  void send(Command cmd, CommandQueue result) {
    Lock lock = guard.readLock();
    lock.lock();
    try {
      if (shutDown) {
        return;
      }
      notifyHook("send");
      Integer id = threadSpeculation.get();
      if (id != null && cmd.getType() != Command.EXIT) {
        Queue<Command> buffer = buffers.get(id);
        if (buffer != null) {
          if (!buffer.offer(cmd)) {
            buffer.clear();
            buffer.offer(MessageCommand.line("speculative buffer overflow: " + id));
          }
          return;
        }
      }
      result.enqueue(cmd);
    } finally {
      lock.unlock();
    }
  }

  void speculate(int id) {
    Lock lock = guard.readLock();
    lock.lock();
    try {
      if (shutDown) {
        return;
      }
      notifyHook("speculate");
      requireBuffer(id);
      threadSpeculation.set(id);
    } finally {
      lock.unlock();
    }
  }

  void commit(int id, CommandQueue result) {
    Lock lock = guard.readLock();
    lock.lock();
    try {
      if (shutDown) {
        return;
      }
      notifyHook("commit");
      requireBuffer(id);
      threadSpeculation.remove();
      Queue<Command> buffer = buffers.remove(id);
      if (buffer != null) {
        result.addAll(buffer);
      }
    } finally {
      lock.unlock();
    }
  }

  void discard(int id) {
    Lock lock = guard.readLock();
    lock.lock();
    try {
      if (shutDown) {
        return;
      }
      notifyHook("discard");
      requireBuffer(id);
      threadSpeculation.remove();
      Queue<Command> buffer = buffers.remove(id);
      if (buffer != null) {
        buffer.clear();
      }
    } finally {
      lock.unlock();
    }
  }

  void setTestHook(TestHook testHook) {
    hookForTest = testHook;
  }

  int speculativeQueueCountForTest() {
    return buffers.size();
  }

  private void requireBuffer(int id) {
    if (!buffers.containsKey(id)) {
      throw new RuntimeException("invalid speculative buffer id: " + id);
    }
  }

  private void notifyHook(String operation) {
    TestHook hook = hookForTest;
    if (hook != null) {
      hook.afterOpenCheck(operation);
    }
  }
}
