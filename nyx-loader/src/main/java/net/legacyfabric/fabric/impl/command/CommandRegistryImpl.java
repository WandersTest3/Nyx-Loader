package net.legacyfabric.fabric.impl.command;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.legacyfabric.fabric.api.command.CommandSide;
import net.legacyfabric.fabric.api.registry.CommandRegistrationCallback;
import net.legacyfabric.fabric.api.registry.CommandRegistry;
import net.minecraft.class_1034;
import net.minecraft.class_955;
import net.minecraft.class_981;
import net.minecraft.server.MinecraftServer;

public class CommandRegistryImpl implements CommandRegistry {

    public static final CommandRegistryImpl INSTANCE = new CommandRegistryImpl();
    private static final Map<class_955, CommandSide> COMMANDS = new LinkedHashMap<class_955, CommandSide>();

    @Override
    public void register(class_955 command, CommandSide side) {
        synchronized (COMMANDS) {
            COMMANDS.put(command, side);
        }
    }

    public static Map<class_955, CommandSide> getCommandMap() {
        return Collections.unmodifiableMap(COMMANDS);
    }

    public static void registerAll(MinecraftServer server) {
        CommandRegistrationCallback.EVENT.invoker().register(INSTANCE);
        boolean dedicated = server.method_2983();
        class_1034 manager = server.method_2971();
        if (!(manager instanceof class_981)) {
            return;
        }
        class_981 handler = (class_981) manager;
        synchronized (COMMANDS) {
            for (Map.Entry<class_955, CommandSide> entry : COMMANDS.entrySet()) {
                if (dedicated ? entry.getValue().isDedicated() : entry.getValue().isIntegrated()) {
                    handler.method_3103(entry.getKey());
                }
            }
        }
    }
}
