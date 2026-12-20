```java
package io.btrace.instr;

import static org.objectweb.asm.Opcodes.ACC_STATIC;
import static org.objectweb.asm.Opcodes.ACC_SYNCHRONIZED;
import static org.objectweb.asm.Opcodes.MONITORENTER;
import static org.objectweb.asm.Opcodes.MONITOREXIT;

import org.objectweb.asm.MethodVisitor;

/**
 * Method visitor base class allowing subclasses to generate code around monitor acquisition and
 * release, both for explicit monitor instructions and for the implicit monitor of a synchronized
 * method.
 */
public class SynchronizedInstrumentor extends MethodEntryExitInstrumentor {
  protected final boolean isStatic;
  protected final boolean isSyncMethod;

  public SynchronizedInstrumentor(
      ClassLoader cl,
      MethodVisitor mv,
      MethodInstrumentorHelper mHelper,
      String parentClz,
      String superClz,
      int access,
      String name,
      String desc) {
    super(cl, mv, mHelper, parentClz, superClz, access, name, desc);
    isStatic = (access & ACC_STATIC) != 0;
    isSyncMethod = (access & ACC_SYNCHRONIZED) != 0;
  }

  @Override
  public void visitInsn(int opcode) {
    switch (opcode) {
      case MONITORENTER:
        onBeforeSyncEntry();
        super.visitInsn(opcode);
        onAfterSyncEntry();
        break;
      case MONITOREXIT:
        onBeforeSyncExit();
        super.visitInsn(opcode);
        onAfterSyncExit();
        break;
      default:
        super.visitInsn(opcode);
        break;
    }
  }

  @Override
  protected void onMethodEntry() {
    if (isSyncMethod) {
      onAfterSyncEntry();
    }
  }

  @Override
  protected void onMethodReturn(int opcode) {
    onErrorReturn();
  }

  @Override
  protected void onErrorReturn() {
    if (isSyncMethod) {
      onBeforeSyncExit();
    }
  }

  protected void onBeforeSyncEntry() {
    asm.println("before synchronized entry");
  }

  protected void onAfterSyncEntry() {
    asm.println("after synchronized entry");
  }

  protected void onBeforeSyncExit() {
    asm.println("before synchronized exit");
  }

  protected void onAfterSyncExit() {
    asm.println("after synchronized exit");
  }
}
```

- The four hooks print short messages naming the point reached: "before synchronized entry", "after synchronized entry", "before synchronized exit" and "after synchronized exit".
- `visitInsn` uses a classic `switch` statement on the opcode; plain `if` tests would behave the same.
- The overrides of `onMethodEntry`, `onMethodReturn` and `onErrorReturn` do not call the superclass versions. The spec gives their full behaviour, and the base hooks are notification points.
- I added a brief class Javadoc. There is no license header or `@author` tag.
