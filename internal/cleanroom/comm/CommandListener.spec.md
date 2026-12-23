# CommandListener

## Role

A callback that receives commands as they arrive from the other side of a connection.

## Declaration

`public interface CommandListener` with one method:
`void onCommand(Command cmd) throws java.io.IOException`.

## Acceptance

`CommCommandsCharacterizationTest.apiSurface` and `checkedExceptionsOfReadAndWrite`.
