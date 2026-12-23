```java
package io.btrace.instr;

import static org.objectweb.asm.Opcodes.ARETURN;
import static org.objectweb.asm.Opcodes.DRETURN;
import static org.objectweb.asm.Opcodes.FRETURN;
import static org.objectweb.asm.Opcodes.IRETURN;
import static org.objectweb.asm.Opcodes.LRETURN;
import static org.objectweb.asm.Opcodes.RETURN;

import org.objectweb.asm.MethodVisitor;

/**
 * Method visitor base class that lets subclasses generate code immediately
 * before each normal return instruction of the instrumented method.
 */
public class MethodReturnInstrumentor extends MethodEntryInstrumentor {

  public MethodReturnInstrumentor(
      ClassLoader cl,
      MethodVisitor mv,
      MethodInstrumentorHelper mHelper,
      String parentClz,
      String superClz,
      int access,
      String name,
      String desc) {
    super(cl, mv, mHelper, parentClz, superClz, access, name, desc);
  }

  @Override
  public void visitInsn(int opcode) {
    if (isReturn(opcode)) {
      onMethodReturn(opcode);
    }
    super.visitInsn(opcode);
  }

  /**
   * Hook called immediately before a normal return instruction is emitted.
   *
   * @param opcode the return instruction about to execute
   */
  protected void onMethodReturn(int opcode) {
    asm.println("leaving " + getName() + getDescriptor());
  }

  private static boolean isReturn(int opcode) {
    switch (opcode) {
      case IRETURN:
      case LRETURN:
      case FRETURN:
      case DRETURN:
      case ARETURN:
      case RETURN:
        return true;
      default:
        return false;
    }
  }
}
```

- The default diagnostic message reads `"leaving " + name + descriptor` (for example `leaving foo(I)V`).
- I check for a return opcode with a private static helper that uses a `switch` over the six return opcodes. I used this instead of a range check on the opcode values so the code reads clearly.
- There is no class-level state, and no ASM types are imported beyond `MethodVisitor` and the static `Opcodes` constants, because none are needed.
