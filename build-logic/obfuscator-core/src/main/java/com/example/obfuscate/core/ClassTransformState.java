package com.example.obfuscate.core;

import java.util.HashSet;
import java.util.Set;

/** Per-class state shared by the renaming, injection and string visitors. */
final class ClassTransformState {

    String ownerInternalName;
    String decoderName;
    boolean needsDecoder;
    int encodedStrings;
    final Set<String> existingMethods = new HashSet<>();

    void remember(String methodName) {
        existingMethods.add(methodName);
    }

    String uniqueMethodName(String prefix) {
        String candidate = prefix;
        int suffix = 0;
        while (existingMethods.contains(candidate)) {
            candidate = prefix + "_" + suffix++;
        }
        existingMethods.add(candidate);
        return candidate;
    }
}
