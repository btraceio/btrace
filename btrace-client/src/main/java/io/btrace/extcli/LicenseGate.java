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
package io.btrace.extcli;

import java.io.IOException;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Shows an extension's declared license during {@code btracex install} and decides whether the
 * install may go on.
 *
 * <p>The license is the SPDX expression in the {@code BTrace-Extension-License} manifest attribute.
 * An expression made only of {@link #SHOWN_ONLY} identifiers, joined by {@code AND} or {@code OR},
 * is shown and accepted. Any other expression, including one with a {@code WITH} exception, is
 * shown together with the license texts the extension ships, and must be accepted: at a prompt, or
 * with {@code --accept-license} giving the exact expression. BTrace shows the texts as shipped and
 * never summarises them.
 */
final class LicenseGate {
  /** Licenses that are shown but need no acceptance. */
  static final Set<String> SHOWN_ONLY =
      Collections.unmodifiableSet(
          new HashSet<>(Arrays.asList("APACHE-2.0", "MIT", "BSD-2-CLAUSE", "BSD-3-CLAUSE")));

  /** Asks the user a yes/no question; {@code null} where nobody can answer. */
  interface Prompt {
    boolean confirm(String question) throws IOException;
  }

  /** How the license came to be accepted, as recorded in {@code .btracex-source}. */
  static final String SHOWN = "shown";

  static final String PROMPT = "accepted at prompt";
  static final String OPTION = "accepted with --accept-license";

  private LicenseGate() {}

  /**
   * Shows the license and returns how it was accepted.
   *
   * @throws IOException when the extension declares no license, ships no text for a license that
   *     needs acceptance, or the license is not accepted
   */
  static String check(ExtensionArchive archive, String acceptOption, Prompt prompt, PrintStream out)
      throws IOException {
    String expr = archive.license;
    if (expr == null) {
      throw new IOException(
          "Extension '"
              + archive.id
              + "' declares no license (BTrace-Extension-License in its manifest); nothing was"
              + " installed");
    }
    out.println("License: " + expr);
    if (shownOnly(expr)) {
      return SHOWN;
    }
    if (archive.licenseTexts.isEmpty()) {
      throw new IOException(
          "Extension '"
              + archive.id
              + "' declares "
              + expr
              + " but ships no LICENSE text to show; nothing was installed");
    }
    if (acceptOption != null) {
      if (normalise(acceptOption).equals(normalise(expr))) {
        out.println("Accepted with --accept-license.");
        return OPTION;
      }
      throw new IOException(
          "--accept-license '"
              + acceptOption
              + "' does not match the declared license '"
              + expr
              + "'; nothing was installed");
    }
    out.println();
    out.println("Extension '" + archive.id + "' is licensed under " + expr + ".");
    out.println("The license texts it ships follow.");
    for (Map.Entry<String, String> t : archive.licenseTexts.entrySet()) {
      out.println();
      out.println("----- " + t.getKey() + " -----");
      out.println(t.getValue());
    }
    out.println("----- end of license texts -----");
    if (prompt == null) {
      throw new IOException(
          "Extension '"
              + archive.id
              + "' is licensed under "
              + expr
              + ", which must be accepted. Nothing can answer a prompt here; read the texts above"
              + " and rerun with --accept-license '"
              + expr
              + "' to accept it.");
    }
    if (prompt.confirm("Accept " + expr + " for extension '" + archive.id + "'? [y/N] ")) {
      return PROMPT;
    }
    throw new IOException("License not accepted; nothing was installed");
  }

  /** Whether every identifier of {@code expr} is in {@link #SHOWN_ONLY}. */
  static boolean shownOnly(String expr) {
    String[] tokens = expr.replace("(", " ").replace(")", " ").trim().split("\\s+");
    boolean any = false;
    for (String t : tokens) {
      if (t.equals("AND") || t.equals("OR")) {
        continue;
      }
      if (!SHOWN_ONLY.contains(t.toUpperCase(Locale.ROOT))) {
        return false; // includes WITH, LicenseRef-*, and "+" forms
      }
      any = true;
    }
    return any;
  }

  private static String normalise(String expr) {
    return expr.trim().replaceAll("\\s+", " ");
  }
}
