package net.legacyfabric.fabric.api.permission.v1;

import net.minecraft.class_798;

public interface PlayerPermissionsApi {

    String getId();

    boolean hasPermission(class_798 player, String permission);
}
