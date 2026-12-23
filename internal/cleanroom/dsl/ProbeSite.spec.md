# ProbeSite

Package `io.btrace`. Declaration: `final class ProbeSite`, with a private no-argument constructor
and the two static methods below.

## Purpose

A tracing script's handler method runs when a traced method reaches a tracing point; the handler
is called from that traced method. Scripts ask "which method, and which source line, called my
handler?". `io.btrace.BTrace` answers with these helpers by looking a fixed number of counted
frames up the current thread's stack.

BTrace defines the classes that hold handler methods in the package `io.btrace.runtime.auxiliary`
(and its subpackages). Depending on the JVM, frames of those classes appear in a stack trace or
are left out of it. So that the answer is the same either way, they are never counted.

## Counting frames

Use `Thread.currentThread().getStackTrace()`. On the JVMs BTrace supports, the first element of
that array describes `getStackTrace` itself and the second the method that called it (here, the
helper below). Frames that the JVM omits from that array, such as its internal method-handle
frames, are not counted. Frames whose class name (`StackTraceElement.getClassName()`) starts with
`io.btrace.runtime.auxiliary.` are skipped as well: they are neither counted nor returned.

`depth` counts from the method that called the helper: depth 0 is that calling method, depth 1
its caller, depth 2 the caller's caller, and so on. A negative `depth` is treated as 0.

## `static String methodName(int depth)`

The method name (as `StackTraceElement.getMethodName()` reports it, without class name or
signature) of the frame at `depth`, or `null` when the stack is not that deep.

## `static int lineNumber(int depth)`

The source line number (as `StackTraceElement.getLineNumber()` reports it, including its own
negative values for unknown or native frames) of the frame at `depth`, or `-1` when the stack is
not that deep.

## Acceptance

`ProbeSiteTest` in `btrace-core`.
