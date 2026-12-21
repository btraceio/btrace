Write the properties entries described by the specification below.

# BTrace messages

BTrace is a tool for tracing a running Java program. A user writes a small Java class, the
tracing script, whose annotated static methods (probe handlers) run when the traced program
reaches the places the annotations name. The `btracec` command compiles scripts; the `btrace`
command attaches to a running JVM, compiles and submits a script, and prints what it reports;
the agent (`-javaagent:btrace.jar=<arguments>`) runs scripts inside the JVM.

Because a script runs inside someone else's program, BTrace checks it before running it: in the
compiler, against the source, and in the agent, against the compiled class. Each rule it can
break has a message, shown to the user as the reason the script was rejected (usually after the
file name and line, or the method). A trusted script skips these checks, but that is not part of
these messages.

Write the entries below, in this order, as lines of a Java properties file.

## Form

- One line per entry: `key=text`. No line continuations, no `\n`, no backslashes.
- ASCII only. Do not use `'`, `{` or `}` (the text goes through `java.text.MessageFormat`).
- Error messages: one sentence, no final full stop, starting with a lowercase letter unless it
  starts with a Java name or annotation. Say what is not allowed or what is required, in terms of
  the script, plainly; at most 90 characters.
- Usage lines: at most 76 characters.

## Error messages

The script, as a whole:

- `btrace.program.should.be.class`: the script is declared as an interface, an enum or an
  annotation type; it has to be a class.
- `not.a.btrace.program`: the script class does not carry the `@BTrace` annotation.
- `class.should.be.public`: the script class is not public; it has to be.
- `object.superclass.required`: the script class extends some class; it may only extend
  `java.lang.Object`, the default.
- `no.interface.implementation`: the script class implements an interface; it may not.
- `no.outer.class`: the compiled script class is itself declared inside another class or inside
  a method; it has to be a top-level class.
- `no.nested.class`: the script declares a class inside its class (nested or inner).
- `no.local.class`: the script declares a class inside a method.

Probe handler methods:

- `return.type.should.be.void`: a probe handler method returns a value; it has to be declared
  `void`.
- `method.should.be.public`: a probe handler method (a static method with a probe annotation) is
  not public; it has to be.
- `no.synchronized.methods`: a probe handler method is declared `synchronized`; it may not be.

Code inside the script:

- `no.asserts`: the script uses an `assert` statement.
- `no.catch`: the script catches an exception (a `catch` clause or exception handler).
- `no.throw`: the script throws an exception (a `throw` statement).
- `no.try`: the script uses a `try` statement in any form (with `catch`, with `finally`, or with
  resources).
- `no.while.loop`: the script uses a `while` loop.
- `no.do.while`: the script uses a `do`/`while` loop.
- `no.for.loop`: the script uses a classic `for` loop (with initializer, condition and update).
- `no.enhanced.for`: the script uses a for-each loop (`for (T x : items)`).
- `no.loops`: the compiled script contains a loop, that is, a jump back to an earlier instruction
  (found by the agent in the bytecode, whatever source construct produced it).
- `no.array.creation`: the script creates an array.
- `no.synchronized.blocks`: the script uses a `synchronized` block.
- `no.assignment`: the script writes to a field of an object, to a static field of another
  class, or to an array element; it may only change its own static fields, so that it cannot
  change the state of the traced program.
- `no.class.literals`: the script uses a class literal (`Foo.class`).
- `no.other`: the script uses a kind of statement or expression the checker does not accept and
  has no specific message for.

## Usage lines

These are lines of the help text the commands print. Write only the text described; another part
of the help text, written separately, supplies the indentation and the option names in front of
the option descriptions.

`btracec` (compiles scripts):

- `usage.btracec.synopsis`: the first line of the `btracec` help. Starts with `Usage: btracec `
  and shows that the command takes options and then one or more script source files.
- `usage.btracec.options.intro`: a line that introduces the list of options that follows; ends
  with `:`.
- `usage.btracec.classpath`: the description of `-classpath <path>`: the class path used when
  compiling the scripts, that is, where the classes the scripts refer to are found. It defaults
  to the current directory. At most 56 characters.
- `usage.btracec.cp`: the description of `-cp <path>`, which is the same option as
  `-classpath`. At most 56 characters.

`btrace` (attaches to a JVM and runs a script):

- `usage.btrace.synopsis`: the first line of the `btrace` help. Starts with `Usage: btrace ` and
  shows, in this order: options; the JVM to attach to (`<pid>`, explained in the next help line,
  which is written separately); the script, either a Java source file or a compiled `.class`
  file; and arguments passed on to the script.
- `usage.btrace.options.intro`: a line that introduces the list of options that follows; ends
  with `:`.
- `usage.btrace.classpath`: the description of `-classpath <path>`: the class path used when
  compiling the script; defaults to the current directory. At most 50 characters.
- `usage.btrace.cp`: the description of `-cp <path>`, the same option as `-classpath`. At most
  50 characters.

The agent:

- `usage.agent.arguments.intro`: follows the line
  `Usage: java -javaagent:btrace.jar=<arguments> <main class> <application arguments>` and
  explains that `<arguments>` is a single comma-separated list of `name=value` entries, then
  introduces the list of names that follows; ends with `:`.
- `usage.agent.debug`: the description of the `debug` argument: `true` turns on the agent's
  debug output. At most 58 characters.
- `usage.agent.dumpClasses`: the description of `dumpClasses`: `true` makes the agent write
  every class it instrumented to a `.class` file. At most 58 characters.
- `usage.agent.dumpDir`: the description of `dumpDir`: the directory those `.class` files are
  written to. At most 58 characters.
- `usage.agent.help`: the description of `help`: prints this help text. At most 58 characters.


## Environment (batch 15)

- The entries go into `messages.properties`, the message catalogue of BTrace, read with
  `java.util.Properties` (ISO-8859-1) and formatted with `java.text.MessageFormat`.
- The rest of the catalogue, written separately, uses a plain style: error messages start with a
  lowercase letter and have no final full stop. In the `btrace` and `btracec` help, option
  descriptions start with a capital letter; in the agent help they start with a lowercase letter
  (for example `boolean flag to enable trusted mode`). Neither has a final full stop.
