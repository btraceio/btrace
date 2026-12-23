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

import io.btrace.core.extensions.Extension;
import io.btrace.core.jfr.JfrEvent;

/** Implementation of {@link JfrService}. */
public final class JfrServiceImpl extends Extension implements JfrService {
  @Override
  public JfrEvent prepareEvent(JfrEvent.Factory factory) {
    return factory.newEvent();
  }

  @Override
  public void setEventField(JfrEvent event, String fieldName, byte value) {
    event.withValue(fieldName, value);
  }

  @Override
  public void setEventField(JfrEvent event, String fieldName, char value) {
    event.withValue(fieldName, value);
  }

  @Override
  public void setEventField(JfrEvent event, String fieldName, short value) {
    event.withValue(fieldName, value);
  }

  @Override
  public void setEventField(JfrEvent event, String fieldName, int value) {
    event.withValue(fieldName, value);
  }

  @Override
  public void setEventField(JfrEvent event, String fieldName, long value) {
    event.withValue(fieldName, value);
  }

  @Override
  public void setEventField(JfrEvent event, String fieldName, float value) {
    event.withValue(fieldName, value);
  }

  @Override
  public void setEventField(JfrEvent event, String fieldName, double value) {
    event.withValue(fieldName, value);
  }

  @Override
  public void setEventField(JfrEvent event, String fieldName, boolean value) {
    event.withValue(fieldName, value);
  }

  @Override
  public void setEventField(JfrEvent event, String fieldName, String value) {
    event.withValue(fieldName, value);
  }

  @Override
  public boolean shouldCommit(JfrEvent event) {
    return event.shouldCommit();
  }

  @Override
  public void commit(JfrEvent event) {
    event.commit();
  }

  @Override
  public void begin(JfrEvent event) {
    event.begin();
  }

  @Override
  public void end(JfrEvent event) {
    event.end();
  }
}
