package net.legacyfabric.fabric.api.util;

import net.minecraft.server.MinecraftServer;

public class ServerUtils {

    public static MinecraftServer getServer() {
        return MinecraftServer.method_2970();
    }
}
