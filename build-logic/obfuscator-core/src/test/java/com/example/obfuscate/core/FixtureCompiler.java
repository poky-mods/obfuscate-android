package com.example.obfuscate.core;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compiles small in-memory Java fixtures with the JDK compiler available in CI. */
final class FixtureCompiler {

    private FixtureCompiler() {
    }

    static Map<String, byte[]> compile(String className, String source) throws IOException {
        return compile(Map.of(className, source));
    }

    static Map<String, byte[]> compile(Map<String, String> sources) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "Core tests require a JDK, not just a JRE");

        Path output = Files.createTempDirectory("obfuscate-fixtures");
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (StandardJavaFileManager manager = compiler.getStandardFileManager(diagnostics, null, null)) {
            List<JavaFileObject> units = new ArrayList<>();
            sources.forEach((name, code) -> units.add(new Source(name, code)));
            List<String> options = List.of("-d", output.toString(), "-encoding", "UTF-8");
            Boolean success = compiler.getTask(null, manager, diagnostics, options, null, units).call();
            assertTrue(Boolean.TRUE.equals(success), () -> "Fixture compilation failed: " + diagnostics.getDiagnostics());
        }

        Map<String, byte[]> result = new TreeMap<>();
        try (Stream<Path> files = Files.walk(output)) {
            for (Path path : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                String relative = output.relativize(path).toString().replace(File.separatorChar, '/');
                if (!relative.endsWith(".class")) {
                    continue;
                }
                result.put(relative.substring(0, relative.length() - ".class".length()), Files.readAllBytes(path));
            }
        }
        return result;
    }

    private static final class Source extends SimpleJavaFileObject {

        private final String code;

        Source(String className, String code) {
            super(URI.create("string:///" + className.replace('.', '/') + Kind.SOURCE.extension), Kind.SOURCE);
            this.code = code;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return code;
        }
    }
}
