package net.legacyfabric.fabric.api.registry;

import net.legacyfabric.fabric.api.command.CommandSide;
import net.legacyfabric.fabric.impl.command.CommandRegistryImpl;
import net.minecraft.class_955;

public interface CommandRegistry {

    CommandRegistry INSTANCE = CommandRegistryImpl.INSTANCE;

    void register(class_955 command, CommandSide side);

    default void register(class_955 command) {
        register(command, CommandSide.COMMON);
    }
}
