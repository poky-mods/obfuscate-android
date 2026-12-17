plugins {
    id("com.android.application")
    id("com.example.obfuscate")
}

android {
    namespace = "com.example.obfuscate.test"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.obfuscate.test"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

// The plugin transforms project-scope classes before DEX conversion.
// Manifest-referenced classes must be excluded because renaming them would
// also require rewriting the merged AndroidManifest.xml.
obfuscate {
    // Only the dedicated internal package is renamed in the APK. The classes
    // exercised by JVM unit tests stay stable (excluded below) so that the
    // test runtime can load them by their original names, while the internal
    // demo still exercises renaming, flattening and string encoding.
    includedPackages.addAll(
        "com.example.obfuscate.test.core",
        "com.example.obfuscate.test.model",
        "com.example.obfuscate.test.ui",
        "com.example.obfuscate.test.internal"
    )
    excludedClasses.addAll(
        "com.example.obfuscate.test.MainActivity",
        "com.example.obfuscate.test.core.Calculator",
        "com.example.obfuscate.test.core.SecretMessage",
        "com.example.obfuscate.test.model.User",
        "com.example.obfuscate.test.ui.StatusFormatter"
    )
    seed.set(20240917L)
    renameClasses.set(true)
    flattenPackages.set(true)
    flattenedPackage.set("o")
    controlFlow.set(true)
    arithmetic.set(true)
    junkCode.set(true)
    bogusCode.set(true)
    stringObfuscation.set(true)
    verbose.set(true)
}
