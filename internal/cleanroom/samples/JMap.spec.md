# JMap

Works like the JDK's `jmap -dump`, all in the static initializer: dump the traced JVM's heap to a
file and exit the script with status 0. The file name comes from a `file=<name>` argument on the
BTrace command line; without it the file is `heap.hprof`. After the dump, print a line saying the
heap was dumped, with the file name.

The class comment shows how to pass the argument and explains the file name rules: it must be a
plain file name, without any directory, and end in `.hprof` (the JVM refuses other names), and
BTrace writes the file into a directory it creates under the traced JVM's working directory, not
where the BTrace client runs.
