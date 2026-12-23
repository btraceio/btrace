# FileTracker

Prints the files a Java application opens.

- Constructing `java.io.FileInputStream` from a `java.io.File`: when the constructor returns,
  print a line saying the file was opened for reading, with the file.
- Constructing `java.io.FileOutputStream` from a `File` and a `boolean` (append): when the
  constructor returns, print a line saying the file was opened for writing, with the file.

Record the file on constructor entry in a per-thread (`@TLS`) field, and print and clear it in a
handler at the constructor's return, so that only constructors that returned normally are
reported. Restrict each return handler to the matching constructor with `type`. The class
comment notes that streams created from a `FileDescriptor` are not reported.
