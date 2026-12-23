package dev.nyx.forge;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public final class ForgeMain {

    private ForgeMain() {
    }

    public static void main(String[] args) throws Throwable {
        String target = System.getProperty("nyx.forge.main");
        if (target == null) {
            throw new IllegalStateException("Missing -Dnyx.forge.main");
        }
        String game = System.getProperty("nyx.forge.game", "unknown");
        String forge = System.getProperty("nyx.forge.version", "unknown");
        System.out.println("[Nyx] Nyx Loader " + version() + " for Minecraft " + game + " on Java "
                + System.getProperty("java.version") + " (Forge " + forge + ")");
        File gameDir = new File(option(args, "--gameDir", "."));
        ClassLoader loader = ForgeSetup.run(game, forge);
        prepare(gameDir, game);
        Thread.currentThread().setContextClassLoader(loader);
        Method main = Class.forName(target, true, loader)
                .getMethod("main", String[].class);
        try {
            main.invoke(null, (Object) args);
        } catch (InvocationTargetException error) {
            throw error.getCause();
        }
    }

    private static void prepare(File gameDir, String game) {
        File output = new File(new File(gameDir, "mods"), "nyx-fabric.jar");
        String intermediary = System.getProperty("nyx.forge.intermediary");
        String mojang = System.getProperty("nyx.forge.mojang");
        if (intermediary == null || mojang == null) {
            if (output.isFile() && !output.delete()) {
                System.out.println("[Nyx] Could not remove " + output);
            }
            return;
        }
        System.setProperty("nyx.minecraft", game);
        System.setProperty("nyx.forge.gameDir", gameDir.getAbsolutePath());
        System.setProperty("nyx.forge.fabricJar", output.getAbsolutePath());
        try {
            File cache = new File(new File(gameDir, ".nyx"), "forge");
            File loader = extract(new File(cache, "nyx-loader-" + version() + ".jar"), "/nyx/runtime/loader.jar");
            File bridge = extract(new File(cache, "nyx-bridge-" + version() + ".jar"), "/nyx/runtime/bridge.jar");
            URL[] urls = {bridge.toURI().toURL(), loader.toURI().toURL()};
            try (URLClassLoader tools = new URLClassLoader(urls, ClassLoader.getSystemClassLoader())) {
                Class.forName("dev.nyx.forge.fabric.FabricForge", true, tools)
                        .getMethod("prepare", File.class, String.class, String[].class, String[].class, File.class,
                                File.class, String.class, String.class)
                        .invoke(null, gameDir, game, intermediary.split(";"), mojang.split(";"), loader, bridge,
                                System.getProperty("nyx.forge.packFormat", "34"), version());
            }
        } catch (InvocationTargetException error) {
            fail(output, error.getCause());
        } catch (Exception error) {
            fail(output, error);
        }
    }

    private static void fail(File output, Throwable error) {
        System.out.println("[Nyx] Fabric mods were not loaded: " + error);
        error.printStackTrace();
        if (output.isFile() && !output.delete()) {
            System.out.println("[Nyx] Could not remove " + output);
        }
    }

    private static File extract(File target, String resource) throws IOException {
        Files.createDirectories(target.getParentFile().toPath());
        try (InputStream input = ForgeMain.class.getResourceAsStream(resource)) {
            if (input == null) {
                throw new IOException(resource + " is missing from the Nyx jar");
            }
            Files.copy(input, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        return target;
    }

    private static String version() {
        String version = ForgeMain.class.getPackage().getImplementationVersion();
        return version == null ? "0.0.20" : version;
    }

    static String option(String[] args, String name, String fallback) {
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals(name) && i + 1 < args.length) {
                return args[i + 1];
            }
            if (args[i].startsWith(name + "=")) {
                return args[i].substring(name.length() + 1);
            }
        }
        return fallback;
    }
}
