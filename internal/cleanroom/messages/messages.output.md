```properties
btrace.program.should.be.class=the script must be a class, not an interface, enum or annotation type
not.a.btrace.program=the script class must have the @BTrace annotation
class.should.be.public=the script class must be public
object.superclass.required=the script class must not extend any class other than java.lang.Object
no.interface.implementation=the script class must not implement any interface
no.outer.class=the script class must be a top-level class, not declared inside a class or method
no.nested.class=the script must not declare a class inside its class
no.local.class=the script must not declare a class inside a method
return.type.should.be.void=probe handler methods must be declared void
method.should.be.public=probe handler methods must be public
no.synchronized.methods=probe handler methods must not be synchronized
no.asserts=assert statements are not allowed in the script
no.catch=catching exceptions is not allowed in the script
no.throw=throwing exceptions is not allowed in the script
no.try=try statements are not allowed in the script
no.while.loop=while loops are not allowed in the script
no.do.while=do-while loops are not allowed in the script
no.for.loop=for loops are not allowed in the script
no.enhanced.for=for-each loops are not allowed in the script
no.loops=loops are not allowed in the script
no.array.creation=creating arrays is not allowed in the script
no.synchronized.blocks=synchronized blocks are not allowed in the script
no.assignment=the script may assign only to its own static fields, not other fields or array elements
no.class.literals=class literals are not allowed in the script
no.other=this statement or expression is not allowed in the script
usage.btracec.synopsis=Usage: btracec [options] <script file>...
usage.btracec.options.intro=Options:
usage.btracec.classpath=Class path for compiling; default: current directory
usage.btracec.cp=Same as -classpath
usage.btrace.synopsis=Usage: btrace [options] <pid> <script.java|script.class> [script arguments]
usage.btrace.options.intro=Options:
usage.btrace.classpath=Class path for compiling; default: current dir
usage.btrace.cp=Same as -classpath
usage.agent.arguments.intro=<arguments> is a comma-separated list of name=value pairs; the names are:
usage.agent.debug=true to turn on debug output from the agent
usage.agent.dumpClasses=true to write each instrumented class to a .class file
usage.agent.dumpDir=directory the dumped .class files are written to
usage.agent.help=print this help text
```

- Error messages say what the script must or must not do. The code-construct rules all use the same pattern: "... are not allowed in the script".
- `no.loops` uses the same wording as the source-level loop messages and does not mention bytecode. A user reading it only needs to know that loops are forbidden.
- `no.other` says "this statement or expression". The message usually follows a file and line, so "this" points at the offending code.
- `no.class.literals` leaves out the `Foo.class` example, so the message stays short and general.
- The synopses use the usual conventions: `[...]` marks optional parts and `...` means "one or more". The `btrace` script is shown as `<script.java|script.class>` to cover both forms and stay within 76 characters.
- Both options intros are just `Options:`.
- The `-classpath` descriptions say "Class path for compiling", which implies where referenced classes are found. Because of the 50-character limit, the `btrace` version shortens "directory" to "dir".
- The agent descriptions start in lowercase and begin with `true to ...` for the boolean flags, following the catalogue example.
