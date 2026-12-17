# obfuscate-android

A reusable Gradle plugin that obfuscates selected Android application classes at compile time, plus a real Android APK module that exercises every transformation.

## Repository layout

| Path | Purpose |
| --- | --- |
| `build-logic/obfuscator-core` | ASM-based Java 17 engine: renaming, flattening, control flow, arithmetic, junk/bogus members, string encoding. |
| `build-logic/obfuscate-plugin` | Gradle plugin `com.example.obfuscate`; wires the engine into AGP's `ScopedArtifact.CLASSES` transform for each variant. |
| `test-app` | Android application with `ui`, `core` and `model` packages, real strings/arithmetic, and JUnit tests. |
| `scripts/verify_apk.py` | Checks that the produced APK contains DEX and that test literals did not survive as plaintext. |
| `.github/workflows/build.yml` | Builds, tests, verifies and uploads the APK on GitHub Actions. |

## Requirements

- Gradle **8.7 or newer** and JDK 17.
- Android SDK platform 35 + build-tools to produce an APK.
- AGP 8.6.1 (declared in the root build; compatible with Gradle 8.7+).

A Gradle wrapper JAR is deliberately **not** committed: this environment has no Gradle installation and the task forbids installing one. On a machine with Gradle installed, run `gradle wrapper --gradle-version 8.7` to generate one. CI uses `gradle/actions/setup-gradle@v4` with Gradle 8.7 instead.

## Usage

```kotlin
plugins {
    id("com.android.application")
    id("com.example.obfuscate")
}

obfuscate {
    includedPackages.addAll("com.example.app.core", "com.example.app.model")
    excludedPackages.add("com.example.app.publicapi")
    excludedClasses.add("com.example.app.MainActivity") // referenced by the manifest
    seed.set(20240917L)
    flattenPackages.set(true)
    flattenedPackage.set("o")
    stringObfuscation.set(true)
    verbose.set(true)
}
```

The plugin registers `obfuscateClasses<Variant>` for every Android variant and replaces the project-scope compiled classes before DEX conversion. A `build/tmp/obfuscate/<variant>/mapping.txt` report is produced for diagnostics. See [docs/CONFIGURATION.md](docs/CONFIGURATION.md) for all options.

## Transformations

- **Class/package renaming** — deterministic seeded short names; all bytecode references are updated with ASM `ClassRemapper`.
- **Package flattening** — selected classes are moved into one short package.
- **Identifier renaming** — private methods and fields of selected classes are renamed.
- **Control flow** — opaque predicates and discarded computations are inserted at method entry.
- **Arithmetic** — integer/long constants are replaced with equivalent XOR expressions.
- **Junk code** — synthetic, never-called fields and methods are injected.
- **Bogus code** — synthetic methods with opaque branches complicate static analysis.
- **String obfuscation** — string literals become encoded byte arrays; an injected private static decoder reconstructs them when accessed, so they are not readable as JVM string literals in the class file.

## Verification

```bash
gradle verifyAll                                   # core + plugin tests
gradle :test-app:assembleDebug :test-app:testDebugUnitTest
python3 scripts/verify_apk.py test-app/build/outputs/apk/debug/test-app-debug.apk
gradle :test-app:obfuscateVerifyConfiguration       # fail-fast plugin wiring check
```

GitHub Actions runs the same checks with the JDK and Android SDK preinstalled on `ubuntu-latest`, and uploads the real APK as a build artifact.

## Limitations

Renaming does not rewrite manifests, resources, reflection strings or JNI signatures; classes referenced from those places must be excluded. See [docs/LIMITATIONS.md](docs/LIMITATIONS.md) for the full list, including the local environment's inability to build an APK.
