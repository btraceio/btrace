import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public class GenStub {
  static Map<String, String> table = new HashMap<>();
  static Map<String, String[]> services = new HashMap<>();
  static StringBuilder out = new StringBuilder();
  static Set<String> seen = new HashSet<>();
  static TreeSet<String> imports = new TreeSet<>();
  static Set<String> nestedNames = new HashSet<>();

  public static void main(String[] a) throws Exception {
    String src = new String(Files.readAllBytes(Paths.get(a[0])), "UTF-8");
    Matcher sm = Pattern.compile("\\{\"(\\w+)\", \"([\\w.]+)\", \"([\\w-]+)\"\\}").matcher(src);
    while (sm.find()) services.put(sm.group(1), new String[] {sm.group(2), sm.group(3)});
    Matcher m = Pattern.compile("\"(\\S+) (\\S+) (\\S+)(?: compat=\\S+)?\"").matcher(src);
    while (m.find()) table.put(m.group(1) + " " + m.group(2), m.group(3));
    System.err.println("entries " + table.size());
    Class<?> c = Class.forName("io.btrace.core.BTraceUtils", false, GenStub.class.getClassLoader());
    collectNested(c);
    imports.add("java.lang.annotation.ElementType");
    imports.add("java.lang.annotation.Retention");
    imports.add("java.lang.annotation.RetentionPolicy");
    imports.add("java.lang.annotation.Target");
    emit(c, "", "");
    StringBuilder head = new StringBuilder();
    for (String i : imports) head.append("import ").append(i).append(";\n");
    head.append("\n");
    Files.write(Paths.get(a[1]), (head.toString() + out).getBytes("UTF-8"));
    int missing = 0;
    for (String k : table.keySet()) if (!seen.contains(k)) { System.err.println("table entry not emitted: " + k); missing++; }
    System.err.println("emitted " + seen.size() + ", unmatched " + missing);
  }

  static void collectNested(Class<?> c) {
    for (Class<?> n : c.getDeclaredClasses()) { nestedNames.add(n.getSimpleName()); collectNested(n); }
  }

  static String owner(Class<?> c) {
    String n = c.getName();
    String top = "io.btrace.core.BTraceUtils";
    return n.equals(top) ? "-" : n.substring(top.length());
  }

  static void emit(Class<?> c, String ind, String unused) throws Exception {
    boolean top = c.getDeclaringClass() == null;
    if (top) {
      out.append("/**\n * The {@code BTraceUtils} API of BTrace 3.0 and earlier, kept so old scripts still compile.\n"
          + " *\n * <p>Only the compiler sees this class. Every method is {@code native} and has no body: the agent\n"
          + " * rewrites each call when it loads the probe, to the core DSL ({@link io.btrace.BTrace}) or to a\n"
          + " * method of an extension service, as each method's documentation says. A probe whose call cannot\n"
          + " * be rewritten, because the extension is not installed, is refused.\n *\n"
          + " * @deprecated Use {@link io.btrace.BTrace} and the extension services.\n */\n");
      out.append("@Deprecated\npublic final class BTraceUtils {\n");
      out.append("  /**\n   * The extension whose service replaces a method. The compiler reads it to warn that the probe\n"
          + "   * needs that extension.\n   */\n"
          + "  @Retention(RetentionPolicy.CLASS)\n"
          + "  @Target(ElementType.METHOD)\n"
          + "  public @interface MovedTo {\n    /** The extension ids: the one whose service replaces the method, then any it also calls. */\n    String[] extension();\n  }\n\n");
    } else {
      out.append("\n").append(ind).append("/** The nested class {@code BTraceUtils.").append(c.getName().substring(c.getName().lastIndexOf('.') + 1).replace('$', '.').substring("BTraceUtils.".length())).append("} of the old API. */\n");
      out.append(ind).append("public static final class ").append(c.getSimpleName()).append(" {\n");
    }
    String in = ind + "  ";
    out.append(in).append("private ").append(c.getSimpleName()).append("() {}\n");
    List<Method> ms = new ArrayList<>();
    for (Method mt : c.getDeclaredMethods()) {
      int mod = mt.getModifiers();
      if (Modifier.isPublic(mod) && Modifier.isStatic(mod) && !mt.isSynthetic()) ms.add(mt);
    }
    ms.sort(Comparator.comparing((Method x) -> x.getName()).thenComparing(GenStub::desc));
    for (Method mt : ms) {
      String key = owner(c) + " " + mt.getName() + desc(mt);
      String target = table.get(key);
      if (target == null) { System.err.println("no table entry: " + key); continue; }
      seen.add(key);
      out.append("\n").append(in).append("/** Rewritten to ").append(describe(mt.getName(), target)).append(". */\n");
      if (target.startsWith("svc:")) {
        String ext = services.get(target.split(":")[1])[1];
        // the classForName adapter also calls the btrace-classloader service
        if (target.endsWith(":classForName")) {
          out.append(in).append("@MovedTo(extension = {\"").append(ext).append("\", \"").append(services.get("ClassLoader")[1]).append("\"})\n");
        } else {
          out.append(in).append("@MovedTo(extension = \"").append(ext).append("\")\n");
        }
      }
      out.append(in).append("public static native ");
      TypeVariable<Method>[] tps = mt.getTypeParameters();
      if (tps.length > 0) {
        out.append("<");
        for (int i = 0; i < tps.length; i++) {
          if (i > 0) out.append(", ");
          out.append(tps[i].getName());
          Type[] b = tps[i].getBounds();
          if (!(b.length == 1 && b[0] == Object.class)) {
            out.append(" extends ");
            for (int j = 0; j < b.length; j++) { if (j > 0) { out.append(" & "); } out.append(t(b[j])); }
          }
        }
        out.append("> ");
      }
      out.append(t(mt.getGenericReturnType())).append(" ").append(mt.getName()).append("(");
      Type[] ps = mt.getGenericParameterTypes();
      for (int i = 0; i < ps.length; i++) {
        if (i > 0) out.append(", ");
        String ts = t(ps[i]);
        if (mt.isVarArgs() && i == ps.length - 1) ts = ts.substring(0, ts.length() - 2) + "...";
        out.append(ts).append(" p").append(i);
      }
      out.append(")");
      Type[] ex = mt.getGenericExceptionTypes();
      if (ex.length > 0) {
        out.append(" throws ");
        for (int i = 0; i < ex.length; i++) { if (i > 0) { out.append(", "); } out.append(t(ex[i])); }
      }
      out.append(";\n");
    }
    List<Class<?>> nested = new ArrayList<>(Arrays.asList(c.getDeclaredClasses()));
    nested.removeIf(n -> !Modifier.isPublic(n.getModifiers()) || n.isAnnotation());
    nested.sort(Comparator.comparing(Class::getSimpleName));
    for (Class<?> n : nested) emit(n, in, "");
    out.append(ind).append("}\n");
  }

  static String describe(String name, String target) {
    String[] p = target.split(":", -1);
    String tname = p.length > 1 && !p[p.length > 1 ? 1 : 0].isEmpty() && !p[0].equals("svc") ? p[1] : name;
    if (p[0].equals("core")) {
      String n = p.length > 1 && !p[1].isEmpty() ? p[1] : name;
      return "{@code io.btrace.BTrace." + n + "}";
    }
    if (p[0].equals("svc")) {
      String[] s = services.get(p[1]);
      String n = p.length > 2 && !p[2].isEmpty() ? p[2] : name;
      return "{@code " + s[0] + "." + n + "} (extension {@code " + s[1] + "})";
    }
    return target;
  }

  static String desc(Method m) {
    StringBuilder b = new StringBuilder("(");
    for (Class<?> p : m.getParameterTypes()) b.append(d(p));
    return b.append(")").append(d(m.getReturnType())).toString();
  }

  static String d(Class<?> c) {
    if (c.isArray()) return c.getName().replace('.', '/');
    if (c == void.class) return "V";
    if (c.isPrimitive()) {
      return String.valueOf("ZBCSIJFD".charAt(Arrays.asList(boolean.class, byte.class, char.class, short.class, int.class, long.class, float.class, double.class).indexOf(c)));
    }
    return "L" + c.getName().replace('.', '/') + ";";
  }

  static String t(Type ty) {
    if (ty instanceof Class) {
      Class<?> c = (Class<?>) ty;
      if (c.isArray()) return t(c.getComponentType()) + "[]";
      if (c.isPrimitive()) return c.getName();
      Class<?> top = c;
      while (top.getEnclosingClass() != null) top = top.getEnclosingClass();
      String rel = c.getCanonicalName().substring(top.getPackage().getName().length() + 1);
      if (top.getName().equals("io.btrace.core.BTraceUtils")) return rel;
      if (nestedNames.contains(top.getSimpleName())) {
        System.err.println("name clash, kept qualified: " + c.getCanonicalName());
        return c.getCanonicalName();
      }
      if (!top.getPackage().getName().equals("java.lang")) imports.add(top.getName());
      return rel;
    }
    if (ty instanceof ParameterizedType) {
      ParameterizedType p = (ParameterizedType) ty;
      StringBuilder b = new StringBuilder(t(p.getRawType())).append("<");
      Type[] as = p.getActualTypeArguments();
      for (int i = 0; i < as.length; i++) { if (i > 0) { b.append(", "); } b.append(t(as[i])); }
      return b.append(">").toString();
    }
    if (ty instanceof TypeVariable) return ((TypeVariable<?>) ty).getName();
    if (ty instanceof WildcardType) {
      WildcardType w = (WildcardType) ty;
      if (w.getLowerBounds().length > 0) return "? super " + t(w.getLowerBounds()[0]);
      Type[] u = w.getUpperBounds();
      return u.length == 0 || u[0] == Object.class ? "?" : "? extends " + t(u[0]);
    }
    if (ty instanceof GenericArrayType) return t(((GenericArrayType) ty).getGenericComponentType()) + "[]";
    throw new IllegalArgumentException(ty.toString());
  }
}
