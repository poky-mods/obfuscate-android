package com.example.obfuscate.core;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Immutable-in-practice configuration for {@link ObfuscationEngine}.
 *
 * <p>Package prefixes accept either dotted ({@code com.example.core}) or internal
 * ({@code com/example/core}) notation. Matching is boundary aware: {@code com.example.core}
 * matches that package and its children, but not {@code com.example.coreutils}.
 */
public final class ObfuscationConfig {

    private final Set<String> includedPackages = new LinkedHashSet<>();
    private final Set<String> excludedPackages = new LinkedHashSet<>();
    private final Set<String> excludedClasses = new LinkedHashSet<>();

    private long seed = 20240917L;
    private boolean renameClasses = true;
    private boolean flattenPackages = true;
    private boolean controlFlow = true;
    private boolean arithmetic = true;
    private boolean junkCode = true;
    private boolean bogusCode = true;
    private boolean stringObfuscation = true;
    private String flattenedPackage = "o";
    private boolean verbose;

    public Set<String> includedPackages() {
        return includedPackages;
    }

    public Set<String> excludedPackages() {
        return excludedPackages;
    }

    public Set<String> excludedClasses() {
        return excludedClasses;
    }

    public long seed() {
        return seed;
    }

    public boolean renameClasses() {
        return renameClasses;
    }

    public boolean flattenPackages() {
        return flattenPackages;
    }

    public boolean controlFlow() {
        return controlFlow;
    }

    public boolean arithmetic() {
        return arithmetic;
    }

    public boolean junkCode() {
        return junkCode;
    }

    public boolean bogusCode() {
        return bogusCode;
    }

    public boolean stringObfuscation() {
        return stringObfuscation;
    }

    public String flattenedPackage() {
        return flattenedPackage;
    }

    public boolean verbose() {
        return verbose;
    }

    public ObfuscationConfig addIncludedPackages(Collection<String> values) {
        values.stream().filter(ObfuscationConfig::hasText).map(ObfuscationConfig::internal).forEach(includedPackages::add);
        return this;
    }

    public ObfuscationConfig addExcludedPackages(Collection<String> values) {
        values.stream().filter(ObfuscationConfig::hasText).map(ObfuscationConfig::internal).forEach(excludedPackages::add);
        return this;
    }

    public ObfuscationConfig addExcludedClasses(Collection<String> values) {
        values.stream().filter(ObfuscationConfig::hasText).map(ObfuscationConfig::internal).forEach(excludedClasses::add);
        return this;
    }

    public ObfuscationConfig seed(long value) {
        seed = value;
        return this;
    }

    public ObfuscationConfig renameClasses(boolean value) {
        renameClasses = value;
        return this;
    }

    public ObfuscationConfig flattenPackages(boolean value) {
        flattenPackages = value;
        return this;
    }

    public ObfuscationConfig controlFlow(boolean value) {
        controlFlow = value;
        return this;
    }

    public ObfuscationConfig arithmetic(boolean value) {
        arithmetic = value;
        return this;
    }

    public ObfuscationConfig junkCode(boolean value) {
        junkCode = value;
        return this;
    }

    public ObfuscationConfig bogusCode(boolean value) {
        bogusCode = value;
        return this;
    }

    public ObfuscationConfig stringObfuscation(boolean value) {
        stringObfuscation = value;
        return this;
    }

    public ObfuscationConfig flattenedPackage(String value) {
        flattenedPackage = hasText(value) ? internal(value.trim()) : "o";
        return this;
    }

    public ObfuscationConfig verbose(boolean value) {
        verbose = value;
        return this;
    }

    /** Fails fast with a readable message before any bytecode is touched. */
    public void validate() {
        if (!flattenedPackage.matches("[A-Za-z_$][A-Za-z0-9_$]*(/[A-Za-z_$][A-Za-z0-9_$]*)*")) {
            throw new IllegalArgumentException(
                    "obfuscate.flattenedPackage must be a valid Java package path, got: " + flattenedPackage);
        }
        for (String prefix : includedPackages) {
            validatePrefix("includedPackages", prefix);
        }
        for (String prefix : excludedPackages) {
            validatePrefix("excludedPackages", prefix);
        }
        for (String clazz : excludedClasses) {
            if (!clazz.matches("[A-Za-z_$][A-Za-z0-9_$]*(/[A-Za-z_$][A-Za-z0-9_$]*)*")) {
                throw new IllegalArgumentException(
                        "obfuscate.excludedClasses contains an invalid class name: " + clazz);
            }
        }
    }

    /** Returns true when this class is inside an included package and not excluded. */
    public boolean isTarget(String internalName) {
        if (!includedPackages.isEmpty() && includedPackages.stream().noneMatch(p -> inPackage(internalName, p))) {
            return false;
        }
        if (excludedPackages.stream().anyMatch(p -> inPackage(internalName, p))) {
            return false;
        }
        return !excludedClasses.contains(internalName);
    }

    public static String internal(String name) {
        return name.trim().replace('.', '/');
    }

    private static boolean inPackage(String internalName, String packagePrefix) {
        int slash = internalName.lastIndexOf('/');
        String pkg = slash < 0 ? "" : internalName.substring(0, slash);
        return pkg.equals(packagePrefix) || pkg.startsWith(packagePrefix + "/");
    }

    private static void validatePrefix(String option, String prefix) {
        if (!prefix.matches("[A-Za-z_$][A-Za-z0-9_$]*(/[A-Za-z_$][A-Za-z0-9_$]*)*")) {
            throw new IllegalArgumentException(
                    "obfuscate." + option + " contains an invalid package prefix: " + prefix);
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
