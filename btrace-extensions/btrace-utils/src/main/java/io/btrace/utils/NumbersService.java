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
package io.btrace.utils;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import org.jetbrains.annotations.Nullable;

/** Number parsing, boxing and math functions for BTrace scripts. */
@ServiceDescriptor(permissions = {Permission.MESSAGING})
public interface NumbersService {
  /** Boxes a boolean. */
  @Nullable Boolean box(boolean v);

  /** Boxes a byte. */
  @Nullable Byte box(byte v);

  /** Boxes a char. */
  @Nullable Character box(char v);

  /** Boxes a double. */
  @Nullable Double box(double v);

  /** Boxes a float. */
  @Nullable Float box(float v);

  /** Boxes a int. */
  @Nullable Integer box(int v);

  /** Boxes a long. */
  @Nullable Long box(long v);

  /** Boxes a short. */
  @Nullable Short box(short v);

  /** Unboxes a Boolean. */
  boolean unbox(Boolean v);

  /** Unboxes a Byte. */
  byte unbox(Byte v);

  /** Unboxes a Character. */
  char unbox(Character v);

  /** Unboxes a Double. */
  double unbox(Double v);

  /** Unboxes a Float. */
  float unbox(Float v);

  /** Unboxes a Integer. */
  int unbox(Integer v);

  /** Unboxes a Long. */
  long unbox(Long v);

  /** Unboxes a Short. */
  short unbox(Short v);

  /** {@link Math#exp}. */
  double exp(double v);

  /** {@link Math#log}. */
  double log(double v);

  /** {@link Math#log10}. */
  double log10(double v);

  /** {@link Double#isInfinite(double)}. */
  boolean isInfinite(double v);

  /** {@link Float#isInfinite(float)}. */
  boolean isInfinite(float v);

  /** {@link Double#isNaN(double)}. */
  boolean isNaN(double v);

  /** {@link Float#isNaN(float)}. */
  boolean isNaN(float v);

  /** {@link Boolean#parseBoolean}. */
  boolean parseBoolean(String s);

  /** {@link Byte#parseByte(String)}. */
  byte parseByte(String s);

  /** {@link Double#parseDouble}. */
  double parseDouble(String s);

  /** {@link Float#parseFloat}. */
  float parseFloat(String s);

  /** {@link Integer#parseInt(String)}. */
  int parseInt(String s);

  /** {@link Long#parseLong(String)}. */
  long parseLong(String s);

  /** {@link Short#parseShort(String)}. */
  short parseShort(String s);

  /** A random number in [0, 1). */
  double random();
}
