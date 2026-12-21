```java
package io.btrace.instr;

import io.btrace.core.PrefixMap;
import io.btrace.core.annotations.BTrace;
import java.lang.annotation.Annotation;
import java.lang.ref.Reference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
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
 * Decides which application classes a probe wants to instrument, based on the class patterns of
 * its {@code @OnMethod} declarations, and lists the classes and methods that must never be
 * instrumented.
 */
public class ClassFilter {
  private static final PrefixMap SENSITIVE_CLASSES;
  private static final Map<String, Set<String>> SENSITIVE_METHODS;

  static {
    // Load ASM classes early; loading them during a class transformation can deadlock.
    ClassReader.class.getClassLoader();
    AnnotationVisitor.class.getClassLoader();
    FieldVisitor.class.getClassLoader();
    MethodVisitor.class.getClassLoader();
    Attribute.class.getClassLoader();

    PrefixMap classes = new PrefixMap();
    String[] prefixes =
        new String[] {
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
    Set<String> threadMethods =
        new HashSet<String>(
            Arrays.asList(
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
                "getUncaughtExceptionHandler"));
    methods.put("java/lang/Thread", Collections.unmodifiableSet(threadMethods));
    SENSITIVE_METHODS = Collections.unmodifiableMap(methods);
  }

  private final Set<String> classNames = new HashSet<String>();
  private final List<Pattern> classNamePatterns = new ArrayList<Pattern>();
  private final Set<String> annotationNames = new HashSet<String>();
  private final List<Pattern> annotationNamePatterns = new ArrayList<Pattern>();
  private final List<String> superTypes = new ArrayList<String>();

  public ClassFilter(Iterable<OnMethod> onMethods) {
    for (OnMethod om : onMethods) {
      String pattern = om.getClazz();
      if (pattern == null || pattern.isEmpty()) {
        continue;
      }
      boolean regex = om.isClassRegexMatcher();
      boolean annotation = om.isClassAnnotationMatcher();
      if (regex) {
        Pattern p;
        try {
          p = Pattern.compile(pattern);
        } catch (PatternSyntaxException e) {
          System.err.println("btrace ERROR: invalid regex pattern - " + pattern);
          continue;
        }
        if (annotation) {
          annotationNamePatterns.add(p);
        } else {
          classNamePatterns.add(p);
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
    if (target.isInterface() || target.isPrimitive() || target.isArray()) {
      return false;
    }
    if (target == Reference.class) {
      return false;
    }
    try {
      if (target.getAnnotation(BTrace.class) != null) {
        return false;
      }
    } catch (Throwable t) { // swallow: such a class cannot be inspected safely, so it is left alone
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

    if (!annotationNames.isEmpty() || !annotationNamePatterns.isEmpty()) {
      Annotation[] annotations = target.getAnnotations();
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
    }
    return false;
  }

  public boolean isNameMatching(String className) {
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
    if (clazz == null) {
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
      if (c.getName().equals(typeName)) {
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
    boolean internal = types[0].contains("/");
    String name = internal ? typeName.replace('.', '/') : typeName.replace('/', '.');
    for (String t : types) {
      if (name.equals(t)) {
        return true;
      }
    }
    ClassLoader cl = loader != null ? loader : ClassLoader.getSystemClassLoader();
    ClassInfo ci = ClassCache.getInstance().get(cl, name);
    if (ci == null) {
      return false;
    }
    Collection<ClassInfo> supertypes = ci.getSupertypes(false);
    if (supertypes == null) {
      return false;
    }
    for (ClassInfo st : supertypes) {
      String stName = internal ? st.getClassName() : st.getJavaClassName();
      for (String t : types) {
        if (t.equals(stName)) {
          return true;
        }
      }
    }
    return false;
  }

  public static boolean isSensitiveClass(String internalName) {
    return SENSITIVE_CLASSES.contains(internalName);
  }

  public static boolean isSensitiveMethod(String owner, String name, String desc) {
    Set<String> names = SENSITIVE_METHODS.get(owner);
    return names != null && names.contains(name);
  }
}
```

- `isSubTypeOf(Class, String)` walks the type graph breadth-first and keeps a visited set. This way each superclass and interface is checked only once.
- The sensitive method table is an unmodifiable map from owner to an unmodifiable set of names. The sensitive class prefixes go into a `PrefixMap` that is filled once in the static initializer and only read after that.
- In the constructor, only `PatternSyntaxException` is caught for an invalid regex. A pattern that is null is skipped the same way as an empty one.
- The annotation step of `isCandidate` calls `getAnnotations()` only when at least one annotation name or annotation pattern was declared. This does not change the result.
