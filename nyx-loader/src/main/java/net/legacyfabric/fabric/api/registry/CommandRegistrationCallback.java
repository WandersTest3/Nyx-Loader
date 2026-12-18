package net.legacyfabric.fabric.api.registry;

import net.legacyfabric.fabric.api.event.Event;
import net.legacyfabric.fabric.api.event.EventFactory;

@FunctionalInterface
public interface CommandRegistrationCallback {

    Event<CommandRegistrationCallback> EVENT = EventFactory.createArrayBacked(CommandRegistrationCallback.class,
            listeners -> registry -> {
                for (CommandRegistrationCallback listener : listeners) {
                    listener.register(registry);
                }
            });

    void register(CommandRegistry registry);
}
