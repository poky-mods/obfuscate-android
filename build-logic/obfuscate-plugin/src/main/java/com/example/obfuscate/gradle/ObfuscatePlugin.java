package com.example.obfuscate.gradle;

import java.util.concurrent.atomic.AtomicBoolean;

import org.gradle.api.Action;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.TaskProvider;

import com.android.build.api.artifact.ScopedArtifact;
import com.android.build.api.variant.AndroidComponentsExtension;
import com.android.build.api.variant.ScopedArtifacts;
import com.android.build.api.variant.Variant;

/** Entry point for the {@code com.example.obfuscate} Gradle plugin. */
public final class ObfuscatePlugin implements Plugin<Project> {

    @Override
    public void apply(Project project) {
        ObfuscateExtension extension = project.getExtensions()
                .create("obfuscate", ObfuscateExtension.class, project.getObjects());

        AtomicBoolean wired = new AtomicBoolean(false);
        Property<Boolean> androidDetected = project.getObjects().property(Boolean.class).convention(false);

        // Always available: useful for diagnostics and SDK-free integration tests.
        project.getTasks().register("obfuscateConfigReport", ObfuscateConfigReportTask.class, task -> {
            task.setGroup("obfuscate");
            task.setDescription("Prints the resolved obfuscation configuration.");
            task.getConfigurationSummary().set(project.provider(extension::describe));
        });
        project.getTasks().register("obfuscateVerifyConfiguration", ObfuscateVerifyTask.class, task -> {
            task.setGroup("obfuscate");
            task.setDescription("Verifies that the plugin is attached to an Android variant.");
            task.getAndroidPluginDetected().set(androidDetected);
        });

        project.getPluginManager().withPlugin("com.android.application",
                ignored -> wire(project, extension, wired, androidDetected));
        project.getPluginManager().withPlugin("com.android.library",
                ignored -> wire(project, extension, wired, androidDetected));

        project.afterEvaluate(evaluated -> {
            if (!wired.get()) {
                evaluated.getLogger().warn("obfuscate: no Android plugin detected; run "
                        + "'obfuscateVerifyConfiguration' for details. No bytecode was transformed.");
            }
        });
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void wire(Project project, ObfuscateExtension extension,
                             AtomicBoolean wired, Property<Boolean> androidDetected) {
        if (!wired.compareAndSet(false, true)) {
            return;
        }
        androidDetected.set(true);
        AndroidComponentsExtension components =
                (AndroidComponentsExtension) project.getExtensions().getByType(AndroidComponentsExtension.class);
        // The onVariants overload that takes an Action<Variant> is unambiguous
        // when the callback is typed as Action<Variant>.
        Action<Variant> callback = variant -> registerTransform(project, extension, variant);
        components.onVariants(components.selector().all(), callback);
    }

    private static void registerTransform(Project project, ObfuscateExtension extension, Variant variant) {
        String variantName = variant.getName();
        String taskName = "obfuscateClasses" + capitalize(variantName);

        TaskProvider<ObfuscateClassesTask> task = project.getTasks().register(
                taskName, ObfuscateClassesTask.class, obfuscate -> {
                    obfuscate.setGroup("obfuscate");
                    obfuscate.setDescription("Obfuscates compiled classes for the " + variantName + " variant.");
                    obfuscate.configureFrom(extension);
                    obfuscate.getOutputJar().set(project.getLayout().getBuildDirectory()
                            .file("tmp/obfuscate/" + variantName + "/classes.jar"));
                    obfuscate.getMappingFile().set(project.getLayout().getBuildDirectory()
                            .file("tmp/obfuscate/" + variantName + "/mapping.txt"));
                });

        variant.getArtifacts()
                .forScope(ScopedArtifacts.Scope.PROJECT)
                .use(task)
                .toTransform(
                        ScopedArtifact.CLASSES.INSTANCE,
                        ObfuscateClassesTask::getInputJars,
                        ObfuscateClassesTask::getInputDirectories,
                        ObfuscateClassesTask::getOutputJar);

        project.getLogger().lifecycle("obfuscate: registered transform for variant " + variantName);
    }

    private static String capitalize(String value) {
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
