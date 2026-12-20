```java
package io.btrace.core;

/**
 * Unchecked exception thrown by the BTrace script verifier when a compiled class is not an
 * acceptable BTrace script, for example because it uses a construct scripts may not use.
 */
public class VerifierException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  /**
   * Creates a verifier exception with the given message and no cause.
   *
   * @param msg the detail message
   */
  public VerifierException(String msg) {
    super(msg);
  }

  /**
   * Creates a verifier exception wrapping the given cause. The message is the one {@link
   * RuntimeException#RuntimeException(Throwable)} produces.
   *
   * @param cause the cause of this exception
   */
  public VerifierException(Throwable cause) {
    super(cause);
  }
}
```

- I added a private `serialVersionUID` because exceptions are serializable. It is private, so it does not change the public API.
- Both constructors pass straight through to the matching `RuntimeException` constructor. So the message-only constructor sets no cause, and the cause-only constructor uses the default message that `RuntimeException(Throwable)` builds.
