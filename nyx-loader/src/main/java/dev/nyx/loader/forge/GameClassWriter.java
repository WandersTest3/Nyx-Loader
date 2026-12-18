package dev.nyx.loader.forge;

import net.minecraft.launchwrapper.Launch;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;

public class GameClassWriter extends ClassWriter {

    public GameClassWriter(int flags) {
        super(flags);
    }

    public GameClassWriter(ClassReader reader, int flags) {
        super(reader, flags);
    }

    @Override
    protected ClassLoader getClassLoader() {
        ClassLoader game = Launch.classLoader;
        return game != null ? game : super.getClassLoader();
    }
}
