# Project notes

## Environment
- This sandbox has no JDK, Gradle, Android SDK, `d8` or `adb`; only `git`, `gh`, `curl`, Python and Node are available. Do not install anything here — verification runs in GitHub Actions (`ubuntu-latest`, JDK 17, Gradle 8.7, preinstalled SDK).
- No Gradle wrapper JAR is committed by design; CI uses `gradle/actions/setup-gradle@v4`. Generate a wrapper locally with an existing Gradle install if needed.

## Architecture decisions
- The obfuscation plugin lives in the `build-logic` included build (`:obfuscator-core` + `:obfuscate-plugin`) and is resolved by id via `pluginManagement { includeBuild("build-logic") }`.
- AGP integration uses the supported `variant.artifacts.forScope(PROJECT).use(task).toTransform(ScopedArtifact.CLASSES, ...)` API, not internal AGP classes.
- Manifest-, reflection- and JNI-referenced classes must be excluded from renaming; `test-app` excludes `MainActivity`.
