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
 * Holds the fields of a short-syntax script while the class is rewritten. It writes them out at
 * the end of the class as {@code public static} fields, keeping their annotations and attributes.
 */
final class ShortSyntaxFields {

  private final List<CapturedField> queue = new ArrayList<CapturedField>();

  ShortSyntaxFields() {}

  /**
   * Records a field in place of writing it.
   *
   * <p>The returned visitor records the field's annotations and attributes. The field joins the
   * queue when the visitor's {@code visitEnd} is called.
   */
  FieldVisitor capture(
      int access, String name, String descriptor, String signature, Object value) {
    final CapturedField field = new CapturedField(access, name, descriptor, signature, value);
    return new FieldVisitor(Opcodes.ASM9) {
      @Override
      public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
        AnnotationNode node = new AnnotationNode(Opcodes.ASM9, annotationDescriptor);
        field.annotations.add(new CapturedAnnotation(node, visible));
        return node;
      }

      @Override
      public void visitAttribute(Attribute attribute) {
        field.attributes.add(attribute);
      }

      @Override
      public void visitEnd() {
        queue.add(field);
      }
    };
  }

  /** Writes every queued field to {@code target}, in queue order, as {@code public static}. */
  void emitInto(ClassVisitor target) {
    for (CapturedField field : queue) {
      int newAccess =
          (field.access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED))
              | Opcodes.ACC_PUBLIC
              | Opcodes.ACC_STATIC;
      FieldVisitor fv =
          target.visitField(newAccess, field.name, field.descriptor, field.signature, field.value);
      if (fv == null) {
        continue;
      }
      for (CapturedAnnotation annotation : field.annotations) {
        AnnotationVisitor av = fv.visitAnnotation(annotation.node.desc, annotation.visible);
        if (av != null) {
          annotation.node.accept(av);
        }
      }
      for (Attribute attribute : field.attributes) {
        fv.visitAttribute(attribute);
      }
      fv.visitEnd();
    }
  }

  /** One annotation recorded on a field, with its visibility. */
  private static final class CapturedAnnotation {
    final AnnotationNode node;
    final boolean visible;

    CapturedAnnotation(AnnotationNode node, boolean visible) {
      this.node = node;
      this.visible = visible;
    }
  }

  /** One recorded field with its annotations and attributes. */
  private static final class CapturedField {
    final int access;
    final String name;
    final String descriptor;
    final String signature;
    final Object value;
    final List<CapturedAnnotation> annotations = new ArrayList<CapturedAnnotation>();
    final List<Attribute> attributes = new ArrayList<Attribute>();

    CapturedField(int access, String name, String descriptor, String signature, Object value) {
      this.access = access;
      this.name = name;
      this.descriptor = descriptor;
      this.signature = signature;
      this.value = value;
    }
  }
}
```

- `emitInto` leaves the queue unchanged afterwards. If it is called a second time, it writes the same fields again; it does not clear the queue.
- A field whose visitor never receives `visitEnd` is not queued and is never written out.
- If `target`'s field visitor returns `null` from `visitAnnotation`, that annotation's values are skipped. The other annotations, attributes and `visitEnd` are still written.
- Type annotations go to the `FieldVisitor` base implementation and are dropped. No delegate is set, so this is the default no-op.
- Annotations and fields are kept in small private nested holder classes. Annotations are held as `AnnotationNode`, which records all value kinds and replays them with `accept`.
