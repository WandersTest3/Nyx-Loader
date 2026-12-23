package dev.nyx.installer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Api {

    private Api() {
    }

    public static final class Version {
        public final String game;
        public final String version;
        public final String forge;
        public final String fabric;
        public final String forgeVersion;
        public final boolean forgeAuto;
        public final boolean forgeFabric;

        Version(Catalog.Entry entry) {
            game = entry.game;
            version = entry.version;
            forge = entry.forge;
            fabric = entry.fabric;
            forgeVersion = entry.forgeVersion;
            forgeAuto = entry.forgeAuto;
            forgeFabric = entry.forgeFabric;
        }
    }

    public static List<Version> versions() throws IOException {
        List<Version> result = new ArrayList<>();
        for (Catalog.Entry entry : Catalog.load(null)) {
            result.add(new Version(entry));
        }
        return result;
    }

    public static byte[] download(String url, String versionName) throws IOException {
        Map<String, Object> version = parse(Net.text(url));
        if (version.get("mainClass") == null || version.get("libraries") == null) {
            throw new IOException(url);
        }
        version.put("id", versionName);
        return write(version).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    public static Map<String, Object> parse(String text) throws IOException {
        try {
            return Json.object(Json.parse(text));
        } catch (RuntimeException error) {
            throw new IOException("JSON", error);
        }
    }

    public static Map<String, Object> object(Object value) {
        return Json.object(value);
    }

    public static Map<String, Object> child(Map<String, Object> parent, String key) {
        Object value = parent.get(key);
        if (value == null) {
            value = new LinkedHashMap<String, Object>();
            parent.put(key, value);
        }
        return Json.object(value);
    }

    public static String write(Object value) {
        return Json.write(value);
    }
}
