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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Javac plug-in that runs the BTrace safety rules on every analyzed script class and records the
 * names of the classes it has seen.
 */
@SupportedAnnotationTypes("*")
@SupportedSourceVersion(SourceVersion.RELEASE_8)
public class Verifier extends AbstractProcessor implements TaskListener {
  private static final Logger log = LoggerFactory.getLogger(Verifier.class);

  private static final String BTRACE_ANNOTATION = "io.btrace.core.annotations.BTrace";

  private final List<String> classNames = new ArrayList<>();
  private final Set<String> verified = new HashSet<>();
  private Trees treeUtils;
  private CompilationUnitTree compilationUnit;

  @Override
  public synchronized void init(ProcessingEnvironment env) {
    super.init(env);
    treeUtils = Trees.instance(env);
    try {
      JavacTask.instance(env)
          .addTaskListener(
              new TaskListener() {
                @Override
                public void started(TaskEvent e) {}

                @Override
                public void finished(TaskEvent e) {
                  handleFinished(e);
                }
              });
    } catch (IllegalArgumentException | IllegalStateException e) {
      log.warn("Unable to register task listener with javac", e);
    }
  }

  @Override
  public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
    return true;
  }

  @Override
  public void started(TaskEvent e) {}

  @Override
  public void finished(TaskEvent e) {
    handleFinished(e);
  }

  private synchronized void handleFinished(TaskEvent e) {
    if (treeUtils == null || e.getKind() != TaskEvent.Kind.ANALYZE) {
      return;
    }
    TypeElement typeElement = e.getTypeElement();
    CompilationUnitTree unit = e.getCompilationUnit();
    if (typeElement == null || unit == null) {
      return;
    }
    for (Tree decl : unit.getTypeDecls()) {
      if (decl.getKind() != Tree.Kind.CLASS) {
        continue;
      }
      Element element = treeUtils.getElement(new TreePath(new TreePath(unit), decl));
      if (typeElement.equals(element)) {
        verify(unit, (ClassTree) decl, typeElement);
        return;
      }
    }
  }

  private void verify(CompilationUnitTree unit, ClassTree classTree, TypeElement classElement) {
    String name = className(classElement);
    if (!verified.add(name)) {
      return;
    }
    compilationUnit = unit;
    classNames.add(name);
    if (isTrusted(classTree, classElement)) {
      return;
    }
    classTree.accept(new VerifierVisitor(this, classElement), null);
  }

  private String className(TypeElement classElement) {
    String simpleName = classElement.getSimpleName().toString();
    PackageElement pkg = processingEnv.getElementUtils().getPackageOf(classElement);
    if (pkg == null || pkg.isUnnamed()) {
      return simpleName;
    }
    return pkg.getQualifiedName().toString() + "." + simpleName;
  }

  private boolean isTrusted(ClassTree classTree, Element classElement) {
    boolean trusted = false;
    for (AnnotationTree annotation : classTree.getModifiers().getAnnotations()) {
      if (!BTRACE_ANNOTATION.equals(resolveAnnotationTypeName(annotation))) {
        continue;
      }
      for (ExpressionTree argument : annotation.getArguments()) {
        if (!(argument instanceof AssignmentTree)) {
          continue;
        }
        AssignmentTree assignment = (AssignmentTree) argument;
        ExpressionTree variable = assignment.getVariable();
        if (!(variable instanceof IdentifierTree)) {
          continue;
        }
        String key = ((IdentifierTree) variable).getName().toString();
        if (!"trusted".equals(key) && !"unsafe".equals(key)) {
          continue;
        }
        String value = assignment.getExpression().toString();
        if ("true".equals(value)) {
          trusted = true;
        } else if (!"false".equals(value)) {
          getMessager()
              .printMessage(
                  Diagnostic.Kind.WARNING, Messages.get("no.complex.unsafe.value"), classElement);
        }
      }
    }
    return trusted;
  }

  List<String> getClassNames() {
    return classNames;
  }

  CompilationUnitTree getCompilationUnit() {
    return compilationUnit;
  }

  Trees getTreeUtils() {
    return treeUtils;
  }

  SourcePositions getSourcePositions() {
    return treeUtils.getSourcePositions();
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
    if (compilationUnit == null || treeUtils == null) {
      return null;
    }
    TreePath path = TreePath.getPath(compilationUnit, annotation.getAnnotationType());
    if (path == null) {
      return null;
    }
    Element element = treeUtils.getElement(path);
    if (element == null || element.getKind() != ElementKind.ANNOTATION_TYPE) {
      return null;
    }
    return ((TypeElement) element).getQualifiedName().toString();
  }
}
```

- **Tracking verified classes:** I record which classes have been verified by their computed name in a `HashSet`. Event handling is `synchronized`, so an event arriving through both routes is handled only once.
- **Before `init`:** a `null` `Trees` instance means `init` has not run yet, so every event is ignored until then.
- **Listener registration:** if `JavacTask.instance(env)` or `addTaskListener` throws `IllegalArgumentException` or `IllegalStateException`, I log a warning and carry on. Events then still arrive through the directly installed listener.
- **No resolution context:** `resolveAnnotationTypeName` returns `null` when there is no current compilation unit yet.
- **Several trust arguments:** if the annotation has more than one matching argument, any one whose value is `true` makes the class trusted. A warning is given for each argument whose value is neither `true` nor `false`.
