package net.legacyfabric.fabric.api.client.networking.v1;

import net.legacyfabric.fabric.api.event.Event;
import net.legacyfabric.fabric.api.event.EventFactory;
import net.legacyfabric.fabric.api.networking.v1.PacketSender;
import net.minecraft.class_1600;
import net.minecraft.class_1845;

public final class ClientPlayConnectionEvents {

    public static final Event<Init> INIT = EventFactory.createArrayBacked(Init.class, listeners -> (handler, client) -> {
        for (Init listener : listeners) {
            listener.onPlayInit(handler, client);
        }
    });

    public static final Event<Join> JOIN = EventFactory.createArrayBacked(Join.class, listeners -> (handler, sender, client) -> {
        for (Join listener : listeners) {
            listener.onPlayReady(handler, sender, client);
        }
    });

    public static final Event<Disconnect> DISCONNECT = EventFactory.createArrayBacked(Disconnect.class, listeners -> (handler, client) -> {
        for (Disconnect listener : listeners) {
            listener.onPlayDisconnect(handler, client);
        }
    });

    private ClientPlayConnectionEvents() {
    }

    @FunctionalInterface
    public interface Init {

        void onPlayInit(class_1845 handler, class_1600 client);
    }

    @FunctionalInterface
    public interface Join {

        void onPlayReady(class_1845 handler, PacketSender sender, class_1600 client);
    }

    @FunctionalInterface
    public interface Disconnect {

        void onPlayDisconnect(class_1845 handler, class_1600 client);
    }
}
