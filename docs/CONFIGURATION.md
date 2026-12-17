# Configuration reference

All options live in the `obfuscate { ... }` DSL block. Every property has a convention, so applying the plugin with no configuration is valid.

| Option | Gradle type | Default | Meaning |
| --- | --- | --- | --- |
| `includedPackages` | `ListProperty<String>` | empty (all packages) | Package prefixes to transform. Dotted and slash notation both work; matching is boundary aware. |
| `excludedPackages` | `ListProperty<String>` | empty | Package prefixes that are never transformed, even when included. |
| `excludedClasses` | `ListProperty<String>` | empty | Fully qualified classes that are never transformed. Use this for manifest/JNI/reflection entry points. |
| `seed` | `Property<Long>` | `20240917` | Determines all generated names and constants. The same seed and inputs produce identical output. |
| `renameClasses` | `Property<Boolean>` | `true` | Rename selected classes and update all references. |
| `flattenPackages` | `Property<Boolean>` | `true` | Move renamed classes into `flattenedPackage`. Ignored when `renameClasses` is false. |
| `flattenedPackage` | `Property<String>` | `o` | Destination package for flattened classes. |
| `controlFlow` | `Property<Boolean>` | `true` | Insert opaque predicates and discarded computations. |
| `arithmetic` | `Property<Boolean>` | `true` | Replace int/long constants with equivalent XOR expressions. |
| `junkCode` | `Property<Boolean>` | `true` | Inject unused synthetic fields and methods. |
| `bogusCode` | `Property<Boolean>` | `true` | Inject synthetic methods with opaque branches. |
| `stringObfuscation` | `Property<Boolean>` | `true` | Encode string constants and inject a runtime decoder. |
| `verbose` | `Property<Boolean>` | `false` | Log selection counts, renamed members and encoded-string counts. |

## Example

```kotlin
obfuscate {
    includedPackages.addAll("com.example.app.core", "com.example.app.model")
    excludedPackages.add("com.example.app.api")
    excludedClasses.addAll("com.example.app.MainActivity", "com.example.app.App")
    seed.set(987654321L)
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
```

## Diagnostics tasks

- `obfuscateConfigReport` — prints the resolved configuration; works without an Android SDK.
- `obfuscateVerifyConfiguration` — fails with an actionable message if neither `com.android.application` nor `com.android.library` was applied.
- `obfuscateClasses<Variant>` — the generated per-variant transform task; its mapping file is at `build/tmp/obfuscate/<variant>/mapping.txt`.

Invalid package names, invalid flattened package names and unreadable class input fail the build with a GradleException that names the offending option.
