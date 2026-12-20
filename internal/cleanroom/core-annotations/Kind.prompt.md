Write the Java source file for the type `io.btrace.core.annotations.Kind` described by the specification below.

# Kind

## Role

The kinds of place in a probed method where an `@OnMethod` handler can be called. Used as
`Location.value()`. Each kind also decides which values the handler's parameters can receive.

## Declaration

A public enum with exactly these seventeen constants, in this order, and no other members:

`ARRAY_GET`, `ARRAY_SET`, `CALL`, `CATCH`, `CHECKCAST`, `ENTRY`, `ERROR`, `FIELD_GET`,
`FIELD_SET`, `INSTANCEOF`, `LINE`, `NEW`, `NEWARRAY`, `RETURN`, `SYNC_ENTRY`, `SYNC_EXIT`, `THROW`

## Facts for the documentation

Rules common to every kind (worth stating once, on the enum):

- `@Self` receives the instance the probed method runs on, or `null` in a static method.
- `@ProbeClassName` receives the name of the class the probed method belongs to, and
  `@ProbeMethodName` the probed method's name.
- These three are available at every kind.
- A handler may leave out any value it does not need; parameters are matched by their annotation
  and, for unannotated ones, by their order.
- `AnyType` can stand for a parameter type the handler does not want to name.

Per kind. "Plain" lists the unannotated parameters, in order; the other columns list what the
annotated parameters receive. "After only" means the value is available only with
`where = Where.AFTER`.

| Kind | Fires at | Plain | `@TargetInstance` | Other |
|---|---|---|---|---|
| `ARRAY_GET` | reading an array element | the index (`int`) | the array | `@Return`: the element read (after only) |
| `ARRAY_SET` | writing an array element | the index (`int`), then the value written | the array | |
| `CALL` | a call made from the probed method to a method selected by `Location.clazz`, `method` and `type` | the arguments of the call, in order; or a single `AnyType[]` holding all of them | the object the method is called on, `null` for a static method | `@TargetMethodOrField`: the called method's name; `@Return`: the call's result (after only); `@Duration`: the time the call took, in nanoseconds (after only) |
| `CATCH` | the start of an exception handler (catch block) | | the caught exception | |
| `CHECKCAST` | a cast | the name of the type cast to (`String`) | the object being cast | |
| `ENTRY` | the start of the probed method | the arguments of the probed method, in order; or a single `AnyType[]` holding all of them | | |
| `ERROR` | the probed method ending because an exception was thrown out of it | | the exception | `@Duration`: the time the method ran, in nanoseconds |
| `FIELD_GET` | reading a field selected by `Location.clazz` and `field` | | the object owning the field, `null` for a static field | `@TargetMethodOrField`: the field's name; `@Return`: the value read (after only) |
| `FIELD_SET` | writing such a field | the value written | the object owning the field, `null` for a static field | `@TargetMethodOrField`: the field's name |
| `INSTANCEOF` | an `instanceof` test | the name of the type tested against (`String`) | the object being tested | |
| `LINE` | reaching the source line `Location.line`, or every line when it is `-1` | the line number (`int`) | | |
| `NEW` | creating an object of a class selected by `Location.clazz` | the class name of the new object (`String`) | | `@Return`: the new object (after only) |
| `NEWARRAY` | creating an array whose element type `Location.clazz` selects | the element type's name (`String`), then the number of dimensions (`int`) | | `@Return`: the new array (after only) |
| `RETURN` | each normal return from the probed method | the arguments of the probed method, in order; or a single `AnyType[]` holding all of them | | `@Return`: the returned value (not for `void` methods); `@Duration`: the time the method ran, in nanoseconds |
| `SYNC_ENTRY` | entering a synchronized block, or a synchronized method | | the lock object | |
| `SYNC_EXIT` | leaving a synchronized block, or a synchronized method | | the lock object | |
| `THROW` | a `throw` statement in the probed method | | the exception about to be thrown | |

More facts:

- At `CATCH`, `ERROR` and `THROW` the exception may instead be taken by an unannotated parameter
  of type `java.lang.Throwable`: when no parameter is annotated `@TargetInstance`, the last
  unannotated `Throwable` parameter receives it.
- `LINE` is limited to the methods `@OnMethod` selects. javac places the code of some lines in
  generated or special methods: a lambda's body in `lambda$<enclosing method>$<number>`, instance
  field initializers in `<init>`, static initializers in `<clinit>`. To reach those lines the
  `@OnMethod` selection must include that method too (a regular expression naming both the method
  and its lambdas does it), or `method` must be left empty so that the whole class is covered.

## Acceptance

`CoreAnnotationsCharacterizationTest.kindConstantsInOrder` and `enumsDeclareNoExtraMembers` in
`btrace-core`.

## Environment (common to batch 2)

- Language level: Java 8.
- Package: `io.btrace.core.annotations`. Write no license header and no `@author` tag; the build
  adds the header. Formatting is applied by google-java-format afterwards.
- These types are the public API that BTrace scripts are compiled against. Scripts already
  compiled refer to every type, member and constant by name and read the defaults from the class
  file, so the declarations given in each specification are exact: same names, same member types,
  same defaults, same retention and target, same order of enum constants. Add no other members,
  annotations, interfaces, fields or methods.
- Every type and every member gets a Javadoc comment written for script authors. The comments
  are the only part of these files that is free; write them from the facts in the specification.
  Plain HTML and `{@code}`, `{@link}`, `{@linkplain}` tags are fine; the Javadoc tool must accept
  them (no self-closing tags, headings must not skip levels within a comment).
- Other types that exist and may be linked from Javadoc:
  - in `io.btrace.core.annotations`: the parameter annotations `Self`, `ProbeClassName`,
    `ProbeMethodName`, `Return`, `Duration`, `TargetInstance`, `TargetMethodOrField`; the
    annotation `Level` (an instrumentation-level expression); and the types described in this
    batch (`BTrace`, `Kind`, `Location`, `OnError`, `OnEvent`, `OnExit`, `OnLowMemory`,
    `OnMethod`, `OnTimer`, `TLS`, `Where`).
  - `io.btrace.core.types.AnyType`: a placeholder type a handler parameter can use to accept a
    value of any type.

## Terms

- A *script* is a Java class annotated `@BTrace`. Its static methods annotated with one of the
  `On...` annotations are *handlers*. The BTrace agent loads the script into a running JVM and
  calls the handlers when the described event happens.
- The *probed method* is a method of the application that `@OnMethod` selects. The handler code
  is inserted into it at the place `@Location` describes.
- *Unannotated parameters* of a handler are the parameters that carry none of the parameter
  annotations listed above.
