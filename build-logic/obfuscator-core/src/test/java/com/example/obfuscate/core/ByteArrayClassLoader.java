package com.example.obfuscate.core;

import java.util.Map;

/** Loads transformed classes directly from byte arrays for behavior checks. */
final class ByteArrayClassLoader extends ClassLoader {

    private final Map<String, byte[]> classes;

    ByteArrayClassLoader(Map<String, byte[]> classes) {
        super(ByteArrayClassLoader.class.getClassLoader());
        this.classes = classes;
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        byte[] bytes = classes.get(name.replace('.', '/'));
        if (bytes == null) {
            throw new ClassNotFoundException(name);
        }
        return defineClass(name, bytes, 0, bytes.length);
    }
}
