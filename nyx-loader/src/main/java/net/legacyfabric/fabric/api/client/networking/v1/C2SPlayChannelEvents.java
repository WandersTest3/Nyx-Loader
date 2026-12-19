package net.legacyfabric.fabric.api.client.networking.v1;

import java.util.List;
import net.legacyfabric.fabric.api.event.Event;
import net.legacyfabric.fabric.api.event.EventFactory;
import net.legacyfabric.fabric.api.networking.v1.PacketSender;
import net.minecraft.class_1600;
import net.minecraft.class_1845;

public final class C2SPlayChannelEvents {

    public static final Event<Register> REGISTER = EventFactory.createArrayBacked(Register.class, listeners -> (handler, sender, client, channels) -> {
        for (Register listener : listeners) {
            listener.onChannelRegister(handler, sender, client, channels);
        }
    });

    public static final Event<Unregister> UNREGISTER = EventFactory.createArrayBacked(Unregister.class, listeners -> (handler, sender, client, channels) -> {
        for (Unregister listener : listeners) {
            listener.onChannelUnregister(handler, sender, client, channels);
        }
    });

    private C2SPlayChannelEvents() {
    }

    @FunctionalInterface
    public interface Register {

        void onChannelRegister(class_1845 handler, PacketSender sender, class_1600 client, List<String> channels);
    }

    @FunctionalInterface
    public interface Unregister {

        void onChannelUnregister(class_1845 handler, PacketSender sender, class_1600 client, List<String> channels);
    }
}
