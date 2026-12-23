# URLTracker

Prints every URL the application successfully opens a connection to. Handlers on entry to
`java.net.URL.openConnection()` and `openConnection(java.net.Proxy)` store the URL (`@Self`) in a
`@TLS` field; a handler at the return of `openConnection` prints a line saying the URL was opened,
then clears the field.

## Names and output text

- `@TLS` field: `connecting` (`URL`).
- Entry handlers: `connectionOpening(@Self URL target)` and
  `connectionOpeningViaProxy(@Self URL target, Proxy proxy)`.
- Return handler: `connectionOpened()`.
- Line printed: `connection opened to <url>`.
