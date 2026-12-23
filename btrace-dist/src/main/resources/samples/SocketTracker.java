/*
 * Copyright (c) 2026, Jaroslav Bachorik <j.bachorik@btrace.io>.
 * All rights reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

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

import static io.btrace.BTrace.println;
import static io.btrace.BTrace.str;

/**
 * Tracks server sockets in the traced application. It reports when server sockets
 * are created and bound, and when client connections are accepted. Both kinds of
 * server socket are covered: classic {@code java.net.ServerSocket} and NIO server
 * socket channels ({@code sun.nio.ch.ServerSocketChannelImpl}).
 *
 * <p>The sample also shows how handlers can share code. One handler may not call
 * another, so the common code is placed in {@code private static} helper methods.
 * The bind and accept handlers for both socket kinds call these helpers.
 *
 * <p>The script needs no extensions and no special permissions. Attach it to any
 * application that opens server sockets, for example a web server.
 */
@BTrace
public class SocketTracker {

    // Port passed to the ServerSocket constructor on this thread; -1 means "no port".
    @TLS
    private static int requestedPort = -1;

    // Bind address passed to the ServerSocket constructor on this thread.
    @TLS
    private static InetAddress requestedAddress;

    // Endpoint passed to a bind(...) call that is running on this thread.
    @TLS
    private static SocketAddress bindTarget;

    /*
     * ServerSocket(int port, int backlog, InetAddress bindAddr): on entry, store the
     * requested port and address. The return handler reports them once the
     * constructor has finished.
     */
    @OnMethod(clazz = "java.net.ServerSocket", method = "<init>")
    public static void serverSocketCreating(int portNumber, int queueLength, InetAddress address) {
        requestedPort = portNumber;
        requestedAddress = address;
    }

    // The same constructor overload has returned: report what was stored, then reset.
    @OnMethod(clazz = "java.net.ServerSocket", method = "<init>",
              type = "void (int, int, java.net.InetAddress)",
              location = @Location(Kind.RETURN))
    public static void serverSocketCreated() {
        if (requestedPort != -1) {
            println("server socket created on port " + str(requestedPort));
        }
        if (requestedAddress != null) {
            println("server socket created on address " + str(requestedAddress));
        }
        requestedPort = -1;
        requestedAddress = null;
    }

    // ServerSocket.bind(SocketAddress, int): store the endpoint being bound.
    @OnMethod(clazz = "java.net.ServerSocket", method = "bind")
    public static void serverSocketBinding(SocketAddress endpoint, int queueLength) {
        bindTarget = endpoint;
    }

    // ServerSocket.bind(SocketAddress, int) has returned: report it through the shared helper.
    @OnMethod(clazz = "java.net.ServerSocket", method = "bind",
              type = "void (java.net.SocketAddress, int)",
              location = @Location(Kind.RETURN))
    public static void serverSocketBound() {
        reportBound();
    }

    // NIO channel bind(SocketAddress, int): store the endpoint being bound.
    @OnMethod(clazz = "sun.nio.ch.ServerSocketChannelImpl", method = "bind")
    public static void channelBinding(SocketAddress endpoint, int queueLength) {
        bindTarget = endpoint;
    }

    // The channel's bind has returned: this uses the same helper as ServerSocket.bind.
    @OnMethod(clazz = "sun.nio.ch.ServerSocketChannelImpl", method = "bind",
              type = "java.nio.channels.ServerSocketChannel (java.net.SocketAddress, int)",
              location = @Location(Kind.RETURN))
    public static void channelBound() {
        reportBound();
    }

    // ServerSocket.accept() has returned a connected client socket.
    @OnMethod(clazz = "java.net.ServerSocket", method = "accept",
              location = @Location(Kind.RETURN))
    public static void connectionAccepted(@Return Socket client) {
        reportAccepted(client);
    }

    // The channel's accept() has returned a client channel. It can be null in non-blocking mode.
    @OnMethod(clazz = "sun.nio.ch.ServerSocketChannelImpl", method = "accept",
              location = @Location(Kind.RETURN))
    public static void channelConnectionAccepted(@Return SocketChannel client) {
        reportAccepted(client);
    }

    // The channel's socket() has returned the ServerSocket adaptor for the channel.
    @OnMethod(clazz = "sun.nio.ch.ServerSocketChannelImpl", method = "socket",
              location = @Location(Kind.RETURN))
    public static void channelSocketCreated(@Return ServerSocket server) {
        println("server socket created for a channel: " + str(server));
    }

    /*
     * Shared helper for both bind handlers. It prints the endpoint stored by the
     * matching entry handler and then clears it.
     */
    private static void reportBound() {
        if (bindTarget != null) {
            println("server socket bound to " + str(bindTarget));
        }
        bindTarget = null;
    }

    /*
     * Shared helper for both accept handlers. It takes Object so that it can accept
     * either a Socket or a SocketChannel.
     */
    private static void reportAccepted(Object connection) {
        if (connection != null) {
            println("connection accepted: " + str(connection));
        }
    }
}
