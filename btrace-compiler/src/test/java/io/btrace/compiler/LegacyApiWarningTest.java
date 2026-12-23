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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.PrintWriter;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;

/** Scripts written against BTraceUtils compile against its stub and are told what they need. */
class LegacyApiWarningTest {
  @Test
  void namesTheExtensionsAndHowToGetThem() {
    String err =
        compile(
            "import static io.btrace.core.BTraceUtils.*;\n"
                + "@BTrace\n"
                + "public class P {\n"
                + "  @OnMethod(clazz = \"a.B\", method = \"c\")\n"
                + "  public static void h(@ProbeClassName String c) {\n"
                + "    println(Strings.strstr(c, str(Sys.Env.property(\"x\"))));\n"
                + "  }\n"
                + "}\n");

    assertTrue(err.contains("P.java:2:"), err);
    assertTrue(
        err.contains("btrace-sysprops (property); btrace-utils (strstr)"),
        "extensions and their methods, sorted: " + err);
    assertTrue(err.contains("btracex install io.btrace:<extension>:<version>"), err);
    assertTrue(err.contains("--allowExtensions btrace-sysprops,btrace-utils"), err);
    assertTrue(err.indexOf("warning:") == err.lastIndexOf("warning:"), "warned once: " + err);
  }

  @Test
  void aFieldLookedUpByClassNameAlsoNeedsTheClassLoaderExtension() {
    String err =
        compile(
            "import static io.btrace.core.BTraceUtils.*;\n"
                + "import java.lang.reflect.Field;\n"
                + "@BTrace\n"
                + "public class P {\n"
                + "  private static Field f = field(\"a.B\", \"count\");\n"
                + "  @OnMethod(clazz = \"a.B\", method = \"c\")\n"
                + "  public static void h() { println(\"x\"); }\n"
                + "}\n");

    assertTrue(
        err.contains("btrace-classloader (field); btrace-reflection (field)"),
        "both extensions the rewritten call needs: " + err);
    assertTrue(
        err.contains("--allowExtensions btrace-classloader,btrace-reflection"),
        "the policy command allows both: " + err);
  }

  @Test
  void coreOnlyCallsNeedNoExtension() {
    String err =
        compile(
            "import static io.btrace.core.BTraceUtils.*;\n"
                + "@BTrace\n"
                + "public class P {\n"
                + "  @OnMethod(clazz = \"a.B\", method = \"c\")\n"
                + "  public static void h() { println(\"x\"); }\n"
                + "}\n");

    assertFalse(err.contains("BTraceUtils"), err);
  }

  private static String compile(String source) {
    StringWriter err = new StringWriter();
    assertNotNull(
        new Compiler()
            .compile(
                "P.java",
                source,
                new PrintWriter(err),
                null,
                System.getProperty("java.class.path")),
        "the script compiles against the stub: " + err);
    return err.toString();
  }
}
