package dev.nyx.installer;

import java.util.List;
import java.util.Map;

final class Installed {

    final String game;
    final String version;
    final boolean forge;

    private Installed(String game, String version, boolean forge) {
        this.game = game;
        this.version = version;
        this.forge = forge;
    }

    static Installed read(Map<String, Object> json) {
        try {
            String version = null;
            String game = null;
            boolean forge = false;
            boolean wrapper = false;
            for (Object raw : Json.array(json.get("libraries"))) {
                String name = String.valueOf(Json.object(raw).get("name"));
                if (name.startsWith("dev.nyx:nyx-loader:") || name.startsWith("dev.nyx:nyx-forge:")) {
                    version = name.substring(name.lastIndexOf(':') + 1);
                    wrapper = name.startsWith("dev.nyx:nyx-forge:");
                }
                forge |= name.startsWith("net.minecraftforge:forge:");
            }
            if (version == null) {
                return null;
            }
            if (wrapper) {
                Object arguments = json.get("arguments");
                for (Object value : Json.array(Json.object(arguments).get("jvm"))) {
                    if (value instanceof String && ((String) value).startsWith("-Dnyx.forge.game=")) {
                        game = ((String) value).substring("-Dnyx.forge.game=".length());
                    }
                }
            } else if (json.get("patches") instanceof List) {
                for (Object raw : Json.array(json.get("patches"))) {
                    Map<String, Object> patch = Json.object(raw);
                    if ("game".equals(patch.get("id"))) {
                        game = String.valueOf(patch.get("version"));
                    }
                }
            }
            return game == null ? null : new Installed(game, version, wrapper || forge);
        } catch (RuntimeException error) {
            return null;
        }
    }
}
