package dev.nyx.loader;

import dev.nyx.loader.fabric.FabricModContainer;
import dev.nyx.loader.fabric.FabricModMetadata;
import dev.nyx.loader.fabric.NyxFabricLoader;
import dev.nyx.loader.hot.HotAccess;
import dev.nyx.loader.hot.HotMixin;
import dev.nyx.loader.mixin.NyxMixinBootstrap;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.fabricmc.loader.api.metadata.ModEnvironment;

public final class HotLoader {

    private static final Set<String> RUNTIME_ENTRYPOINTS = new HashSet<String>(Arrays.asList("client", "modmenu",
            "client-init", "server", "server-init"));
    private static final Set<String> CONTENT_ENTRYPOINTS = new HashSet<String>(Arrays.asList("main", "init"));
    private static final Set<String> PROVIDED = new HashSet<String>(Arrays.asList("minecraft", "java", "fabricloader",
            "fabric-loader", "nyx"));

    private HotLoader() {
    }

    public static final class Result {
        public final boolean loaded;
        public final String reason;
        public final ModContainer mod;

        Result(boolean loaded, String reason, ModContainer mod) {
            this.loaded = loaded;
            this.reason = reason;
            this.mod = mod;
        }
    }

    public static final class Blocked extends IOException {
        public Blocked(String reason) {
            super(reason);
        }
    }

    public static final class Inspection {
        public final boolean nyx;
        public final boolean fabric;
        public final boolean content;
        public final String id;
        public final String blocker;
        public final Set<String> requires;

        Inspection(boolean nyx, boolean fabric, boolean content, String id, String blocker, Set<String> requires) {
            this.nyx = nyx;
            this.fabric = fabric;
            this.content = content;
            this.id = id;
            this.blocker = blocker;
            this.requires = requires;
        }
    }

    public static Inspection inspect(File file, java.util.Collection<String> alsoPresent) throws IOException {
        try (ZipFile zip = new ZipFile(file)) {
            if (zip.getEntry("nyx.mod.properties") != null) {
                return new Inspection(true, false, false, null, NyxRuntime.runtimeBlocker(file), new HashSet<String>());
            }
            ZipEntry entry = zip.getEntry("fabric.mod.json");
            if (entry == null || dev.nyx.loader.launch.NyxLaunch.isForge() && zip.getEntry("mcmod.info") != null) {
                return new Inspection(false, false, false, null, null, new HashSet<String>());
            }
            if (!NyxFabricLoader.isReady()) {
                return new Inspection(false, true, false, null, "fabric", new HashSet<String>());
            }
            FabricModMetadata metadata;
            try (InputStream input = zip.getInputStream(entry)) {
                metadata = FabricModMetadata.parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
            }
            Set<String> requires = new HashSet<String>();
            for (ModDependency dependency : metadata.getDependencies()) {
                if (dependency.getKind() == ModDependency.Kind.DEPENDS) {
                    requires.add(dependency.getModId());
                }
            }
            boolean content = fabricBlocker(metadata, false, alsoPresent) != null;
            return new Inspection(false, true, content, metadata.getId(), fabricBlocker(metadata, true, alsoPresent),
                    requires);
        }
    }

    public static Result load(File file) {
        return load(file, false);
    }

    public static Result load(File file, boolean content) {
        try (ZipFile zip = new ZipFile(file)) {
            if (zip.getEntry("nyx.mod.properties") != null) {
                String blocker = NyxRuntime.runtimeBlocker(file);
                if (blocker != null) {
                    return new Result(false, blocker, null);
                }
                ModContainer mod = NyxRuntime.loadAtRuntime(file);
                return new Result(true, null, mod);
            }
            ZipEntry fabric = zip.getEntry("fabric.mod.json");
            if (fabric != null) {
                return loadFabric(file, zip, fabric, content);
            }
            if (zip.getEntry("mcmod.info") != null) {
                return new Result(false, "forge", null);
            }
            return new Result(false, "unknown", null);
        } catch (Blocked blocked) {
            return new Result(false, blocked.getMessage(), null);
        } catch (Throwable error) {
            NyxRuntime.log("Could not load " + file.getName() + " at runtime: " + error);
            error.printStackTrace();
            return new Result(false, error.getClass().getSimpleName() + ": " + error.getMessage(), null);
        }
    }

