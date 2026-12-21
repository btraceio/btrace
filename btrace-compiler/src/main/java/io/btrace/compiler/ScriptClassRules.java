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
package io.btrace.compiler;

import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.SourcePositions;
import io.btrace.core.Messages;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javax.annotation.processing.Messager;
import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import javax.tools.Diagnostic;

/**
 * Static rules about the shape of a BTrace script class, its allowed assignment targets and the
 * reporting of rule violations.
 */
final class ScriptClassRules {
  private static final String BTRACE_SIMPLE = "BTrace";
  private static final String BTRACE_QUALIFIED = "io.btrace.core.annotations.BTrace";

  private ScriptClassRules() {}

  static boolean usesShortSyntax(ClassTree cls) {
    Set<Modifier> flags = cls.getModifiers().getFlags();
    return !flags.contains(Modifier.PUBLIC)
        && !flags.contains(Modifier.PROTECTED)
        && !flags.contains(Modifier.PRIVATE);
  }

  static boolean hasModifier(Set<Modifier> modifiers, Modifier modifier) {
    return modifiers.contains(modifier);
  }

  static boolean checkDeclaration(
      ClassTree cls, boolean insideMethod, boolean shortSyntax, BiConsumer<String, Tree> report) {
    if (insideMethod) {
      report.accept("no.local.class", cls);
    }

    for (Tree member : cls.getMembers()) {
      if (member.getKind() == Tree.Kind.CLASS) {
        report.accept("no.nested.class", member);
      } else if (member.getKind() == Tree.Kind.VARIABLE) {
        VariableTree field = (VariableTree) member;
        boolean isStatic = hasModifier(field.getModifiers().getFlags(), Modifier.STATIC);
        if (shortSyntax && isStatic) {
          report.accept("no.static.variables", member);
        } else if (!shortSyntax && !isStatic) {
          report.accept("no.instance.variables", member);
        }
      }
    }

    Tree ext = cls.getExtendsClause();
    if (ext != null) {
      String text = ext.toString();
      if (!"Object".equals(text) && !"java.lang.Object".equals(text)) {
        report.accept("object.superclass.required", ext);
      }
    }

    List<? extends Tree> impls = cls.getImplementsClause();
    if (impls != null && !impls.isEmpty()) {
      report.accept("no.interface.implementation", impls.get(0));
    }

    if (!shortSyntax && !hasModifier(cls.getModifiers().getFlags(), Modifier.PUBLIC)) {
      report.accept("class.should.be.public", cls);
    }

    for (AnnotationTree annotation : cls.getModifiers().getAnnotations()) {
      String type = annotation.getAnnotationType().toString();
      if (BTRACE_SIMPLE.equals(type) || BTRACE_QUALIFIED.equals(type)) {
        return true;
      }
    }
    return false;
  }

  static boolean isAllowedAssignmentTarget(Tree target, String scriptClassName) {
    if (target.getKind() == Tree.Kind.IDENTIFIER) {
      return true;
    }
    if (target.getKind() == Tree.Kind.ARRAY_ACCESS) {
      return false;
    }
    if (scriptClassName == null) {
      return false;
    }
    String text = target.toString();
    int idx = text.lastIndexOf('.');
    if (idx < 0) {
      return false;
    }
    return text.substring(0, idx).equals(scriptClassName);
  }

  static void reportError(
      Messager messager,
      CompilationUnitTree unit,
      SourcePositions positions,
      Tree node,
      Supplier<Element> element,
      String key) {
    if (unit == null) {
      messager.printMessage(Diagnostic.Kind.ERROR, Messages.get(key));
      return;
    }
    Element el = element.get();
    long start = positions.getStartPosition(unit, node);
    long line = unit.getLineMap().getLineNumber(start);
    String text =
        unit.getSourceFile().getName()
            + ":"
            + line
            + ":"
            + Messages.get(key)
            + " ["
            + (el == null ? "null" : el.toString())
            + "]";
    messager.printMessage(Diagnostic.Kind.ERROR, text, el);
  }
}
