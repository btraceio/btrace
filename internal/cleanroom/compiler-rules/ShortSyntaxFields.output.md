```java
package io.btrace.compiler;

import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.Attribute;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AnnotationNode;

/**
 * Holds the fields of a short-syntax script while its class is rewritten and writes them out
 * again as {@code public static} fields.
 */
final class ShortSyntaxFields {

  private final List<HeldField> pending = new ArrayList<>();

  ShortSyntaxFields() {}

  /**
   * Starts capturing one field in place of writing it.
   *
   * @return a visitor receiving the rest of the field's events
   */
  FieldVisitor capture(
      int access, String name, String descriptor, String signature, Object value) {
    final HeldField held = new HeldField();
    held.modifiers = access;
    held.memberName = name;
    held.typeDescriptor = descriptor;
    held.genericSignature = signature;
    held.initialValue = value;
    return new FieldVisitor(Opcodes.ASM9) {
      @Override
      public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean isVisible) {
        HeldAnnotation note = new HeldAnnotation();
        note.recorded = new AnnotationNode(Opcodes.ASM9, annotationDescriptor);
        note.runtimeVisible = isVisible;
        held.notes.add(note);
        return note.recorded;
      }

      @Override
      public void visitAttribute(Attribute extra) {
        held.extras.add(extra);
      }

      @Override
      public void visitEnd() {
        pending.add(held);
      }
    };
  }

  /** Writes every queued field to the given visitor, in queue order, as public static. */
  void emitInto(ClassVisitor target) {
    for (HeldField held : pending) {
      int publicStatic =
          (held.modifiers & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED))
              | Opcodes.ACC_PUBLIC
              | Opcodes.ACC_STATIC;
      FieldVisitor written =
          target.visitField(
              publicStatic,
              held.memberName,
              held.typeDescriptor,
              held.genericSignature,
              held.initialValue);
      if (written == null) {
        continue;
      }
      for (HeldAnnotation note : held.notes) {
        AnnotationVisitor av = written.visitAnnotation(note.recorded.desc, note.runtimeVisible);
        if (av != null) {
          note.recorded.accept(av);
        }
      }
      for (Attribute extra : held.extras) {
        written.visitAttribute(extra);
      }
      written.visitEnd();
    }
  }

  /** One captured field. */
  private static final class HeldField {
    int modifiers;
    String memberName;
    String typeDescriptor;
    String genericSignature;
    Object initialValue;
    final List<HeldAnnotation> notes = new ArrayList<>();
    final List<Attribute> extras = new ArrayList<>();
  }

  /** One captured field annotation. */
  private static final class HeldAnnotation {
    AnnotationNode recorded;
    boolean runtimeVisible;
  }
}
```

- The `HeldField` fields are set directly in `capture`. There are no constructors, and the two lists start out empty.
- `visitAnnotation` returns the `AnnotationNode` itself, so the node records every value (plain values, enum constants, arrays and nested annotations). Each annotation is added to the field's list as soon as it starts, so the order seen is kept.
- `visitTypeAnnotation` is not overridden. With no delegate visitor its events are dropped.
- If `written.visitAnnotation` returns `null`, that annotation's values are skipped and the rest of the field is still written.
- `emitInto` does not clear the queue. Calling it twice would write the fields twice.
