package net.legacyfabric.fabric.api.util;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

public class VersionUtils {

    public static boolean matches(String version, String predicate) {
        try {
            return VersionPredicate.parse(predicate).test(Version.parse(version));
        } catch (Exception error) {
            return false;
        }
    }

    public static boolean matches(String predicate) {
        return FabricLoader.getInstance().getModContainer("minecraft")
                .map(container -> matches(container.getMetadata().getVersion().getFriendlyString(), predicate))
                .orElse(false);
    }
}
