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


import io.btrace.core.annotations.BTrace;
import io.btrace.core.annotations.Injected;
import io.btrace.core.annotations.OnMethod;
import io.btrace.core.annotations.Self;
import io.btrace.utils.ClassInfoService;

import static io.btrace.BTrace.concat;
import static io.btrace.BTrace.println;
import static io.btrace.BTrace.size;
import static io.btrace.BTrace.str;

@BTrace
public class Sizeof {
    // Filled in by BTrace. Reads public metadata of Class objects.
    @Injected
    private static ClassInfoService classInfo;

    @OnMethod(
            clazz = "javax.swing.JComponent",
            method = "<init>"
    )
    public static void onnew(@Self Object obj) {
        println(concat("object of: ", classInfo.name(classInfo.classOf(obj))));
        println(concat("size: ", str(size(obj))));
    }
}
