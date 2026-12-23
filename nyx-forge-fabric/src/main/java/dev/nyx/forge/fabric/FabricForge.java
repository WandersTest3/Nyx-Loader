package dev.nyx.forge.fabric;

import dev.nyx.loader.NyxRuntime;
import dev.nyx.loader.fabric.FabricModContainer;
import dev.nyx.loader.fabric.FabricModMetadata;
import dev.nyx.loader.fabric.FabricModResolver;
import dev.nyx.loader.fabric.Json;
import dev.nyx.loader.fabric.NyxFabricLoader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarInputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import net.fabricmc.api.EnvType;

public final class FabricForge {

    public static final String OUTPUT = "nyx-fabric.jar";

    private static final List<String> FABRIC_API = Arrays.asList("fabric-api", "fabric");

    private FabricForge() {
    }

    public static void prepare(File gameDir, String game, String[] intermediary, String[] mojang, File loaderJar,
            File bridgeJar, String packFormat, String version) throws Exception {
        NyxRuntime.setGameDirectory(gameDir);
        File mods = new File(gameDir, "mods");
        File output = new File(mods, OUTPUT);
        List<File> candidates = new ArrayList<>();
        boolean mixinExtrasPresent = Arrays.stream(System.getProperty("java.class.path", "").split(File.pathSeparator))
                .anyMatch(path -> new File(path).getName().startsWith("mixinextras-"));
        File[] files = mods.listFiles();
        if (files != null) {
            Arrays.sort(files);
            for (File file : files) {
                if (!file.isFile() || !file.getName().endsWith(".jar") || file.getName().equals(OUTPUT)) {
                    continue;
                }
                try (ZipFile zip = new ZipFile(file)) {
                    if (zip.getEntry("META-INF/mods.toml") == null && zip.getEntry("fabric.mod.json") != null) {
                        candidates.add(file);
                        continue;
                    }
                    try (InputStream input = Files.newInputStream(file.toPath())) {
                        mixinExtrasPresent |= bundlesMixinExtras(input);
                    }
                } catch (IOException error) {
                    NyxRuntime.log("Skipping " + file.getName() + ": " + error.getMessage());
                }
            }
        }
        removeMissingDependencies(candidates, game);
        if (candidates.isEmpty()) {
            Files.deleteIfExists(output.toPath());
            return;
        }
        StringBuilder state = new StringBuilder(version).append(' ').append(game).append(' ').append(mixinExtrasPresent);
        for (File file : candidates) {
            state.append(' ').append(file.getName()).append(' ').append(file.length()).append(' ')
                    .append(file.lastModified());
        }
        String key = sha1(state.toString().getBytes(StandardCharsets.UTF_8));
        if (key.equals(key(output))) {
            NyxRuntime.log(candidates.size() + " Fabric mod file(s), already converted");
            return;
        }
        Files.deleteIfExists(output.toPath());
        Path cache = gameDir.toPath().resolve(".nyx").resolve("forge");
        Files.createDirectories(cache);
        Mappings mappings = new Mappings();
        if (!intermediary[0].equals("none")) {
            String tiny = entryText(download(cache.resolve("intermediary-" + game + ".jar"), intermediary),
                    "mappings/mappings.tiny");
            String proguard = new String(Files.readAllBytes(download(cache.resolve("mojang-" + game + ".txt"), mojang)),
                    StandardCharsets.UTF_8);
            mappings = Mappings.read(tiny, proguard);
        }
        FabricModResolver resolver = new FabricModResolver(cache.resolve("nested"), EnvType.CLIENT);
        Map<String, String> builtins = new LinkedHashMap<>();
        builtins.put("minecraft", game);
        builtins.put("java", System.getProperty("java.specification.version"));
        builtins.put("fabricloader", NyxFabricLoader.FABRIC_LOADER_VERSION);
        builtins.put("mixinextras", "0.5.5");
        for (Map.Entry<String, String> builtin : builtins.entrySet()) {
            resolver.addBuiltin(FabricModMetadata.builtin(builtin.getKey(), builtin.getKey(), builtin.getValue(), "",
                    "", null, null, null, null), null);
        }
        for (File file : candidates) {
            resolver.addRoot(file.toPath());
        }
        FabricModResolver.Result result = resolver.resolve();
        JarMerger merger = new JarMerger(mappings);
        List<Object> index = new ArrayList<>();
        for (FabricModContainer mod : result.mods) {
            if (mod.isBuiltin()) {
                continue;
            }
            try (ZipFile zip = new ZipFile(mod.getJarPath().toFile())) {
                String json = entryText(zip, "fabric.mod.json");
                merger.addMod(mod, json);
                index.add(json);
            }
            NyxRuntime.log("  - " + mod.getMetadata().getId() + " " + mod.getMetadata().getVersion().getFriendlyString()
                    + " (Fabric on Forge)");
        }
        for (Path library : result.libraries) {
            merger.addLibrary(library);
        }
        merger.addRuntime(loaderJar.toPath(), bridgeJar.toPath(), mixinExtrasPresent);
        merger.addIndex(index, builtins);
        Path temp = Files.createTempFile(cache, "merged", ".tmp");
        try (java.io.OutputStream stream = Files.newOutputStream(temp)) {
            merger.write(stream, key, packFormat);
        }
        Files.move(temp, output.toPath(), StandardCopyOption.REPLACE_EXISTING);
        NyxRuntime.log(index.size() + " Fabric mod(s) converted for Forge");
    }

