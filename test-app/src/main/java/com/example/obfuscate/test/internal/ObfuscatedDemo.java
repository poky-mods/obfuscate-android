package com.example.obfuscate.test.internal;

/**
 * Demo code that is intentionally obfuscated in the APK.
 *
 * <p>Kept separate from the classes used by JVM unit tests so that test
 * class names stay stable. This class exercises class/package renaming,
 * string encoding, arithmetic rewrites and control-flow injection.
 */
public final class ObfuscatedDemo {

    private static final String SECRET_TOKEN = "internal-secret-token";

    public String reveal() {
        return SECRET_TOKEN + "-42";
    }

    public int compute(int value) {
        return value * 7 + 1234;
    }

    public boolean choose(boolean enabled) {
        if (enabled) {
            return true;
        }
        return false;
    }
}
