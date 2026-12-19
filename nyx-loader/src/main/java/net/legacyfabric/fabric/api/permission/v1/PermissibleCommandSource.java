package net.legacyfabric.fabric.api.permission.v1;

import net.minecraft.class_1061;

public interface PermissibleCommandSource extends class_1061 {

    boolean hasPermission(String permission);
}
