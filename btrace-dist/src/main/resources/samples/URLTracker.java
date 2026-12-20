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
import io.btrace.core.annotations.Self;
import io.btrace.core.annotations.TLS;

import java.net.Proxy;
import java.net.URL;

import static io.btrace.core.BTraceUtils.*;

/**
 * Prints every URL that the traced application successfully opens a
 * connection to.
 * <p>
 * The sample shows how to pass data from a method-entry handler to the
 * matching method-return handler using a thread-local ({@code @TLS}) field.
 * On entry to {@code java.net.URL.openConnection()} or
 * {@code java.net.URL.openConnection(java.net.Proxy)}, the URL instance is
 * remembered for the current thread. When {@code openConnection} returns
 * normally, the remembered URL is printed and the field is cleared. If
 * {@code openConnection} throws, there is no return, so nothing is printed.
 * <p>
 * No arguments are needed. Attach this script to any Java application that
 * opens URLs, for example one that downloads resources over HTTP.
 */
@BTrace
public class URLTracker {

    /**
     * The URL whose {@code openConnection} is currently running on this
     * thread, or {@code null} if there is none.
     */
    @TLS
    private static URL url;

    /**
     * Entry to {@code URL.openConnection()}: remember the URL.
     */
    @OnMethod(clazz = "java.net.URL", method = "openConnection")
    public static void onOpenConnection(@Self URL self) {
        remember(self);
    }

    /**
     * Entry to {@code URL.openConnection(Proxy)}: remember the URL.
     * The proxy argument is received but not used.
     */
    @OnMethod(clazz = "java.net.URL", method = "openConnection")
    public static void onOpenConnectionWithProxy(@Self URL self, Proxy proxy) {
        remember(self);
    }

    /**
     * Return from either {@code openConnection} overload: the connection
     * was opened successfully, so print the URL and clear the field.
     */
    @OnMethod(clazz = "java.net.URL", method = "openConnection",
              location = @Location(Kind.RETURN))
    public static void onOpenConnectionReturn() {
        if (url != null) {
            println("opened url: " + str(url));
            url = null;
        }
    }

    // Shared by both entry handlers (one handler may not call another).
    private static void remember(URL self) {
        url = self;
    }
}
