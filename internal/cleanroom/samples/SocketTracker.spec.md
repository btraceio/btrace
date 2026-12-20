# SocketTracker

Reports server sockets being created and bound, and connections being accepted, for both
`java.net.ServerSocket` and NIO server socket channels; it also shows sharing code between
handlers through `private static` methods.

- `ServerSocket(int port, int backlog, InetAddress bindAddr)`: record the port and the address on
  entry (per thread, `@TLS`); when that constructor returns, print the port if one was recorded
  and the address if one was recorded, each on a line saying a server socket was created there,
  and reset them. Use `-1` for "no port".
- `ServerSocket.bind(SocketAddress, int)` and `bind(SocketAddress, int)` of
  `sun.nio.ch.ServerSocketChannelImpl`: record the address on entry (`@TLS`); when the method
  returns, a shared helper prints that a server socket was bound to it and clears it.
- Return of `ServerSocket.accept()` (a `java.net.Socket`) and of
  `sun.nio.ch.ServerSocketChannelImpl.accept()` (a `java.nio.channels.SocketChannel`): a shared
  helper prints that a client connection was accepted, with the socket or channel, unless it is
  `null`.
- Return of `sun.nio.ch.ServerSocketChannelImpl.socket()`: print that a server socket was
  created, with the returned `ServerSocket`.

Restrict each return handler of a recorded entry to the same overload with `type`.
