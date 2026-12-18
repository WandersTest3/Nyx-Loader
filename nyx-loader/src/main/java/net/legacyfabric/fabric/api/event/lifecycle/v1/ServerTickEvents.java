package net.legacyfabric.fabric.api.event.lifecycle.v1;

import net.minecraft.class_795;
import net.minecraft.server.MinecraftServer;
import net.legacyfabric.fabric.api.event.Event;
import net.legacyfabric.fabric.api.event.EventFactory;

public final class ServerTickEvents {

    public static final Event<StartTick> START_SERVER_TICK = EventFactory.createArrayBacked(StartTick.class, listeners -> (server) -> {
        for (StartTick listener : listeners) {
            listener.onStartTick(server);
        }
    });

    public static final Event<EndTick> END_SERVER_TICK = EventFactory.createArrayBacked(EndTick.class, listeners -> (server) -> {
        for (EndTick listener : listeners) {
            listener.onEndTick(server);
        }
    });

    public static final Event<StartWorldTick> START_WORLD_TICK = EventFactory.createArrayBacked(StartWorldTick.class, listeners -> (world) -> {
        for (StartWorldTick listener : listeners) {
            listener.onStartTick(world);
        }
    });

    public static final Event<EndWorldTick> END_WORLD_TICK = EventFactory.createArrayBacked(EndWorldTick.class, listeners -> (world) -> {
        for (EndWorldTick listener : listeners) {
            listener.onEndTick(world);
        }
    });

    private ServerTickEvents() {
    }

    @FunctionalInterface
    public interface StartTick {

        void onStartTick(MinecraftServer server);
    }

    @FunctionalInterface
    public interface EndTick {

        void onEndTick(MinecraftServer server);
    }

    @FunctionalInterface
    public interface StartWorldTick {

        void onStartTick(class_795 world);
    }

    @FunctionalInterface
    public interface EndWorldTick {

        void onEndTick(class_795 world);
    }
}
