# OnEvent

## Role

Marks a handler that runs when the BTrace client sends an event to the script, for example when
the user presses Ctrl-C in the command-line client and chooses to send an event, or types an
event name.

## Declaration

A public annotation type, runtime retention, target: methods. One member:

| Member | Type | Default |
|---|---|---|
| `value` | `String` | `""` |

## Facts for the documentation

- `value` is the event name the handler answers to. The empty default means the handler answers
  events sent without a name.
- The name may contain references to script arguments in the form `${argName}`; they are
  replaced by the argument values before names are compared.
- The handler takes no parameters.
- Only one handler is called per event: if several handlers declare the same name, one of them
  wins.

## Acceptance

`CoreAnnotationsCharacterizationTest.valuedHandlers` in `btrace-core`.
