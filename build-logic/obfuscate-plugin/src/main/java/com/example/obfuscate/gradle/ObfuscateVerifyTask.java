package com.example.obfuscate.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.TaskAction;

/** Fails with an actionable message when the plugin was applied to a non-Android project. */
public abstract class ObfuscateVerifyTask extends DefaultTask {

    @Input
    public abstract Property<Boolean> getAndroidPluginDetected();

    @TaskAction
    public void verify() {
        if (!getAndroidPluginDetected().get()) {
            throw new GradleException("obfuscate: apply 'com.android.application' or "
                    + "'com.android.library' before 'com.example.obfuscate'. "
                    + "No Android Gradle Plugin was detected, so no bytecode transform was registered.");
        }
        getLogger().lifecycle("obfuscate: Android plugin detected; variant transforms are registered.");
    }
}
