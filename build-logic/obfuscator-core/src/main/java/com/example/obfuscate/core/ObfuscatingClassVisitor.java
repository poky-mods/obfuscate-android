package com.example.obfuscate.core;

import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Applies method-level transformations to every method of a selected class. */
final class ObfuscatingClassVisitor extends ClassVisitor implements Opcodes {

    private final ObfuscationConfig config;
    private final ClassTransformState state;
    private final long seed;
    private final boolean transformBodies;

    ObfuscatingClassVisitor(ClassVisitor delegate, ObfuscationConfig config,
                            ClassTransformState state, long seed, boolean transformBodies) {
        super(ASM9, delegate);
        this.config = config;
        this.state = state;
        this.seed = seed;
        this.transformBodies = transformBodies;
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor,
                                     String signature, String[] exceptions) {
        MethodVisitor delegate = super.visitMethod(access, name, descriptor, signature, exceptions);
        if (!transformBodies || delegate == null) {
            return delegate;
        }
        return new ObfuscatingMethodVisitor(delegate, config, state, name, seed);
    }
}
