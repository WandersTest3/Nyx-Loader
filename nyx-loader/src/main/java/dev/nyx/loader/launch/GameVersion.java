package dev.nyx.loader.launch;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class GameVersion {

    private static final String MAIN_CLASS = "net/minecraft/client/main/Main.class";
    private static final String TABLE = "/nyx/versions.txt";
    private static final String NATIVE_UI = "1.7.10";
    private static final Pattern ID = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");

    private static final String CURRENT = detect();

    private GameVersion() {
    }

    public static String id() {
        return CURRENT;
    }

    public static boolean hasNativeAdapter() {
        return NATIVE_UI.equals(CURRENT);
    }

    static Path gameJar() throws IOException {
        String override = System.getProperty("nyx.gameJar");
        if (override != null) {
            return Paths.get(override);
        }
        URL url = ClassLoader.getSystemResource(MAIN_CLASS);
        if (url == null || !"jar".equals(url.getProtocol())) {
            return null;
        }
        try {
            return Paths.get(((JarURLConnection) url.openConnection()).getJarFileURL().toURI());
        } catch (java.net.URISyntaxException error) {
            throw new IOException(error);
        }
    }

    private static String detect() {
        String override = System.getProperty("nyx.minecraft");
        if (override != null && !override.isEmpty()) {
            return override;
        }
        try {
            Path jar = gameJar();
            if (jar == null) {
                return "unknown";
            }
            String embedded = fromVersionJson(jar);
            if (embedded != null) {
                return embedded;
            }
            String known = fromTable(jar);
            return known != null ? known : "unknown";
        } catch (IOException error) {
            return "unknown";
        }
    }

    private static String fromVersionJson(Path jar) throws IOException {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry entry = zip.getEntry("version.json");
            if (entry == null) {
                return null;
            }
            try (InputStream input = zip.getInputStream(entry)) {
                Matcher matcher = ID.matcher(new String(input.readAllBytes(), StandardCharsets.UTF_8));
                return matcher.find() ? matcher.group(1) : null;
            }
        }
    }

    private static String fromTable(Path jar) throws IOException {
        String hash;
        try {
            StringBuilder hex = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(jar))) {
                hex.append(String.format("%02x", b));
            }
            hash = hex.toString();
        } catch (java.security.NoSuchAlgorithmException error) {
            throw new IOException(error);
        }
        try (InputStream input = GameVersion.class.getResourceAsStream(TABLE)) {
            if (input == null) {
                return null;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith(hash + " ")) {
                    return line.substring(hash.length() + 1).trim();
                }
            }
        }
        return null;
    }
}
