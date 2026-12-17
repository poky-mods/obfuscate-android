package com.example.obfuscate.core;

import java.util.Random;
import java.util.Set;

/** Deterministic short-name generator with collision avoidance. */
final class NameGenerator {

    private static final char[] FIRST = "abcdefghijklmnopqrstuvwxyz".toCharArray();
    private static final char[] REST = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();
    private static final Set<String> KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
            "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
            "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native",
            "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp",
            "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void",
            "volatile", "while", "true", "false", "null", "record", "sealed", "yield", "var");

    private final Random random;
    private final Set<String> reserved;

    NameGenerator(long seed, Set<String> reserved) {
        this.random = new Random(seed);
        this.reserved = reserved;
    }

    String next() {
        while (true) {
            StringBuilder candidate = new StringBuilder();
            candidate.append(FIRST[random.nextInt(FIRST.length)]);
            int extra = random.nextInt(3);
            for (int i = 0; i < extra; i++) {
                candidate.append(REST[random.nextInt(REST.length)]);
            }
            String name = candidate.toString();
            if (!KEYWORDS.contains(name) && reserved.add(name)) {
                return name;
            }
        }
    }
}
