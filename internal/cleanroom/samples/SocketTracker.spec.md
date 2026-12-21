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

Restrict each return handler of a recorded entry to the same overload with `type`:
`"void (int, int, java.net.InetAddress)"` for the constructor,
`"void (java.net.SocketAddress, int)"` for `ServerSocket.bind`, and
`"java.nio.channels.ServerSocketChannel (java.net.SocketAddress, int)"` for the channel's `bind`.

## Names and output text

- `@TLS` fields: `requestedPort` (`int`, initially `-1`), `requestedAddress` (`InetAddress`),
  `bindTarget` (`SocketAddress`).
- Handlers, in this order:
  - `serverSocketCreating(int portNumber, int queueLength, InetAddress address)` and
    `serverSocketCreated()`;
  - `serverSocketBinding(SocketAddress endpoint, int queueLength)` and `serverSocketBound()`;
  - `channelBinding(SocketAddress endpoint, int queueLength)` and `channelBound()`;
  - `connectionAccepted(@Return Socket client)` and
    `channelConnectionAccepted(@Return SocketChannel client)`;
  - `channelSocketCreated(@Return ServerSocket server)`.
- Helpers: `reportBound()` and `reportAccepted(Object connection)`.
- Lines printed: `server socket created on port <port>`, `server socket created on address
  <address>`, `server socket bound to <endpoint>`, `connection accepted: <connection>`,
  `server socket created for a channel: <server>`.
