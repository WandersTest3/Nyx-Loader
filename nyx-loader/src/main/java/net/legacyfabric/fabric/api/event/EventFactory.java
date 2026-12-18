package net.legacyfabric.fabric.api.event;

import java.util.function.Function;
import net.legacyfabric.fabric.impl.base.event.ArrayBackedEvent;

public final class EventFactory {

    private static boolean profilingEnabled = true;

    private EventFactory() {
    }

    public static boolean isProfilingEnabled() {
        return profilingEnabled;
    }

    public static void setProfilingEnabled(boolean enabled) {
        profilingEnabled = enabled;
    }

    public static void invalidate() {
        ArrayBackedEvent.invalidateAll();
    }

    public static <T> Event<T> createArrayBacked(Class<? super T> type, Function<T[], T> invokerFactory) {
        return new ArrayBackedEvent<T>(type, invokerFactory);
    }

    public static <T> Event<T> createArrayBacked(Class<T> type, T emptyInvoker, Function<T[], T> invokerFactory) {
        return createArrayBacked(type, listeners -> {
            if (listeners.length == 0) {
                return emptyInvoker;
            }
            if (listeners.length == 1) {
                return listeners[0];
            }
            return invokerFactory.apply(listeners);
        });
    }

    public static String getHandlerName(Object handler) {
        return handler.getClass().getName();
    }
}
