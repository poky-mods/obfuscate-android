package com.example.obfuscate.core;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.SimpleRemapper;

/** Applies all configured transformations to a set of JVM class files. */
public final class ObfuscationEngine implements Opcodes {

    private final ObfuscationConfig config;
    private final Consumer<String> logger;

    public ObfuscationEngine(ObfuscationConfig config) {
        this(config, message -> { });
    }

    public ObfuscationEngine(ObfuscationConfig config, Consumer<String> logger) {
        this.config = config;
        this.logger = logger;
    }

    public ObfuscationResult obfuscate(Map<String, byte[]> input) {
        config.validate();

        Map<String, byte[]> source = new TreeMap<>(input);
        Set<String> targets = new TreeSet<>();
        for (String name : source.keySet()) {
            if (isEligible(name)) {
                targets.add(name);
            }
        }

        Map<String, String> classMap = new TreeMap<>();
        Map<String, String> methodMap = new TreeMap<>();
        Map<String, String> fieldMap = new TreeMap<>();

        if (config.renameClasses()) {
            Set<String> reserved = new HashSet<>(source.keySet());
            NameGenerator classNames = new NameGenerator(config.seed(), reserved);
            for (String original : targets) {
                String simple = classNames.next();
                String pkg = config.flattenPackages() ? config.flattenedPackage() : packageOf(original);
                classMap.put(original, pkg.isEmpty() ? simple : pkg + "/" + simple);
            }
        }

        for (String original : targets) {
            NameGenerator memberNames = new NameGenerator(config.seed() ^ original.hashCode(), new HashSet<>());
            new ClassReader(source.get(original)).accept(
                    new MemberCollector(memberNames, original, methodMap, fieldMap),
                    ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }

        SimpleRemapper remapper = new SimpleRemapper(classMap) {
            @Override
            public String mapMethodName(String owner, String name, String descriptor) {
                String mapped = methodMap.get(owner + "." + name + descriptor);
                return mapped != null ? mapped : super.mapMethodName(owner, name, descriptor);
            }

            @Override
            public String mapFieldName(String owner, String name, String descriptor) {
                String mapped = fieldMap.get(owner + "." + name + ":" + descriptor);
                return mapped != null ? mapped : super.mapFieldName(owner, name, descriptor);
            }
        };

        Map<String, String> superClasses = new TreeMap<>();
        superClasses.put("java/lang/Object", null);
        for (Map.Entry<String, byte[]> entry : source.entrySet()) {
            ClassReader reader = new ClassReader(entry.getValue());
            String originalName = reader.getClassName();
            String mappedName = classMap.getOrDefault(originalName, originalName);
            String mappedSuper = classMap.getOrDefault(reader.getSuperName(), reader.getSuperName());
            superClasses.put(originalName, mappedSuper);
            superClasses.put(mappedName, mappedSuper);
        }
        superClasses.put("java/lang/String", "java/lang/Object");
        superClasses.put("java/lang/Number", "java/lang/Object");
        superClasses.put("java/lang/Integer", "java/lang/Number");
        superClasses.put("java/lang/Long", "java/lang/Number");
        superClasses.put("java/lang/Boolean", "java/lang/Object");

        Map<String, byte[]> output = new TreeMap<>();
        int encodedStrings = 0;
        for (Map.Entry<String, byte[]> entry : source.entrySet()) {
            String original = entry.getKey();
            boolean target = targets.contains(original);
            ClassTransformState state = new ClassTransformState();
            // Recompute frames because injected control-flow and arithmetic
            // instructions invalidate the original stack-map frames. Resolve
            // common supertypes from the known class set instead of loading
            // classes, so the transform stays deterministic and SDK-free.
            ClassWriter writer = new FrameComputingClassWriter(superClasses);
            SyntheticMemberInjector injector = new SyntheticMemberInjector(writer, config, state, target);
            ObfuscatingClassVisitor obfuscating =
                    new ObfuscatingClassVisitor(injector, config, state, config.seed(), target);
            new ClassReader(entry.getValue()).accept(new ClassRemapper(obfuscating, remapper), 0);

            output.put(classMap.getOrDefault(original, original), writer.toByteArray());
            encodedStrings += state.encodedStrings;
        }

        if (config.verbose()) {
            logger.accept("obfuscate: selected " + targets.size() + " of " + source.size() + " classes");
            logger.accept("obfuscate: renamed " + classMap.size() + " classes, "
                    + methodMap.size() + " private methods, " + fieldMap.size() + " private fields");
            logger.accept("obfuscate: encoded " + encodedStrings + " string constants");
        }

        return new ObfuscationResult(output, classMap, methodMap, fieldMap, encodedStrings);
    }

    private boolean isEligible(String internalName) {
        if (internalName.startsWith("META-INF/") || internalName.equals("module-info")
                || internalName.endsWith("/package-info")) {
            return false;
        }
        if (!config.isTarget(internalName)) {
            return false;
        }
        String simple = internalName.substring(internalName.lastIndexOf('/') + 1);
        // Generated Android support classes are referenced from resources and
        // generated code; renaming them would require rewriting those artifacts.
        return !simple.equals("R") && !simple.startsWith("R$")
                && !simple.equals("BuildConfig") && !simple.equals("Manifest");
    }

    private static String packageOf(String internalName) {
        int slash = internalName.lastIndexOf('/');
        return slash < 0 ? "" : internalName.substring(0, slash);
    }

    /** Collects private identifiers that are safe to rename within a class. */
    private static final class MemberCollector extends ClassVisitor implements Opcodes {

        private final NameGenerator names;
        private final String owner;
        private final Map<String, String> methods;
        private final Map<String, String> fields;

        MemberCollector(NameGenerator names, String owner,
                        Map<String, String> methods, Map<String, String> fields) {
            super(ASM9);
            this.names = names;
            this.owner = owner;
            this.methods = methods;
            this.fields = fields;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor,
                                         String signature, String[] exceptions) {
            if ((access & ACC_PRIVATE) != 0 && canRenameMethod(name)) {
                methods.put(owner + "." + name + descriptor, names.next());
            }
            return null;
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor,
                                       String signature, Object value) {
            if ((access & ACC_PRIVATE) != 0 && (access & ACC_SYNTHETIC) == 0 && canRenameField(name)) {
                fields.put(owner + "." + name + ":" + descriptor, names.next());
            }
            return null;
        }

        private static boolean canRenameMethod(String name) {
            return !name.startsWith("<") && !name.startsWith("lambda$")
                    && !name.startsWith("access$") && !name.startsWith("__obf$");
        }

        private static boolean canRenameField(String name) {
            return !name.equals("serialVersionUID") && !name.equals("$VALUES")
                    && !name.startsWith("this$") && !name.startsWith("__obf$");
        }
    }

    /**
     * Computes frames without loading classes. It knows the superclasses of
     * every class in the current transform set and falls back conservatively
     * for external framework classes.
     */
    private static final class FrameComputingClassWriter extends ClassWriter {
        private final Map<String, String> superClasses;

        FrameComputingClassWriter(Map<String, String> superClasses) {
            super(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
            this.superClasses = superClasses;
        }

        @Override
        protected String getCommonSuperClass(String type1, String type2) {
            if (type1.equals(type2)) {
                return type1;
            }
            if ("java/lang/Object".equals(type1) || "java/lang/Object".equals(type2)
                    || isUnknown(type1) || isUnknown(type2)) {
                return "java/lang/Object";
            }
            Set<String> ancestors = new HashSet<>();
            String current = type1;
            while (current != null && ancestors.add(current)) {
                if (current.equals(type2)) {
                    return type2;
                }
                current = superClasses.get(current);
            }
            current = type2;
            while (current != null) {
                if (ancestors.contains(current)) {
                    return current;
                }
                current = superClasses.get(current);
            }
            return "java/lang/Object";
        }

        private boolean isUnknown(String type) {
            return !superClasses.containsKey(type);
        }
    }
}