    private static Result loadFabric(File file, ZipFile zip, ZipEntry entry, boolean content) throws IOException {
        if (!NyxFabricLoader.isReady()) {
            return new Result(false, "fabric", null);
        }
        FabricModMetadata metadata;
        try (InputStream input = zip.getInputStream(entry)) {
            metadata = FabricModMetadata.parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
        String blocker = fabricBlocker(metadata, content, java.util.Collections.<String>emptySet());
        if (blocker != null) {
            return new Result(false, blocker, null);
        }
        NyxRuntime.getClassLoader().addURL(file.toURI().toURL());
        FabricModContainer container = new FabricModContainer(metadata, file.toPath(), false, null);
        if (metadata.getAccessWidener() != null) {
            String widened = HotAccess.apply(file, metadata.getAccessWidener(), metadata.getId());
            if (widened != null) {
                return new Result(false, "mixin: " + widened, null);
            }
        }
        List<String> configs = metadata.getMixinConfigs(EnvType.CLIENT);
        if (!configs.isEmpty()) {
            List<HotMixin.Spec> specs = new java.util.ArrayList<HotMixin.Spec>();
            int compatibility = NyxMixinBootstrap.compatibility(container);
            for (String config : configs) {
                specs.add(new HotMixin.Spec(config, metadata.getId(), compatibility));
            }
            String refused = HotMixin.apply(specs);
            if (refused != null) {
                return new Result(false, "mixin: " + refused, null);
            }
        }
        NyxFabricLoader loader = NyxFabricLoader.get();
        loader.addRuntimeMod(container);
        ModContainer listed = NyxRuntime.toEntry(container);
        NyxRuntime.addFabricEntry(listed);
        String id = metadata.getId();
        if (content) {
            loader.invokeModEntrypoints("main", id, ModInitializer.class, ModInitializer::onInitialize);
        }
        loader.invokeModEntrypoints("client", id, ClientModInitializer.class, ClientModInitializer::onInitializeClient);
        if (content) {
            loader.invokeModEntrypoints("init", id, net.ornithemc.osl.entrypoints.api.ModInitializer.class,
                    net.ornithemc.osl.entrypoints.api.ModInitializer::init);
        }
        loader.invokeModEntrypoints("client-init", id,
                net.ornithemc.osl.entrypoints.api.client.ClientModInitializer.class,
                net.ornithemc.osl.entrypoints.api.client.ClientModInitializer::initClient);
        NyxRuntime.log("Loaded " + metadata.getName() + " " + metadata.getVersion().getFriendlyString()
                + " without restarting");
        return new Result(true, null, listed);
    }

    private static String fabricBlocker(FabricModMetadata metadata, boolean content,
            java.util.Collection<String> alsoPresent) {
        if (NyxRuntime.isModLoaded(metadata.getId())) {
            return "already loaded";
        }
        if (metadata.getEnvironment() == ModEnvironment.SERVER) {
            return "server only";
        }
        if (!metadata.getJars().isEmpty()) {
            return "nested jars";
        }
        if (!metadata.getLanguageAdapterDefinitions().isEmpty()) {
            return "language adapter";
        }
        for (Map.Entry<String, List<FabricModMetadata.EntrypointDef>> key : metadata.getEntrypointDefs().entrySet()) {
            boolean allowed = RUNTIME_ENTRYPOINTS.contains(key.getKey())
                    || content && CONTENT_ENTRYPOINTS.contains(key.getKey());
            if (!allowed && !key.getValue().isEmpty()) {
                return "entrypoint " + key.getKey();
            }
            for (FabricModMetadata.EntrypointDef def : key.getValue()) {
                if (!"default".equals(def.adapter)) {
                    return "language adapter";
                }
            }
        }
        for (ModDependency dependency : metadata.getDependencies()) {
            if (dependency.getKind() != ModDependency.Kind.DEPENDS) {
                continue;
            }
            String id = dependency.getModId();
            if (!PROVIDED.contains(id) && !NyxRuntime.isModLoaded(id) && !alsoPresent.contains(id)) {
                return "missing " + id;
            }
        }
        return null;
    }
}
