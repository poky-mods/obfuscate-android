package com.example.obfuscate.core;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.util.CheckClassAdapter;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObfuscationEngineTest {

    @Test
    void renamesClassesAndUpdatesReferencesWhilePreservingBehaviour() throws Exception {
        Map<String, String> sources = Map.of(
                "fixture.core.Calculator",
                "package fixture.core; public class Calculator {"
                        + " private int offset = 7;"
                        + " public int add(int a, int b) { return a + b + offset; }"
                        + " public String label() { return \"secret-label\"; } }",
                "fixture.app.Caller",
                "package fixture.app; import fixture.core.Calculator;"
                        + " public class Caller { public int run() { return new Calculator().add(2, 3); } }");

        ObfuscationResult result = new ObfuscationEngine(baseConfig()).obfuscate(FixtureCompiler.compile(sources));

        // Both classes are renamed and their internal references updated.
        String calculatorRenamed = result.classMappings().get("fixture/core/Calculator");
        String callerRenamed = result.classMappings().get("fixture/app/Caller");
        assertNotNull(calculatorRenamed, "Calculator should have been renamed");
        assertNotNull(callerRenamed, "Caller should have been renamed");
        assertTrue(calculatorRenamed.startsWith("o/"), calculatorRenamed);
        assertTrue(callerRenamed.startsWith("o/"), callerRenamed);
        // Original names must no longer exist in the output map.
        assertFalse(result.classes().containsKey("fixture/core/Calculator"),
                "Original Calculator class must not be present after renaming");
        assertFalse(result.classes().containsKey("fixture/app/Caller"),
                "Original Caller class must not be present after renaming");
        // Behaviour is preserved via the renamed classes.
        assertEquals(12, invoke(result.classes(), callerRenamed.replace('/', '.'), "run"));
        assertEquals("secret-label", invoke(result.classes(), calculatorRenamed.replace('/', '.'), "label"));
    }

    @Test
    void stringLiteralsAreEncodedAndDecodedOnlyAtRuntime() throws Exception {
        String source = "package fixture; public class Strings {"
                + " public String secret() { return \"top-secret-value\"; } }";
        ObfuscationConfig config = baseConfig()
                .renameClasses(false)
                .controlFlow(false).arithmetic(false).junkCode(false).bogusCode(false);

        ObfuscationResult result = new ObfuscationEngine(config).obfuscate(FixtureCompiler.compile("fixture.Strings", source));
        byte[] bytes = result.classes().get("fixture/Strings");
        assertNotNull(bytes);
        assertFalse(new String(bytes, StandardCharsets.ISO_8859_1).contains("top-secret-value"));
        assertEquals(1, result.encodedStringCount());
        assertEquals("top-secret-value", invoke(result.classes(), "fixture.Strings", "secret"));

        Class<?> loaded = new ByteArrayClassLoader(result.classes()).loadClass("fixture.Strings");
        assertTrue(Arrays.stream(loaded.getDeclaredMethods())
                .anyMatch(method -> method.getName().startsWith("__obf$d")));
    }

    @Test
    void staticStringConstantsAreRemovedFromTheConstantPool() throws Exception {
        String source = "package fixture; public class Secrets {"
                + " private static final String TOKEN = \"static-secret-token\";"
                + " private static final int SIZE = Integer.parseInt(\"7\");"
                + " public String token() { return TOKEN + \"-suffix\"; }"
                + " public int size() { return SIZE; } }";
        ObfuscationConfig config = baseConfig()
                .renameClasses(false).controlFlow(false).arithmetic(false)
                .junkCode(false).bogusCode(false);

        ObfuscationResult result = new ObfuscationEngine(config)
                .obfuscate(FixtureCompiler.compile("fixture.Secrets", source));
        byte[] bytes = result.classes().get("fixture/Secrets");
        assertNotNull(bytes);
        assertFalse(new String(bytes, StandardCharsets.ISO_8859_1).contains("static-secret-token"),
                "static final String constant must not stay in the constant pool");
        assertEquals("static-secret-token-suffix", invoke(result.classes(), "fixture.Secrets", "token"));
        assertEquals(7, invoke(result.classes(), "fixture.Secrets", "size"));

        Class<?> loaded = new ByteArrayClassLoader(result.classes()).loadClass("fixture.Secrets");
        Field tokenField = Arrays.stream(loaded.getDeclaredFields())
                .filter(field -> field.getType() == String.class)
                .findFirst().orElseThrow();
        tokenField.setAccessible(true);
        assertEquals("static-secret-token", tokenField.get(null));
    }

    @Test
    void arithmeticAndControlFlowKeepResultsIdentical() throws Exception {
        String source = "package fixture; public class Logic {"
                + " public int compute(int x) { int c = 1000; return x * 3 + c; }"
                + " public long big(long x) { return x + 12345678901L; }"
                + " public String pick(int x) { if (x > 0) return \"positive-value\"; return \"other-value\"; } }";
        ObfuscationConfig config = baseConfig()
                .renameClasses(false).junkCode(false).bogusCode(false);

        ObfuscationResult result = new ObfuscationEngine(config).obfuscate(FixtureCompiler.compile("fixture.Logic", source));
        for (int value : new int[] {-5, 0, 7}) {
            assertEquals(value * 3 + 1000, invoke(result.classes(), "fixture.Logic", "compute", int.class, value));
            assertEquals(value + 12345678901L,
                    invoke(result.classes(), "fixture.Logic", "big", long.class, (long) value));
            assertEquals(value > 0 ? "positive-value" : "other-value",
                    invoke(result.classes(), "fixture.Logic", "pick", int.class, value));
        }
    }

    @Test
    void packageFlatteningCanBeDisabled() throws IOException {
        Map<String, byte[]> input = FixtureCompiler.compile("fixture.deep.Nested",
                "package fixture.deep; public class Nested { public int one() { return 1; } }");

        String flat = new ObfuscationEngine(baseConfig().flattenPackages(true))
                .obfuscate(input).classMappings().get("fixture/deep/Nested");
        String kept = new ObfuscationEngine(baseConfig().flattenPackages(false))
                .obfuscate(input).classMappings().get("fixture/deep/Nested");

        assertNotNull(flat);
        assertNotNull(kept);
        assertTrue(flat.startsWith("o/"), flat);
        assertTrue(kept.startsWith("fixture/deep/"), kept);
    }

    @Test
    void includeAndExcludeFiltersAreBoundaryAware() throws IOException {
        Map<String, byte[]> input = FixtureCompiler.compile(Map.of(
                "fixture.keep.Kept", "package fixture.keep; public class Kept {}",
                "fixture.keep.Excluded", "package fixture.keep; public class Excluded {}",
                "fixture.keep.sub.Child", "package fixture.keep.sub; public class Child {}",
                "fixture.other.Other", "package fixture.other; public class Other {}"));

        ObfuscationConfig config = new ObfuscationConfig()
                .seed(4242L)
                .addIncludedPackages(List.of("fixture.keep"))
                .addExcludedClasses(List.of("fixture.keep.Excluded"))
                .addExcludedPackages(List.of("fixture.keep.sub"));
        Map<String, String> mappings = new ObfuscationEngine(config).obfuscate(input).classMappings();

        assertEquals(1, mappings.size(), "Only fixture.keep.Kept should be selected");
        assertTrue(mappings.containsKey("fixture/keep/Kept"));
    }

    @Test
    void sameSeedProducesIdenticalOutput() throws IOException {
        Map<String, byte[]> input = FixtureCompiler.compile("fixture.Repeatable",
                "package fixture; public class Repeatable {"
                        + " private String name = \"value\";"
                        + " public String get() { return name; } }");

        ObfuscationResult first = new ObfuscationEngine(baseConfig()).obfuscate(input);
        ObfuscationResult second = new ObfuscationEngine(baseConfig()).obfuscate(input);

        assertEquals(first.classMappings(), second.classMappings());
        assertEquals(first.methodMappings(), second.methodMappings());
        assertEquals(first.fieldMappings(), second.fieldMappings());
        assertEquals(first.classes().keySet(), second.classes().keySet());
        for (String name : first.classes().keySet()) {
            assertArrayEquals(first.classes().get(name), second.classes().get(name), name);
        }
    }

    @Test
    void transformedBytecodePassesVerification() throws IOException {
        Map<String, byte[]> input = FixtureCompiler.compile(Map.of(
                "fixture.Verified", "package fixture; public class Verified {"
                        + " public int calc(int x) { return x + 42; }"
                        + " public String text() { return \"verified\"; } }",
                "fixture.User", "package fixture; public class User {"
                        + " public int run() { return new Verified().calc(1); } }"));

        ObfuscationResult result = new ObfuscationEngine(baseConfig()).obfuscate(input);
        for (Map.Entry<String, byte[]> entry : result.classes().entrySet()) {
            StringWriter output = new StringWriter();
            CheckClassAdapter.verify(new ClassReader(entry.getValue()), false, new PrintWriter(output));
            String report = output.toString();
            assertTrue(report.isEmpty(), entry.getKey() + ": " + report);
        }
    }

    @Test
    void junkAndBogusMembersAreInjectedWithoutChangingBehaviour() throws Exception {
        String source = "package fixture; public class Sample { public int value() { return 9; } }";
        ObfuscationConfig config = baseConfig().renameClasses(false)
                .controlFlow(false).arithmetic(false).stringObfuscation(false);

        ObfuscationResult result = new ObfuscationEngine(config).obfuscate(FixtureCompiler.compile("fixture.Sample", source));
        assertEquals(9, invoke(result.classes(), "fixture.Sample", "value"));

        Class<?> loaded = new ByteArrayClassLoader(result.classes()).loadClass("fixture.Sample");
        assertTrue(Arrays.stream(loaded.getDeclaredMethods())
                .anyMatch(method -> method.getName().contains("__obf$j")));
        assertTrue(Arrays.stream(loaded.getDeclaredMethods())
                .anyMatch(method -> method.getName().contains("__obf$b")));
        assertTrue(Arrays.stream(loaded.getDeclaredFields())
                .anyMatch(field -> field.getName().contains("__obf$f")));
    }

    private static ObfuscationConfig baseConfig() {
        return new ObfuscationConfig().seed(4242L).addIncludedPackages(List.of("fixture"));
    }

    private static Object invoke(Map<String, byte[]> classes, String className, String methodName, Object... args)
            throws Exception {
        Class<?> type = new ByteArrayClassLoader(classes).loadClass(className);
        // Supports two styles:
        // 1) invoke(..., value...) where primitive types are inferred.
        // 2) invoke(..., paramType, value, paramType, value, ...) for explicit types.
        Class<?>[] parameterTypes;
        Object[] values;
        if (args.length > 0 && args[0] instanceof Class<?>) {
            parameterTypes = new Class<?>[args.length / 2];
            values = new Object[args.length / 2];
            for (int i = 0; i < parameterTypes.length; i++) {
                parameterTypes[i] = (Class<?>) args[i * 2];
                values[i] = args[i * 2 + 1];
            }
        } else {
            parameterTypes = Arrays.stream(args)
                    .map(arg -> arg instanceof Integer ? int.class
                            : arg instanceof Long ? long.class
                            : arg instanceof Boolean ? boolean.class
                            : arg.getClass())
                    .toArray(Class<?>[]::new);
            values = args;
        }
        Method method = type.getDeclaredMethod(methodName, parameterTypes);
        method.setAccessible(true);
        Object instance = java.lang.reflect.Modifier.isStatic(method.getModifiers())
                ? null : type.getDeclaredConstructor().newInstance();
        return method.invoke(instance, values);
    }
}
