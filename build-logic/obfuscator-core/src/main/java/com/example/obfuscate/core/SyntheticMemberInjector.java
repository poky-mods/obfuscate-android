package com.example.obfuscate.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Adds synthetic members: a string decoder, non-executing junk and opaque bogus methods. */
final class SyntheticMemberInjector extends ClassVisitor implements Opcodes {

    private static final String DECODER_DESC = "([BI)Ljava/lang/String;";

    private final ObfuscationConfig config;
    private final ClassTransformState state;
    private final boolean target;
    private final Random random;
    private final String suffix;
    private final List<ConstantField> constantFields = new ArrayList<>();
    private boolean hasClinit;

    SyntheticMemberInjector(ClassVisitor delegate, ObfuscationConfig config,
                            ClassTransformState state, boolean target) {
        super(ASM9, delegate);
        this.config = config;
        this.state = state;
        this.target = target;
        this.random = new Random(config.seed() ^ 0x9E3779B97F4A7C15L);
        this.suffix = Long.toHexString(config.seed() & 0xFFFFFFFFL);
    }

    @Override
    public void visit(int version, int access, String name, String signature,
                      String superName, String[] interfaces) {
        // This visitor sits downstream of ClassRemapper, so `name` is already renamed.
        state.ownerInternalName = name;
        state.decoderName = "__obf$d" + suffix;
        super.visit(version, access, name, signature, superName, interfaces);
    }

    @Override
    public FieldVisitor visitField(int access, String name, String descriptor,
                                   String signature, Object value) {
        if (target && config.stringObfuscation() && (access & ACC_STATIC) != 0 && value instanceof String) {
            constantFields.add(new ConstantField(name, descriptor, (String) value));
            state.needsDecoder = true;
            state.encodedStrings++;
            return super.visitField(access, name, descriptor, signature, null);
        }
        return super.visitField(access, name, descriptor, signature, value);
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor,
                                     String signature, String[] exceptions) {
        state.remember(name);
        MethodVisitor delegate = super.visitMethod(access, name, descriptor, signature, exceptions);
        if ("<clinit>".equals(name)) {
            hasClinit = true;
            if (delegate != null && !constantFields.isEmpty()) {
                return new ClinitConstantInitializer(delegate);
            }
        }
        return delegate;
    }

    @Override
    public void visitEnd() {
        if (target) {
            if (state.needsDecoder) {
                emitDecoder();
            }
            if (!constantFields.isEmpty() && !hasClinit) {
                emitClinit();
            }
            if (config.junkCode()) {
                emitJunk();
            }
            if (config.bogusCode()) {
                emitBogus();
            }
        }
        super.visitEnd();
    }

    private void emitConstantAssignments(MethodVisitor out) {
        int key = StringEncoder.keyFor(config.seed());
        for (ConstantField field : constantFields) {
            StringEncoder.emitDecoded(out, field.value, key, state.ownerInternalName, state.decoderName);
            out.visitFieldInsn(PUTSTATIC, state.ownerInternalName, field.name, field.descriptor);
        }
    }

