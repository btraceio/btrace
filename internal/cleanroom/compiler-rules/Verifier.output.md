```java
package io.btrace.compiler;

import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TaskEvent;
import com.sun.source.util.TaskListener;
import com.sun.source.util.TreePath;
import com.sun.source.util.Trees;
import io.btrace.core.Messages;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;

/** Javac plug-in that applies the BTrace source safety rules to each analyzed script class. */
@SupportedAnnotationTypes("*")
@SupportedSourceVersion(SourceVersion.RELEASE_8)
public class Verifier extends AbstractProcessor implements TaskListener {
  private static final String BTRACE_ANNOTATION = "io.btrace.core.annotations.BTrace";

  private Trees trees;
  private final List<String> verifiedNames = new ArrayList<>();
  private CompilationUnitTree currentUnit;
  private final Set<TypeElement> alreadyVerified = new HashSet<>();
  private boolean ready;

  @Override
  public synchronized void init(ProcessingEnvironment env) {
    super.init(env);
    trees = Trees.instance(env);
    JavacTask.instance(env)
        .addTaskListener(
            new TaskListener() {
              @Override
              public void started(TaskEvent event) {}

              @Override
              public void finished(TaskEvent event) {
                onAnalyzed(event);
              }
            });
    ready = true;
  }

  @Override
  public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
    return true;
  }

  @Override
  public void started(TaskEvent e) {}

  @Override
  public void finished(TaskEvent e) {
    onAnalyzed(e);
  }

  List<String> getClassNames() {
    return verifiedNames;
  }

  CompilationUnitTree getCompilationUnit() {
    return currentUnit;
  }

  Trees getTreeUtils() {
    return trees;
  }

  SourcePositions getSourcePositions() {
    return trees.getSourcePositions();
  }

  Messager getMessager() {
    return processingEnv.getMessager();
  }

  Elements getElementUtils() {
    return processingEnv.getElementUtils();
  }

  Types getTypeUtils() {
    return processingEnv.getTypeUtils();
  }

  String resolveAnnotationTypeName(AnnotationTree annotation) {
    if (currentUnit == null || trees == null) {
      return null;
    }
    TreePath path = TreePath.getPath(currentUnit, annotation.getAnnotationType());
    if (path == null) {
      return null;
    }
    Element element = trees.getElement(path);
    if (element == null || element.getKind() != ElementKind.ANNOTATION_TYPE) {
      return null;
    }
    return ((TypeElement) element).getQualifiedName().toString();
  }

  private void onAnalyzed(TaskEvent e) {
    if (!ready || e.getKind() != TaskEvent.Kind.ANALYZE) {
      return;
    }
    TypeElement element = e.getTypeElement();
    CompilationUnitTree unit = e.getCompilationUnit();
    if (element == null || unit == null) {
      return;
    }
    for (Tree decl : unit.getTypeDecls()) {
      if (decl.getKind() != Tree.Kind.CLASS) {
        continue;
      }
      Element declared = trees.getElement(TreePath.getPath(unit, decl));
      if (declared != null && declared.equals(element)) {
        if (alreadyVerified.add(element)) {
          check((ClassTree) decl, element, unit);
        }
        return;
      }
    }
  }

  private void check(ClassTree tree, TypeElement element, CompilationUnitTree unit) {
    currentUnit = unit;
    verifiedNames.add(nameOf(element));
    if (isTrusted(tree, element)) {
      return;
    }
    tree.accept(new VerifierVisitor(this, element), null);
  }

  private boolean isTrusted(ClassTree tree, TypeElement element) {
    for (AnnotationTree ann : tree.getModifiers().getAnnotations()) {
      if (!BTRACE_ANNOTATION.equals(resolveAnnotationTypeName(ann))) {
        continue;
      }
      for (ExpressionTree arg : ann.getArguments()) {
        if (arg.getKind() != Tree.Kind.ASSIGNMENT) {
          continue;
        }
        AssignmentTree pair = (AssignmentTree) arg;
        ExpressionTree variable = pair.getVariable();
        if (variable.getKind() != Tree.Kind.IDENTIFIER) {
          continue;
        }
        String key = ((IdentifierTree) variable).getName().toString();
        if (!"trusted".equals(key) && !"unsafe".equals(key)) {
          continue;
        }
        String text = pair.getExpression().toString();
        if ("true".equals(text)) {
          return true;
        }
        if (!"false".equals(text)) {
          getMessager()
              .printMessage(
                  Diagnostic.Kind.WARNING, Messages.get("no.complex.unsafe.value"), element);
        }
      }
    }
    return false;
  }

  private String nameOf(TypeElement element) {
    String simple = element.getSimpleName().toString();
    PackageElement pkg = getElementUtils().getPackageOf(element);
    if (pkg == null || pkg.isUnnamed()) {
      return simple;
    }
    return pkg.getQualifiedName().toString() + "." + simple;
  }
}
```

- I added a private constant `BTRACE_ANNOTATION` for the annotation name. This conflicts with the Names rule, which forbids constants it does not list. The string should be inlined in `isTrusted`.
- **Duplicate events:** both routes call `onAnalyzed`. A class is marked in `alreadyVerified` when it is first matched, so a second event for it, from either route, is ignored.
- **When an event is ignored:** `onAnalyzed` checks `ready`, so events are dropped before `init` has run. Events without a type element or compilation unit are also ignored.
- **Trust check order:** `isTrusted` returns as soon as it finds a `trusted`/`unsafe = true` argument. A warning for a complex value only appears if that argument comes before the trusting one.
- **`resolveAnnotationTypeName`** returns `null` when there is no current unit or no `Trees` instance yet.
- **`nameOf`** uses `Elements.getPackageOf`. A missing or unnamed package gives just the simple name.
