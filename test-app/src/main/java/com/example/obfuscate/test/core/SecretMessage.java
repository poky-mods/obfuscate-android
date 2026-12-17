package com.example.obfuscate.test.core;

/** String-heavy logic used to exercise literal encoding and runtime decoding. */
public final class SecretMessage {

    private static final String PREFIX = "hidden-prefix";

    public String reveal() {
        return PREFIX + "-value-42";
    }

    public String choose(boolean enabled) {
        if (enabled) {
            return "enabled-path";
        }
        return "disabled-path";
    }
}
