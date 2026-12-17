pluginManagement {
    // The obfuscation plugin and its core library are built from source as an
    // included build. This makes `id("com.example.obfuscate")` resolvable by id
    // without publishing anything to a repository first.
    includeBuild("build-logic")

    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "obfuscate-android"

include(":test-app")
