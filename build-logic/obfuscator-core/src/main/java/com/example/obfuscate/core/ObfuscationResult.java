package com.example.obfuscate.core;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** Output of a transformation pass, including the deterministic mapping report. */
public final class ObfuscationResult {

    private final Map<String, byte[]> classes;
    private final Map<String, String> classMappings;
    private final Map<String, String> methodMappings;
    private final Map<String, String> fieldMappings;
    private final int stringCount;

    ObfuscationResult(Map<String, byte[]> classes,
                      Map<String, String> classMappings,
                      Map<String, String> methodMappings,
                      Map<String, String> fieldMappings,
                      int stringCount) {
        this.classes = Collections.unmodifiableMap(new TreeMap<>(classes));
        this.classMappings = Collections.unmodifiableMap(new TreeMap<>(classMappings));
        this.methodMappings = Collections.unmodifiableMap(new TreeMap<>(methodMappings));
        this.fieldMappings = Collections.unmodifiableMap(new TreeMap<>(fieldMappings));
        this.stringCount = stringCount;
    }

    public Map<String, byte[]> classes() {
        return classes;
    }

    public Map<String, String> classMappings() {
        return classMappings;
    }

    public Map<String, String> methodMappings() {
        return methodMappings;
    }

    public Map<String, String> fieldMappings() {
        return fieldMappings;
    }

    public int encodedStringCount() {
        return stringCount;
    }

    /** Stable, human-readable mapping file suitable for build diagnostics. */
    public String mappingReport() {
        StringBuilder out = new StringBuilder();
        out.append("# obfuscate mapping (regenerate with the same seed to reproduce)\n");
        out.append("# classes: ").append(classMappings.size())
                .append(", methods: ").append(methodMappings.size())
                .append(", fields: ").append(fieldMappings.size())
                .append(", encoded strings: ").append(stringCount).append('\n');
        classMappings.forEach((from, to) -> out.append("class ").append(from).append(" -> ").append(to).append('\n'));
        methodMappings.forEach((from, to) -> out.append("method ").append(from).append(" -> ").append(to).append('\n'));
        fieldMappings.forEach((from, to) -> out.append("field ").append(from).append(" -> ").append(to).append('\n'));
        return out.toString();
    }
}
