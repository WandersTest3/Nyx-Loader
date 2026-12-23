package dev.nyx.installer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

final class Installer {

    interface Progress {
        void update(int percent, String message);
    }

    static final class Request {
        Catalog.Entry entry;
        boolean forge = true;
        Launcher launcher;
        Path folder;
        boolean separate = true;
        boolean libraries;
    }

    static final class Result {
        final String name;
        final Path mods;
        final Path file;

        Result(String name, Path mods, Path file) {
            this.name = name;
            this.mods = mods;
            this.file = file;
        }
    }

    private Installer() {
    }

    static Result install(Request request, Progress progress) throws IOException {
        boolean forge = request.forge && request.entry.forge != null;
        String url = forge ? request.entry.forge : request.entry.fabric;
        if (url == null) {
            throw new IOException(Text.get("error_variant"));
        }
        if (forge && request.entry.forgeVersion != null && request.launcher.instances()) {
            throw new IOException(Text.get("error_forge_instances"));
        }
        String name = "Nyx-" + request.entry.game;
        if (request.launcher != Launcher.JSON && !Files.isDirectory(request.folder)) {
            throw new IOException(Text.get("error_folder") + " " + request.folder);
        }
        if (request.launcher == Launcher.OFFICIAL && Launcher.profiles(request.folder).isEmpty()) {
            throw new IOException(Text.get("error_official") + " " + request.folder);
        }
        if (request.launcher.instances() && !Files.isDirectory(Launcher.instancesFolder(request.folder))) {
            throw new IOException(Text.get("error_instances") + " " + Launcher.instancesFolder(request.folder));
        }
        progress.update(10, Text.get("step_version"));
        Map<String, Object> version = Json.object(Json.parse(Net.text(url)));
        progress.update(55, Text.get("step_files"));
        Result result;
        if (request.launcher.instances()) {
            result = instance(request, version, name);
        } else if (request.launcher == Launcher.JSON) {
            Path file = request.folder.resolve(name + ".json");
            Net.write(file, Json.write(version));
            result = new Result(name, null, file);
        } else {
            result = version(request, version, name);
        }
        if (request.libraries && !request.launcher.instances() && request.launcher != Launcher.JSON) {
            libraries(request.folder, version, progress);
        }
        progress.update(100, Text.get("step_done"));
        return result;
    }

    private static Result version(Request request, Map<String, Object> version, String name) throws IOException {
        boolean official = request.launcher == Launcher.OFFICIAL
                || request.launcher == Launcher.OTHER && !Launcher.profiles(request.folder).isEmpty();
        if (official) {
            version.keySet().removeAll(Arrays.asList("patches", "root", "jar"));
        }
        version.put("id", name);
        Path file = request.folder.resolve("versions").resolve(name).resolve(name + ".json");
        Net.write(file, Json.write(version));
        Path game = request.folder;
        if (official) {
            Path separate = request.separate ? request.folder.resolve("nyx").resolve(request.entry.game) : null;
            for (Path profiles : Launcher.profiles(request.folder)) {
                Path chosen = profile(profiles, name, separate);
                game = chosen != null ? chosen : game;
            }
        }
        Path mods = game.resolve("mods");
        Files.createDirectories(mods);
        return new Result(name, mods, file);
    }

