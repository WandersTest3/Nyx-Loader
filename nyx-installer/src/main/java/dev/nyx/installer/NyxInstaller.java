package dev.nyx.installer;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NyxInstaller {
    static final String DEFAULT_INDEX = "https://raw.githubusercontent.com/WandersTest3/Nyx-Loader/main/launcher/index.json";

    static final String FALLBACK_INDEX = "https://raw.githubusercontent.com/WandersTest3/Nyx-Loader/v0.0.14/launcher/index.json";

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    private NyxInstaller() {
    }

    public static void main(String[] args) throws Exception {
        Map<String, String> options = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.equals("--help") || arg.equals("-h")) {
                usage();
                return;
            }
            if (!arg.startsWith("--")) {
                fail("Unexpected argument: " + arg);
            }
            String key = arg.substring(2);
            if (key.equals("list") || key.equals("no-profile")) {
                options.put(key, "true");
            } else {
                if (i + 1 >= args.length) {
                    fail("Missing value for " + arg);
                }
                options.put(key, args[++i]);
            }
        }

        String indexText;
        if (options.containsKey("index")) {
            indexText = get(options.get("index"));
        } else {
            try {
                indexText = get(DEFAULT_INDEX);
            } catch (IOException e) {
                indexText = get(FALLBACK_INDEX);
            }
        }
        List<Object> versions = Json.array(Json.object(Json.parse(indexText)).get("versions"));

        if (options.containsKey("list")) {
            for (Object item : versions) {
                Map<String, Object> entry = Json.object(item);
                System.out.println("Minecraft " + entry.get("game") + "  Nyx " + entry.get("version"));
            }
            return;
        }

        String mc = options.getOrDefault("mc", "1.7.10");
        String requested = options.get("version");
        Map<String, Object> chosen = null;
        for (Object item : versions) {
            Map<String, Object> entry = Json.object(item);
            if (!mc.equals(entry.get("game"))) {
                continue;
            }
            if (requested != null && !requested.equals(entry.get("version"))) {
                continue;
            }
            chosen = entry;
        }
        if (chosen == null) {
            fail("No Nyx build found for Minecraft " + mc + (requested == null ? "" : " and version " + requested));
        }

        Path mcDir = Paths.get(options.getOrDefault("mc-dir", defaultMinecraftDir()));
        String parent = options.getOrDefault("inherits", mc);
        String nyxVersion = String.valueOf(chosen.get("version"));
        String id = options.getOrDefault("id", "Nyx-" + mc);

        Map<String, Object> patch = Json.object(Json.parse(get(String.valueOf(chosen.get("url")))));
        List<Object> libraries = Json.array(patch.get("libraries"));

        Path librariesDir = mcDir.resolve("libraries");
        int done = 0;
        for (Object item : libraries) {
            Map<String, Object> artifact = Json.object(Json.object(Json.object(item).get("downloads")).get("artifact"));
            Path target = librariesDir.resolve(String.valueOf(artifact.get("path")));
            download(String.valueOf(artifact.get("url")), target, String.valueOf(artifact.get("sha1")));
            System.out.println("[" + (++done) + "/" + libraries.size() + "] " + artifact.get("path"));
        }

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("id", id);
        profile.put("inheritsFrom", parent);
        profile.put("type", patch.getOrDefault("type", "release"));
        profile.put("releaseTime", patch.get("releaseTime"));
        profile.put("time", patch.get("time"));
        profile.put("mainClass", patch.get("mainClass"));
        profile.put("minecraftArguments", patch.get("minecraftArguments"));
        if (patch.containsKey("javaVersion")) {
            profile.put("javaVersion", patch.get("javaVersion"));
        }
        List<Object> profileLibraries = new ArrayList<>();
        for (Object item : libraries) {
            Map<String, Object> library = Json.object(item);
            Map<String, Object> slim = new LinkedHashMap<>();
            slim.put("name", library.get("name"));
            slim.put("downloads", library.get("downloads"));
            profileLibraries.add(slim);
        }
        profile.put("libraries", profileLibraries);

        Path versionDir = mcDir.resolve("versions").resolve(id);
        Files.createDirectories(versionDir);
        Files.writeString(versionDir.resolve(id + ".json"), Json.write(profile), StandardCharsets.UTF_8);

        if (!options.containsKey("no-profile")) {
            addLauncherProfile(mcDir, id);
        }

        System.out.println("Installed " + id + " (Nyx " + nyxVersion + ") in " + mcDir);
        System.out.println("Base version required: " + parent + ". For Forge mods, install Forge first and pass --inherits <Forge version id>.");
    }

    private static void usage() {
        System.out.println("NyxInstaller [--mc 1.7.10] [--version <nyx>] [--mc-dir <dir>] [--inherits <version id>] [--id <id>] [--index <url>] [--no-profile] [--list]");
    }

    private static void fail(String message) {
        System.err.println(message);
        usage();
        System.exit(1);
    }

    private static String defaultMinecraftDir() {
        String os = System.getProperty("os.name", "").toLowerCase();
        String home = System.getProperty("user.home");
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            return (appData != null ? appData : home) + "\\.minecraft";
        }
        if (os.contains("mac")) {
            return home + "/Library/Application Support/minecraft";
        }
        return home + "/.minecraft";
    }

    private static String get(String url) throws IOException, InterruptedException {
        HttpResponse<String> response = HTTP.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("HTTP " + response.statusCode() + " for " + url);
        }
        return response.body();
    }

    private static void download(String url, Path target, String sha1) throws IOException, InterruptedException {
        if (Files.isRegularFile(target) && sha1(target).equalsIgnoreCase(sha1)) {
            return;
        }
        Files.createDirectories(target.getParent());
        Path temp = target.resolveSibling(target.getFileName() + ".part");
        HttpResponse<InputStream> response = null;
        for (int attempt = 0; attempt < 6; attempt++) {
            response = HTTP.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofInputStream());
            int status = response.statusCode();
            if (status == 200 || (status != 429 && status < 500)) {
                break;
            }
            response.body().close();
            Thread.sleep(2000L * (attempt + 1));
        }
        if (response.statusCode() != 200) {
            throw new IOException("HTTP " + response.statusCode() + " for " + url);
        }
        try (InputStream in = response.body()) {
            Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
        }
        String actual = sha1(temp);
        if (!actual.equalsIgnoreCase(sha1)) {
            Files.deleteIfExists(temp);
            throw new IOException("SHA-1 mismatch for " + url + ": expected " + sha1 + " got " + actual);
        }
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String sha1(Path path) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            digest.update(Files.readAllBytes(path));
            StringBuilder out = new StringBuilder();
            for (byte b : digest.digest()) {
                out.append(String.format("%02x", b));
            }
            return out.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    private static void addLauncherProfile(Path mcDir, String id) throws IOException {
        Path file = mcDir.resolve("launcher_profiles.json");
        if (!Files.isRegularFile(file)) {
            return;
        }
        Map<String, Object> root = Json.object(Json.parse(Files.readString(file, StandardCharsets.UTF_8)));
        Object existing = root.get("profiles");
        Map<String, Object> profiles = existing == null ? new LinkedHashMap<>() : Json.object(existing);
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("name", id);
        entry.put("type", "custom");
        entry.put("lastVersionId", id);
        profiles.put(id, entry);
        root.put("profiles", profiles);
        Files.copy(file, file.resolveSibling("launcher_profiles.json.nyx-backup"), StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(file, Json.write(root), StandardCharsets.UTF_8);
    }
}
