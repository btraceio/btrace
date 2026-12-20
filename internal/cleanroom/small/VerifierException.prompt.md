Write the Java source file for the class `io.btrace.core.VerifierException` described by the specification below.

# VerifierException

Package `io.btrace.core`.

## Role

The unchecked exception the BTrace script verifier throws when a compiled class is not an
acceptable BTrace script (for example because it uses a construct scripts may not use).

## Declaration

`public class VerifierException extends RuntimeException` (not final), with exactly two public
constructors:

| Constructor | Behaviour |
|---|---|
| `VerifierException(String msg)` | message `msg`, no cause |
| `VerifierException(Throwable cause)` | the given cause; the message is the one `RuntimeException(Throwable)` produces |

## Acceptance

`CoreSmallClassesCharacterizationTest.verifierException` in `btrace-core`.

## Environment (common to batch 4)

- Language level: Java 8. No `var`, no switch expressions, no records, no text blocks.
- Write no license header and no `@author` tag; the build adds the header. Formatting is applied
  by google-java-format afterwards.
- The package of each class is given in its specification. Other code calls these classes, so
  every public, protected and package-private declaration listed is exact. Private members are
  free; add no other non-private members.
- Each public type and each public or protected member gets a short Javadoc comment. In Javadoc
  code examples, never start a line with `@`.
- Only the Java standard library is available (including `javax.tools` for the compiler class).
