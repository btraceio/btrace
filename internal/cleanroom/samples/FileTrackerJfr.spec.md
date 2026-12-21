# FileTrackerJfr

The same tracing as a file-open tracker (see below), but instead of printing it records a JDK
Flight Recorder event per opened file.

- Declare an event type with the name, label, description, categories and two `STRING` fields
  given below.
- Constructing `java.io.FileInputStream` from a `java.io.File`: when the constructor returns,
  record an event with the file and the mode `input`.
- Constructing `java.io.FileOutputStream` from a `File` and a `boolean`: when the constructor
  returns, record an event with the file and the mode `output`.

Record the file on constructor entry in a `@TLS` field, and create, fill and commit the event
in a handler at the constructor's return, then clear the field; restrict each return handler to
the matching constructor with `type`. The class comment notes that streams created from a
`FileDescriptor` are not reported, and that the events appear in a flight recording of the
traced JVM.

## Names and output text

- `@TLS` field: `openedFile` (`String`), holding the file as text (`str(file)`).
- Entry handlers: `inputStreamOpening(File file)` for `FileInputStream`,
  `outputStreamOpening(File file, boolean append)` for `FileOutputStream`.
- Return handlers: `inputStreamOpened()` and `outputStreamOpened()`.
- Injected field: `recorder` (`JfrService`).
- Event factory field: `openEvents`, with `@Event(name = "sampleFileOpen", label = "File opened
  (BTrace sample)", description = "A file the traced application opened, recorded by a BTrace
  sample script", category = {"BTrace", "Sample scripts"})` and the `STRING` fields `path` and
  `mode`.
- Field values: `path` is the file, `mode` is `input` or `output`.
