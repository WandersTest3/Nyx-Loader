package dev.nyx.loader.fabric;

import dev.nyx.loader.NyxRuntime;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.LocalVariablesSorter;
import org.objectweb.asm.commons.Remapper;

public final class OrnitheRemapper {

    private static final String RESOURCE = "/mappings/ornithe-to-legacy.txt.gz";
    private static final byte[] MARKER = "net/minecraft/unmapped/".getBytes(StandardCharsets.UTF_8);
    private static final byte[] DOTTED_MARKER = "net.minecraft.unmapped.".getBytes(StandardCharsets.UTF_8);
    private static final Pattern TOKEN = Pattern.compile("(?<![A-Za-z0-9_$])(C_\\d+|m_\\d+|f_\\d+)(?![A-Za-z0-9_])");

    private static final Map<String, String> FASTUTIL = new HashMap<>();

    static {
        FASTUTIL.put("it/unimi/dsi/fastutil/ints/Int2ObjectOpenHashMap", "java/util/HashMap");
        FASTUTIL.put("it/unimi/dsi/fastutil/objects/Object2ObjectOpenHashMap", "java/util/HashMap");
        FASTUTIL.put("it/unimi/dsi/fastutil/objects/ObjectArrayList", "java/util/ArrayList");
        FASTUTIL.put("it/unimi/dsi/fastutil/objects/ObjectOpenHashSet", "java/util/HashSet");
    }

    private static Map<String, String> classes;
    private static Map<String, String> members;

    private OrnitheRemapper() {
    }

