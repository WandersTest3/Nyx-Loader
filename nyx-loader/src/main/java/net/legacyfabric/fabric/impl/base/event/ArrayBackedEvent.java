package net.legacyfabric.fabric.impl.base.event;

import java.lang.ref.WeakReference;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import net.legacyfabric.fabric.api.event.Event;

public final class ArrayBackedEvent<T> extends Event<T> {

    private static final List<WeakReference<ArrayBackedEvent<?>>> EVENTS = new ArrayList<WeakReference<ArrayBackedEvent<?>>>();

    private final Function<T[], T> invokerFactory;
    private final Object lock = new Object();
    private T[] handlers;

    @SuppressWarnings("unchecked")
    public ArrayBackedEvent(Class<? super T> type, Function<T[], T> invokerFactory) {
        this.invokerFactory = invokerFactory;
        this.handlers = (T[]) Array.newInstance(type, 0);
        update();
        synchronized (EVENTS) {
            EVENTS.add(new WeakReference<ArrayBackedEvent<?>>(this));
        }
    }

    public static void invalidateAll() {
        synchronized (EVENTS) {
            for (WeakReference<ArrayBackedEvent<?>> reference : EVENTS) {
                ArrayBackedEvent<?> event = reference.get();
                if (event != null) {
                    event.update();
                }
            }
        }
    }

    void update() {
        invoker = invokerFactory.apply(handlers);
    }

    @Override
    public void register(T listener) {
        if (listener == null) {
            throw new NullPointerException("Tried to register a null listener!");
        }
        synchronized (lock) {
            handlers = Arrays.copyOf(handlers, handlers.length + 1);
            handlers[handlers.length - 1] = listener;
            update();
        }
    }
}
