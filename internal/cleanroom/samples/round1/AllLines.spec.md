# AllLines

Shows line probes. Every time execution reaches a source line in any method of
`java.lang.Thread`, print the traced class name, method name and line number, in a form like
`java.lang.Thread.run:42`. Use one `Kind.LINE` probe that covers every line. The class comment
should tell the reader that a specific line number can be given instead, to fire only there.
