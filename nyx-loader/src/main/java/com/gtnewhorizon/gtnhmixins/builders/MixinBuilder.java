package com.gtnewhorizon.gtnhmixins.builders;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class MixinBuilder extends AbstractBuilder {

    public MixinBuilder() {
    }

    public MixinBuilder(String description) {
    }

    public MixinBuilder addCommonMixins(String... mixins) {
        addCommonClasses(mixins);
        return this;
    }

    public MixinBuilder addClientMixins(String... mixins) {
        addClientClasses(mixins);
        return this;
    }

    public MixinBuilder addServerMixins(String... mixins) {
        addServerClasses(mixins);
        return this;
    }

    public MixinBuilder addSidedMixins(IBaseTransformer.Side side, String... mixins) {
        addSidedClasses(side, mixins);
        return this;
    }

    @Override
    public MixinBuilder setApplyIf(Supplier<Boolean> applyIf) {
        super.setApplyIf(applyIf);
        return this;
    }

    @Override
    public MixinBuilder addRequiredMod(ITargetMod mod) {
        super.addRequiredMod(mod);
        return this;
    }

    @Override
    public MixinBuilder addExcludedMod(ITargetMod mod) {
        super.addExcludedMod(mod);
        return this;
    }

    public MixinBuilder setPhase(IBaseTransformer.Phase phase) {
        this.phase = phase;
        return this;
    }

    protected static <E extends Enum<E> & IMixins> void loadMixins(Class<E> type, List<String> load,
            List<String> skipped) {
        List<AbstractBuilder> builders = getEnabledBuildersForPhase(type, null, skipped);
        Set<ITargetMod> present = getLoadedTargetedMods(builders, null, Collections.emptySet(), Collections.emptySet());
        loadClasses(builders, present, load, skipped);
    }

    protected static <E extends Enum<E> & IMixins> void loadEarlyMixins(Class<E> type, Set<String> loadedCoreMods,
            List<String> load, List<String> skipped) {
        List<AbstractBuilder> builders = getEnabledBuildersForPhase(type, IBaseTransformer.Phase.EARLY, skipped);
        Set<ITargetMod> present = getLoadedTargetedMods(builders, IBaseTransformer.Phase.EARLY, loadedCoreMods,
                Collections.emptySet());
        loadClasses(builders, present, load, skipped);
    }

    protected static <E extends Enum<E> & IMixins> void loadLateMixins(Class<E> type, Set<String> loadedMods,
            List<String> load, List<String> skipped) {
        List<AbstractBuilder> builders = getEnabledBuildersForPhase(type, IBaseTransformer.Phase.LATE, skipped);
        Set<ITargetMod> present = getLoadedTargetedMods(builders, IBaseTransformer.Phase.LATE, Collections.emptySet(),
                loadedMods);
        loadClasses(builders, present, load, skipped);
    }

    private static <E extends Enum<E> & IMixins> List<AbstractBuilder> getEnabledBuildersForPhase(Class<E> type,
            IBaseTransformer.Phase phase, List<String> skipped) {
        E[] constants = type.getEnumConstants();
        List<AbstractBuilder> result = new ArrayList<>(constants.length);
        for (E constant : constants) {
            MixinBuilder builder = constant.getBuilder();
            validateBuilder(builder, constant, phase != null);
            if (phase != null && builder.phase != phase) {
                continue;
            }
            Boolean apply = builder.applyIf.get();
            if (apply != null && apply) {
                result.add(builder);
            } else {
                builder.addAllClassesTo(skipped);
            }
        }
        return result;
    }

    private static void validateBuilder(MixinBuilder builder, Enum<?> constant, boolean needsPhase) {
        if (builder == null) {
            throw new NullPointerException("Builder is null for IMixins : " + constant.name());
        }
        int count = (builder.commonClasses == null ? 0 : builder.commonClasses.size())
                + (builder.clientClasses == null ? 0 : builder.clientClasses.size())
                + (builder.serverClasses == null ? 0 : builder.serverClasses.size());
        if (count == 0) {
            throw new IllegalArgumentException("No mixin class registered for IMixins : " + constant.name());
        }
        if (needsPhase && builder.phase == null) {
            throw new IllegalArgumentException("No Phase specified for IMixins : " + constant.name());
        }
    }
}
