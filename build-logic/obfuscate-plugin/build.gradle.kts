plugins {
    `java-gradle-plugin`
}

group = "com.example.obfuscate"
version = "1.0.0"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

gradlePlugin {
    plugins {
        create("obfuscate") {
            id = "com.example.obfuscate"
            implementationClass = "com.example.obfuscate.gradle.ObfuscatePlugin"
            displayName = "Compile-time bytecode obfuscation"
            description = "Configurable class, identifier, control-flow and string obfuscation for Android builds."
        }
    }
}

dependencies {
    implementation(project(":obfuscator-core"))
    compileOnly(gradleApi())
    // The API artifact is enough: we never depend on AGP implementation classes.
    compileOnly("com.android.tools.build:gradle-api:8.6.1")
    // TestKit's plugin-under-test metadata is built from the runtime classpath,
    // so include the API jar there without pulling AGP's transitive dependencies.
    runtimeOnly("com.android.tools.build:gradle-api:8.6.1") {
        isTransitive = false
    }

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation(gradleTestKit())
    // TestKit loads the plugin class at runtime; AGP types appear in its API
    // signatures, so the API artifact must be present on the test runtime too.
    testRuntimeOnly("com.android.tools.build:gradle-api:8.6.1")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        events("failed", "skipped")
        showStandardStreams = false
    }
}
