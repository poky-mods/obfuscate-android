package com.example.obfuscate.core;

import java.nio.charset.StandardCharsets;
import java.util.Random;

import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Rewrites constants, adds opaque control flow and encodes string literals. */
final class ObfuscatingMethodVisitor extends MethodVisitor implements Opcodes {

    private final ObfuscationConfig config;
    private final ClassTransformState state;
    private final String methodName;
    private final Random random;
    private final int stringKey;

    ObfuscatingMethodVisitor(MethodVisitor delegate, ObfuscationConfig config,
                             ClassTransformState state, String methodName, long seed) {
        super(ASM9, delegate);
        this.config = config;
        this.state = state;
        this.methodName = methodName;
        this.random = new Random(seed ^ Long.rotateLeft(methodName.hashCode(), 7));
        this.stringKey = (int) (seed ^ 0x5A5AL) & 0xFF;
    }

    @Override
    public void visitCode() {
        super.visitCode();
        if (!config.controlFlow() || methodName.equals("<init>") || methodName.equals("<clinit>")) {
            return;
        }
        // A discarded computation plus a predicate that can never be taken.
        // The forward jump targets the very next instruction, so behavior and
        // verifier-visible stack state are unchanged.
        int noise = random.nextInt();
        emitInt(noise);
        emitInt(noise ^ 0x5A5A5A5A);
        mv.visitInsn(IXOR);
        mv.visitInsn(POP);

        Label next = new Label();
        switch (random.nextInt(3)) {
            case 0:
                emitInt(0);
                mv.visitJumpInsn(IFNE, next);
                break;
            case 1:
                emitInt(1);
                mv.visitJumpInsn(IFEQ, next);
                break;
            default:
                int value = random.nextInt();
                emitInt(value);
                emitInt(value);
                mv.visitJumpInsn(IF_ICMPNE, next);
                break;
        }
        mv.visitLabel(next);
    }

    @Override
    public void visitInsn(int opcode) {
        if (config.arithmetic() && opcode >= ICONST_M1 && opcode <= ICONST_5) {
            emitObfuscatedInt(opcode - ICONST_0);
            return;
        }
        super.visitInsn(opcode);
    }

    @Override
    public void visitIntInsn(int opcode, int operand) {
        if (config.arithmetic() && (opcode == BIPUSH || opcode == SIPUSH)) {
            emitObfuscatedInt(operand);
            return;
        }
        super.visitIntInsn(opcode, operand);
    }

    @Override
    public void visitLdcInsn(Object value) {
        if (config.stringObfuscation() && value instanceof String) {
            if (state.decoderName == null) {
                throw new IllegalStateException("String decoder was not initialized for " + state.ownerInternalName);
            }
            byte[] encoded = encode((String) value);
            emitByteArray(encoded);
            emitInt(stringKey);
            mv.visitMethodInsn(INVOKESTATIC, state.ownerInternalName, state.decoderName,
                    "([BI)Ljava/lang/String;", false);
            state.needsDecoder = true;
            state.encodedStrings++;
            return;
        }
        if (config.arithmetic() && value instanceof Integer) {
            emitObfuscatedInt((Integer) value);
            return;
        }
        if (config.arithmetic() && value instanceof Long) {
            emitObfuscatedLong((Long) value);
            return;
        }
        super.visitLdcInsn(value);
    }

    private byte[] encode(String value) {
        byte[] raw = value.getBytes(StandardCharsets.UTF_8);
        byte[] encoded = new byte[raw.length];
        for (int i = 0; i < raw.length; i++) {
            encoded[i] = (byte) (raw[i] ^ stringKey ^ i);
        }
        return encoded;
    }

    private void emitByteArray(byte[] bytes) {
        emitInt(bytes.length);
        mv.visitIntInsn(NEWARRAY, T_BYTE);
        for (int i = 0; i < bytes.length; i++) {
            mv.visitInsn(DUP);
            emitInt(i);
            emitInt(bytes[i] & 0xFF);
            mv.visitInsn(BASTORE);
        }
    }

    private void emitObfuscatedInt(int value) {
        int first = 1 + random.nextInt(0xFFFF);
        int second = 1 + random.nextInt(0xFFFF);
        emitInt(value ^ first ^ second);
        emitInt(first);
        mv.visitInsn(IXOR);
        emitInt(second);
        mv.visitInsn(IXOR);
    }

    private void emitObfuscatedLong(long value) {
        long first = 1L + random.nextInt(0xFFFF);
        long second = 1L + random.nextInt(0xFFFF);
        emitLong(value ^ first ^ second);
        emitLong(first);
        mv.visitInsn(LXOR);
        emitLong(second);
        mv.visitInsn(LXOR);
    }

    private void emitInt(int value) {
        // Calls super deliberately: our own constants must not be re-obfuscated.
        super.visitLdcInsn(value);
    }

    private void emitLong(long value) {
        super.visitLdcInsn(value);
    }
}
