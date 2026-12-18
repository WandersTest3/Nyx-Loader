package dev.nyx.mc171;

import dev.nyx.loader.fabric.FabricModContainer;
import dev.nyx.loader.fabric.NyxFabricLoader;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.class_1653;
import net.minecraft.class_1655;
import net.minecraft.class_1669;
import net.minecraft.class_1671;

public final class NyxModResources implements class_1655 {

    private static NyxModResources instance;

    private final List<Path> indexed = new ArrayList<Path>();
    private final Map<String, ZipFile> entries = new HashMap<String, ZipFile>();
    private final Set<String> domains = new HashSet<String>();

    private NyxModResources() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static synchronized void install(Object client) throws Exception {
        if (instance != null) {
            return;
        }
        instance = new NyxModResources();
        java.lang.reflect.Field field = Mc.field(client.getClass(), "field_6275");
        List packs = (List) field.get(client);
        packs.add(instance);
    }

    private synchronized void refresh() {
        List<Path> jars = new ArrayList<Path>();
        for (net.fabricmc.loader.api.ModContainer mod : NyxFabricLoader.get().getAllMods()) {
            if (!(mod instanceof FabricModContainer)) {
                continue;
            }
            FabricModContainer container = (FabricModContainer) mod;
            Path jar = container.getJarPath();
            if (!container.isBuiltin() && jar != null && jar.getFileName().toString().endsWith(".jar") && !jars.contains(jar)) {
                jars.add(jar);
            }
        }
        if (jars.equals(indexed)) {
            return;
        }
        for (Path jar : jars) {
            if (indexed.contains(jar)) {
                continue;
            }
            try {
                ZipFile zip = new ZipFile(jar.toFile());
                Enumeration<? extends ZipEntry> all = zip.entries();
                while (all.hasMoreElements()) {
                    ZipEntry entry = all.nextElement();
                    String name = entry.getName();
                    if (entry.isDirectory() || !name.startsWith("assets/")) {
                        continue;
                    }
                    int slash = name.indexOf('/', 7);
                    if (slash <= 7) {
                        continue;
                    }
                    domains.add(name.substring(7, slash));
                    if (!entries.containsKey(name)) {
                        entries.put(name, zip);
                    }
                }
            } catch (IOException error) {
                dev.nyx.loader.NyxRuntime.log("Could not index assets of " + jar + ": " + error);
            }
        }
        indexed.clear();
        indexed.addAll(jars);
    }

    private static String path(class_1653 location) {
        return "assets/" + location.method_5891() + "/" + location.method_5890();
    }

    @Override
    public InputStream method_5897(class_1653 location) throws IOException {
        refresh();
        String name = path(location);
        ZipFile zip;
        synchronized (this) {
            zip = entries.get(name);
        }
        if (zip == null) {
            throw new FileNotFoundException(name);
        }
        try (InputStream input = zip.getInputStream(zip.getEntry(name))) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0) {
                output.write(buffer, 0, read);
            }
            return new ByteArrayInputStream(output.toByteArray());
        }
    }

    @Override
    public boolean method_5900(class_1653 location) {
        refresh();
        synchronized (this) {
            return entries.containsKey(path(location));
        }
    }

    @Override
    public Set method_5901() {
        refresh();
        synchronized (this) {
            return new HashSet<String>(domains);
        }
    }

    @Override
    public class_1669 method_5898(class_1671 serializer, String section) {
        return null;
    }

    @Override
    public BufferedImage method_5896() throws IOException {
        throw new FileNotFoundException("pack.png");
    }

    @Override
    public String method_5899() {
        return "Nyx Fabric Mods";
    }
}
