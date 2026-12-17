package com.example.obfuscate.test.ui;

/** Formatter in its own package so package flattening can be observed. */
public final class StatusFormatter {

    public static String format(int value) {
        return "result=" + value;
    }

    public static String decorate(String value) {
        return "[" + value + "]";
    }
}
