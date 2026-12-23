# BTrace

## Role

Marks a class as a BTrace script. The compiler and the agent accept a class as a script only when
it carries this annotation.

## Declaration

A public annotation type, runtime retention, target: types (classes). Members, in this order:

| Member | Type | Default | Notes |
|---|---|---|---|
| `name` | `String` | `""` | |
| `description` | `String` | `""` | |
| `unsafe` | `boolean` | `false` | carries `@Deprecated` |
| `trusted` | `boolean` | `false` | |

## Facts for the documentation

- `name`: an optional name for the script. The agent no longer uses it (it once named a JMX bean
  for the script); it is kept so that existing scripts still compile.
- `description`: optional free text that says what the script does. Not used by the agent.
- `trusted`: when `true` the script asks to run without the safety checks that normally restrict
  what a script may do. The compiler then skips those checks. An agent that does not allow trusted
  scripts rejects such a script with an error instead of loading it. In source, only the literal
  values `true` and `false` are understood.
- `unsafe`: the old name of `trusted`, with the same effect. Deprecated; the documentation should
  point to `trusted` with a `{@link}`, as a normal `@deprecated` Javadoc tag on the member.

## Acceptance

`CoreAnnotationsCharacterizationTest.btrace` in `btrace-core`.
