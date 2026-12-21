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

/** Selects the application classes a probe wants to instrument and lists those never touched. */
public class ClassFilter {
  private static final PrefixMap NEVER_CLASSES = new PrefixMap();
  private static final Map<String, Set<String>> NEVER_METHODS = new HashMap<>();

  static {
    NEVER_CLASSES.add("java/lang/Integer");
    NEVER_CLASSES.add("java/lang/Number");
    NEVER_CLASSES.add("java/lang/Object");
    NEVER_CLASSES.add("java/lang/String");
    NEVER_CLASSES.add("java/lang/StringUTF16");
    NEVER_CLASSES.add("java/lang/ThreadLocal");
    NEVER_CLASSES.add("java/lang/ThreadLocal$ThreadLocalMap");
    NEVER_CLASSES.add("java/lang/WeakPairMap");
    NEVER_CLASSES.add("java/lang/WeakPairMap$Pair$Weak");
    NEVER_CLASSES.add("java/lang/instrument/");
    NEVER_CLASSES.add("java/lang/invoke/");
    NEVER_CLASSES.add("java/lang/ref/");
    NEVER_CLASSES.add("java/util/concurrent/");
    NEVER_CLASSES.add("jdk/internal/");
    NEVER_CLASSES.add("sun/invoke/");
    NEVER_CLASSES.add("sun/reflect/");
    NEVER_CLASSES.add("io/btrace/");
    NEVER_CLASSES.add("java/lang/classfile/");

    neverMethods(
        "java/lang/Thread",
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
        "getUncaughtExceptionHandler");

    // pre-load ASM classes to avoid class loading during transformation
    ClassReader.class.getClassLoader();
    AnnotationVisitor.class.getClassLoader();
    FieldVisitor.class.getClassLoader();
    MethodVisitor.class.getClassLoader();
    Attribute.class.getClassLoader();
  }

  private final Set<String> exactNames = new HashSet<>();
  private final List<Pattern> namePatterns = new ArrayList<>();
  private final Set<String> exactAnnotations = new HashSet<>();
  private final List<Pattern> annotationPatterns = new ArrayList<>();
  private final List<String> parentTypes = new ArrayList<>();

  public ClassFilter(Iterable<OnMethod> onMethods) {
    for (OnMethod decl : onMethods) {
      String spec = decl.getClazz();
      if (spec == null || spec.isEmpty()) {
        continue;
      }
      boolean regex = decl.isClassRegexMatcher();
      boolean annotation = decl.isClassAnnotationMatcher();
      try {
        if (regex && annotation) {
          annotationPatterns.add(Pattern.compile(spec));
        } else if (regex) {
          namePatterns.add(Pattern.compile(spec));
        } else if (annotation) {
          exactAnnotations.add(spec);
        } else if (decl.isSubtypeMatcher()) {
          parentTypes.add(spec);
        } else {
          exactNames.add(spec);
        }
      } catch (PatternSyntaxException e) {
        System.err.println("btrace ERROR: invalid regex pattern '" + spec + "': " + e.getMessage());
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
    for (String parent : parentTypes) {
      if (isSubTypeOf(target, parent)) {
        return true;
      }
    }
    if (!exactAnnotations.isEmpty() || !annotationPatterns.isEmpty()) {
      for (Annotation annotation : target.getAnnotations()) {
        String annoName = annotation.annotationType().getName();
        if (exactAnnotations.contains(annoName)) {
          return true;
        }
        for (Pattern pattern : annotationPatterns) {
          if (pattern.matcher(annoName).matches()) {
            return true;
          }
        }
      }
    }
    return false;
  }

  public boolean isNameMatching(String className) {
    if (exactNames.contains(className)) {
      return true;
    }
    for (Pattern pattern : namePatterns) {
      if (pattern.matcher(className).matches()) {
        return true;
      }
    }
    return false;
  }

  public static boolean isSubTypeOf(Class<?> clazz, String typeName) {
    if (clazz == null) {
      return false;
    }
    Deque<Class<?>> pending = new ArrayDeque<>();
    Set<Class<?>> seen = new HashSet<>();
    pending.add(clazz);
    while (!pending.isEmpty()) {
      Class<?> type = pending.poll();
      if (!seen.add(type)) {
        continue;
      }
      if (type.getName().equals(typeName)) {
        return true;
      }
      Class<?> superclass = type.getSuperclass();
      if (superclass != null) {
        pending.add(superclass);
      }
      Collections.addAll(pending, type.getInterfaces());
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
    boolean internalForm = types[0].contains("/");
    String wanted = internalForm ? typeName.replace('.', '/') : typeName.replace('/', '.');
    for (String t : types) {
      if (wanted.equals(t)) {
        return true;
      }
    }
    ClassLoader cl = loader != null ? loader : ClassLoader.getSystemClassLoader();
    ClassInfo info = ClassCache.getInstance().get(cl, wanted);
    if (info == null) {
      return false;
    }
    Collection<ClassInfo> supertypes = info.getSupertypes(false);
    if (supertypes == null) {
      return false;
    }
    for (ClassInfo ancestor : supertypes) {
      String name = internalForm ? ancestor.getClassName() : ancestor.getJavaClassName();
      for (String t : types) {
        if (t.equals(name)) {
          return true;
        }
      }
    }
    return false;
  }

  public static boolean isSensitiveClass(String internalName) {
    return NEVER_CLASSES.contains(internalName);
  }

  public static boolean isSensitiveMethod(String owner, String name, String desc) {
    Set<String> names = NEVER_METHODS.get(owner);
    return names != null && names.contains(name);
  }

  private static void neverMethods(String owner, String... names) {
    Set<String> set = NEVER_METHODS.get(owner);
    if (set == null) {
      set = new HashSet<>();
      NEVER_METHODS.put(owner, set);
    }
    Collections.addAll(set, names);
  }
}
```

- `isSubTypeOf(Class<?>, String)` walks a work list (`pending`) and keeps a set of types already seen, so an interface reached by more than one path is checked only once.
- `isSensitiveClass` and `isSensitiveMethod` return `false` for a null name. `isSubTypeOf(String, ClassLoader, String...)` treats a null `types` array like an empty one and returns `false`.
- `isCandidate` skips reading the annotations when there are no annotation groups. Its catch for `Throwable` covers only the `BTrace` annotation check. If `getAnnotations()` throws later, the exception is not caught.
- The `btrace ERROR:` line includes the pattern and the regex error message.
