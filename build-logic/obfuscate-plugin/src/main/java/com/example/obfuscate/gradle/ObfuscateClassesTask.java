package com.example.obfuscate.gradle;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.Directory;
import org.gradle.api.file.RegularFile;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;

import com.example.obfuscate.core.ObfuscationConfig;
import com.example.obfuscate.core.ObfuscationEngine;
import com.example.obfuscate.core.ObfuscationResult;

/** Transforms the project-scope class files of one Android variant. */
public abstract class ObfuscateClassesTask extends DefaultTask {

    @InputFiles
    public abstract ListProperty<RegularFile> getInputJars();

    @InputFiles
    public abstract ListProperty<Directory> getInputDirectories();

    @OutputFile
    public abstract RegularFileProperty getOutputJar();

    @OutputFile
    public abstract RegularFileProperty getMappingFile();

    @Input
    public abstract ListProperty<String> getIncludedPackages();

    @Input
    public abstract ListProperty<String> getExcludedPackages();

    @Input
    public abstract ListProperty<String> getExcludedClasses();

    @Input
    public abstract Property<Long> getSeed();

    @Input
    public abstract Property<Boolean> getRenameClasses();

    @Input
    public abstract Property<Boolean> getFlattenPackages();

    @Input
    public abstract Property<Boolean> getControlFlow();

    @Input
    public abstract Property<Boolean> getArithmetic();

    @Input
    public abstract Property<Boolean> getJunkCode();

    @Input
    public abstract Property<Boolean> getBogusCode();

    @Input
    public abstract Property<Boolean> getStringObfuscation();

    @Input
    public abstract Property<String> getFlattenedPackage();

    @Input
    public abstract Property<Boolean> getVerbose();

    @TaskAction
    public void transform() {
        Map<String, byte[]> classes = new TreeMap<>();
        for (RegularFile jar : getInputJars().get()) {
            readJar(jar.getAsFile(), classes);
        }
        for (Directory directory : getInputDirectories().get()) {
            readDirectory(directory.getAsFile(), classes);
        }
        if (classes.isEmpty()) {
            getLogger().warn("obfuscate: no project classes were found; the transform is a no-op");
        }

        ObfuscationConfig config = new ObfuscationConfig()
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

        ObfuscationResult result;
        try {
            result = new ObfuscationEngine(config, getLogger()::lifecycle).obfuscate(classes);
        } catch (IllegalArgumentException | IllegalStateException failure) {
            throw new GradleException("obfuscate configuration or bytecode is invalid: " + failure.getMessage(), failure);
        }

        Path output = getOutputJar().get().getAsFile().toPath();
        Path mapping = getMappingFile().get().getAsFile().toPath();
        try {
            Files.createDirectories(output.getParent());
            Files.createDirectories(mapping.getParent());
            try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(output))) {
                for (Map.Entry<String, byte[]> entry : result.classes().entrySet()) {
                    jar.putNextEntry(new JarEntry(entry.getKey() + ".class"));
                    jar.write(entry.getValue());
                    jar.closeEntry();
                }
            }
            Files.writeString(mapping, result.mappingReport());
        } catch (IOException failure) {
            throw new UncheckedIOException("obfuscate: could not write transformed classes: " + failure.getMessage(), failure);
        }

        getLogger().lifecycle("obfuscate: " + result.classes().size() + " classes written to " + output);
        getLogger().lifecycle("obfuscate: " + result.encodedStringCount() + " string constants encoded; mapping: " + mapping);
    }

    private void readJar(File file, Map<String, byte[]> classes) {
        try (JarFile jar = new JarFile(file)) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory() || !entry.getName().endsWith(".class")) {
                    continue;
                }
                String name = entry.getName().substring(0, entry.getName().length() - ".class".length());
                if (isSkipped(name)) {
                    continue;
                }
                try (InputStream stream = jar.getInputStream(entry)) {
                    add(classes, name, stream.readAllBytes());
                }
            }
        } catch (IOException failure) {
            throw new UncheckedIOException("obfuscate: cannot read input jar " + file + ": " + failure.getMessage(), failure);
        }
    }

    private void readDirectory(File root, Map<String, byte[]> classes) {
        Path base = root.toPath();
        try (Stream<Path> files = Files.walk(base)) {
            for (Path path : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                String relative = base.relativize(path).toString().replace(File.separatorChar, '/');
                if (!relative.endsWith(".class")) {
                    continue;
                }
                String name = relative.substring(0, relative.length() - ".class".length());
                if (isSkipped(name)) {
                    continue;
                }
                add(classes, name, Files.readAllBytes(path));
            }
        } catch (IOException failure) {
            throw new UncheckedIOException("obfuscate: cannot read classes in " + root + ": " + failure.getMessage(), failure);
        }
    }

    private void add(Map<String, byte[]> classes, String name, byte[] bytes) {
        if (classes.putIfAbsent(name, bytes) != null) {
            getLogger().warn("obfuscate: duplicate class " + name + "; keeping the first definition");
        }
    }

    private static boolean isSkipped(String internalName) {
        return internalName.startsWith("META-INF/") || internalName.equals("module-info")
                || internalName.endsWith("/package-info");
    }

    /** Kept for parity with the extension; the plugin sets every property lazily. */
    public void configureFrom(ObfuscateExtension extension) {
        getIncludedPackages().set(extension.getIncludedPackages());
        getExcludedPackages().set(extension.getExcludedPackages());
        getExcludedClasses().set(extension.getExcludedClasses());
        getSeed().set(extension.getSeed());
        getRenameClasses().set(extension.getRenameClasses());
        getFlattenPackages().set(extension.getFlattenPackages());
        getControlFlow().set(extension.getControlFlow());
        getArithmetic().set(extension.getArithmetic());
        getJunkCode().set(extension.getJunkCode());
        getBogusCode().set(extension.getBogusCode());
        getStringObfuscation().set(extension.getStringObfuscation());
        getFlattenedPackage().set(extension.getFlattenedPackage());
        getVerbose().set(extension.getVerbose());
    }
}
