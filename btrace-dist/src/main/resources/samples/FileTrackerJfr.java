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

import static io.btrace.BTrace.*;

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

/**
 * Tracks the files the traced application opens and records one JDK Flight
 * Recorder event per opened file, instead of printing a line for it.
 * <p>
 * The sample covers two constructors:
 * <ul>
 *   <li>{@code java.io.FileInputStream(File)}, recorded with mode {@code input};</li>
 *   <li>{@code java.io.FileOutputStream(File, boolean)}, recorded with mode
 *       {@code output}.</li>
 * </ul>
 * Streams created from a {@code java.io.FileDescriptor} are not reported,
 * because they have no file name to record.
 * <p>
 * Each probe works in two steps: the entry handler remembers the file in a
 * thread-local ({@code @TLS}) field, and the return handler, which runs only
 * once the constructor has completed and the file is really open, creates,
 * fills and commits the event and then clears the field.
 * <p>
 * The script prints nothing. The events, of type {@code sampleFileOpen}
 * (shown as "File opened (BTrace sample)" under the categories "BTrace" /
 * "Sample scripts"), appear in a flight recording of the traced JVM, for
 * example one started with {@code jcmd <pid> JFR.start} and saved with
 * {@code jcmd <pid> JFR.dump}. The script uses the {@code btrace-jfr}
 * extension, which needs no setup.
 */
@BTrace
public class FileTrackerJfr {

    /** The JFR service, filled in by BTrace; used to create and commit events. */
    @Injected
    private static JfrService recorder;

    /** Factory for the file-open event type this script declares. */
    @Event(
        name = "sampleFileOpen",
        label = "File opened (BTrace sample)",
        description = "A file the traced application opened, recorded by a BTrace sample script",
        category = {"BTrace", "Sample scripts"},
        fields = {
            @Event.Field(type = Event.FieldType.STRING, name = "path"),
            @Event.Field(type = Event.FieldType.STRING, name = "mode")
        }
    )
    private static JfrEvent.Factory openEvents;

    /**
     * The file being opened on the current thread, as text. Set at constructor
     * entry and read (then cleared) at constructor return on the same thread.
     */
    @TLS
    private static String openedFile;

    /** Entry of {@code new FileInputStream(File)}: remember the file. */
    @OnMethod(clazz = "java.io.FileInputStream", method = "<init>")
    public static void inputStreamOpening(File file) {
        openedFile = str(file);
    }

    /** Return of {@code new FileInputStream(File)}: the file is open, record it. */
    @OnMethod(clazz = "java.io.FileInputStream", method = "<init>",
              type = "void (java.io.File)",
              location = @Location(Kind.RETURN))
    public static void inputStreamOpened() {
        recordOpen("input");
    }

    /** Entry of {@code new FileOutputStream(File, boolean)}: remember the file. */
    @OnMethod(clazz = "java.io.FileOutputStream", method = "<init>")
    public static void outputStreamOpening(File file, boolean append) {
        openedFile = str(file);
    }

    /** Return of {@code new FileOutputStream(File, boolean)}: the file is open, record it. */
    @OnMethod(clazz = "java.io.FileOutputStream", method = "<init>",
              type = "void (java.io.File, boolean)",
              location = @Location(Kind.RETURN))
    public static void outputStreamOpened() {
        recordOpen("output");
    }

    /**
     * Creates, fills and commits one event for the file remembered on this
     * thread, then clears the remembered file. Shared by both return handlers.
     */
    private static void recordOpen(String mode) {
        // Nothing remembered: the script was attached while the constructor
        // was already running, so its entry was missed.
        if (openedFile == null) {
            return;
        }
        JfrEvent event = recorder.prepareEvent(openEvents);
        recorder.setEventField(event, "path", openedFile);
        recorder.setEventField(event, "mode", mode);
        recorder.commit(event);
        openedFile = null;
    }
}
