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
package io.btrace.reflection;

import io.btrace.core.extensions.Permission;
import io.btrace.core.extensions.ServiceDescriptor;
import org.jetbrains.annotations.Nullable;

/**
 * Reads fields of objects and classes the probe already holds, private fields included. Fields are
 * looked up in the given class and then its superclasses. To read a field of a class known only by
 * name, get the class from {@code ClassLoaderService.classForName} first.
 *
 * <p>Getters of a primitive type accept a field of that type or of one that widens to it, as {@link
 * java.lang.reflect.Field#getInt} does. Any failure to read throws {@link
 * IllegalArgumentException}.
 */
@ServiceDescriptor(permissions = {Permission.REFLECTION})
public interface ReflectionService {
  /**
   * The field {@code name} declared by {@code clazz} or the nearest of its superclasses, made
   * readable even if private.
   *
   * @throws IllegalArgumentException if there is no such field or it cannot be made readable
   */
  @Nullable FieldRef field(Class<?> clazz, String name);

  /**
   * Like {@link #field(Class, String)}, but returns {@code null} instead of throwing when {@code
   * throwIfMissing} is {@code false}.
   */
  @Nullable FieldRef field(Class<?> clazz, String name, boolean throwIfMissing);

  /** The field's name. */
  String name(FieldRef field);

  /** The field's modifiers, as {@link java.lang.reflect.Modifier} encodes them. */
  int accessFlags(FieldRef field);

  /** The class that declares the field. */
  @Nullable Class<?> declaringClass(FieldRef field);

  /** The field's type. */
  @Nullable Class<?> type(FieldRef field);

  /** The value of a static field. */
  @Nullable Object get(FieldRef field);

  /** The value of the field in {@code instance}; {@code null} instance for a static field. */
  @Nullable Object get(FieldRef field, @Nullable Object instance);

  /** The value of the field {@code name} of {@code instance}, looked up from its class. */
  @Nullable Object get(String name, Object instance);

  /** The value of the static field {@code name} of {@code clazz}. */
  @Nullable Object getStatic(String name, Class<?> clazz);

  /** The value of a static boolean field. */
  boolean getBoolean(FieldRef field);

  /**
   * The value of the boolean field in {@code instance}; {@code null} instance for a static field.
   */
  boolean getBoolean(FieldRef field, @Nullable Object instance);

  /** The value of the boolean field {@code name} of {@code instance}, looked up from its class. */
  boolean getBoolean(String name, Object instance);

  /** The value of the static boolean field {@code name} of {@code clazz}. */
  boolean getBooleanStatic(String name, Class<?> clazz);

  /** The value of a static byte field. */
  byte getByte(FieldRef field);

  /** The value of the byte field in {@code instance}; {@code null} instance for a static field. */
  byte getByte(FieldRef field, @Nullable Object instance);

  /** The value of the byte field {@code name} of {@code instance}, looked up from its class. */
  byte getByte(String name, Object instance);

  /** The value of the static byte field {@code name} of {@code clazz}. */
  byte getByteStatic(String name, Class<?> clazz);

  /** The value of a static char field. */
  char getChar(FieldRef field);

  /** The value of the char field in {@code instance}; {@code null} instance for a static field. */
  char getChar(FieldRef field, @Nullable Object instance);

  /** The value of the char field {@code name} of {@code instance}, looked up from its class. */
  char getChar(String name, Object instance);

  /** The value of the static char field {@code name} of {@code clazz}. */
  char getCharStatic(String name, Class<?> clazz);

  /** The value of a static short field. */
  short getShort(FieldRef field);

  /** The value of the short field in {@code instance}; {@code null} instance for a static field. */
  short getShort(FieldRef field, @Nullable Object instance);

  /** The value of the short field {@code name} of {@code instance}, looked up from its class. */
  short getShort(String name, Object instance);

  /** The value of the static short field {@code name} of {@code clazz}. */
  short getShortStatic(String name, Class<?> clazz);

  /** The value of a static int field. */
  int getInt(FieldRef field);

  /** The value of the int field in {@code instance}; {@code null} instance for a static field. */
  int getInt(FieldRef field, @Nullable Object instance);

  /** The value of the int field {@code name} of {@code instance}, looked up from its class. */
  int getInt(String name, Object instance);

  /** The value of the static int field {@code name} of {@code clazz}. */
  int getIntStatic(String name, Class<?> clazz);

  /** The value of a static long field. */
  long getLong(FieldRef field);

  /** The value of the long field in {@code instance}; {@code null} instance for a static field. */
  long getLong(FieldRef field, @Nullable Object instance);

  /** The value of the long field {@code name} of {@code instance}, looked up from its class. */
  long getLong(String name, Object instance);

  /** The value of the static long field {@code name} of {@code clazz}. */
  long getLongStatic(String name, Class<?> clazz);

  /** The value of a static float field. */
  float getFloat(FieldRef field);

  /** The value of the float field in {@code instance}; {@code null} instance for a static field. */
  float getFloat(FieldRef field, @Nullable Object instance);

  /** The value of the float field {@code name} of {@code instance}, looked up from its class. */
  float getFloat(String name, Object instance);

  /** The value of the static float field {@code name} of {@code clazz}. */
  float getFloatStatic(String name, Class<?> clazz);

  /** The value of a static double field. */
  double getDouble(FieldRef field);

  /**
   * The value of the double field in {@code instance}; {@code null} instance for a static field.
   */
  double getDouble(FieldRef field, @Nullable Object instance);

  /** The value of the double field {@code name} of {@code instance}, looked up from its class. */
  double getDouble(String name, Object instance);

  /** The value of the static double field {@code name} of {@code clazz}. */
  double getDoubleStatic(String name, Class<?> clazz);

  /** Prints the instance fields of {@code instance} and its superclasses as name-value pairs. */
  void printFields(Object instance);

  /**
   * Prints the instance fields of {@code instance} and its superclasses, each name prefixed with
   * its declaring class if {@code classNamePrefix}.
   */
  void printFields(Object instance, boolean classNamePrefix);

  /** Prints the static fields of {@code clazz} and its superclasses as name-value pairs. */
  void printStaticFields(Class<?> clazz);

  /**
   * Prints the static fields of {@code clazz} and its superclasses, each name prefixed with its
   * declaring class if {@code classNamePrefix}.
   */
  void printStaticFields(Class<?> clazz, boolean classNamePrefix);
}
