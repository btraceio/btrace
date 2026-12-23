# JStack

Works like the JDK's `jstack` tool, all in the static initializer: print any deadlocked threads
(without their stacks), then the stacks of all threads, then exit the script with status 0.
