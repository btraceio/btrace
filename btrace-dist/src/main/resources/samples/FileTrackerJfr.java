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
import io.btrace.core.annotations.Event;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.Kind;
import io.btrace.core.annotations.Location;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.TLS;
import io.btrace.core.jfr.JfrEvent;
import io.btrace.jfr.JfrService;

import java.io.File;

import static io.btrace.BTrace.str;

/**
 * Tracks files opened for reading or writing and records each one as a
 * JDK Flight Recorder (JFR) event instead of printing it.
 *
 * <p>The script traces two constructors:
 * <ul>
 *   <li>{@code java.io.FileInputStream(java.io.File)}, recorded with operation {@code read};</li>
 *   <li>{@code java.io.FileOutputStream(java.io.File, boolean)}, recorded with operation
 *       {@code write}.</li>
 * </ul>
 * The other {@code File}- and {@code String}-based constructors delegate to these two, so they
 * are covered as well. Streams created from a {@code java.io.FileDescriptor} have no file name
 * and are not reported.
 *
 * <p>The file name is remembered on constructor entry in a thread-local field. The event is
 * created, filled and committed only when the constructor returns, so a file that failed to
 * open is not recorded.
 *
 * <p>The script prints nothing. To see the events, start a flight recording in the traced JVM
 * (for example with {@code jcmd <pid> JFR.start}), dump it, and look for events named
 * {@code fileEvent} in the {@code btrace / samples} category, for example in JDK Mission Control.
 *
 * <p>Events are created and committed through the {@code btrace-jfr} extension, which needs only
 * the default {@code JFR_EVENTS} permission.
 */
@BTrace
public class FileTrackerJfr {

    // Filled in by BTrace. Creates and commits JFR events.
    @Injected
    private static JfrService jfr;

    /**
     * Declares the JFR event type. BTrace fills this field with the factory
     * used to create events of the type.
     */
    @Event(
        name = "fileEvent",
        label = "BTrace File Event",
        description = "BTrace sample event recorded when a file is opened",
        category = {"btrace", "samples"},
        fields = {
            @Event.Field(type = Event.FieldType.STRING, name = "fileName"),
            @Event.Field(type = Event.FieldType.STRING, name = "operation")
        }
    )
    private static JfrEvent.Factory fileEventFactory;

    /** Name of the file being opened for reading, per thread. */
    @TLS
    private static String inFile;

    /** Name of the file being opened for writing, per thread. */
    @TLS
    private static String outFile;

    /**
     * Entry of {@code FileInputStream(File)}: remember the file name.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "<init>")
    public static void onNewFileInputStream(File file) {
        inFile = str(file);
    }

    /**
     * Return of {@code FileInputStream(File)}: the file was opened, so record the event.
     */
    @OnMethod(clazz = "java.io.FileInputStream", method = "<init>",
              type = "void (java.io.File)",
              location = @Location(Kind.RETURN))
    public static void onNewFileInputStreamReturn() {
        recordEvent(inFile, "read");
        inFile = null;
    }

    /**
     * Entry of {@code FileOutputStream(File, boolean)}: remember the file name.
     */
    @OnMethod(clazz = "java.io.FileOutputStream", method = "<init>")
    public static void onNewFileOutputStream(File file, boolean append) {
        outFile = str(file);
    }

    /**
     * Return of {@code FileOutputStream(File, boolean)}: the file was opened, so record the event.
     */
    @OnMethod(clazz = "java.io.FileOutputStream", method = "<init>",
              type = "void (java.io.File, boolean)",
              location = @Location(Kind.RETURN))
    public static void onNewFileOutputStreamReturn() {
        recordEvent(outFile, "write");
        outFile = null;
    }

    /**
     * Creates, fills and commits one {@code fileEvent}.
     */
    private static void recordEvent(String fileName, String operation) {
        JfrEvent event = jfr.prepareEvent(fileEventFactory);
        jfr.setEventField(event, "fileName", fileName);
        jfr.setEventField(event, "operation", operation);
        jfr.commit(event);
    }
}
