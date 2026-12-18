package ru.timeconqueror.spongemixins;

import dev.nyx.loader.forge.ForgeMixins;
import java.io.File;

public final class MinecraftURLClassPath {

    private MinecraftURLClassPath() {
    }

    public static File getJarInModPath(String jarName) {
        return ForgeMixins.findModJar(jarName);
    }

    public static boolean findJarInClassPath(String jarName) {
        return ForgeMixins.isOnClassPath(jarName);
    }

    public static void addJar(File jar) throws Exception {
        ForgeMixins.addJar(jar);
    }
}
