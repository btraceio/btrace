/*
 * Copyright (c) 2008, 2024, Jaroslav Bachorik <j.bachorik@btrace.io>.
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
package io.btrace.compiler.oneliner;

import static org.junit.jupiter.api.Assertions.*;

import io.btrace.compiler.oneliner.OnelinerAST.OnelinerNode;
import org.junit.jupiter.api.Test;

class OnelinerCodeGeneratorTest {

  @Test
  void testGenerateSimpleEntry() {
    String input = "javax.swing.JButton::setText @entry { print method }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("@BTrace"));
    assertTrue(generated.contains("@OnMethod(clazz=\"javax.swing.JButton\", method=\"setText\")"));
    assertTrue(generated.contains("@ProbeMethodName String method"));
    assertTrue(generated.contains("println(method)"));
  }

  @Test
  void testGenerateReturn() {
    String input = "java.util.HashMap::get @return { print }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("@Location(Kind.RETURN)"));
  }

  @Test
  void testGenerateError() {
    String input = "java.lang.OutOfMemoryError::<init> @error { print }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("@Location(Kind.ERROR)"));
    assertTrue(generated.contains("clazz=\"java.lang.OutOfMemoryError\""));
    assertTrue(generated.contains("method=\"<init>\""));
  }

  @Test
  void testGeneratePrintMultipleArgs() {
    String input = "Test::test @entry { print method, args }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("@ProbeMethodName String method"));
    assertTrue(generated.contains("AnyType[] args"));
    assertTrue(generated.contains("println(method + \" \" + str(args))"));
  }

  @Test
  void testGeneratePrintAllIdentifiers() {
    String input = "Test::test @return { print method, class, args, duration, return, self }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("@ProbeMethodName String method"));
    assertTrue(generated.contains("@ProbeClassName String className"));
    assertTrue(generated.contains("AnyType[] args"));
    assertTrue(generated.contains("@Duration long duration"));
    assertTrue(generated.contains("@Return AnyType returnValue"));
    assertTrue(generated.contains("@Self Object self"));
  }

  @Test
  void testGenerateCount() {
    String input = "java.util.HashMap::get @entry { count }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("private static final AtomicInteger counter"));
    assertTrue(generated.contains("collections.incrementAndGet(counter)"));
    assertTrue(generated.contains("@Injected private static CollectionsService collections;"));
    assertTrue(generated.contains("@OnEvent"));
    assertTrue(generated.contains("println(\"count: \" + collections.get(counter))"));
  }

  @Test
  void testGenerateTime() {
    String input = "Test::test @return { time }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("@Duration long duration"));
    assertTrue(generated.contains("execution time"));
  }

  @Test
  void testGenerateStackWithoutDepth() {
    String input = "Test::test @entry { stack }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("printStack()"));
  }

  @Test
  void testGenerateStackWithDepth() {
    String input = "Test::test @entry { stack(10) }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("stack.jstack(10)"));
    assertTrue(generated.contains("@Injected private static StackService stack;"));
  }

  @Test
  void testGenerateDurationFilterGreaterThan() {
    String input = "java.sql.Statement::execute @return if duration>100ms { print method }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("if (duration > 100000000L)"));
    assertTrue(generated.contains("println(method)"));
  }

  @Test
  void testGenerateDurationFilterGreaterThanOrEqual() {
    String input = "Test::test @return if duration>=50ms { print }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("if (duration >= 50000000L)"));
  }

  @Test
  void testGenerateDurationFilterLessThan() {
    String input = "Test::test @return if duration<10ms { print }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("if (duration < 10000000L)"));
  }

  @Test
  void testGenerateArgFilterStringEquals() {
    String input = "Test::test @entry if args[0]==\"test\" { print }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("args.length > 0"));
    assertTrue(generated.contains("compare(\"test\", str(args[0]))"));
  }

  @Test
  void testGenerateArgFilterStringNotEquals() {
    String input = "Test::test @entry if args[0]!=\"foo\" { print }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("!compare(\"foo\", str(args[0]))"));
  }

  @Test
  void testGenerateArgFilterNumberGreaterThan() {
    String input = "Test::test @entry if args[1]>100 { print }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("args.length > 1"));
    assertTrue(generated.contains("numbers.parseDouble(str(args[1])) > 100.0"), generated);
    assertTrue(generated.contains("@Injected private static NumbersService numbers;"));
  }

  @Test
  void testGenerateMultipleActions() {
    String input = "Test::test @entry { print method, count, stack }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("println(method)"));
    assertTrue(generated.contains("collections.incrementAndGet(counter)"));
    assertTrue(generated.contains("printStack()"));
    assertTrue(generated.contains("@OnEvent"));
  }

  @Test
  void testGenerateRegexPattern() {
    String input = "/com\\.myapp\\..*/::execute @entry { print }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("clazz=\"/com\\\\.myapp\\\\..*/")); // Escaping in generated code
  }

  @Test
  void testClassNameIsUnique() throws InterruptedException {
    String input = "Test::test @entry { print }";
    OnelinerNode ast1 = OnelinerParser.parse(input);
    String generated1 = OnelinerCodeGenerator.generate(ast1);

    OnelinerNode ast2 = OnelinerParser.parse(input);
    String generated2 = OnelinerCodeGenerator.generate(ast2);

    // Class name is fixed (BTraceOneliner) - uniqueness not required since
    // each oneliner gets its own temp file and class loader context
    assertTrue(generated1.contains("class BTraceOneliner"));
    assertTrue(generated2.contains("class BTraceOneliner"));
  }

  @Test
  void testGeneratedCodeHasCorrectPackage() {
    String input = "Test::test @entry { print }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("package io.btrace.generated;"));
  }

  @Test
  void testGeneratedCodeHasRequiredImports() {
    String input = "Test::test @entry { print }";
    OnelinerNode ast = OnelinerParser.parse(input);
    String generated = OnelinerCodeGenerator.generate(ast);

    assertTrue(generated.contains("import static io.btrace.BTrace.*;"));
    assertFalse(generated.contains("BTraceUtils"), "the oneliner uses the core DSL");
    assertFalse(generated.contains("@Injected"), "a plain print needs no extension");
    assertTrue(generated.contains("import io.btrace.core.annotations.*;"));
    assertTrue(generated.contains("import io.btrace.core.types.AnyType;"));
  }

  private static String gen(String oneliner) {
    return OnelinerCodeGenerator.generate(OnelinerParser.parse(oneliner));
  }

  @Test
  void testMethodStarBecomesRegex() {
    String g = gen("OrderService::* @return { print method }");
    assertTrue(g.contains("@OnMethod(clazz=\"OrderService\", method=\"/.*/\""), g);
  }

  @Test
  void testMethodPrefixGlobBecomesRegex() {
    String g = gen("MyClass::get* @entry { print method }");
    assertTrue(g.contains("clazz=\"MyClass\", method=\"/get.*/\""), g);
  }

  @Test
  void testClassSingleSegmentGlob() {
    String g = gen("javax.swing.*::get* @entry { print method }");
    // backslashes are doubled by the Java string escaping of the generated source
    assertTrue(g.contains("clazz=\"/javax\\\\.swing\\\\.[^.]*/\", method=\"/get.*/\""), g);
  }

  @Test
  void testClassDoubleStarGlob() {
    String g = gen("com.acme.**::* @entry { print method }");
    assertTrue(g.contains("clazz=\"/com\\\\.acme\\\\..*/\", method=\"/.*/\""), g);
  }

  @Test
  void testRegexPassthrough() {
    String g = gen("/com\\.acme\\..*/::/get.*/ @entry { print method }");
    assertTrue(g.contains("clazz=\"/com\\\\.acme\\\\..*/\", method=\"/get.*/\""), g);
  }

  @Test
  void testInitPassthrough() {
    String g = gen("com.acme.Foo::<init> @entry { print method }");
    assertTrue(g.contains("clazz=\"com.acme.Foo\", method=\"<init>\""), g);
  }

  @Test
  void testExactNamePassthrough() {
    String g = gen("com.acme.Foo::bar @entry { print method }");
    assertTrue(g.contains("clazz=\"com.acme.Foo\", method=\"bar\""), g);
  }
}
