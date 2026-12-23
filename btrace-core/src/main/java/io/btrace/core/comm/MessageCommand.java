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
package io.btrace.core.comm;

import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Carries text printed by a tracing script from the agent to the client, which prints it exactly as
 * sent. A message may carry the time at which it was produced and may be urgent, in which case the
 * client flushes its output right after printing it.
 */
public class MessageCommand extends DataCommand {
  private static final long serialVersionUID = 1L;

  private static final String TIME_PATTERN = "HH:mm:ss:SSS";

  private static final ThreadLocal<DateFormat> DATE_FORMAT =
      new ThreadLocal<DateFormat>() {
        @Override
        protected DateFormat initialValue() {
          return new SimpleDateFormat(TIME_PATTERN);
        }
      };

  private long time;
  private String msg;

  /**
   * Creates a non-urgent message.
   *
   * @param time milliseconds since the epoch, or 0 for no time
   * @param msg the message text, may be {@code null}
   */
  public MessageCommand(long time, String msg) {
    this(time, msg, false);
  }

  /**
   * Creates a message.
   *
   * @param time milliseconds since the epoch, or 0 for no time
   * @param msg the message text, may be {@code null}
   * @param urgent whether the client should flush its output after printing it
   */
  public MessageCommand(long time, String msg, boolean urgent) {
    super(MESSAGE, null, urgent);
    this.time = time;
    this.msg = msg;
  }

  /**
   * Creates a non-urgent message without a time.
   *
   * @param msg the message text, may be {@code null}
   */
  public MessageCommand(String msg) {
    this(0L, msg, false);
  }

  /**
   * Creates a message without a time.
   *
   * @param msg the message text, may be {@code null}
   * @param urgent whether the client should flush its output after printing it
   */
  public MessageCommand(String msg, boolean urgent) {
    this(0L, msg, urgent);
  }

  /** Creates an empty, non-urgent message without a time; used when reading from a stream. */
  protected MessageCommand() {
    this(0L, null, false);
  }

  /**
   * Returns the message terminated by a line break.
   *
   * @param msg the message, may be {@code null}
   * @return {@code msg} when it is {@code null} or already ends with a newline; otherwise {@code
   *     msg} followed by the platform line separator
   */
  public static String terminated(String msg) {
    if (msg == null || msg.endsWith("\n")) {
      return msg;
    }
    return msg + System.lineSeparator();
  }

  /**
   * Creates a message that appears as a whole line.
   *
   * @param msg the message text, may be {@code null}
   * @return a non-urgent message holding the terminated text
   */
  public static MessageCommand line(String msg) {
    return new MessageCommand(terminated(msg));
  }

  /**
   * Returns the time the message was produced.
   *
   * @return milliseconds since the epoch, or 0 for no time
   */
  public long getTime() {
    return time;
  }

  /**
   * Returns the message text.
   *
   * @return the message text, possibly {@code null}
   */
  public String getMessage() {
    return msg;
  }

  /**
   * Writes the urgency flag, time, UTF-8 byte count and message bytes.
   *
   * @param out the stream to write to
   * @throws IOException if writing fails
   */
  @Override
  protected void write(ObjectOutput out) throws IOException {
    out.writeBoolean(isUrgent());
    out.writeLong(time);
    byte[] bytes = msg != null ? msg.getBytes(StandardCharsets.UTF_8) : new byte[0];
    out.writeInt(bytes.length);
    if (bytes.length > 0) {
      out.write(bytes);
    }
  }

  /**
   * Reads the layout produced by {@link #write(ObjectOutput)} into this command.
   *
   * @param in the stream to read from
   * @throws ClassNotFoundException never thrown by this implementation
   * @throws IOException if reading fails or the stream ends early
   */
  @Override
  protected void read(ObjectInput in) throws ClassNotFoundException, IOException {
    if (in.readBoolean()) {
      setUrgent();
    }
    time = in.readLong();
    int len = in.readInt();
    if (len < 0) {
      throw new IOException("Invalid message length: " + len);
    }
    byte[] bytes = new byte[len];
    int off = 0;
    while (off < len) {
      int n = in.read(bytes, off, len - off);
      if (n < 0) {
        throw new IOException("Unexpected end of stream");
      }
      off += n;
    }
    msg = new String(bytes, StandardCharsets.UTF_8);
  }

  /**
   * Prints the optional time stamp followed by the message exactly as sent, flushing when urgent.
   *
   * @param out the writer to print to
   */
  @Override
  public void print(PrintWriter out) {
    if (time != 0L) {
      out.print(DATE_FORMAT.get().format(new Date(time)));
      out.print(" : ");
    }
    if (msg != null) {
      out.print(msg);
    }
    if (isUrgent()) {
      out.flush();
    }
  }
}
