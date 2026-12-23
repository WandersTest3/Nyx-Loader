package dev.nyx.forge.fabric;

import dev.nyx.loader.fabric.FabricModContainer;
import dev.nyx.loader.fabric.FabricModMetadata;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.api.EnvType;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

final class JarMerger {

    private static final String BRIDGE_CONFIG = "nyx-bridge.mixins.json";
    private static final java.util.regex.Pattern ACCESSOR_NAME =
            java.util.regex.Pattern.compile("(?:get|set|is|call|invoke)(Field|Method|Comp)_(\\d+)");
    private static final String MOD_ANNOTATION = "Lnet/minecraftforge/fml/common/Mod;";

    private final Mappings mappings;
    private final Map<String, byte[]> entries = new LinkedHashMap<>();
    private final List<String> mixinConfigs = new ArrayList<>();
    private final List<String> transformers = new ArrayList<>();
    private final Set<String> modIds = new HashSet<>();
    private final StringBuilder toml = new StringBuilder(
            "modLoader=\"javafml\"\nloaderVersion=\"[1,)\"\nlicense=\"See each mod\"\n");
    private final Remapper remapper;
    private boolean usesMixinExtras;

    JarMerger(Mappings mappings) {
        this.mappings = mappings;
        this.remapper = new Remapper() {
            @Override
            public String map(String internalName) {
                return mappings.type(internalName);
            }

            @Override
            public String mapMethodName(String owner, String name, String descriptor) {
                return mappings.name(name);
            }

            @Override
            public String mapInvokeDynamicMethodName(String name, String descriptor) {
                return mappings.name(name);
            }

            @Override
            public String mapFieldName(String owner, String name, String descriptor) {
                return mappings.name(name);
            }

            @Override
            public String mapRecordComponentName(String owner, String name, String descriptor) {
                return mappings.name(name);
            }

            @Override
            public Object mapValue(Object value) {
                return value instanceof String ? mappings.text((String) value) : super.mapValue(value);
            }
        };
    }

    void addMod(FabricModContainer mod, String json) throws IOException {
        FabricModMetadata metadata = mod.getFabricMetadata();
        String id = metadata.getId();
        Set<String> configs = new HashSet<>(metadata.getMixinConfigs(EnvType.CLIENT));
        String widener = metadata.getAccessWidener();
        try (ZipFile zip = new ZipFile(mod.getJarPath().toFile())) {
            Map<String, String> refmaps = new LinkedHashMap<>();
            for (String config : configs) {
                ZipEntry entry = zip.getEntry(config);
                if (entry == null) {
                    continue;
                }
                String text = new String(read(zip, entry), StandardCharsets.UTF_8);
                java.util.regex.Matcher refmap = java.util.regex.Pattern
                        .compile("\"refmap\"\\s*:\\s*\"([^\"]+)\"").matcher(text);
                if (refmap.find()) {
                    refmaps.put(refmap.group(1), id + "-" + refmap.group(1));
                    text = text.substring(0, refmap.start(1)) + id + "-" + refmap.group(1) + text.substring(refmap.end(1));
                }
                text = text.replaceAll("\"required\"\\s*:\\s*true", "\"required\": false")
                        .replaceAll("\"defaultRequire\"\\s*:\\s*\\d+", "\"defaultRequire\": 0")
                        .replaceAll("\"JAVA_(?:2[2-9]|[3-9]\\d)\"", "\"JAVA_21\"");
                String renamed = id + "-" + config.replace('/', '-');
                entries.put(renamed, mappings.text(text).getBytes(StandardCharsets.UTF_8));
                mixinConfigs.add(renamed);
            }
            Enumeration<? extends ZipEntry> all = zip.entries();
            while (all.hasMoreElements()) {
                ZipEntry entry = all.nextElement();
                String name = entry.getName();
                if (entry.isDirectory() || configs.contains(name) || skip(name)) {
                    continue;
                }
                if (name.equals(widener)) {
                    widen(new String(read(zip, entry), StandardCharsets.UTF_8));
                } else if (refmaps.containsKey(name)) {
                    entries.put(refmaps.get(name), mappings.text(new String(read(zip, entry), StandardCharsets.UTF_8))
                            .getBytes(StandardCharsets.UTF_8));
                } else {
                    add(name, read(zip, entry));
                }
            }
        }
        String modId = forgeId(id);
        String type = "dev/nyx/forge/game/generated/Mod_" + modId;
        entries.put(type + ".class", modClass(type, modId));
        toml.append("\n[[mods]]\nmodId=\"").append(modId).append("\"\nversion=\"")
                .append(clean(metadata.getVersion().getFriendlyString())).append("\"\ndisplayName=\"")
                .append(clean(metadata.getName() + " (Fabric)")).append("\"\ndescription=\"")
                .append(clean(metadata.getDescription())).append("\"\n");
        modIds.add(id);
    }

