## Environment (batch 15)

- The entries go into `messages.properties`, the message catalogue of BTrace, read with
  `java.util.Properties` (ISO-8859-1) and formatted with `java.text.MessageFormat`.
- The rest of the catalogue, written separately, uses a plain style: error messages start with a
  lowercase letter and have no final full stop. In the `btrace` and `btracec` help, option
  descriptions start with a capital letter; in the agent help they start with a lowercase letter
  (for example `boolean flag to enable trusted mode`). Neither has a final full stop.
