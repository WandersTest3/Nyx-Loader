package dev.nyx.installer.android;

import android.net.Uri;
import dev.nyx.installer.Api;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;

final class Setup {

    private static final String FCL_SETTINGS = "{\n  \"usesGlobal\": false,\n  \"isolateGameDir\": true\n}\n";

    private Setup() {
    }

    static final class MissingFolder extends IOException {
        private static final long serialVersionUID = 1L;
    }

    static String versionName(String game) {
        return "Nyx-" + game;
    }

    static void install(Tree tree, Target target, String game, byte[] json, byte[] icon) throws IOException {
        Uri minecraft = tree.game();
        if (minecraft == null) {
            throw new MissingFolder();
        }
        String name = versionName(game);
        Uri version = tree.folder(tree.folder(minecraft, "versions"), name);
        tree.write(version, name + ".json", json);
        tree.folder(version, "mods");
        if (target.family == Target.Family.FCL && tree.child(version, "fclversion.cfg") == null) {
            tree.write(version, "fclversion.cfg", FCL_SETTINGS.getBytes(StandardCharsets.UTF_8));
        }
        if (target.family == Target.Family.PROFILES) {
            profile(tree, minecraft, name, icon);
        }
    }

    static final class Report {
        final List<String> updated = new ArrayList<>();
        final List<String> current = new ArrayList<>();
        final List<String> failed = new ArrayList<>();
    }

    static Report update(Tree tree, List<Api.Version> catalog) throws IOException {
        Uri minecraft = tree.game();
        if (minecraft == null) {
            throw new MissingFolder();
        }
        Report report = new Report();
        Uri versions = tree.child(minecraft, "versions");
        if (versions == null) {
            return report;
        }
        for (Map.Entry<String, Uri> folder : tree.children(versions).entrySet()) {
            String name = folder.getKey();
            try {
                Uri file = tree.child(folder.getValue(), name + ".json");
                if (file == null) {
                    continue;
                }
                byte[] old = tree.read(file);
                Api.Update update = Api.update(old, catalog);
                if (update == null) {
                    continue;
                }
                byte[] json = update.download(name);
                if (json == null) {
                    report.current.add(name + " (" + update.from + ")");
                    continue;
                }
                tree.write(folder.getValue(), name + ".json.bak", old);
                tree.write(folder.getValue(), name + ".json", json);
                report.updated.add(name + ": " + update.from + " → " + update.to);
            } catch (IOException error) {
                report.failed.add(name);
            }
        }
        return report;
    }

    private static void profile(Tree tree, Uri minecraft, String name, byte[] icon) throws IOException {
        String fileName = "launcher_profiles.json";
        Uri file = tree.child(minecraft, fileName);
        Map<String, Object> root = file == null ? new LinkedHashMap<>()
                : Api.parse(new String(tree.read(file), StandardCharsets.UTF_8));
        Map<String, Object> profiles = Api.child(root, "profiles");
        String key = null;
        for (Map.Entry<String, Object> entry : profiles.entrySet()) {
            if (name.equals(Api.object(entry.getValue()).get("lastVersionId"))) {
                key = entry.getKey();
            }
        }
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        String now = format.format(new Date());
        if (key == null) {
            Map<String, Object> profile = new LinkedHashMap<>();
            profile.put("name", name);
            profile.put("type", "custom");
            profile.put("created", now);
            profile.put("icon", "data:image/png;base64," + android.util.Base64.encodeToString(icon,
                    android.util.Base64.NO_WRAP));
            profile.put("lastVersionId", name);
            profile.put("gameDir", "./.minecraft/versions/" + name);
            key = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)).toString();
            profiles.put(key, profile);
        }
        Api.object(profiles.get(key)).put("lastUsed", now);
        tree.write(minecraft, fileName, Api.write(root).getBytes(StandardCharsets.UTF_8));
    }
}
