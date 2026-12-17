package com.example.obfuscate.test.core;

/** Arithmetic-heavy logic used to exercise equivalent-operation rewrites. */
public final class Calculator {

    private final int bias;

    public Calculator(int bias) {
        this.bias = bias;
    }

    public int combine(int first, int second) {
        int scaled = first * 3;
        return scaled + second + bias;
    }

    public long checksum(long seed) {
        return (seed ^ 0x5A5AL) + 123456789L;
    }

    public boolean isEven(int value) {
        return (value & 1) == 0;
    }
}
