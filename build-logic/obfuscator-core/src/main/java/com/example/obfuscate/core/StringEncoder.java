package com.example.obfuscate.core;

import java.nio.charset.StandardCharsets;

import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

final class StringEncoder implements Opcodes {

    private StringEncoder() {
    }

    static int keyFor(long seed) {
        return (int) (seed ^ 0x5A5AL) & 0xFF;
    }

    static void emitDecoded(MethodVisitor mv, String value, int key, String owner, String decoderName) {
        byte[] encoded = encode(value, key);
        emitInt(mv, encoded.length);
        mv.visitIntInsn(NEWARRAY, T_BYTE);
        for (int i = 0; i < encoded.length; i++) {
            mv.visitInsn(DUP);
            emitInt(mv, i);
            emitInt(mv, encoded[i] & 0xFF);
            mv.visitInsn(BASTORE);
        }
        emitInt(mv, key);
        mv.visitMethodInsn(INVOKESTATIC, owner, decoderName, "([BI)Ljava/lang/String;", false);
    }

    private static byte[] encode(String value, int key) {
        byte[] raw = value.getBytes(StandardCharsets.UTF_8);
        byte[] encoded = new byte[raw.length];
        for (int i = 0; i < raw.length; i++) {
            encoded[i] = (byte) (raw[i] ^ key ^ i);
        }
        return encoded;
    }

    private static void emitInt(MethodVisitor mv, int value) {
        mv.visitLdcInsn(value);
    }
}
