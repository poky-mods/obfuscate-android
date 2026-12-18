package com.example.obfuscate.gradle;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

import com.example.obfuscate.core.ObfuscationConfig;

/** DSL exposed as the {@code obfuscate { ... }} block in an Android project. */
public abstract class ObfuscateExtension {

    public abstract ListProperty<String> getIncludedPackages();

    public abstract ListProperty<String> getExcludedPackages();

    public abstract ListProperty<String> getExcludedClasses();

    public abstract Property<Long> getSeed();

    public abstract Property<Boolean> getRenameClasses();

    public abstract Property<Boolean> getFlattenPackages();

    public abstract Property<Boolean> getControlFlow();

    public abstract Property<Boolean> getArithmetic();

    public abstract Property<Boolean> getJunkCode();

    public abstract Property<Boolean> getBogusCode();

    public abstract Property<Boolean> getStringObfuscation();

    public abstract Property<String> getFlattenedPackage();

    public abstract Property<Boolean> getVerbose();

    // Public no-arg constructor for Gradle extension creation and TestKit compatibility.
    public ObfuscateExtension() {
        getIncludedPackages().convention(Collections.emptyList());
        getExcludedPackages().convention(Collections.emptyList());
        getExcludedClasses().convention(Collections.emptyList());
        getSeed().convention(20240917L);
        getRenameClasses().convention(true);
        getFlattenPackages().convention(true);
        getControlFlow().convention(true);
        getArithmetic().convention(true);
        getJunkCode().convention(true);
        getBogusCode().convention(true);
        getStringObfuscation().convention(true);
        getFlattenedPackage().convention("o");
        getVerbose().convention(false);
    }

    /** Converts the Gradle DSL values into the core engine configuration. */
    public ObfuscationConfig toConfig() {
        return new ObfuscationConfig()
                .addIncludedPackages(getIncludedPackages().get())
                .addExcludedPackages(getExcludedPackages().get())
                .addExcludedClasses(getExcludedClasses().get())
                .seed(getSeed().get())
                .renameClasses(getRenameClasses().get())
                .flattenPackages(getFlattenPackages().get())
                .flattenedPackage(getFlattenedPackage().get())
                .controlFlow(getControlFlow().get())
                .arithmetic(getArithmetic().get())
                .junkCode(getJunkCode().get())
                .bogusCode(getBogusCode().get())
                .stringObfuscation(getStringObfuscation().get())
                .verbose(getVerbose().get());
    }

    /** Human-readable summary used by the config-report task and diagnostics. */
    public String describe() {
        return "includedPackages=" + format(getIncludedPackages().get().stream()
                        .map(ObfuscationConfig::internal).collect(Collectors.toList()))
                + "\nexcludedPackages=" + format(getExcludedPackages().get().stream()
                        .map(ObfuscationConfig::internal).collect(Collectors.toList()))
                + "\nexcludedClasses=" + format(getExcludedClasses().get().stream()
                        .map(ObfuscationConfig::internal).collect(Collectors.toList()))
                + "\nseed=" + getSeed().get()
                + "\nrenameClasses=" + getRenameClasses().get()
                + "\nflattenPackages=" + getFlattenPackages().get()
                + "\nflattenedPackage=" + getFlattenedPackage().get()
                + "\ncontrolFlow=" + getControlFlow().get()
                + "\narithmetic=" + getArithmetic().get()
                + "\njunkCode=" + getJunkCode().get()
                + "\nbogusCode=" + getBogusCode().get()
                + "\nstringObfuscation=" + getStringObfuscation().get()
                + "\nverbose=" + getVerbose().get();
    }

    private static String format(List<String> values) {
        return values.isEmpty() ? "<all>" : values.stream().collect(Collectors.joining(", ", "[", "]"));
    }
}
