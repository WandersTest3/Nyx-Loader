package com.gtnewhorizon.gtnhmixins.builders;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class TransformerBuilder extends AbstractBuilder {

    public TransformerBuilder() {
    }

    public TransformerBuilder(String description) {
    }

    public TransformerBuilder addCommonTransformers(String... transformers) {
        addCommonClasses(transformers);
        return this;
    }

    public TransformerBuilder addClientTransformers(String... transformers) {
        addClientClasses(transformers);
        return this;
    }

    public TransformerBuilder addServerTransformers(String... transformers) {
        addServerClasses(transformers);
        return this;
    }

    public TransformerBuilder addSidedTransformers(IBaseTransformer.Side side, String... transformers) {
        addSidedClasses(side, transformers);
        return this;
    }

    @Override
    public TransformerBuilder setApplyIf(Supplier<Boolean> applyIf) {
        super.setApplyIf(applyIf);
        return this;
    }

    @Override
    public TransformerBuilder addRequiredMod(ITargetMod mod) {
        super.addRequiredMod(mod);
        return this;
    }

    @Override
    public TransformerBuilder addExcludedMod(ITargetMod mod) {
        super.addExcludedMod(mod);
        return this;
    }

    protected static <E extends Enum<E> & ITransformers> void loadTransformers(Class<E> type, List<String> load,
            List<String> skipped) {
        List<AbstractBuilder> builders = getEnabledBuildersForPhase(type, skipped);
        Set<ITargetMod> present = getLoadedTargetedMods(builders, null, Collections.emptySet(), Collections.emptySet());
        loadClasses(builders, present, load, skipped);
    }

    private static <E extends Enum<E> & ITransformers> List<AbstractBuilder> getEnabledBuildersForPhase(Class<E> type,
            List<String> skipped) {
        E[] constants = type.getEnumConstants();
        List<AbstractBuilder> result = new ArrayList<>(constants.length);
        for (E constant : constants) {
            TransformerBuilder builder = constant.getBuilder();
            validateBuilder(builder, constant);
            Boolean apply = builder.applyIf.get();
            if (apply != null && apply) {
                result.add(builder);
            } else {
                builder.addAllClassesTo(skipped);
            }
        }
        return result;
    }

    private static void validateBuilder(TransformerBuilder builder, Enum<?> constant) {
        if (builder == null) {
            throw new NullPointerException("Builder is null for ITransformers : " + constant.name());
        }
        int count = (builder.commonClasses == null ? 0 : builder.commonClasses.size())
                + (builder.clientClasses == null ? 0 : builder.clientClasses.size())
                + (builder.serverClasses == null ? 0 : builder.serverClasses.size());
        if (count == 0) {
            throw new IllegalArgumentException("No transformer class registered for ITransformers : " + constant.name());
        }
    }
}
