package net.legacyfabric.fabric.impl.client.keybinding;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.class_1600;
import net.minecraft.class_327;
import net.minecraft.class_347;

public final class KeyBindingRegistryImpl {

    private static final List<class_327> MODDED = new ArrayList<class_327>();

    private KeyBindingRegistryImpl() {
    }

    public static synchronized class_327 registerKeyBinding(class_327 binding) {
        for (class_327 existing : MODDED) {
            if (existing == binding) {
                throw new RuntimeException("Attempted to register same key binding twice " + binding.method_6621() + "!");
            }
            if (existing.method_6621().equals(binding.method_6621())) {
                throw new RuntimeException("Attempted to register two key bindings with equal ID: " + binding.method_6621() + "!");
            }
        }
        MODDED.add(binding);
        apply();
        return binding;
    }

    public static synchronized class_327[] process(class_327[] bindings) {
        List<class_327> result = new ArrayList<class_327>(Arrays.asList(bindings));
        for (class_327 binding : MODDED) {
            if (!result.contains(binding)) {
                result.add(binding);
            }
        }
        return result.toArray(new class_327[0]);
    }

    private static void apply() {
        class_1600 client = class_1600.method_2965();
        class_347 options = client == null ? null : client.field_3823;
        if (options == null || options.field_945 == null) {
            return;
        }
        class_327[] merged = process(options.field_945);
        if (merged.length == options.field_945.length) {
            return;
        }
        options.field_945 = merged;
        options.method_865();
        class_327.method_840();
    }

    public static synchronized void attach() {
        apply();
    }
}
