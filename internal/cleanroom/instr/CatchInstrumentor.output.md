```java
package io.btrace.instr;

import java.util.HashMap;
import java.util.Map;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Type;

/**
 * Method visitor base class that allows subclasses to generate code at the
 * entry point of each exception handler catching a specific exception type.
 */
public class CatchInstrumentor extends MethodInstrumentor {
  private final Map<Label, String> handlerTypes = new HashMap<Label, String>();

  public CatchInstrumentor(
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
  public void visitTryCatchBlock(Label start, Label end, Label handler, String type) {
    if (type != null) {
      handlerTypes.put(handler, type);
    }
    super.visitTryCatchBlock(start, end, handler, type);
  }

  @Override
  public void visitLabel(Label label) {
    super.visitLabel(label);
    String type = handlerTypes.get(label);
    if (type != null) {
      insertFrameReplaceStack(label, Type.getObjectType(type));
      onCatch(type);
    }
  }

  protected void onCatch(String type) {
    asm.println("catch: " + type);
  }
}
```

- Handler labels map to their types in a `HashMap<Label, String>`. A later registration for the same label overwrites the earlier one, so the latest type wins.
- The map entry stays after the label is visited. If the same label were visited again, it would be instrumented again. ASM does not normally visit a label twice, so I kept this simple.
- The default diagnostic message reads `"catch: <internal name>"`.
