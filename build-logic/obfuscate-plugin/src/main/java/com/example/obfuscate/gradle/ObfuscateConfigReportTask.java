package com.example.obfuscate.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.TaskAction;

/** Prints the resolved DSL configuration without requiring an Android SDK. */
public abstract class ObfuscateConfigReportTask extends DefaultTask {

    @Input
    public abstract Property<String> getConfigurationSummary();

    @TaskAction
    public void report() {
        getLogger().lifecycle("obfuscate configuration:\n" + getConfigurationSummary().get());
    }
}