    void addLibrary(Path jar) throws IOException {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            Enumeration<? extends ZipEntry> all = zip.entries();
            while (all.hasMoreElements()) {
                ZipEntry entry = all.nextElement();
                if (!entry.isDirectory() && !skip(entry.getName())) {
                    add(entry.getName(), read(zip, entry));
                }
            }
        }
    }

    void addRuntime(Path loaderJar, Path bridgeJar, boolean mixinExtrasPresent) throws IOException {
        if (mixinExtrasPresent) {
            entries.keySet().removeIf(name -> name.startsWith("com/llamalad7/mixinextras/"));
        }
        try (ZipFile zip = new ZipFile(loaderJar.toFile())) {
            Enumeration<? extends ZipEntry> all = zip.entries();
            while (all.hasMoreElements()) {
                ZipEntry entry = all.nextElement();
                String name = entry.getName();
                if (name.endsWith(".class") && (name.startsWith("net/fabricmc/") || name.startsWith("net/ornithemc/")
                        || name.startsWith("dev/nyx/") && !name.startsWith("dev/nyx/forge/")
                                && !name.startsWith("dev/nyx/mc171/"))) {
                    entries.put(name, read(zip, entry));
                }
            }
            ZipEntry extras = zip.getEntry("META-INF/jars/mixinextras-fabric-0.5.5.jar");
            if (usesMixinExtras && !mixinExtrasPresent && extras != null) {
                try (java.util.zip.ZipInputStream nested = new java.util.zip.ZipInputStream(zip.getInputStream(extras))) {
                    for (ZipEntry inner; (inner = nested.getNextEntry()) != null;) {
                        if (inner.getName().startsWith("com/llamalad7/") && !inner.isDirectory()) {
                            entries.put(inner.getName(), readAll(nested));
                        }
                    }
                }
            }
        }
        try (ZipFile zip = new ZipFile(bridgeJar.toFile())) {
            Enumeration<? extends ZipEntry> all = zip.entries();
            while (all.hasMoreElements()) {
                ZipEntry entry = all.nextElement();
                String name = entry.getName();
                if (name.startsWith("dev/nyx/forge/game/") && name.endsWith(".class")) {
                    entries.put(name, read(zip, entry));
                }
            }
        }
    }

    void addIndex(List<Object> mods, Map<String, String> builtins) {
        StringBuilder index = new StringBuilder();
        for (Map.Entry<String, String> builtin : builtins.entrySet()) {
            index.append("{\"schemaVersion\": 1, \"id\": \"").append(builtin.getKey())
                    .append("\", \"version\": \"").append(builtin.getValue()).append("\"}").append('\u0000');
        }
        for (Object mod : mods) {
            index.append(mod).append('\u0000');
        }
        entries.put("nyx/forge/mods.bin", index.toString().getBytes(StandardCharsets.UTF_8));
    }

    void write(OutputStream output, String key, String packFormat) throws IOException {
        entries.put(BRIDGE_CONFIG, ("{\"required\": true, \"package\": \"dev.nyx.forge.game.mixin\", "
                + "\"compatibilityLevel\": \"JAVA_17\", \"plugin\": \"dev.nyx.forge.game.BridgePlugin\", "
                + "\"client\": [\"OptionsMixin\"], \"injectors\": {\"defaultRequire\": 1}}")
                .getBytes(StandardCharsets.UTF_8));
        toml.append("\n[[mods]]\nmodId=\"nyx_fabric\"\nversion=\"1\"\ndisplayName=\"Nyx Fabric Bridge\"\n");
        String bridge = "dev/nyx/forge/game/generated/Mod_nyx_fabric";
        entries.put(bridge + ".class", modClass(bridge, "nyx_fabric"));
        entries.put("META-INF/mods.toml", toml.toString().getBytes(StandardCharsets.UTF_8));
        String range = Integer.parseInt(packFormat) >= 69
                ? ",\"min_format\":" + packFormat + ",\"max_format\":" + packFormat : "";
        entries.put("pack.mcmeta", ("{\"pack\":{\"pack_format\":" + packFormat + range
                + ",\"description\":\"Nyx Fabric mods\"}}").getBytes(StandardCharsets.UTF_8));
        if (!transformers.isEmpty()) {
            entries.put("META-INF/accesstransformer.cfg",
                    String.join("\n", transformers).getBytes(StandardCharsets.UTF_8));
        }
        StringBuilder names = new StringBuilder();
        mappings.classes.forEach((from, to) -> names.append("c ").append(from).append(' ').append(to).append('\n'));
        mappings.members.forEach((from, to) -> names.append("m ").append(from).append(' ').append(to).append('\n'));
        entries.put("nyx/forge/names.txt", names.toString().getBytes(StandardCharsets.UTF_8));
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        List<String> configs = new ArrayList<>();
        configs.add(BRIDGE_CONFIG);
        configs.addAll(mixinConfigs);
        manifest.getMainAttributes().putValue("MixinConfigs", String.join(",", configs));
        manifest.getMainAttributes().putValue("Nyx-Key", key);
        try (JarOutputStream jar = new JarOutputStream(output, manifest)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                jar.putNextEntry(new ZipEntry(entry.getKey()));
                jar.write(entry.getValue());
                jar.closeEntry();
            }
        }
    }

    static String forgeId(String id) {
        String cleaned = id.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        return cleaned.length() < 2 ? cleaned + "_mod" : cleaned;
    }

    private static boolean skip(String name) {
        return name.equals("META-INF/MANIFEST.MF") || name.equals("fabric.mod.json") || name.equals("pack.mcmeta")
                || name.equals("module-info.class") || name.startsWith("META-INF/jars/")
                || name.startsWith("META-INF/versions/") || name.equals("META-INF/mods.toml")
                || name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA")
                        || name.endsWith(".DSA"));
    }

    private void add(String name, byte[] bytes) throws IOException {
        if (name.endsWith(".class")) {
            if (!usesMixinExtras && new String(bytes, StandardCharsets.ISO_8859_1).contains("com/llamalad7/mixinextras")) {
                usesMixinExtras = true;
            }
            ClassNode node = new ClassNode();
            new ClassReader(bytes).accept(new ClassRemapper(node, remapper), 0);
            nameAccessorTargets(node);
            ClassWriter writer = new ClassWriter(0);
            node.accept(writer);
            entries.putIfAbsent(mappings.type(name.substring(0, name.length() - 6)) + ".class", writer.toByteArray());
        } else if (name.startsWith("META-INF/services/")) {
            byte[] old = entries.get(name);
            String text = mappings.text(new String(bytes, StandardCharsets.UTF_8));
            entries.put(name, ((old == null ? "" : new String(old, StandardCharsets.UTF_8) + "\n") + text)
                    .getBytes(StandardCharsets.UTF_8));
        } else {
            entries.putIfAbsent(name, bytes);
        }
    }

    private void nameAccessorTargets(ClassNode node) {
        for (MethodNode method : node.methods) {
            java.util.regex.Matcher name = ACCESSOR_NAME.matcher(method.name);
            if (!name.matches()) {
                continue;
            }
            for (List<AnnotationNode> annotations : java.util.Arrays.asList(method.visibleAnnotations,
                    method.invisibleAnnotations)) {
                if (annotations == null) {
                    continue;
                }
                for (AnnotationNode annotation : annotations) {
                    if (!annotation.desc.startsWith("Lorg/spongepowered/asm/mixin/gen/")) {
                        continue;
                    }
                    if (annotation.values == null) {
                        annotation.values = new ArrayList<>();
                    }
                    if (!annotation.values.contains("value")) {
                        annotation.values.add("value");
                        annotation.values.add(mappings.name(name.group(1).toLowerCase(java.util.Locale.ROOT) + "_"
                                + name.group(2)));
                    }
                }
            }
        }
    }

    private void widen(String widener) {
        for (String line : widener.split("\n")) {
            int comment = line.indexOf('#');
            String[] parts = (comment < 0 ? line : line.substring(0, comment)).trim().split("\\s+");
            if (parts.length < 3 || parts[0].equals("accessWidener")) {
                continue;
            }
            String access = parts[0].startsWith("transitive-") ? parts[0].substring(11) : parts[0];
            String owner = mappings.type(parts[2]).replace('/', '.');
            String modifier = access.equals("accessible") ? "public" : "public-f";
            if (parts[1].equals("class")) {
                transformers.add(modifier + " " + owner);
            } else if (parts.length >= 5 && parts[1].equals("method")) {
                transformers.add(modifier + " " + owner + " " + mappings.name(parts[3]) + mappings.text(parts[4]));
            } else if (parts.length >= 5 && parts[1].equals("field")) {
                transformers.add(modifier + " " + owner + " " + mappings.name(parts[3]));
            }
        }
    }

    private static byte[] modClass(String type, String modId) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, type, null, "java/lang/Object", null);
        AnnotationVisitor annotation = writer.visitAnnotation(MOD_ANNOTATION, true);
        annotation.visit("value", modId);
        annotation.visitEnd();
        org.objectweb.asm.MethodVisitor constructor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        constructor.visitCode();
        constructor.visitVarInsn(Opcodes.ALOAD, 0);
        constructor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        constructor.visitInsn(Opcodes.RETURN);
        constructor.visitMaxs(0, 0);
        constructor.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static String clean(String text) {
        return text == null ? "" : text.replace('\\', '/').replace('"', '\'').replaceAll("\\s+", " ");
    }

    private static byte[] read(ZipFile zip, ZipEntry entry) throws IOException {
        try (InputStream input = zip.getInputStream(entry)) {
            return readAll(input);
        }
    }

    private static byte[] readAll(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int count; (count = input.read(buffer)) >= 0;) {
            output.write(buffer, 0, count);
        }
        return output.toByteArray();
    }
}
