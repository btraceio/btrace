# Location

## Role

A mutable value holder for the attributes of a probe's `@Location` annotation. The agent reads
the annotation's attributes from the probe class file and stores them here, because the
annotation itself is not available through reflection at that point. Code elsewhere creates
instances with the no-argument constructor and fills them through the setters.

## API

`public class Location` with a public no-argument constructor and seven read/write properties,
each with a public getter and a public setter (`void`, one parameter of the property's type):

| Property | Getter | Setter | Type | Initial value |
|---|---|---|---|---|
| class | `getClazz` | `setClazz` | `String` | `""` |
| method | `getMethod` | `setMethod` | `String` | `""` |
| type | `getType` | `setType` | `String` | `""` |
| field | `getField` | `setField` | `String` | `""` |
| line | `getLine` | `setLine` | `int` | `0` |
| kind | `getValue` | `setValue` | `io.btrace.core.annotations.Kind` | `Kind.ENTRY` |
| where | `getWhere` | `setWhere` | `io.btrace.core.annotations.Where` | `Where.BEFORE` |

## Behaviour

- Getters return the last value set, or the initial value. Setters store the value as given,
  with no validation and no copying.
- `toString()` returns a single-line, human-readable text that contains the value of each of the
  seven properties. Nothing parses it; the format is free.
- No `equals`/`hashCode` override.

## Acceptance

`TypeUtilsCharacterizationTest.locationDefaultsAndProperties` in `btrace-agent`, and every agent
test that compiles and instruments a probe with `@Location`.
