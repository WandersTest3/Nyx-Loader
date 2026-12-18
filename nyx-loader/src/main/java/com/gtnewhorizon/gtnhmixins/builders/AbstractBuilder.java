package com.gtnewhorizon.gtnhmixins.builders;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public abstract class AbstractBuilder {

    protected List<String> commonClasses;
    protected List<String> clientClasses;
    protected List<String> serverClasses;
    protected List<ITargetMod> requiredMods;
    protected List<ITargetMod> excludedMods;
    protected IBaseTransformer.Phase phase;
    protected Supplier<Boolean> applyIf = () -> Boolean.TRUE;

    public AbstractBuilder() {
    }

    private static List<String> append(List<String> list, String... names) {
        List<String> result = list == null ? new ArrayList<>() : list;
        result.addAll(Arrays.asList(names));
        return result;
    }

    protected AbstractBuilder addCommonClasses(String... names) {
        commonClasses = append(commonClasses, names);
        return this;
    }

    protected AbstractBuilder addClientClasses(String... names) {
        clientClasses = append(clientClasses, names);
        return this;
    }

    protected AbstractBuilder addServerClasses(String... names) {
        serverClasses = append(serverClasses, names);
        return this;
    }

    protected AbstractBuilder addSidedClasses(IBaseTransformer.Side side, String... names) {
        if (side == IBaseTransformer.Side.CLIENT) {
            return addClientClasses(names);
        }
        if (side == IBaseTransformer.Side.SERVER) {
            return addServerClasses(names);
        }
        return addCommonClasses(names);
    }

    protected AbstractBuilder setApplyIf(Supplier<Boolean> applyIf) {
        this.applyIf = applyIf == null ? () -> Boolean.TRUE : applyIf;
        return this;
    }

    protected AbstractBuilder addRequiredMod(ITargetMod mod) {
        if (requiredMods == null) {
            requiredMods = new ArrayList<>();
        }
        requiredMods.add(mod);
        return this;
    }

    protected AbstractBuilder addExcludedMod(ITargetMod mod) {
        if (excludedMods == null) {
            excludedMods = new ArrayList<>();
        }
        excludedMods.add(mod);
        return this;
    }

    protected void addClassesForCurrentSide(List<String> load, List<String> skipped) {
        if (commonClasses != null) {
            load.addAll(commonClasses);
        }
        if (clientClasses != null) {
            load.addAll(clientClasses);
        }
        if (serverClasses != null) {
            skipped.addAll(serverClasses);
        }
    }

    protected void addAllClassesTo(List<String> list) {
        if (commonClasses != null) {
            list.addAll(commonClasses);
        }
        if (clientClasses != null) {
            list.addAll(clientClasses);
        }
        if (serverClasses != null) {
            list.addAll(serverClasses);
        }
    }

    protected void addAllTargetsTo(Set<ITargetMod> targets) {
        if (requiredMods != null) {
            targets.addAll(requiredMods);
        }
        if (excludedMods != null) {
            targets.addAll(excludedMods);
        }
    }

    protected boolean shouldLoad(Set<ITargetMod> present) {
        return allRequiredModsPresent(present) && noExcludedModsPresent(present);
    }

    protected boolean allRequiredModsPresent(Set<ITargetMod> present) {
        if (requiredMods == null) {
            return true;
        }
        for (ITargetMod mod : requiredMods) {
            if (!present.contains(mod)) {
                return false;
            }
        }
        return true;
    }

    protected boolean noExcludedModsPresent(Set<ITargetMod> present) {
        if (excludedMods == null) {
            return true;
        }
        for (ITargetMod mod : excludedMods) {
            if (present.contains(mod)) {
                return false;
            }
        }
        return true;
    }

    protected static void loadClasses(List<AbstractBuilder> builders, Set<ITargetMod> present, List<String> load,
            List<String> skipped) {
        for (AbstractBuilder builder : builders) {
            if (builder.shouldLoad(present)) {
                builder.addClassesForCurrentSide(load, skipped);
            } else {
                builder.addAllClassesTo(skipped);
            }
        }
    }

    protected static Set<ITargetMod> getLoadedTargetedMods(List<AbstractBuilder> builders, IBaseTransformer.Phase phase,
            Set<String> loadedCoreMods, Set<String> loadedMods) {
        Set<ITargetMod> targets = new HashSet<>();
        for (AbstractBuilder builder : builders) {
            builder.addAllTargetsTo(targets);
        }
        for (Iterator<ITargetMod> iterator = targets.iterator(); iterator.hasNext();) {
            ITargetMod target = iterator.next();
            TargetModBuilder builder = target.getBuilder();
            TargetModBuilder.validateBuilder(builder, target, phase);
            if (!builder.isTargetPresent(loadedCoreMods, loadedMods)) {
                iterator.remove();
            }
        }
        dev.nyx.loader.forge.ForgeMixins.debug("Targets present" + (phase == null ? "" : " in " + phase) + ": " + targets);
        return targets;
    }
}
