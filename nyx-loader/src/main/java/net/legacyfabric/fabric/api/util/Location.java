package net.legacyfabric.fabric.api.util;

import net.minecraft.class_851;

public class Location<T> {

    private final T t;
    private final class_851 pos;

    public Location(T t, class_851 pos) {
        this.t = t;
        this.pos = pos;
    }

    public class_851 getPos() {
        return pos;
    }

    public T getT() {
        return t;
    }
}