    private static Path profile(Path file, String name, Path separate) throws IOException {
        Map<String, Object> root;
        try {
            root = Json.object(Json.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)));
        } catch (RuntimeException error) {
            throw new IOException(Text.get("error_profiles") + " " + file, error);
        }
        Object existing = root.get("profiles");
        Map<String, Object> profiles = existing == null ? new LinkedHashMap<String, Object>() : Json.object(existing);
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        String now = format.format(new Date());
        Object previous = profiles.get(name);
        Map<String, Object> profile = previous == null ? new LinkedHashMap<String, Object>() : Json.object(previous);
        if (previous == null) {
            profile.put("created", now);
            profile.put("name", name);
            profile.put("type", "custom");
            profile.put("icon", icon());
            if (separate != null) {
                profile.put("gameDir", separate.toAbsolutePath().toString());
            }
        }
        profile.put("lastUsed", now);
        profile.put("lastVersionId", name);
        profiles.put(name, profile);
        root.put("profiles", profiles);
        Files.copy(file, file.resolveSibling(file.getFileName() + ".nyx-backup"), StandardCopyOption.REPLACE_EXISTING);
        Net.write(file, Json.write(root));
        Object directory = profile.get("gameDir");
        return directory == null ? null : java.nio.file.Paths.get(String.valueOf(directory));
    }

    private static Result instance(Request request, Map<String, Object> version, String name) throws IOException {
        Path root = Launcher.instancesFolder(request.folder).resolve(name);
        Map<String, Object> nyx = null;
        Map<String, Object> game = null;
        for (Object raw : Json.array(version.get("patches"))) {
            Map<String, Object> patch = Json.object(raw);
            if ("nyx".equals(patch.get("id"))) {
                nyx = patch;
            } else if ("game".equals(patch.get("id"))) {
                game = patch;
            }
        }
        if (nyx == null || game == null) {
            throw new IOException(Text.get("error_variant"));
        }
        Map<String, Object> base = Json.object(Json.parse(Net.text(
                "https://meta.prismlauncher.org/v1/net.minecraft/" + request.entry.game + ".json")));
        Object major = Json.object(nyx.get("javaVersion")).get("majorVersion");
        base.put("compatibleJavaMajors", new ArrayList<Object>(Collections.singletonList(major)));
        base.put("compatibleJavaName", Json.object(nyx.get("javaVersion")).get("component"));

        Map<String, Object> component = new LinkedHashMap<String, Object>();
        component.put("formatVersion", 1L);
        component.put("uid", "dev.nyx.loader");
        component.put("name", "Nyx Loader");
        component.put("version", request.entry.version);
        component.put("order", 10L);
        component.put("type", "release");
        component.put("releaseTime", nyx.get("releaseTime"));
        component.put("mainClass", nyx.get("mainClass"));
        component.put("requires", new ArrayList<Object>(Collections.singletonList(
                pair("uid", "net.minecraft", "equals", request.entry.game))));
        component.put("libraries", nyx.get("libraries"));

        List<Object> components = new ArrayList<Object>();
        Map<String, Object> lwjgl = lwjgl(base);
        lwjgl.put("dependencyOnly", Boolean.TRUE);
        components.add(lwjgl);
        Map<String, Object> minecraft = pair("uid", "net.minecraft", "version", request.entry.game);
        minecraft.put("important", Boolean.TRUE);
        components.add(minecraft);
        components.add(pair("uid", "dev.nyx.loader", "version", request.entry.version));
        Map<String, Object> pack = new LinkedHashMap<String, Object>();
        pack.put("components", components);
        pack.put("formatVersion", 1L);

        Net.write(root.resolve("patches").resolve("net.minecraft.json"), Json.write(base));
        Net.write(root.resolve("patches").resolve("dev.nyx.loader.json"), Json.write(component));
        Path file = root.resolve("mmc-pack.json");
        Net.write(file, Json.write(pack));
        Path config = root.resolve("instance.cfg");
        if (!Files.exists(config)) {
            Net.write(config, "[General]\nConfigVersion=1.2\nInstanceType=OneSix\niconKey=nyx\nname=" + name + "\n");
        }
        Path icons = Launcher.instancesFolder(request.folder).resolveSibling("icons");
        if (Files.isDirectory(icons) && !Files.exists(icons.resolve("nyx.png"))) {
            Net.write(icons.resolve("nyx.png"), iconBytes());
        }
        Path data = Files.isDirectory(root.resolve("minecraft")) ? root.resolve("minecraft") : root.resolve(".minecraft");
        Path mods = data.resolve("mods");
        Files.createDirectories(mods);
        return new Result(name, mods, file);
    }

    private static Map<String, Object> lwjgl(Map<String, Object> base) {
        Object requires = base.get("requires");
        if (requires != null) {
            for (Object raw : Json.array(requires)) {
                Map<String, Object> item = Json.object(raw);
                Object uid = item.get("uid");
                if ("org.lwjgl".equals(uid) || "org.lwjgl3".equals(uid)) {
                    return pair("uid", uid, "version",
                            item.get("equals") != null ? item.get("equals") : item.get("suggests"));
                }
            }
        }
        return pair("uid", "org.lwjgl", "version", "2.9.4-nightly-20150209");
    }

    private static Map<String, Object> pair(String firstKey, Object first, String secondKey, Object second) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put(firstKey, first);
        map.put(secondKey, second);
        return map;
    }

    private static void libraries(Path folder, Map<String, Object> version, Progress progress) throws IOException {
        List<Object> list = Json.array(version.get("libraries"));
        int done = 0;
        for (Object raw : list) {
            Object downloads = Json.object(raw).get("downloads");
            Object artifact = downloads == null ? null : Json.object(downloads).get("artifact");
            done++;
            if (artifact == null) {
                continue;
            }
            Map<String, Object> item = Json.object(artifact);
            progress.update(55 + 44 * done / list.size(), Text.get("step_library") + " " + done + "/" + list.size());
            Net.download(String.valueOf(item.get("url")),
                    folder.resolve("libraries").resolve(String.valueOf(item.get("path"))), String.valueOf(item.get("sha1")));
        }
    }

    private static String icon() throws IOException {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(iconBytes());
    }

    private static byte[] iconBytes() throws IOException {
        try (InputStream input = Installer.class.getResourceAsStream("/nyx-128.png")) {
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }
}
