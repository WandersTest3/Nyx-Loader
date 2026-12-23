package dev.nyx.installer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class Catalog {

    private static final String RAW = "https://raw.githubusercontent.com/WandersTest3/Nyx-Loader/";
    private static final String BRANCHES = "https://api.github.com/repos/WandersTest3/Nyx-Loader/branches?per_page=100";
    private static final String INDEX = "/launcher/index.json";
    private static final String BUILT_WITH = "v0.0.19";

    private Catalog() {
    }

    static final class Entry {
        final String game;
        final String version;
        final String forge;
        final String fabric;
        final String forgeVersion;
        final boolean forgeAuto;
        final boolean forgeFabric;

        Entry(String game, String version, String forge, String fabric, String forgeVersion, boolean forgeAuto,
                boolean forgeFabric) {
            this.game = game;
            this.version = version;
            this.forge = forge;
            this.fabric = fabric;
            this.forgeVersion = forgeVersion;
            this.forgeAuto = forgeAuto;
            this.forgeFabric = forgeFabric;
        }
    }

    static List<Entry> load(String customIndex) throws IOException {
        if (customIndex != null) {
            return parse(Net.text(customIndex));
        }
        List<String> refs = new ArrayList<String>();
        String newest = newestBranch();
        if (newest != null) {
            refs.add(newest);
        }
        if (!refs.contains(BUILT_WITH)) {
            refs.add(BUILT_WITH);
        }
        refs.add("main");
        IOException last = null;
        for (String ref : refs) {
            try {
                List<Entry> entries = parse(Net.text(RAW + ref + INDEX));
                if (!entries.isEmpty()) {
                    return entries;
                }
            } catch (IOException error) {
                last = last == null ? error : last;
            }
        }
        throw last == null ? new IOException("empty index") : last;
    }

    private static String newestBranch() {
        try {
            String best = null;
            for (Object raw : Json.array(Json.parse(Net.text(BRANCHES)))) {
                String name = String.valueOf(Json.object(raw).get("name"));
                if (name.matches("v\\d+(\\.\\d+)+") && (best == null || compare(name, best) > 0)) {
                    best = name;
                }
            }
            return best;
        } catch (IOException | RuntimeException error) {
            return null;
        }
    }

    static List<Entry> parse(String text) throws IOException {
        List<Entry> result = new ArrayList<Entry>();
        try {
            for (Object raw : Json.array(Json.object(Json.parse(text)).get("versions"))) {
                Map<String, Object> item = Json.object(raw);
                String forge = string(item.get("full"));
                String fabric = string(item.get("fullFabric"));
                String forgeVersion = null;
                if (forge == null) {
                    forge = string(item.get("forgeInstall"));
                    forgeVersion = forge == null ? null : string(item.get("forgeVersion"));
                }
                if (forge != null || fabric != null) {
                    result.add(new Entry(string(item.get("game")), string(item.get("version")), forge, fabric,
                            forgeVersion, Boolean.TRUE.equals(item.get("forgeAuto")),
                            Boolean.TRUE.equals(item.get("forgeFabric"))));
                }
            }
        } catch (RuntimeException error) {
            throw new IOException("invalid index", error);
        }
        result.sort((a, b) -> {
            int game = compare(b.game, a.game);
            return game != 0 ? game : compare(b.version, a.version);
        });
        return result;
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    static int compare(String a, String b) {
        String[] left = a.replaceAll("[^0-9.]", "").split("\\.");
        String[] right = b.replaceAll("[^0-9.]", "").split("\\.");
        for (int i = 0; i < Math.max(left.length, right.length); i++) {
            int x = i < left.length && !left[i].isEmpty() ? Integer.parseInt(left[i]) : 0;
            int y = i < right.length && !right[i].isEmpty() ? Integer.parseInt(right[i]) : 0;
            if (x != y) {
                return Integer.compare(x, y);
            }
        }
        return 0;
    }
}
