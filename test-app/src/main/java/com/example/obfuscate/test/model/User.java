package com.example.obfuscate.test.model;

/** A small data holder with private identifiers and string concatenation. */
public final class User {

    private final String name;
    private final int score;

    public User(String name, int score) {
        this.name = name;
        this.score = score;
    }

    public String display() {
        return name + ":" + score;
    }

    public int boosted() {
        return score * 2 + 10;
    }
}
