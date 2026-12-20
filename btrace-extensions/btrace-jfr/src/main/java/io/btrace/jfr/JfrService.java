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
package io.btrace.jfr;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import io.btrace.core.jfr.JfrEvent;
import org.jetbrains.annotations.Nullable;

/**
 * JFR events from BTrace scripts. The event factories and types are the ones BTrace generates for
 * {@code @Event} fields; this service creates, fills and commits their events.
 */
@ServiceDescriptor(permissions = {Permission.JFR_EVENTS})
public interface JfrService {
  /** Creates a new event from the factory. */
  @Nullable
  JfrEvent prepareEvent(JfrEvent.Factory factory);

  /** Sets a field of the event. */
  void setEventField(JfrEvent event, String fieldName, byte value);

  /** Sets a field of the event. */
  void setEventField(JfrEvent event, String fieldName, char value);

  /** Sets a field of the event. */
  void setEventField(JfrEvent event, String fieldName, short value);

  /** Sets a field of the event. */
  void setEventField(JfrEvent event, String fieldName, int value);

  /** Sets a field of the event. */
  void setEventField(JfrEvent event, String fieldName, long value);

  /** Sets a field of the event. */
  void setEventField(JfrEvent event, String fieldName, float value);

  /** Sets a field of the event. */
  void setEventField(JfrEvent event, String fieldName, double value);

  /** Sets a field of the event. */
  void setEventField(JfrEvent event, String fieldName, boolean value);

  /** Sets a field of the event. */
  void setEventField(JfrEvent event, String fieldName, String value);

  /** Whether the event is enabled and passes its thresholds. */
  boolean shouldCommit(JfrEvent event);

  /** Commits the event. */
  void commit(JfrEvent event);

  /** Starts timing the event. */
  void begin(JfrEvent event);

  /** Stops timing the event. */
  void end(JfrEvent event);
}
