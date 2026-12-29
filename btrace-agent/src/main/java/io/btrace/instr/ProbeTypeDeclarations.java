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
package io.btrace.instr;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.objectweb.asm.Type;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads the method type declarations of probe handlers for both instrumentation backends. One is
 * written like Java source, {@code "void (int, java.lang.Object...)"}, as a method descriptor,
 * {@code "(I[Ljava/lang/Object;)V"}, or as a regular expression that matches whole descriptors,
 * {@code "/\\(I.*\\)V/"}. A descriptor stands for exactly that type, without subtypes. A
 * declaration that cannot name any method type matches nothing: it must neither abort the
 * instrumentation of the class nor go unnoticed, so it is logged as a warning.
 */
final class ProbeTypeDeclarations {
  private static final Logger log = LoggerFactory.getLogger(ProbeTypeDeclarations.class);

  private static final Pattern TRAILING_VARARGS = Pattern.compile("\\s*\\.\\.\\.\\s*$");

  /**
   * Text no class name in Java source contains: white space, type arguments, stray brackets, empty
   * segments. The JVM itself allows white space and {@code <>} in a class name, but here they are
   * far more likely a parameter name or type arguments.
   */
  private static final Pattern NOT_A_CLASS_NAME = Pattern.compile("^$|[\\s<>(\\[\\]]|^/|//|/$");

  /** A descriptor's field type; no Java declaration has the form of a whole descriptor. */
  private static final String FIELD_TYPE = "\\[*+(?:[ZBCSIJFD]|L[^.;\\[]++;)";

  private static final Pattern DESCRIPTOR =
      Pattern.compile("\\((?:" + FIELD_TYPE + ")*+\\)(?:V|" + FIELD_TYPE + ")");

  /** Handlers already warned about: a declaration is compared with every candidate method. */
  private static final Set<OnMethod> reported =
      Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<OnMethod, Boolean>()));

  private ProbeTypeDeclarations() {}

  /**
   * Whether a method with {@code descriptor} fits {@code declaration}, a type declaration of {@code
   * handler}. A handler without a declaration fits every method.
   */
  static boolean matches(
      OnMethod handler, String declaration, String descriptor, ClassLoader loader) {
    if (declaration == null || declaration.isEmpty()) {
      return true;
    }
    if (DESCRIPTOR.matcher(declaration).matches()) {
      return declaration.equals(descriptor);
    }
    if (declaration.length() > 1 && declaration.startsWith("/") && declaration.endsWith("/")) {
      try {
        return descriptor.matches(declaration.substring(1, declaration.length() - 1));
      } catch (PatternSyntaxException e) {
        reportMalformed(handler, declaration, e);
        return false;
      }
    }
    String declared = toDescriptorOrNull(handler, declaration);
    if (declared == null) {
      return false;
    }
    boolean exact = handler.isExactTypeMatch();
    return InstrumentUtils.isAssignable(
            Type.getReturnType(declared), Type.getReturnType(descriptor), loader, exact)
        && InstrumentUtils.isAssignable(
            Type.getArgumentTypes(declared), Type.getArgumentTypes(descriptor), loader, exact);
  }

  /**
   * The descriptor of the method type {@code declaration} names, or {@code null} if it names none.
   * The first such declaration of a handler is logged.
   */
  static String toDescriptorOrNull(OnMethod handler, String declaration) {
    try {
      return toDescriptor(declaration);
    } catch (IllegalArgumentException e) {
      reportMalformed(handler, declaration, e);
      return null;
    }
  }

  private static void reportMalformed(
      OnMethod handler, String declaration, IllegalArgumentException e) {
    if (reported.add(handler)) {
      log.warn(
          "Probe handler {} matches no method, its type \"{}\" is malformed: {}",
          handler.getTargetName(),
          declaration,
          e.getMessage());
    }
  }

  private static String toDescriptor(String declaration) {
    // Text after the parameter list, such as "throws ..." or a final ';', has no meaning
    int close = declaration.indexOf(')');
    if ((close < 0 ? declaration : declaration.substring(0, close)).indexOf(';') >= 0) {
      throw new IllegalArgumentException("it mixes Java type names and descriptors");
    }
    String descriptor = TypeUtils.declarationToDescriptor(varargsAsArray(declaration));
    for (Type parameter : Type.getArgumentTypes(descriptor)) {
      if (parameter.getSort() == Type.VOID) {
        throw new IllegalArgumentException("a parameter cannot be void");
      }
      checkName(parameter);
    }
    checkName(Type.getReturnType(descriptor));
    return descriptor;
  }

  /** Writes a varargs last parameter, {@code T...}, as the array it is in the method's type. */
  private static String varargsAsArray(String declaration) {
    int close = declaration.indexOf(')');
    if (close < 0) {
      return declaration;
    }
    String upToLast = declaration.substring(0, close);
    return TRAILING_VARARGS.matcher(upToLast).replaceFirst("[]") + declaration.substring(close);
  }

  private static void checkName(Type type) {
    Type element = type.getSort() == Type.ARRAY ? type.getElementType() : type;
    if (element != type && element.getSort() == Type.VOID) {
      throw new IllegalArgumentException("there are no arrays of void");
    }
    if (element.getSort() == Type.OBJECT
        && NOT_A_CLASS_NAME.matcher(element.getInternalName()).find()) {
      throw new IllegalArgumentException("'" + element.getClassName() + "' is not a type name");
    }
  }
}
