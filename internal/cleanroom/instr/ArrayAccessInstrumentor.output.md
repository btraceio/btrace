```java
package io.btrace.instr;

import static org.objectweb.asm.Opcodes.AALOAD;
import static org.objectweb.asm.Opcodes.AASTORE;
import static org.objectweb.asm.Opcodes.BALOAD;
import static org.objectweb.asm.Opcodes.BASTORE;
import static org.objectweb.asm.Opcodes.CALOAD;
import static org.objectweb.asm.Opcodes.CASTORE;
import static org.objectweb.asm.Opcodes.DALOAD;
import static org.objectweb.asm.Opcodes.DASTORE;
import static org.objectweb.asm.Opcodes.FALOAD;
import static org.objectweb.asm.Opcodes.FASTORE;
import static org.objectweb.asm.Opcodes.IALOAD;
import static org.objectweb.asm.Opcodes.IASTORE;
import static org.objectweb.asm.Opcodes.LALOAD;
import static org.objectweb.asm.Opcodes.LASTORE;
import static org.objectweb.asm.Opcodes.SALOAD;
import static org.objectweb.asm.Opcodes.SASTORE;

import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;

public class ArrayAccessInstrumentor extends MethodInstrumentor {

  public ArrayAccessInstrumentor(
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
    if (isArrayLoad(opcode)) {
      onBeforeArrayLoad(opcode);
      super.visitInsn(opcode);
      onAfterArrayLoad(opcode);
    } else if (isArrayStore(opcode)) {
      onBeforeArrayStore(opcode);
      super.visitInsn(opcode);
      onAfterArrayStore(opcode);
    } else {
      super.visitInsn(opcode);
    }
  }

  protected void onBeforeArrayLoad(int opcode) {}

  protected void onAfterArrayLoad(int opcode) {}

  protected void onBeforeArrayStore(int opcode) {}

  protected void onAfterArrayStore(int opcode) {}

  protected final boolean locationTypeMismatch(
      Location location, Type arrayType, Type elementType) {
    String t = location.getType();
    if (t.isEmpty()) {
      return false;
    }
    return !t.equals(arrayType.getClassName()) && !t.equals(elementType.getClassName());
  }

  private static boolean isArrayLoad(int opcode) {
    switch (opcode) {
      case IALOAD:
      case LALOAD:
      case FALOAD:
      case DALOAD:
      case AALOAD:
      case BALOAD:
      case CALOAD:
      case SALOAD:
        return true;
      default:
        return false;
    }
  }

  private static boolean isArrayStore(int opcode) {
    switch (opcode) {
      case IASTORE:
      case LASTORE:
      case FASTORE:
      case DASTORE:
      case AASTORE:
      case BASTORE:
      case CASTORE:
      case SASTORE:
        return true;
      default:
        return false;
    }
  }
}
```

- The specification does not give the package of `Location`. I assumed it is in the same package, `io.btrace.instr`, so the file has no import for it. If it lives somewhere else, for example `io.btrace.core.annotations`, add that import.
- I put the opcode classification in private static helper methods that use `switch` statements. This keeps the code Java 8 compatible and adds no new protected or public API.
- `locationTypeMismatch` relies on `location.getType()` never being null, as the specification states, so it does no null check.
