# FileTrackerJfr

The same tracing as a file-open tracker (see below), but instead of printing it records a JDK
Flight Recorder event per opened file.

- Declare an event type with name `fileEvent`, a label and description that describe it as a
  BTrace sample file event, categories `btrace` and `samples`, and two `STRING` fields:
  `fileName` and `operation`.
- Constructing `java.io.FileInputStream` from a `java.io.File`: when the constructor returns,
  record an event with the file name and the operation `read`.
- Constructing `java.io.FileOutputStream` from a `File` and a `boolean`: when the constructor
  returns, record an event with the file name and the operation `write`.

Record the file name on constructor entry in a `@TLS` field, and create, fill and commit the event
in a handler at the constructor's return, then clear the field; restrict each return handler to
the matching constructor with `type`. The class comment notes that streams created from a
`FileDescriptor` are not reported, and that the events appear in a flight recording of the
traced JVM.