    private static synchronized void load() throws IOException {
        if (classes != null) {
            return;
        }
        Map<String, String> c = new HashMap<>();
        Map<String, String> m = new HashMap<>();
        try (InputStream raw = OrnitheRemapper.class.getResourceAsStream(RESOURCE)) {
            if (raw == null) {
                throw new IOException("Ornithe mappings are missing from the Nyx jar");
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] parts = line.split("\t");
                    if (parts.length < 3) {
                        continue;
                    }
                    if (parts[0].equals("C")) {
                        String key = parts[1].substring(parts[1].lastIndexOf('/') + 1);
                        c.put(key, parts[2]);
                    } else {
                        m.put(parts[1], parts[2]);
                    }
                }
            }
        }
        classes = c;
        members = m;
    }

    public static boolean isOrnithe(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (entry.isDirectory() || !(name.endsWith(".class") || name.endsWith(".json")) || name.equals("fabric.mod.json")) {
                    continue;
                }
                byte[] bytes;
                try (InputStream input = zip.getInputStream(entry)) {
                    bytes = input.readAllBytes();
                }
                if (contains(bytes, MARKER) || contains(bytes, DOTTED_MARKER)) {
                    return true;
                }
            }
        } catch (IOException error) {
            return false;
        }
        return false;
    }

    private static boolean contains(byte[] data, byte[] needle) {
        outer:
        for (int i = 0; i <= data.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (data[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    public static Path convert(Path jar, Path cache) {
        try {
            if (!isOrnithe(jar)) {
                return jar;
            }
            load();
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(jar));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                hex.append(String.format("%02x", digest[i]));
            }
            Path directory = cache.resolve("ornithe").resolve(hex.toString());
            Path target = directory.resolve(jar.getFileName().toString());
            if (Files.isRegularFile(target)) {
                return target;
            }
            Files.createDirectories(directory);
            Path temp = Files.createTempFile(directory, "convert", ".tmp");
            int[] counts = new int[2];
            try (ZipFile zip = new ZipFile(jar.toFile()); ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(temp))) {
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    String name = entry.getName();
                    if (name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA") || name.endsWith(".EC"))) {
                        continue;
                    }
                    ZipEntry copy = new ZipEntry(name);
                    out.putNextEntry(copy);
                    if (!entry.isDirectory()) {
                        byte[] bytes;
                        try (InputStream input = zip.getInputStream(entry)) {
                            bytes = input.readAllBytes();
                        }
                        if (name.endsWith(".class")) {
                            bytes = remapClass(bytes);
                            counts[0]++;
                        } else if (name.endsWith(".json") && !name.equals("fabric.mod.json")) {
                            bytes = replace(new String(bytes, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
                            counts[1]++;
                        }
                        out.write(bytes);
                    }
                    out.closeEntry();
                }
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            NyxRuntime.log("Converted Ornithe mod " + jar.getFileName() + " (" + counts[0] + " classes, " + counts[1] + " json files)");
            return target;
        } catch (Exception error) {
            NyxRuntime.log("Could not convert Ornithe mod " + jar.getFileName() + ": " + error);
            return jar;
        }
    }

    private static final Pattern PREFIXED = Pattern.compile("net([/.])minecraft\\1unmapped\\1(C_\\d+)");

    private static String replace(String text) {
        Matcher prefixed = PREFIXED.matcher(text);
        StringBuilder first = new StringBuilder();
        int last = 0;
        while (prefixed.find()) {
            String mapped = classes.get(prefixed.group(2));
            if (mapped == null) {
                continue;
            }
            first.append(text, last, prefixed.start()).append("/".equals(prefixed.group(1)) ? mapped : mapped.replace('/', '.'));
            last = prefixed.end();
        }
        first.append(text, last, text.length());
        Matcher matcher = TOKEN.matcher(first);
        StringBuilder out = new StringBuilder();
        last = 0;
        String source = first.toString();
        while (matcher.find()) {
            String token = matcher.group(1);
            String mapped = token.startsWith("C_") ? classes.get(token) : members.get(token);
            if (mapped == null) {
                continue;
            }
            out.append(source, last, matcher.start()).append(token.startsWith("C_") ? mapped.substring(mapped.lastIndexOf('/') + 1) : mapped);
            last = matcher.end();
        }
        out.append(source, last, source.length());
        return out.toString();
    }

    private static byte[] remapClass(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        Remapper remapper = new Remapper() {
            @Override
            public String map(String internalName) {
                String plain = FASTUTIL.get(internalName);
                if (plain != null) {
                    return plain;
                }
                if (internalName.startsWith("net/minecraft/unmapped/")) {
                    String mapped = classes.get(internalName.substring(internalName.lastIndexOf('/') + 1));
                    return mapped != null ? mapped : internalName;
                }
                return internalName;
            }

            @Override
            public String mapMethodName(String owner, String name, String descriptor) {
                String mapped = name.startsWith("m_") ? members.get(name) : null;
                return mapped != null ? mapped : name;
            }

            @Override
            public String mapFieldName(String owner, String name, String descriptor) {
                String mapped = name.startsWith("f_") ? members.get(name) : null;
                return mapped != null ? mapped : name;
            }
        };
        ClassVisitor strings = new ClassVisitor(Opcodes.ASM9, new ClassRemapper(writer, remapper)) {
            @Override
            public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                return wrap(super.visitAnnotation(descriptor, visible));
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor delegate = super.visitMethod(access, name, descriptor, signature, exceptions);
                if (delegate == null) {
                    return null;
                }
                return new LoggerFixer(access, descriptor, delegate);
            }
        };
        reader.accept(strings, ClassReader.EXPAND_FRAMES);
        return writer.toByteArray();
    }

    private static AnnotationVisitor wrap(AnnotationVisitor delegate) {
        if (delegate == null) {
            return null;
        }
        return new AnnotationVisitor(Opcodes.ASM9, delegate) {
            @Override
            public void visit(String name, Object value) {
                super.visit(name, value instanceof String ? replace((String) value) : value);
            }

            @Override
            public AnnotationVisitor visitAnnotation(String name, String descriptor) {
                return wrap(super.visitAnnotation(name, descriptor));
            }

            @Override
            public AnnotationVisitor visitArray(String name) {
                return wrap(super.visitArray(name));
            }
        };
    }

    private static final class LoggerFixer extends LocalVariablesSorter {

        private static final String LOGGER = "org/apache/logging/log4j/Logger";
        private static final String OBJECT = "java/lang/Object";

        LoggerFixer(int access, String descriptor, MethodVisitor delegate) {
            super(Opcodes.ASM9, access, descriptor, delegate);
        }

        @Override
        public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
            return wrap(super.visitAnnotation(descriptor, visible));
        }

        @Override
        public void visitLdcInsn(Object value) {
            super.visitLdcInsn(value instanceof String ? replace((String) value) : value);
        }

        @Override
        public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
            if (opcode == Opcodes.INVOKEINTERFACE && LOGGER.equals(owner) && descriptor.endsWith(")V")
                    && descriptor.startsWith("(Ljava/lang/String;Ljava/lang/Object;")) {
                Type[] arguments = Type.getArgumentTypes(descriptor);
                boolean plain = true;
                for (int i = 1; i < arguments.length; i++) {
                    plain &= arguments[i].getDescriptor().equals("Ljava/lang/Object;");
                }
                if (plain && arguments.length <= 6) {
                    int count = arguments.length - 1;
                    int[] slots = new int[count];
                    for (int i = count - 1; i >= 0; i--) {
                        slots[i] = newLocal(Type.getObjectType(OBJECT));
                        mv.visitVarInsn(Opcodes.ASTORE, slots[i]);
                    }
                    mv.visitLdcInsn(count);
                    mv.visitTypeInsn(Opcodes.ANEWARRAY, OBJECT);
                    for (int i = 0; i < count; i++) {
                        mv.visitInsn(Opcodes.DUP);
                        mv.visitLdcInsn(i);
                        mv.visitVarInsn(Opcodes.ALOAD, slots[i]);
                        mv.visitInsn(Opcodes.AASTORE);
                    }
                    mv.visitMethodInsn(opcode, owner, name, "(Ljava/lang/String;[Ljava/lang/Object;)V", isInterface);
                    return;
                }
            }
            super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
        }
    }
}
