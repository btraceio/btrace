# AgentArgsParser

Package `io.btrace.agent`. Declared `final class AgentArgsParser` (package-private), not
instantiable (a private constructor).

Parses the option string of the BTrace agent, the text after `=` in
`-javaagent:btrace-agent.jar=port=2020,script=Probe.class,grant=NETWORK,THREADS` (or the string
passed when the agent is loaded into a running JVM). Options are separated by commas and written
`key=value`; an option may also be a bare word. Some options take a comma-separated list as their
value. Because a comma also separates options, a list such as `grant=NETWORK,THREADS` is split
into two pieces, and the second piece, `THREADS`, has to be put back into the list.

## Method

`static ArgsMap parse(String args, Set<String> listKeys, String helpKey)`: `listKeys` are the keys
whose value is a list; `helpKey` is the bare word that asks for help (`help`).

1. `null` is read as the empty string.
2. Split at every `,` (`String.split(",")` semantics: trailing empty pieces are dropped, so the
   empty string gives one empty piece, and `a,,b` gives `a`, an empty piece, `b`).
3. Go through the pieces in order, with a *current list key* that is initially none:
   - A piece containing `=`: the key is the text before the first `=`, trimmed; the value is the
     text after it, trimmed (empty when nothing follows). Put the pair in the map, replacing an
     earlier value of the same key. The current list key becomes this key if it is one of
     `listKeys`, else none.
   - A piece without `=`, when there is a current list key and the trimmed piece is not
     `helpKey`: append `,` and the trimmed piece to the current list key's value in the map. The
     current list key stays.
   - Any other piece without `=`: put it, exactly as written (not trimmed), as a key with the
     empty value. The current list key becomes this piece if it is one of `listKeys`, else none.
4. Return the map.

Examples, with `listKeys` = {`grant`}: `grant=NETWORK, THREADS ,debug=true` gives `grant` →
`NETWORK,THREADS` and `debug` → `true`; `grant=,THREADS` gives `grant` → `,THREADS`;
`grant=A,help` gives `grant` → `A` and `help` → empty; ` noisy ` gives the key ` noisy `; `k=a=b`
gives `k` → `a=b`; `=x` gives the empty key → `x`.

## Tests that must pass

`btrace-agent`: `AgentArgsParsingCharacterizationTest`, `MainTest`, `AgentArgsPropertyTest`,
through `Main.parseAgentArgs`, which delegates here.
