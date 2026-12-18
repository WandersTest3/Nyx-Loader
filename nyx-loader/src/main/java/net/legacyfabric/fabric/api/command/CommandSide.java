package net.legacyfabric.fabric.api.command;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

public enum CommandSide {
    INTEGRATED(false, true),
    DEDICATED(true, false),
    COMMON(true, true);

    private final boolean dedicated;
    private final boolean integrated;

    CommandSide(boolean dedicated, boolean integrated) {
        this.dedicated = dedicated;
        this.integrated = integrated;
    }

    public boolean isDedicated() {
        return dedicated;
    }

    public boolean isIntegrated() {
        return integrated;
    }

    public static CommandSide getServerSide() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT ? INTEGRATED : DEDICATED;
    }
}
