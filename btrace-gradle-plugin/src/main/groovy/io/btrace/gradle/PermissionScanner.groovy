package io.btrace.gradle

import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.util.ArrayDeque
import java.util.Collection
import java.util.Collections
import java.util.Deque
import java.util.List
import java.util.Set
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import io.btrace.extension.scan.BytecodePermissionRules

/**
 * Scans a compiled extension implementation JAR, and the classes it references on the class
 * path, to infer required permissions based on referenced JDK/runtime APIs.
 *
 * <p>Which API implies which permission is decided by {@link BytecodePermissionRules}, the same
 * source file the agent applies before it links an implementation. Only the traversal is here.
 */
final class PermissionScanner {

    static Set<String> scan(File jarFile, Collection<File> classpath = Collections.emptyList()) {
        Set<String> perms = [] as Set
        if (jarFile == null || !jarFile.exists()) return perms

        List<File> sources = []
        sources.add(jarFile)
        classpath?.each { File f ->
            if (f == null || !f.exists()) return
            if (isProvidedByAgent(f)) return
            sources.add(f)
        }

        Set<String> visited = [] as Set
        Deque<String> queue = new ArrayDeque<>()
        new ZipFile(jarFile).withCloseable { zip ->
            zip.entries().each { e ->
                if (!e.isDirectory() && e.name.endsWith('.class')) {
                    queue.add(e.name.substring(0, e.name.length() - '.class'.length()))
                }
            }
        }

        while (!queue.isEmpty()) {
            String cn = queue.removeFirst()
            if (!visited.add(cn)) continue
            InputStream is = openClassStream(cn, sources)
            if (is == null) continue
            try {
                Set<String> owners = [] as Set
                BytecodePermissionRules.scanClass(is.bytes, perms, owners)
                queue.addAll(owners)
            } finally {
                is.close()
            }
        }
        return perms
    }

    /**
     * Whether a class path entry is one of BTrace's own modules, which the agent provides and
     * whose classes are not the extension's code. Paths are compared with '/' separators so
     * that Windows paths match too.
     */
    static boolean isProvidedByAgent(File f) {
        String path = f.absolutePath.replace(File.separatorChar, (char) '/')
        return path.contains('/btrace-core') || path.contains('/btrace-runtime') || path.contains('/btrace-agent')
    }

    private static InputStream openClassStream(String internalName, List<File> sources) {
        String entry = internalName.endsWith('.class') ? internalName : (internalName + '.class')
        for (File f : sources) {
            if (f.isDirectory()) {
                File cf = new File(f, entry)
                if (cf.exists()) return new FileInputStream(cf)
            } else if (f.name.endsWith('.jar')) {
                try {
                    def zip = new ZipFile(f)
                    try {
                        def ze = zip.getEntry(entry)
                        if (ze != null) {
                            byte[] bytes = zip.getInputStream(ze).bytes
                            return new java.io.ByteArrayInputStream(bytes)
                        }
                    } finally {
                        zip.close()
                    }
                } catch (IOException ignored) { }
            }
        }
        return null
    }
}

