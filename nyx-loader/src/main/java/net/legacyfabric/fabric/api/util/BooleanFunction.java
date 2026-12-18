package net.legacyfabric.fabric.api.util;

@FunctionalInterface
public interface BooleanFunction<R> {

    R apply(boolean value);
}