    private static boolean bundlesMixinExtras(InputStream jar) throws IOException {
        ZipInputStream zip = new ZipInputStream(jar);
        for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
            String name = entry.getName();
            if (name.startsWith("com/llamalad7/mixinextras/")) {
                return true;
            }
            if (name.endsWith(".jar") && bundlesMixinExtras(new java.io.ByteArrayInputStream(readAll(zip)))) {
                return true;
            }
        }
        return false;
    }

    private static void removeMissingDependencies(List<File> candidates, String game) {
        boolean changed = true;
        while (changed) {
            changed = false;
            Set<String> available = new HashSet<>(Arrays.asList("minecraft", "java", "fabricloader", "mixinextras"));
            Map<File, List<Map<?, ?>>> found = new LinkedHashMap<>();
            for (File file : candidates) {
                List<Map<?, ?>> metadata = new ArrayList<>();
                try (InputStream input = Files.newInputStream(file.toPath())) {
                    scan(input, metadata);
                } catch (IOException | RuntimeException error) {
                    NyxRuntime.log("Skipping " + file.getName() + ": " + error.getMessage());
                }
                found.put(file, metadata);
                for (Map<?, ?> mod : metadata) {
                    available.add(String.valueOf(mod.get("id")));
                    Object provides = mod.get("provides");
                    if (provides instanceof List) {
                        for (Object id : (List<?>) provides) {
                            available.add(String.valueOf(id));
                        }
                    }
                }
            }
            for (Map.Entry<File, List<Map<?, ?>>> entry : found.entrySet()) {
                String reason = entry.getValue().isEmpty() ? "invalid fabric.mod.json" : null;
                if (reason == null && FABRIC_API.contains(String.valueOf(entry.getValue().get(0).get("id")))) {
                    reason = "Fabric API does not work on Forge";
                }
                if (reason == null) {
                    Object depends = entry.getValue().get(0).get("depends");
                    if (depends instanceof Map) {
                        for (Object id : ((Map<?, ?>) depends).keySet()) {
                            if (!available.contains(String.valueOf(id))) {
                                reason = "needs " + id + ", which is not available on Forge " + game;
                                break;
                            }
                        }
                    }
                }
                if (reason != null) {
                    NyxRuntime.log("Skipping " + entry.getKey().getName() + ": " + reason);
                    candidates.remove(entry.getKey());
                    changed = true;
                }
            }
        }
    }

    private static void scan(InputStream jar, List<Map<?, ?>> found) throws IOException {
        ZipInputStream zip = new ZipInputStream(jar);
        byte[] root = null;
        List<byte[]> nested = new ArrayList<>();
        for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
            if (entry.getName().equals("fabric.mod.json")) {
                root = readAll(zip);
            } else if (entry.getName().startsWith("META-INF/jars/") && entry.getName().endsWith(".jar")) {
                nested.add(readAll(zip));
            }
        }
        if (root != null) {
            Object parsed = Json.parse(new String(root, StandardCharsets.UTF_8));
            found.add((Map<?, ?>) parsed);
        }
        for (byte[] bytes : nested) {
            scan(new java.io.ByteArrayInputStream(bytes), found);
        }
    }

    private static String key(File jar) {
        if (!jar.isFile()) {
            return null;
        }
        try (JarInputStream input = new JarInputStream(Files.newInputStream(jar.toPath()))) {
            Manifest manifest = input.getManifest();
            return manifest == null ? null : manifest.getMainAttributes().getValue("Nyx-Key");
        } catch (IOException error) {
            return null;
        }
    }

    private static Path download(Path target, String[] source) throws IOException {
        if (Files.isRegularFile(target) && sha1(Files.readAllBytes(target)).equals(source[1])) {
            return target;
        }
        NyxRuntime.log("Downloading " + target.getFileName() + "...");
        URLConnection connection = new URL(source[0]).openConnection();
        connection.setRequestProperty("User-Agent", "nyx");
        connection.setConnectTimeout(30000);
        connection.setReadTimeout(120000);
        byte[] bytes;
        try (InputStream input = connection.getInputStream()) {
            bytes = readAll(input);
        }
        if (!sha1(bytes).equals(source[1])) {
            throw new IOException("Checksum mismatch for " + source[0]);
        }
        Files.write(target, bytes);
        return target;
    }

    private static String entryText(Path jar, String name) throws IOException {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            return entryText(zip, name);
        }
    }

    private static String entryText(ZipFile zip, String name) throws IOException {
        try (InputStream input = zip.getInputStream(zip.getEntry(name))) {
            return new String(readAll(input), StandardCharsets.UTF_8);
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

    private static String sha1(byte[] bytes) {
        try {
            StringBuilder text = new StringBuilder();
            for (byte value : MessageDigest.getInstance("SHA-1").digest(bytes)) {
                text.append(String.format("%02x", value & 0xff));
            }
            return text.toString();
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }
}
