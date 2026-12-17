package com.example.obfuscate.gradle;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** SDK-free TestKit checks for plugin resolution, DSL wiring and diagnostics. */
class ObfuscatePluginIntegrationTest {

    @TempDir
    Path projectDir;

    @Test
    void pluginResolvesAndReportsResolvedConfiguration() throws IOException {
        write("settings.gradle", "rootProject.name = 'sample'");
        write("build.gradle",
                "plugins { id 'com.example.obfuscate' }\n"
                        + "obfuscate {\n"
                        + "  includedPackages.set(['fixture.core'])\n"
                        + "  excludedClasses.set(['fixture.core.Skip'])\n"
                        + "  seed.set(7L)\n"
                        + "  stringObfuscation.set(false)\n"
                        + "}\n");

        BuildResult result = runner("obfuscateConfigReport").build();

        assertTrue(result.getOutput().contains("includedPackages=[fixture/core]"), result.getOutput());
        assertTrue(result.getOutput().contains("excludedClasses=[fixture/core/Skip]"), result.getOutput());
        assertTrue(result.getOutput().contains("seed=7"), result.getOutput());
        assertTrue(result.getOutput().contains("stringObfuscation=false"), result.getOutput());
    }

    @Test
    void defaultsAreUsableWithoutExplicitConfiguration() throws IOException {
        write("settings.gradle", "rootProject.name = 'sample'");
        write("build.gradle", "plugins { id 'com.example.obfuscate' }\n");

        BuildResult result = runner("obfuscateConfigReport").build();

        assertTrue(result.getOutput().contains("seed=20240917"), result.getOutput());
        assertTrue(result.getOutput().contains("renameClasses=true"), result.getOutput());
        assertTrue(result.getOutput().contains("flattenedPackage=o"), result.getOutput());
    }

    @Test
    void missingAndroidPluginFailsWithActionableMessage() throws IOException {
        write("settings.gradle", "rootProject.name = 'sample'");
        write("build.gradle", "plugins { id 'com.example.obfuscate' }\n");

        BuildResult result = runner("obfuscateVerifyConfiguration").buildAndFail();

        assertTrue(result.getOutput().contains("apply 'com.android.application'"), result.getOutput());
        assertTrue(result.getOutput().contains("No Android Gradle Plugin was detected"), result.getOutput());
    }

    private GradleRunner runner(String... tasks) {
        String[] arguments = new String[tasks.length + 1];
        System.arraycopy(tasks, 0, arguments, 0, tasks.length);
        arguments[tasks.length] = "--stacktrace";
        return GradleRunner.create()
                .withProjectDir(projectDir.toFile())
                .withPluginClasspath()
                .withArguments(arguments);
    }

    private void write(String name, String content) throws IOException {
        Path file = projectDir.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
