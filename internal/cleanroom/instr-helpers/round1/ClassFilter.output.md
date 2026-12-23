```java
package io.btrace.instr;

import io.btrace.core.PrefixMap;
import io.btrace.core.annotations.BTrace;
import java.lang.annotation.Annotation;
import java.lang.ref.Reference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.Attribute;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;

/**
 * Selects the classes a probe wants to instrument, based on the class patterns of its
 * &lt;OnMethod&gt; declarations, and lists the classes and methods that are never instrumented.
 */
public class ClassFilter {
  private static final PrefixMap SENSITIVE_CLASSES;
  private static final Map<String, Set<String>> SENSITIVE_METHODS;

  static {
    // Load the ASM classes up front; loading them during a transformation can deadlock.
    ClassReader.class.getClassLoader();
    AnnotationVisitor.class.getClassLoader();
    FieldVisitor.class.getClassLoader();
    MethodVisitor.class.getClassLoader();
    Attribute.class.getClassLoader();

    PrefixMap classes = new PrefixMap();
    String[] prefixes = {
      "java/lang/Integer",
      "java/lang/Number",
      "java/lang/Object",
      "java/lang/String",
      "java/lang/StringUTF16",
      "java/lang/ThreadLocal",
      "java/lang/ThreadLocal$ThreadLocalMap",
      "java/lang/WeakPairMap",
      "java/lang/WeakPairMap$Pair$Weak",
      "java/lang/instrument/",
      "java/lang/invoke/",
      "java/lang/ref/",
      "java/util/concurrent/",
      "jdk/internal/",
      "sun/invoke/",
      "sun/reflect/",
      "io/btrace/",
      "java/lang/classfile/"
    };
    for (String prefix : prefixes) {
      classes.add(prefix);
    }
    SENSITIVE_CLASSES = classes;

    Map<String, Set<String>> methods = new HashMap<String, Set<String>>();
    Set<String> threadMethods = new HashSet<String>();
    String[] threadNames = {
      "threadLocals",
      "setThreadLocals",
      "inheritableThreadLocals",
      "setInheritableThreadLocals",
      "terminatingThreadLocals",
      "setTerminatingThreadLocals",
      "getAndClearInterrupt",
      "setInterrupt",
      "clearInterrupt",
      "dispatchUncaughtException",
      "getUncaughtExceptionHandler"
    };
    for (String name : threadNames) {
      threadMethods.add(name);
    }
    methods.put("java/lang/Thread", Collections.unmodifiableSet(threadMethods));
    SENSITIVE_METHODS = Collections.unmodifiableMap(methods);
  }

  private final Set<String> classNames = new HashSet<String>();
  private final List<Pattern> classNamePatterns = new ArrayList<Pattern>();
  private final Set<String> annotationNames = new HashSet<String>();
  private final List<Pattern> annotationNamePatterns = new ArrayList<Pattern>();
  private final List<String> superTypes = new ArrayList<String>();

  public ClassFilter(Iterable<OnMethod> onMethods) {
    if (onMethods == null) {
      return;
    }
    for (OnMethod om : onMethods) {
      if (om == null) {
        continue;
      }
      String pattern = om.getClazz();
      if (pattern == null || pattern.isEmpty()) {
        continue;
      }
      boolean regex = om.isClassRegexMatcher();
      boolean annotation = om.isClassAnnotationMatcher();
      if (regex) {
        Pattern compiled;
        try {
          compiled = Pattern.compile(pattern);
        } catch (PatternSyntaxException e) {
          System.err.println("btrace ERROR: invalid class pattern: " + pattern);
          continue;
        }
        if (annotation) {
          annotationNamePatterns.add(compiled);
        } else {
          classNamePatterns.add(compiled);
        }
      } else if (annotation) {
        annotationNames.add(pattern);
      } else if (om.isSubtypeMatcher()) {
        superTypes.add(pattern);
      } else {
        classNames.add(pattern);
      }
    }
  }

  public boolean isCandidate(Class<?> target) {
    if (target == null || target.isInterface() || target.isPrimitive() || target.isArray()) {
      return false;
    }
    if (target == Reference.class) {
      return false;
    }
    try {
      if (target.getAnnotation(BTrace.class) != null) {
        return false;
      }
    } catch (Throwable t) {
      return false;
    }
    if (isNameMatching(target.getName())) {
      return true;
    }
    for (String superType : superTypes) {
      if (isSubTypeOf(target, superType)) {
        return true;
      }
    }
    if (annotationNames.isEmpty() && annotationNamePatterns.isEmpty()) {
      return false;
    }
    Annotation[] annotations = target.getAnnotations();
    if (annotations == null) {
      return false;
    }
    for (Annotation a : annotations) {
      String name = a.annotationType().getName();
      if (annotationNames.contains(name)) {
        return true;
      }
      for (Pattern p : annotationNamePatterns) {
        if (p.matcher(name).matches()) {
          return true;
        }
      }
    }
    return false;
  }

  public boolean isNameMatching(String className) {
    if (className == null) {
      return false;
    }
    if (classNames.contains(className)) {
      return true;
    }
    for (Pattern p : classNamePatterns) {
      if (p.matcher(className).matches()) {
        return true;
      }
    }
    return false;
  }

  public static boolean isSubTypeOf(Class<?> clazz, String typeName) {
    if (clazz == null || typeName == null) {
      return false;
    }
    Set<Class<?>> visited = new HashSet<Class<?>>();
    Deque<Class<?>> queue = new ArrayDeque<Class<?>>();
    queue.add(clazz);
    while (!queue.isEmpty()) {
      Class<?> c = queue.poll();
      if (!visited.add(c)) {
        continue;
      }
      if (typeName.equals(c.getName())) {
        return true;
      }
      Class<?> sup = c.getSuperclass();
      if (sup != null) {
        queue.add(sup);
      }
      for (Class<?> itf : c.getInterfaces()) {
        queue.add(itf);
      }
    }
    return false;
  }

  public static boolean isSubTypeOf(String typeName, ClassLoader loader, String... types) {
    if (typeName == null || Constants.OBJECT_INTERNAL.equals(typeName)) {
      return false;
    }
    if (types == null || types.length == 0) {
      return false;
    }
    boolean internal = types[0] != null && types[0].indexOf('/') >= 0;
    String name = internal ? typeName.replace('.', '/') : typeName.replace('/', '.');
    for (String t : types) {
      if (name.equals(t)) {
        return true;
      }
    }
    ClassLoader cl = loader != null ? loader : ClassLoader.getSystemClassLoader();
    ClassInfo info = ClassCache.getInstance().get(cl, name);
    if (info == null) {
      return false;
    }
    Collection<ClassInfo> supertypes = info.getSupertypes(false);
    if (supertypes == null) {
      return false;
    }
    for (ClassInfo sup : supertypes) {
      if (sup == null) {
        continue;
      }
      String supName = internal ? sup.getClassName() : sup.getJavaClassName();
      for (String t : types) {
        if (supName != null && supName.equals(t)) {
          return true;
        }
      }
    }
    return false;
  }

  public static boolean isSensitiveClass(String internalName) {
    return internalName != null && SENSITIVE_CLASSES.contains(internalName);
  }

  public static boolean isSensitiveMethod(String owner, String name, String desc) {
    if (owner == null || name == null) {
      return false;
    }
    Set<String> names = SENSITIVE_METHODS.get(owner);
    return names != null && names.contains(name);
  }
}
```

- A null `onMethods` iterable or a null entry is skipped; a null pattern is treated like an empty one.
- In `isCandidate`, the call to `getAnnotations()` is skipped when there are no annotation names or annotation patterns. The result is the same either way.
- `isSubTypeOf(Class, String)` walks the hierarchy breadth-first and keeps a visited set, so each interface is checked only once. A null `typeName` returns `false`.
- The sensitive-method table is an unmodifiable `Map<String, Set<String>>`. The sensitive-class prefixes go into a `PrefixMap` that is only read after the static initializer finishes.
- In `isSubTypeOf(String, ...)`, a null first entry in `types` selects Java-form comparison. Null supertype names never match.
