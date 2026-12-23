# ShortSyntaxFields

Package `io.btrace.compiler`. Declared `final class ShortSyntaxFields` (package-private), with a
no-argument constructor.

Used by the class rewriter that runs after javac (an ASM `ClassVisitor`) on a script written in
short syntax: a class without access modifier whose fields are declared without `static`. Such a
script's fields must end up `public static`. The rewriter does not pass the fields through as it
reads them: it hands each one to this class and has them all written out, changed, when the class
ends.

## Methods

`FieldVisitor capture(int access, String name, String descriptor, String signature, Object
value)`: called in place of writing a field. Returns a visitor (ASM 9 API) for the rest of that
field's events. It records:

- each annotation on the field, with its type descriptor, its visibility (the `visible` flag) and
  all of its values, of every kind ASM reports: plain values, enum constants, arrays and nested
  annotations (`org.objectweb.asm.tree.AnnotationNode` records all of this and replays it with
  `accept`);
- each non-standard attribute (`visitAttribute`).

Type annotations need not be kept. The field is added to the queue, after those captured before
it, when its visitor's `visitEnd` is called.

`void emitInto(ClassVisitor target)`: writes every queued field to `target`, in queue order:

1. `target.visitField(newAccess, name, descriptor, signature, value)`, where `newAccess` is the
   recorded access with `ACC_PRIVATE` and `ACC_PROTECTED` cleared and `ACC_PUBLIC` and
   `ACC_STATIC` set; every other flag (for example `ACC_FINAL`) stays. If it returns `null`, go on
   with the next field.
2. Each recorded annotation, in the order seen, with its recorded visibility and all its values.
3. Each recorded attribute, in the order seen.
4. `visitEnd()`.

## Names

- Field: `pending`, the queue (a `java.util.List<HeldField>`).
- Nested types, both `private static final`:
  - `HeldField`, one captured field, with the fields `modifiers` (the access flags),
    `memberName`, `typeDescriptor`, `genericSignature`, `initialValue`, `notes` (a
    `List<HeldAnnotation>`) and `extras` (a `List<Attribute>`);
  - `HeldAnnotation`, one captured annotation, with the fields `recorded` (the `AnnotationNode`)
    and `runtimeVisible` (the visibility flag).
- `capture` returns an anonymous `FieldVisitor`; it keeps the field being captured in a local
  `held`. In its methods the parameters are `annotationDescriptor` and `isVisible`
  (`visitAnnotation`) and `extra` (`visitAttribute`).
- In `emitInto`: the visitor `visitField` returns is `written`, the new access `publicStatic`,
  and the loop variables are `held`, `note` and `extra`.

## Tests that must pass

`btrace-compiler`: `SourceRulesCharacterizationTest` (the short-syntax field cases),
`PostprocessorDslRewriteTest` and the module's other tests, through `Postprocessor`.
