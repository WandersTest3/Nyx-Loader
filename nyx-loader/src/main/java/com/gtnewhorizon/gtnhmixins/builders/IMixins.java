package com.gtnewhorizon.gtnhmixins.builders;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public interface IMixins extends IBaseTransformer {

    MixinBuilder getBuilder();

    static <E extends Enum<E> & IMixins> List<String> getMixins(Class<E> type) {
        List<String> load = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        MixinBuilder.loadMixins(type, load, skipped);
        dev.nyx.loader.forge.ForgeMixins.debug(type.getName() + " mixins: " + load + ", skipped: " + skipped);
        return load;
    }

    static <E extends Enum<E> & IMixins> List<String> getEarlyMixins(Class<E> type, Set<String> loadedCoreMods) {
        List<String> load = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        MixinBuilder.loadEarlyMixins(type, loadedCoreMods, load, skipped);
        dev.nyx.loader.forge.ForgeMixins.debug(type.getName() + " early mixins: " + load + ", skipped: " + skipped);
        return load;
    }

    static <E extends Enum<E> & IMixins> List<String> getLateMixins(Class<E> type, Set<String> loadedMods) {
        List<String> load = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        MixinBuilder.loadLateMixins(type, loadedMods, load, skipped);
        dev.nyx.loader.forge.ForgeMixins.debug(type.getName() + " late mixins: " + load + ", skipped: " + skipped);
        return load;
    }
}
