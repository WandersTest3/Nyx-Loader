package net.legacyfabric.fabric.api.permission.v1;

import net.legacyfabric.fabric.api.logger.v1.Logger;
import net.minecraft.class_798;

public class PermissionsApiHolder {

    private static final Logger LOGGER = Logger.get("PermissionsApiHolder");
    private static PlayerPermissionsApi PLAYER_PERMISSIONS_API;
    private static PlayerPermissionsApi FALLBACK_PLAYER_PERMISSIONS_API = new PlayerPermissionsApi() {
        @Override
        public String getId() {
            return "legacy-fabric-api:fallback";
        }

        @Override
        public boolean hasPermission(class_798 player, String permission) {
            return player.method_3333(2, permission);
        }
    };

    public static boolean setPlayerPermissionsApi(PlayerPermissionsApi api) {
        if (PLAYER_PERMISSIONS_API != null) {
            LOGGER.warn("A permissions API (" + PLAYER_PERMISSIONS_API.getId() + ") is already set; ignoring " + api.getId());
            return false;
        }
        PLAYER_PERMISSIONS_API = api;
        return true;
    }

    public static PlayerPermissionsApi getPlayerPermissionsApi() {
        return PLAYER_PERMISSIONS_API != null ? PLAYER_PERMISSIONS_API : FALLBACK_PLAYER_PERMISSIONS_API;
    }

    public static void setFallbackPlayerPermissionsApi(PlayerPermissionsApi api) {
        FALLBACK_PLAYER_PERMISSIONS_API = api;
    }
}
