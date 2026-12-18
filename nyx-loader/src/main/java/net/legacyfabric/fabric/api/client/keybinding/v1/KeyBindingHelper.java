package net.legacyfabric.fabric.api.client.keybinding.v1;

import net.legacyfabric.fabric.impl.client.keybinding.KeyBindingRegistryImpl;
import net.minecraft.class_327;

public final class KeyBindingHelper {

    private KeyBindingHelper() {
    }

    public static class_327 registerKeyBinding(class_327 keyBinding) {
        return KeyBindingRegistryImpl.registerKeyBinding(keyBinding);
    }
}
