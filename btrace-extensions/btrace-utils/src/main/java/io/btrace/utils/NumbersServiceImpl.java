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

import io.btrace.core.extensions.Extension;

/** Implementation of {@link NumbersService}. */
public final class NumbersServiceImpl extends Extension implements NumbersService {
  @Override
  public Boolean box(boolean v) {
    return Boolean.valueOf(v);
  }

  @Override
  public Byte box(byte v) {
    return Byte.valueOf(v);
  }

  @Override
  public Character box(char v) {
    return Character.valueOf(v);
  }

  @Override
  public Double box(double v) {
    return Double.valueOf(v);
  }

  @Override
  public Float box(float v) {
    return Float.valueOf(v);
  }

  @Override
  public Integer box(int v) {
    return Integer.valueOf(v);
  }

  @Override
  public Long box(long v) {
    return Long.valueOf(v);
  }

  @Override
  public Short box(short v) {
    return Short.valueOf(v);
  }

  @Override
  public boolean unbox(Boolean v) {
    return v.booleanValue();
  }

  @Override
  public byte unbox(Byte v) {
    return v.byteValue();
  }

  @Override
  public char unbox(Character v) {
    return v.charValue();
  }

  @Override
  public double unbox(Double v) {
    return v.doubleValue();
  }

  @Override
  public float unbox(Float v) {
    return v.floatValue();
  }

  @Override
  public int unbox(Integer v) {
    return v.intValue();
  }

  @Override
  public long unbox(Long v) {
    return v.longValue();
  }

  @Override
  public short unbox(Short v) {
    return v.shortValue();
  }

  @Override
  public double exp(double v) {
    return Math.exp(v);
  }

  @Override
  public double log(double v) {
    return Math.log(v);
  }

  @Override
  public double log10(double v) {
    return Math.log10(v);
  }

  @Override
  public boolean isInfinite(double v) {
    return Double.isInfinite(v);
  }

  @Override
  public boolean isInfinite(float v) {
    return Float.isInfinite(v);
  }

  @Override
  public boolean isNaN(double v) {
    return Double.isNaN(v);
  }

  @Override
  public boolean isNaN(float v) {
    return Float.isNaN(v);
  }

  @Override
  public boolean parseBoolean(String s) {
    return Boolean.parseBoolean(s);
  }

  @Override
  public byte parseByte(String s) {
    return Byte.parseByte(s);
  }

  @Override
  public double parseDouble(String s) {
    return Double.parseDouble(s);
  }

  @Override
  public float parseFloat(String s) {
    return Float.parseFloat(s);
  }

  @Override
  public int parseInt(String s) {
    return Integer.parseInt(s);
  }

  @Override
  public long parseLong(String s) {
    return Long.parseLong(s);
  }

  @Override
  public short parseShort(String s) {
    return Short.parseShort(s);
  }

  @Override
  public double random() {
    return Math.random();
  }
}
