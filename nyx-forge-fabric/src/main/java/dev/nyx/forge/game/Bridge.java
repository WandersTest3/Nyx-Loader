package dev.nyx.forge.game;

import dev.nyx.loader.NyxRuntime;
import dev.nyx.loader.fabric.FabricModContainer;
import dev.nyx.loader.fabric.FabricModMetadata;
import dev.nyx.loader.fabric.NyxFabricLoader;
import dev.nyx.loader.launch.GameLoader;
import dev.nyx.loader.launch.NyxLaunch;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

public final class Bridge {

    private static boolean initialized;
    private static boolean started;

    private Bridge() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        try {
            NyxRuntime.setGameDirectory(new File(System.getProperty("nyx.forge.gameDir", ".")));
            NyxLaunch.attachForge(loader(Bridge.class.getClassLoader()));
            Path jar = Paths.get(System.getProperty("nyx.forge.fabricJar"));
            List<FabricModContainer> mods = new ArrayList<>();
            for (String json : text("/nyx/forge/mods.bin").split("\u0000")) {
                FabricModMetadata metadata = FabricModMetadata.parse(json);
                boolean builtin = metadata.getEntrypointDefs().isEmpty();
                mods.add(new FabricModContainer(metadata, jar, builtin, null));
            }
            NyxFabricLoader.create(mods, new ForgeMappingResolver(text("/nyx/forge/names.txt")), new String[0]);
        } catch (IOException error) {
            throw new IllegalStateException("Could not prepare Fabric mods", error);
        }
    }

    public static synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        init();
        NyxFabricLoader loader = NyxFabricLoader.get();
        try {
            loader.setGameInstance(Class.forName("net.minecraft.client.Minecraft", true, Bridge.class.getClassLoader())
                    .getMethod("getInstance").invoke(null));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not read the Minecraft instance", error);
        }
        loader.setupEntrypoints();
        loader.invokeEntrypoints("preLaunch", PreLaunchEntrypoint.class, PreLaunchEntrypoint::onPreLaunch);
        loader.invokeEntrypoints("main", ModInitializer.class, ModInitializer::onInitialize);
        loader.invokeEntrypoints("client", ClientModInitializer.class, ClientModInitializer::onInitializeClient);
        NyxRuntime.log("Fabric entrypoints done");
    }

    private static String text(String resource) throws IOException {
        try (InputStream input = Bridge.class.getResourceAsStream(resource)) {
            if (input == null) {
                throw new IOException(resource + " is missing");
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int count; (count = input.read(buffer)) >= 0;) {
                output.write(buffer, 0, count);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static GameLoader loader(ClassLoader classes) {
        return new GameLoader() {
            @Override
            public ClassLoader asClassLoader() {
                return classes;
            }

            @Override
            public void addURL(URL url) {
                throw new UnsupportedOperationException("Forge owns the class path");
            }

            @Override
            public boolean isClassLoadedHere(String name) {
                return false;
            }

            @Override
            public byte[] getClassBytesForMixin(String name, boolean runTransformers) throws IOException {
                throw new IOException("Forge owns the class transformers");
            }
        };
    }
}
