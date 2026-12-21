```properties
btrace.program.should.be.class=the script must be a class, not an interface, enum or annotation type
not.a.btrace.program=the script class must be annotated with @BTrace
class.should.be.public=the script class must be public
object.superclass.required=the script class must not extend any class other than java.lang.Object
no.interface.implementation=the script class must not implement any interface
no.outer.class=the script class must be a top-level class, not declared inside a class or method
no.nested.class=the script must not declare nested or inner classes
no.local.class=the script must not declare classes inside methods
return.type.should.be.void=probe handler methods must be declared void
method.should.be.public=probe handler methods must be public
no.synchronized.methods=probe handler methods must not be synchronized
no.asserts=the script must not use assert statements
no.catch=the script must not catch exceptions
no.throw=the script must not throw exceptions
no.try=the script must not use try statements
no.while.loop=the script must not use while loops
no.do.while=the script must not use do-while loops
no.for.loop=the script must not use for loops
no.enhanced.for=the script must not use for-each loops
no.loops=the script must not contain loops
no.array.creation=the script must not create arrays
no.synchronized.blocks=the script must not use synchronized blocks
no.assignment=the script may only assign to its own static fields, not other fields or array elements
no.class.literals=the script must not use class literals
no.other=the script uses a statement or expression that is not allowed
usage.btracec.synopsis=Usage: btracec [options] <script file>...
usage.btracec.options.intro=Options:
usage.btracec.classpath=Class path for compiling; defaults to current directory
usage.btracec.cp=Same as -classpath
usage.btrace.synopsis=Usage: btrace [options] <pid> <script.java|script.class> [script arguments]
usage.btrace.options.intro=Options:
usage.btrace.classpath=Compile class path; defaults to current directory
usage.btrace.cp=Same as -classpath
usage.agent.arguments.intro=<arguments> is one comma-separated list of name=value pairs, with these names:
usage.agent.debug=If true, print debug output from the agent
usage.agent.dumpClasses=If true, write each instrumented class to a .class file
usage.agent.dumpDir=Directory the instrumented .class files are written to
usage.agent.help=Print this help text
```

- I used "must" / "must not" for every error message so the rejection reasons read the same way. `no.other` does not name the construct, because the checker has no specific message for it.
- `no.assignment` states what is allowed (the script's own static fields) and then what is not. This keeps it within 90 characters.
- `no.for.loop` says only "for loops". The separate `no.enhanced.for` message covers for-each loops, so the two are not confused.
- The synopses use `[options]` for optional parts and `<...>` for required parts. `<script file>...` means one or more files. `<script.java|script.class>` shows the two kinds of script file.
- Both options intro lines are just "Options:".
- The `btrace` classpath description is shortened to "Compile class path" to stay within 50 characters. The `btracec` one has room to say "Class path for compiling".
- The agent descriptions for `debug` and `dumpClasses` start with "If true," to show that the value is `true`.
