```java
package io.btrace.instr;

import static org.objectweb.asm.Opcodes.CHECKCAST;
import static org.objectweb.asm.Opcodes.INSTANCEOF;

import org.objectweb.asm.MethodVisitor;

/**
 * Method visitor that lets subclasses emit code immediately before and after each type check
 * instruction ({@code instanceof} and {@code checkcast}) in the instrumented method.
 */
public class TypeCheckInstrumentor extends MethodInstrumentor {

  public TypeCheckInstrumentor(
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
  public void visitTypeInsn(int opcode, String desc) {
    if (opcode == CHECKCAST || opcode == INSTANCEOF) {
      onBeforeTypeCheck(opcode, desc);
      super.visitTypeInsn(opcode, desc);
      onAfterTypeCheck(opcode, desc);
    } else {
      super.visitTypeInsn(opcode, desc);
    }
  }

  protected void onBeforeTypeCheck(int opcode, String desc) {
    asm.println("before type check for " + desc);
  }

  protected void onAfterTypeCheck(int opcode, String desc) {
    asm.println("after type check for " + desc);
  }
}
```

- The default hook messages are "before type check for <type>" and "after type check for <type>". They do not say whether the instruction was a `checkcast` or an `instanceof`.
- Only `CHECKCAST` and `INSTANCEOF` are tested explicitly. Every other opcode goes straight to the superclass with no hooks.
- I added a short class Javadoc. There is no license header and no `@author` tag.
