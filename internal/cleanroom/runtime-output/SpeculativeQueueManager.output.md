```java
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
 * Holds back commands reported by a tracing script while a thread speculates on an id, and
 * either passes them on to the client (commit) or drops them (discard).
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
```

- **Id allocation:** `idCounter` uses a compare-and-set loop. When ids run out the counter stays at 32767 instead of growing. Each id is handed out once, and the buffer is created after the id is claimed.
- **Buffer overflow:** when the buffer is full, the command that did not fit is dropped. The buffer then holds only the overflow message, and later commands go in after it.
- **`commit`:** it removes the buffer from the map first and then passes its commands to `result.addAll`. Commands from other threads that arrive at that moment can still land in the removed queue, so they go to the client with it.
- **Discarded buffers:** `discard` also empties the removed buffer, so its commands are released right away.
- **Order of checks:** in `speculate`, `commit` and `discard` the test hook is called before the id is checked, as the spec orders. An invalid id therefore throws after the hook has run, and changes nothing.
