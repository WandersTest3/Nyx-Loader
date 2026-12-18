package net.legacyfabric.fabric.api.networking.v1;

import net.minecraft.class_2107;
import net.minecraft.server.MinecraftServer;
import net.legacyfabric.fabric.api.event.Event;
import net.legacyfabric.fabric.api.event.EventFactory;

public final class ServerPlayConnectionEvents {

    public static final Event<Init> INIT = EventFactory.createArrayBacked(Init.class, listeners -> (handler, server) -> {
        for (Init listener : listeners) {
            listener.onPlayInit(handler, server);
        }
    });

    public static final Event<Join> JOIN = EventFactory.createArrayBacked(Join.class, listeners -> (handler, sender, server) -> {
        for (Join listener : listeners) {
            listener.onPlayReady(handler, sender, server);
        }
    });

    public static final Event<Disconnect> DISCONNECT = EventFactory.createArrayBacked(Disconnect.class, listeners -> (handler, server) -> {
        for (Disconnect listener : listeners) {
            listener.onPlayDisconnect(handler, server);
        }
    });

    private ServerPlayConnectionEvents() {
    }

    @FunctionalInterface
    public interface Init {

        void onPlayInit(class_2107 handler, MinecraftServer server);
    }

    @FunctionalInterface
    public interface Join {

        void onPlayReady(class_2107 handler, PacketSender sender, MinecraftServer server);
    }

    @FunctionalInterface
    public interface Disconnect {

        void onPlayDisconnect(class_2107 handler, MinecraftServer server);
    }
}
