package com.gtnewhorizon.gtnhmixins.builders;

import java.util.Set;
import java.util.function.Predicate;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.service.MixinService;

public class TargetModBuilder implements ITargetMod {

    private String coreModClass;
    private String modId;
    private String targetClass;
    private Predicate<ClassNode> classNodeTest;
    private boolean foundTargetClass;

    public TargetModBuilder() {
    }

    public TargetModBuilder setCoreModClass(String coreModClass) {
        this.coreModClass = coreModClass;
        return this;
    }

    public TargetModBuilder setModId(String modId) {
        this.modId = modId;
        return this;
    }

    public TargetModBuilder setTargetClass(String targetClass) {
        this.targetClass = targetClass;
        return this;
    }

    public TargetModBuilder setClassNodeTest(Predicate<ClassNode> classNodeTest) {
        this.classNodeTest = classNodeTest;
        return this;
    }

    public TargetModBuilder testModID(String modId) {
        this.classNodeTest = Predicates.testModAnnotation(Predicates.equals(modId), null, null);
        return this;
    }

    public TargetModBuilder testModVersion(String modId, String version) {
        this.classNodeTest = Predicates.testModAnnotation(Predicates.equals(modId), null, Predicates.equals(version));
        return this;
    }

    public TargetModBuilder testModVersion(String modId, Predicate<String> version) {
        this.classNodeTest = Predicates.testModAnnotation(Predicates.equals(modId), null, version);
        return this;
    }

    public TargetModBuilder testModAnnotation(Predicate<String> modId, Predicate<String> name,
            Predicate<String> version) {
        this.classNodeTest = Predicates.testModAnnotation(modId, name, version);
        return this;
    }

    protected static void validateBuilder(TargetModBuilder builder, ITargetMod target, IBaseTransformer.Phase phase) {
        if (builder == null) {
            throw new NullPointerException("TargetModBuilder is null for ITargetMod " + target);
        }
        if (builder.modId == null && builder.coreModClass == null && builder.targetClass == null
                && builder.classNodeTest == null) {
            throw new IllegalArgumentException("No information at all provided by ITargetMod " + target);
        }
        if (phase == IBaseTransformer.Phase.EARLY) {
            if (builder.coreModClass == null && builder.targetClass == null && builder.classNodeTest == null) {
                throw new IllegalArgumentException("Not enough information provided by ITargetMod " + target
                        + " used by early mixins");
            }
        } else if (phase == IBaseTransformer.Phase.LATE) {
            if (builder.modId == null && builder.targetClass == null && builder.classNodeTest == null) {
                throw new IllegalArgumentException("Not enough information provided by ITargetMod " + target
                        + " used by late mixins");
            }
        } else if (builder.targetClass == null && builder.classNodeTest == null) {
            throw new IllegalArgumentException("Not enough information provided by ITargetMod " + target);
        }
        if (builder.classNodeTest != null && builder.targetClass == null) {
            throw new IllegalArgumentException("ITargetMod " + target + " uses a ClassNode test but doesn't specify the target class");
        }
    }

    protected boolean isTargetPresent(Set<String> loadedCoreMods, Set<String> loadedMods) {
        if (!loadedCoreMods.isEmpty() && coreModClass != null && loadedCoreMods.contains(coreModClass)) {
            return true;
        }
        if (!loadedMods.isEmpty() && modId != null && loadedMods.contains(modId)) {
            return true;
        }
        if (targetClass == null) {
            return false;
        }
        if (foundTargetClass) {
            return true;
        }
        try {
            ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(targetClass, false);
            if (classNodeTest == null || classNodeTest.test(node)) {
                foundTargetClass = true;
            }
        } catch (ClassNotFoundException | java.io.IOException | RuntimeException error) {
            return false;
        }
        return foundTargetClass;
    }

    @Override
    public TargetModBuilder getBuilder() {
        return this;
    }
}
