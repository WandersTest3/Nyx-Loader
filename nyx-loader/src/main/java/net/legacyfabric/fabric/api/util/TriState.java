package net.legacyfabric.fabric.api.util;

import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public enum TriState {
    FALSE,
    DEFAULT,
    TRUE;

    public static TriState of(boolean value) {
        return value ? TRUE : FALSE;
    }

    public static TriState of(Boolean value) {
        return value == null ? DEFAULT : of(value.booleanValue());
    }

    public boolean get() {
        return this == TRUE;
    }

    public Boolean getBoxed() {
        return this == DEFAULT ? null : Boolean.valueOf(get());
    }

    public boolean orElse(boolean value) {
        return this == DEFAULT ? value : get();
    }

    public boolean orElseGet(BooleanSupplier supplier) {
        return this == DEFAULT ? supplier.getAsBoolean() : get();
    }

    public <T> Optional<T> map(BooleanFunction<? extends T> mapper) {
        if (this == DEFAULT) {
            return Optional.empty();
        }
        return Optional.ofNullable(mapper.apply(get()));
    }

    public <X extends Throwable> boolean orElseThrow(Supplier<X> exceptionSupplier) throws X {
        if (this == DEFAULT) {
            throw exceptionSupplier.get();
        }
        return get();
    }
}
