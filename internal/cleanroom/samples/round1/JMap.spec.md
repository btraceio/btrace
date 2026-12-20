# JMap

Works like the JDK's `jmap -dump`, all in the static initializer: dump the traced JVM's heap to a
file and exit the script with status 0. The file name comes from a `file=<name>` argument on the
BTrace command line; without it the file is `heap.bin`. After the dump, print a line saying where
the heap was written. The class comment shows how to pass the argument.
