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

import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.TLS;

import java.io.File;

import static io.btrace.BTrace.*;

/**
 * Prints the files that the traced Java application opens through
 * {@code java.io.FileInputStream} and {@code java.io.FileOutputStream}.
 *
 * <p>Two constructors are traced:
 * <ul>
 *   <li>{@code FileInputStream(File)}: the file is reported as opened for reading;</li>
 *   <li>{@code FileOutputStream(File, boolean)}: the file is reported as opened for writing.</li>
 * </ul>
 * The other {@code File}- and {@code String}-based constructors of these classes delegate to
 * these two, so files opened through them are reported as well.
 *
 * <p>The file is recorded in a per-thread field when a constructor starts and is printed only
 * when that constructor returns. A constructor that fails, for example because the file does
 * not exist, does not reach its return point, so the file is not reported.
 *
 * <p>Streams created from a {@code java.io.FileDescriptor} are not reported, because no file
 * name is passed to those constructors.
 *
 * <p>The sample needs no extensions and no special setup.
 */
@BTrace
public class FileTracker {

    /**
     * The file whose stream is being constructed on the current thread, as text. It is set
     * when a traced constructor starts and is cleared when that constructor returns.
     */
    @TLS
    private static String openedFile;

    /**
     * Runs when a {@code FileInputStream(File)} constructor starts: remember the file.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "<init>")
    public static void inputStreamOpening(File file) {
        openedFile = str(file);
    }

    /**
     * Runs just before the {@code FileInputStream(File)} constructor returns normally: the
     * file is now open for reading.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "<init>",
              type = "void (java.io.File)",
              location = @Location(Kind.RETURN))
    public static void inputStreamOpened() {
        println("input stream opened on " + openedFile);
        openedFile = null;
    }

    /**
     * Runs when a {@code FileOutputStream(File, boolean)} constructor starts: remember the
     * file. The {@code append} flag is only needed to select this constructor.
     */
    @OnMethod(clazz = "java.io.FileOutputStream", method = "<init>")
    public static void outputStreamOpening(File file, boolean append) {
        openedFile = str(file);
    }

    /**
     * Runs just before the {@code FileOutputStream(File, boolean)} constructor returns
     * normally: the file is now open for writing.
     */
    @OnMethod(clazz = "java.io.FileOutputStream", method = "<init>",
              type = "void (java.io.File, boolean)",
              location = @Location(Kind.RETURN))
    public static void outputStreamOpened() {
        println("output stream opened on " + openedFile);
        openedFile = null;
    }
}
