package dev.nyx.installer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

enum Launcher {
    OFFICIAL("official"), PRISM("prism"), MULTIMC("multimc"), HMCL("hmcl"), OTHER("other"), JSON("json");

    final String id;

    Launcher(String id) {
        this.id = id;
    }

    static Launcher byId(String id) {
        for (Launcher launcher : values()) {
            if (launcher.id.equalsIgnoreCase(id)) {
                return launcher;
            }
        }
        return null;
    }

    boolean instances() {
        return this == PRISM || this == MULTIMC;
    }

    private static String os() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    }

    private static Path home() {
        return Paths.get(System.getProperty("user.home", "."));
    }

    private static Path appData() {
        String value = System.getenv("APPDATA");
        return value != null ? Paths.get(value) : home().resolve("AppData").resolve("Roaming");
    }

    static Path minecraft() {
        if (os().contains("win")) {
            return appData().resolve(".minecraft");
        }
        if (os().contains("mac")) {
            return home().resolve("Library/Application Support/minecraft");
        }
        return home().resolve(".minecraft");
    }

    private List<Path> candidates() {
        List<Path> result = new ArrayList<Path>();
        boolean windows = os().contains("win");
        boolean mac = os().contains("mac");
        switch (this) {
            case OFFICIAL:
            case OTHER:
                result.add(minecraft());
                break;
            case PRISM:
                if (windows) {
                    result.add(appData().resolve("PrismLauncher"));
                } else if (mac) {
                    result.add(home().resolve("Library/Application Support/PrismLauncher"));
                } else {
                    result.add(home().resolve(".local/share/PrismLauncher"));
                    result.add(home().resolve(".var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher"));
                }
                break;
            case MULTIMC:
                if (windows) {
                    result.add(Paths.get("C:\\MultiMC"));
                    result.add(home().resolve("Downloads").resolve("MultiMC"));
                    result.add(home().resolve("Desktop").resolve("MultiMC"));
                } else if (mac) {
                    result.add(Paths.get("/Applications/MultiMC.app/Data"));
                } else {
                    result.add(home().resolve(".local/share/multimc"));
                }
                break;
            case HMCL:
                result.add(minecraft());
                break;
            default:
                result.add(home().resolve("Downloads"));
                result.add(home());
                break;
        }
        return result;
    }

    Path defaultFolder() {
        List<Path> candidates = candidates();
        for (Path path : candidates) {
            if (Files.isDirectory(path)) {
                return path;
            }
        }
        return candidates.get(0);
    }

    boolean detected() {
        Path folder = defaultFolder();
        switch (this) {
            case OFFICIAL:
                return !profiles(folder).isEmpty();
            case PRISM:
            case MULTIMC:
                return Files.isDirectory(instancesFolder(folder));
            case HMCL:
                return Files.isDirectory(os().contains("win") ? appData().resolve(".hmcl")
                        : home().resolve(".local/share/hmcl")) || Files.isDirectory(home().resolve(".hmcl"));
            default:
                return false;
        }
    }

    static List<Path> profiles(Path folder) {
        List<Path> result = new ArrayList<Path>();
        for (String name : new String[] {"launcher_profiles.json", "launcher_profiles_microsoft_store.json"}) {
            Path file = folder.resolve(name);
            if (Files.isRegularFile(file)) {
                result.add(file);
            }
        }
        return result;
    }

    static Path instancesFolder(Path folder) {
        if (folder.getFileName() != null && folder.getFileName().toString().equalsIgnoreCase("instances")) {
            return folder;
        }
        for (String name : new String[] {"prismlauncher.cfg", "multimc.cfg", "polymc.cfg"}) {
            Path config = folder.resolve(name);
            if (!Files.isRegularFile(config)) {
                continue;
            }
            try {
                for (String line : new String(Files.readAllBytes(config), StandardCharsets.UTF_8).split("\\r?\\n")) {
                    if (line.startsWith("InstanceDir=")) {
                        String value = line.substring(12).trim();
                        if (value.startsWith("\"") && value.endsWith("\"") && value.length() > 1) {
                            value = value.substring(1, value.length() - 1);
                        }
                        value = value.replace("\\\\", "\\");
                        if (!value.isEmpty()) {
                            Path path = Paths.get(value);
                            return path.isAbsolute() ? path : folder.resolve(path);
                        }
                    }
                }
            } catch (IOException | RuntimeException ignored) {
                continue;
            }
        }
        return folder.resolve("instances");
    }
}
