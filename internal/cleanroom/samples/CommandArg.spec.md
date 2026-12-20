# CommandArg

Shows passing arguments to a script from the BTrace command line. The user starts the script
with an argument `thread=<name>`. On entry to `java.lang.Thread.run()`, if the current thread's
name equals the given name, print a line saying that thread has started. The class comment shows
how to pass the argument, for example `btrace <pid> CommandArg.java thread=main`.