    private void emitClinit() {
        MethodVisitor mv = super.visitMethod(ACC_STATIC, "<clinit>", "()V", null, null);
        if (mv == null) {
            return;
        }
        mv.visitCode();
        emitConstantAssignments(mv);
        mv.visitInsn(RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    private final class ClinitConstantInitializer extends MethodVisitor {

        ClinitConstantInitializer(MethodVisitor delegate) {
            super(ASM9, delegate);
        }

        @Override
        public void visitCode() {
            super.visitCode();
            emitConstantAssignments(mv);
        }
    }

    private static final class ConstantField {

        final String name;
        final String descriptor;
        final String value;

        ConstantField(String name, String descriptor, String value) {
            this.name = name;
            this.descriptor = descriptor;
            this.value = value;
        }
    }

    /** Decodes the XOR/position encoded byte array back into a String at access time. */
    private void emitDecoder() {
        MethodVisitor mv = super.visitMethod(ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC,
                state.decoderName, DECODER_DESC, null, null);
        if (mv == null) {
            return;
        }
        mv.visitCode();
        mv.visitVarInsn(ALOAD, 0);
        mv.visitInsn(ARRAYLENGTH);
        mv.visitVarInsn(ISTORE, 2);
        mv.visitVarInsn(ILOAD, 2);
        mv.visitIntInsn(NEWARRAY, T_BYTE);
        mv.visitVarInsn(ASTORE, 3);
        mv.visitInsn(ICONST_0);
        mv.visitVarInsn(ISTORE, 4);

        Object[] locals = {"[B", INTEGER, INTEGER, "[B", INTEGER};
        Label loop = new Label();
        Label body = new Label();
        Label end = new Label();

        mv.visitLabel(loop);
        mv.visitFrame(F_NEW, locals.length, locals, 0, new Object[0]);
        mv.visitVarInsn(ILOAD, 4);
        mv.visitVarInsn(ILOAD, 2);
        mv.visitJumpInsn(IF_ICMPGE, end);

        mv.visitLabel(body);
        mv.visitFrame(F_NEW, locals.length, locals, 0, new Object[0]);
        mv.visitVarInsn(ALOAD, 3);
        mv.visitVarInsn(ILOAD, 4);
        mv.visitVarInsn(ALOAD, 0);
        mv.visitVarInsn(ILOAD, 4);
        mv.visitInsn(BALOAD);
        mv.visitVarInsn(ILOAD, 1);
        mv.visitInsn(IXOR);
        mv.visitVarInsn(ILOAD, 4);
        mv.visitInsn(IXOR);
        mv.visitInsn(I2B);
        mv.visitInsn(BASTORE);
        mv.visitIincInsn(4, 1);
        mv.visitJumpInsn(GOTO, loop);

        mv.visitLabel(end);
        mv.visitFrame(F_NEW, locals.length, locals, 0, new Object[0]);
        mv.visitTypeInsn(NEW, "java/lang/String");
        mv.visitInsn(DUP);
        mv.visitVarInsn(ALOAD, 3);
        mv.visitFieldInsn(GETSTATIC, "java/nio/charset/StandardCharsets", "UTF_8",
                "Ljava/nio/charset/Charset;");
        mv.visitMethodInsn(INVOKESPECIAL, "java/lang/String", "<init>",
                "([BLjava/nio/charset/Charset;)V", false);
        mv.visitInsn(ARETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    /** Fields and methods that are never referenced by real program code. */
    private void emitJunk() {
        super.visitField(ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC,
                state.uniqueMethodName("__obf$f0" + suffix), "I", null, null).visitEnd();
        super.visitField(ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC,
                state.uniqueMethodName("__obf$f1" + suffix), "J", null, null).visitEnd();

        MethodVisitor mv = super.visitMethod(ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC,
                state.uniqueMethodName("__obf$j0" + suffix), "()I", null, null);
        if (mv != null) {
            mv.visitCode();
            int constant = random.nextInt();
            mv.visitLdcInsn(constant);
            mv.visitVarInsn(ISTORE, 0);
            mv.visitVarInsn(ILOAD, 0);
            mv.visitLdcInsn(constant);
            mv.visitInsn(IXOR);
            mv.visitInsn(IRETURN);
            mv.visitMaxs(0, 0);
            mv.visitEnd();
        }

        MethodVisitor lv = super.visitMethod(ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC,
                state.uniqueMethodName("__obf$j1" + suffix), "()V", null, null);
        if (lv != null) {
            lv.visitCode();
            long constant = random.nextLong();
            lv.visitLdcInsn(constant);
            lv.visitLdcInsn(constant);
            lv.visitInsn(LXOR);
            lv.visitInsn(POP2);
            lv.visitInsn(RETURN);
            lv.visitMaxs(0, 0);
            lv.visitEnd();
        }
    }

    /** A method with an opaque branch whose two paths return the same family of values. */
    private void emitBogus() {
        MethodVisitor mv = super.visitMethod(ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC,
                state.uniqueMethodName("__obf$b0" + suffix), "()I", null, null);
        if (mv == null) {
            return;
        }
        int alwaysEven = 2 * (1 + random.nextInt(1 << 20));
        int result = random.nextInt();
        Object[] locals = {INTEGER, INTEGER};

        mv.visitCode();
        mv.visitLdcInsn(alwaysEven);
        mv.visitVarInsn(ISTORE, 0);
        mv.visitLdcInsn(result);
        mv.visitVarInsn(ISTORE, 1);

        Label unreachable = new Label();
        Label reachable = new Label();
        mv.visitVarInsn(ILOAD, 0);
        mv.visitInsn(ICONST_0);
        mv.visitJumpInsn(IF_ICMPNE, unreachable);

        mv.visitLabel(reachable);
        mv.visitFrame(F_NEW, locals.length, locals, 0, new Object[0]);
        mv.visitVarInsn(ILOAD, 1);
        mv.visitInsn(IRETURN);

        mv.visitLabel(unreachable);
        mv.visitFrame(F_NEW, locals.length, locals, 0, new Object[0]);
        mv.visitVarInsn(ILOAD, 0);
        mv.visitInsn(IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }
}
