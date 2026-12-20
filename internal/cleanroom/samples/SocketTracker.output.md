```java
import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Return;
import io.btrace.core.annotations.TLS;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.nio.channels.SocketChannel;

import static io.btrace.core.BTraceUtils.*;

/**
 * Tracks server sockets in the traced application. It reports when a server
 * socket is created, when it is bound to an address and when it accepts a
 * client connection. Both classic {@code java.net.ServerSocket} and NIO server
 * socket channels ({@code sun.nio.ch.ServerSocketChannelImpl}) are covered.
 * <p>
 * The sample also shows how handlers can share code. A handler must not call
 * another handler, so the common printing code is placed in
 * {@code private static} helper methods that several handlers call.
 * <p>
 * Run it by attaching BTrace to a running Java process, for example
 * {@code btrace <pid> SocketTracker.java}, and then let the application open
 * server sockets and accept connections.
 */
@BTrace
public class SocketTracker {

    /* Port passed to the ServerSocket constructor on this thread; -1 means "no port". */
    @TLS
    private static int port = -1;

    /* Bind address passed to the ServerSocket constructor on this thread. */
    @TLS
    private static InetAddress inetAddr;

    /* Address passed to bind(...) on this thread. */
    @TLS
    private static SocketAddress sockAddr;

    /*
     * ServerSocket(int port, int backlog, InetAddress bindAddr): remember the
     * port and the address so the return handler can report them.
     */
    @OnMethod(
        clazz = "java.net.ServerSocket",
        method = "<init>"
    )
    public static void onServerSocket(int p, int backlog, InetAddress bindAddr) {
        port = p;
        inetAddr = bindAddr;
    }

    /*
     * Return from the same constructor overload: report what was recorded on
     * entry, then reset the per-thread values.
     */
    @OnMethod(
        clazz = "java.net.ServerSocket",
        method = "<init>",
        type = "void (int, int, java.net.InetAddress)",
        location = @Location(Kind.RETURN)
    )
    public static void onServerSocketReturn() {
        if (port != -1) {
            println("server socket created at port " + str(port));
            port = -1;
        }
        if (inetAddr != null) {
            println("server socket created at " + str(inetAddr));
            inetAddr = null;
        }
    }

    /* ServerSocket.bind(SocketAddress, int): remember the address. */
    @OnMethod(
        clazz = "java.net.ServerSocket",
        method = "bind"
    )
    public static void onBind(SocketAddress addr, int backlog) {
        sockAddr = addr;
    }

    /* Return from ServerSocket.bind(SocketAddress, int). */
    @OnMethod(
        clazz = "java.net.ServerSocket",
        method = "bind",
        type = "void (java.net.SocketAddress, int)",
        location = @Location(Kind.RETURN)
    )
    public static void onBindReturn() {
        printBinding();
    }

    /* ServerSocketChannelImpl.bind(SocketAddress, int): remember the address. */
    @OnMethod(
        clazz = "sun.nio.ch.ServerSocketChannelImpl",
        method = "bind"
    )
    public static void onChannelBind(SocketAddress addr, int backlog) {
        sockAddr = addr;
    }

    /* Return from ServerSocketChannelImpl.bind(SocketAddress, int). */
    @OnMethod(
        clazz = "sun.nio.ch.ServerSocketChannelImpl",
        method = "bind",
        type = "java.nio.channels.ServerSocketChannel (java.net.SocketAddress, int)",
        location = @Location(Kind.RETURN)
    )
    public static void onChannelBindReturn() {
        printBinding();
    }

    /* ServerSocket.accept() returned a connected client socket. */
    @OnMethod(
        clazz = "java.net.ServerSocket",
        method = "accept",
        location = @Location(Kind.RETURN)
    )
    public static void onAcceptReturn(@Return Socket sock) {
        printAccepted(sock);
    }

    /* ServerSocketChannelImpl.accept() returned a client channel (or null). */
    @OnMethod(
        clazz = "sun.nio.ch.ServerSocketChannelImpl",
        method = "accept",
        location = @Location(Kind.RETURN)
    )
    public static void onChannelAcceptReturn(@Return SocketChannel channel) {
        printAccepted(channel);
    }

    /* ServerSocketChannelImpl.socket() returned the channel's ServerSocket. */
    @OnMethod(
        clazz = "sun.nio.ch.ServerSocketChannelImpl",
        method = "socket",
        location = @Location(Kind.RETURN)
    )
    public static void onSocketReturn(@Return ServerSocket ssock) {
        println("server socket created: " + str(ssock));
    }

    /* Shared by both bind return handlers: report the address and clear it. */
    private static void printBinding() {
        if (sockAddr != null) {
            println("server socket bound to " + str(sockAddr));
            sockAddr = null;
        }
    }

    /* Shared by both accept return handlers: report the accepted connection. */
    private static void printAccepted(Object conn) {
        if (conn != null) {
            println("client connection accepted: " + str(conn));
        }
    }
}
```

Choices I made:
- The entry handlers have no `type`. Their parameter list already selects the right overload. The return handlers use `type`, as the specification asks.
- I gave the `ServerSocketChannelImpl.bind` return handler the signature `java.nio.channels.ServerSocketChannel (java.net.SocketAddress, int)`.
- Both bind paths share one `@TLS` address field, because the values are per thread and the entry and return calls on a thread are paired.
- On return from the constructor, the port is reset to `-1` and the address to `null`, but only when a value was recorded.
- The accept and `socket()` return handlers have no `type`. Each method has only one no-argument overload, and the `@Return` parameter type already restricts them.
- Every value is turned into text with `str(...)` before it is joined with `+`.
