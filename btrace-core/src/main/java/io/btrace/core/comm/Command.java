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

import io.btrace.core.extensions.ClientMessage;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.Serializable;

/**
 * Base class of every message exchanged between the BTrace client and agent. A command has a
 * one-byte type code and an "urgent" flag; subclasses add their payload and write and read it
 * themselves.
 */
public abstract class Command implements Serializable, ClientMessage {
  /** Type code of an error command. */
  public static final byte ERROR = 0;

  /** Type code of an event command. */
  public static final byte EVENT = 1;

  /** Type code of an exit command. */
  public static final byte EXIT = 2;

  /** Type code of an instrument command. */
  public static final byte INSTRUMENT = 3;

  /** Type code of a message command. */
  public static final byte MESSAGE = 4;

  /** Type code of a rename command. */
  public static final byte RENAME = 5;

  /** Type code of a status command. */
  public static final byte STATUS = 6;

  /** Type code of a number map command. */
  public static final byte NUMBER_MAP = 7;

  /** Type code of a string map command. */
  public static final byte STRING_MAP = 8;

  /** Type code of a number command. */
  public static final byte NUMBER = 9;

  /** Type code of a grid data command. */
  public static final byte GRID_DATA = 10;

  /** Type code of a retransformation start notification. */
  public static final byte RETRANSFORMATION_START = 11;

  /** Type code of a retransform class notification. */
  public static final byte RETRANSFORM_CLASS = 12;

  /** Type code of a set parameters command. */
  public static final byte SET_PARAMS = 13;

  /** Type code of a list probes command. */
  public static final byte LIST_PROBES = 14;

  /** Type code of a disconnect command. */
  public static final byte DISCONNECT = 15;

  /** Type code of a reconnect command. */
  public static final byte RECONNECT = 16;

  /** Type code of a list failed extensions command. */
  public static final byte LIST_FAILED_EXTENSIONS = 17;

  /**
   * Type code of a heartbeat command, sent while a connection has nothing else to carry, to show
   * that the peer is still there.
   *
   * <p>Only protocol version 2 ({@link BinaryWireProtocol}) knows this type code. It must never be
   * sent over protocol version 1, where an unknown type code breaks the stream.
   */
  public static final byte HEARTBEAT = 18;

  /** The lowest valid type code. */
  public static final byte FIRST_COMMAND = ERROR;

  /** The highest valid type code. */
  public static final byte LAST_COMMAND = HEARTBEAT;

  /**
   * Placeholder command meaning "no command". Its type is {@code -1}, it is urgent, and writing or
   * reading it does nothing. Compare against it by identity.
   */
  public static final Command NULL =
      new Command((byte) -1, true, null) {
        @Override
        protected void write(ObjectOutput out) throws IOException {}

        @Override
        protected void read(ObjectInput in) throws IOException, ClassNotFoundException {}
      };

  /** The type code of this command. */
  protected byte type;

  private boolean urgent;

  /**
   * Creates an urgent command of the given type.
   *
   * @param type the type code
   * @throws IllegalArgumentException if the type code is out of range
   */
  protected Command(byte type) {
    this(type, true);
  }

  /**
   * Creates a command of the given type and urgency.
   *
   * @param type the type code
   * @param urgent whether a sender should flush the stream right after this command
   * @throws IllegalArgumentException if the type code is out of range
   */
  protected Command(byte type, boolean urgent) {
    if (type < FIRST_COMMAND || type > LAST_COMMAND) {
      throw new IllegalArgumentException("Invalid command type: " + type);
    }
    this.type = type;
    this.urgent = urgent;
  }

  /** Unchecked constructor used only to build {@link #NULL}. */
  private Command(byte type, boolean urgent, Void unchecked) {
    this.type = type;
    this.urgent = urgent;
  }

  /**
   * Writes the payload of this command (not the type code).
   *
   * @param out the output to write to
   * @throws IOException if writing fails
   */
  protected abstract void write(ObjectOutput out) throws IOException;

  /**
   * Reads the payload written by {@link #write(ObjectOutput)}.
   *
   * @param in the input to read from
   * @throws IOException if reading fails
   * @throws ClassNotFoundException if a required class cannot be found
   */
  protected abstract void read(ObjectInput in) throws IOException, ClassNotFoundException;

  /**
   * Returns the type code of this command.
   *
   * @return the type code
   */
  public final byte getType() {
    return type;
  }

  /**
   * Tells whether a sender should flush the stream right after this command.
   *
   * @return {@code true} if the command is urgent
   */
  public final boolean isUrgent() {
    return urgent;
  }

  final void setUrgent() {
    urgent = true;
  }
}
