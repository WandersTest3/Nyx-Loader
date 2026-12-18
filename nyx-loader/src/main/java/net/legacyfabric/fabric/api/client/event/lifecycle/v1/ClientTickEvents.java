package net.legacyfabric.fabric.api.client.event.lifecycle.v1;

import net.minecraft.class_1600;
import net.minecraft.class_478;
import net.legacyfabric.fabric.api.event.Event;
import net.legacyfabric.fabric.api.event.EventFactory;

public final class ClientTickEvents {

    public static final Event<StartTick> START_CLIENT_TICK = EventFactory.createArrayBacked(StartTick.class, listeners -> (client) -> {
        for (StartTick listener : listeners) {
            listener.onStartTick(client);
        }
    });

    public static final Event<EndTick> END_CLIENT_TICK = EventFactory.createArrayBacked(EndTick.class, listeners -> (client) -> {
        for (EndTick listener : listeners) {
            listener.onEndTick(client);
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

    private ClientTickEvents() {
    }

    @FunctionalInterface
    public interface StartTick {

        void onStartTick(class_1600 client);
    }

    @FunctionalInterface
    public interface EndTick {

        void onEndTick(class_1600 client);
    }

    @FunctionalInterface
    public interface StartWorldTick {

        void onStartTick(class_478 world);
    }

    @FunctionalInterface
    public interface EndWorldTick {

        void onEndTick(class_478 world);
    }
}
