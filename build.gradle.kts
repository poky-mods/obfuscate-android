plugins {
    // AGP is applied per-module; declaring it here pins a single version for
    // the whole build. AGP 8.6.1 is compatible with Gradle 8.7+.
    id("com.android.application") version "8.6.1" apply false
}

tasks.register("verifyAll") {
    group = "verification"
    description = "Runs the obfuscator-core and plugin unit/integration tests from the included build."
    dependsOn(
        gradle.includedBuild("build-logic").task(":obfuscator-core:test"),
        gradle.includedBuild("build-logic").task(":obfuscate-plugin:test")
    )
}
