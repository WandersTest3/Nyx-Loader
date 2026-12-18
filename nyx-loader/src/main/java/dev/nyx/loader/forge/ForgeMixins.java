package dev.nyx.loader.forge;

import dev.nyx.loader.NyxRuntime;
import dev.nyx.loader.launch.NyxLaunch;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import org.spongepowered.asm.mixin.FabricUtil;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;
import org.spongepowered.asm.mixin.transformer.Config;

public final class ForgeMixins {

    private static final String[] PROVIDED = {
        "io/github/legacymoddingmc/unimixins/",
        "com/gtnewhorizon/gtnhmixins/core/GTNHMixinsCore.class",
        "ru/timeconqueror/spongemixins/core/SpongeMixinsCore.class",
        "io/github/tox1cozz/mixinbooterlegacy/MixinBooterLegacyPlugin.class",
        "zone/rong/mixinbooter/MixinBooterPlugin.class"
    };
    private static final String[][] MANUAL_COREMODS = {
        {"optifine.OptiFineForgeTweaker", "optifine.OptiFineForgeTweaker"},
        {"codechicken.lib.asm.ModularASMTransformer", "codechicken.lib"},
        {"org.bukkit.World", "Bukkit"}
    };
    private static final String[] LATE_ANNOTATIONS = {
        "com.gtnewhorizon.gtnhmixins.LateMixin",
        "io.github.tox1cozz.mixinbooterlegacy.LateMixin"
    };
    private static final String CORE_MOD_MANAGER = "cpw.mods.fml.relauncher.CoreModManager";
    private static final boolean DEBUG = Boolean.getBoolean("nyx.debugForgeMixins");

    private static final Map<String, Boolean> PROVIDED_CACHE = new ConcurrentHashMap<>();
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();
    private static final Set<File> TWEAK_JARS = Collections.synchronizedSet(new LinkedHashSet<>());
    private static final Map<String, List<String>> OVERRIDES = new ConcurrentHashMap<>();
    private static final Map<String, String> OWNERS = new ConcurrentHashMap<>();
    private static final Set<String> TWEAKERS = Collections.synchronizedSet(new LinkedHashSet<>());
    private static volatile boolean lateDone;
    private static int configCount;

    private ForgeMixins() {
    }

    public static void debug(String message) {
        if (DEBUG) {
            NyxRuntime.log("[forge-mixin] " + message);
        }
    }

    private static void logOnce(String message) {
        if (LOGGED.add(message)) {
            NyxRuntime.log(message);
        }
    }

    public static void setTweakers(Collection<String> names) {
        TWEAKERS.addAll(names);
    }

    public static boolean isProvided(File file) {
        if (file == null || !file.isFile() || !file.getName().toLowerCase(Locale.ROOT).endsWith(".jar")) {
            return false;
        }
        String key = file.getAbsolutePath() + ":" + file.length() + ":" + file.lastModified();
        return PROVIDED_CACHE.computeIfAbsent(key, ignored -> scanProvided(file));
    }

    private static boolean scanProvided(File file) {
        try (ZipFile zip = new ZipFile(file)) {
            if (zip.getEntry("fabric.mod.json") != null) {
                return false;
            }
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                for (String marker : PROVIDED) {
                    if (name.startsWith(marker)) {
                        return true;
                    }
                }
            }
        } catch (IOException ignored) {
            return false;
        }
        return false;
    }

    public static File[] filterProvided(File[] files) {
        if (files == null || !NyxLaunch.isForge()) {
            return files;
        }
        List<File> kept = new ArrayList<>(files.length);
        for (File file : files) {
            if (isProvided(file)) {
                logOnce("Ignoring " + file.getName() + ": Mixin support for Forge mods is built into Nyx");
                continue;
            }
            kept.add(file);
        }
        return kept.size() == files.length ? files : kept.toArray(new File[0]);
    }

    private static Class<?> coreModManager() throws ClassNotFoundException {
        return Class.forName(CORE_MOD_MANAGER, false, ForgeMixins.class.getClassLoader());
    }

    @SuppressWarnings("unchecked")
    private static <T> T staticField(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return (T) field.get(null);
    }

    private static List<Object> coreModInstances() {
        List<Object> result = new ArrayList<>();
        try {
            List<?> plugins = staticField(coreModManager(), "loadPlugins");
            for (Object wrapper : new ArrayList<>(plugins)) {
                Field field = wrapper.getClass().getDeclaredField("coreModInstance");
                field.setAccessible(true);
                Object instance = field.get(wrapper);
                if (instance != null) {
                    result.add(instance);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            NyxRuntime.log("Could not read the Forge core plugins: " + error);
        }
        return result;
    }

    private static boolean isCoreModLoaded(String className) {
        for (Object instance : coreModInstances()) {
            if (instance.getClass().getName().equals(className)) {
                return true;
            }
        }
        return false;
    }

    private static Attributes attributes(File jar) {
        try (JarFile file = new JarFile(jar)) {
            Manifest manifest = file.getManifest();
            return manifest == null ? null : manifest.getMainAttributes();
        } catch (IOException error) {
            return null;
        }
    }

    private static boolean hasEntry(File jar, String name) {
        try (ZipFile zip = new ZipFile(jar)) {
            return zip.getEntry(name) != null;
        } catch (IOException error) {
            return false;
        }
    }

    public static void acceptTweak(File jar) {
        if (jar == null) {
            return;
        }
        if (isProvided(jar)) {
            logOnce("Ignoring " + jar.getName() + ": Mixin support for Forge mods is built into Nyx");
            return;
        }
        if (!TWEAK_JARS.add(jar.getAbsoluteFile())) {
            return;
        }
        try {
            LaunchClassLoader loader = Launch.classLoader;
            loader.addURL(jar.toURI().toURL());
            Attributes attributes = attributes(jar);
            String plugin = attributes == null ? null : attributes.getValue("FMLCorePlugin");
            if (plugin != null && !plugin.trim().isEmpty() && !isCoreModLoaded(plugin.trim())) {
                Method load = coreModManager().getDeclaredMethod("loadCoreMod", LaunchClassLoader.class, String.class,
                        File.class);
                load.setAccessible(true);
                Object wrapper = load.invoke(null, loader, plugin.trim(), jar);
                NyxRuntime.log((wrapper == null ? "Could not load core plugin " : "Loaded core plugin ") + plugin.trim()
                        + " from " + jar.getName());
            }
            String configs = attributes == null ? null : attributes.getValue("MixinConfigs");
            if (configs != null) {
                for (String config : configs.split(",")) {
                    addConfig(config, owner(jar));
                }
            }
            NyxRuntime.log("Mixin mod " + jar.getName() + " handled by Nyx (no Mixin tweaker needed)");
        } catch (Throwable error) {
            report("Could not prepare Mixin mod " + jar.getName(), error);
        }
    }

    private static boolean containsMod(File jar, Attributes attributes) {
        if (attributes != null && (attributes.getValue("FMLCorePluginContainsFMLMod") != null
                || "true".equalsIgnoreCase(attributes.getValue("ForceLoadAsMod")))) {
            return true;
        }
        return hasEntry(jar, "mcmod.info");
    }

    private static List<File> modJars() {
        List<File> jars = new ArrayList<>();
        File mods = NyxRuntime.getModsDirectory();
        for (File directory : new File[] {mods, new File(mods, "1.7.10")}) {
            File[] files = directory.listFiles();
            if (files == null) {
                continue;
            }
            Arrays.sort(files);
            for (File file : files) {
                if (file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".jar")) {
                    jars.add(file);
                }
            }
        }
        return jars;
    }

    private static String owner(File jar) {
        String name = jar.getName();
        return name.toLowerCase(Locale.ROOT).endsWith(".jar") ? name.substring(0, name.length() - 4) : name;
    }

    private static String owner(Object instance) {
        try {
            java.net.URL location = instance.getClass().getProtectionDomain().getCodeSource().getLocation();
            return owner(new File(location.toURI()));
        } catch (Exception error) {
            return instance.getClass().getName();
        }
    }

    private static boolean addConfig(String config, String owner) {
        String name = config == null ? "" : config.trim();
        if (name.isEmpty()) {
            return false;
        }
        String previous = OWNERS.putIfAbsent(name, owner);
        if (previous != null) {
            debug("Mixin config " + name + " of " + owner + " was already added by " + previous);
            return false;
        }
        int before = Mixins.getConfigs().size();
        Mixins.addConfiguration(name);
        for (Config raw : Mixins.getConfigs()) {
            if (!raw.getName().equals(name)) {
                continue;
            }
            IMixinConfig mixinConfig = raw.getConfig();
            try {
                mixinConfig.decorate(FabricUtil.KEY_MOD_ID, modId(owner));
                mixinConfig.decorate(FabricUtil.KEY_COMPATIBILITY, FabricUtil.COMPATIBILITY_LATEST);
            } catch (IllegalArgumentException ignored) {
                debug("Mixin config " + name + " was already decorated");
            }
        }
        boolean added = Mixins.getConfigs().size() > before;
        if (added) {
            configCount++;
            debug("Added Mixin config " + name + " of " + owner);
        } else {
            NyxRuntime.log("Mixin config " + name + " of " + owner + " could not be read");
        }
        return added;
    }

    private static String modId(String owner) {
        String id = owner.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_").replaceAll("^_+|_+$", "");
        if (id.length() > 40) {
            id = id.substring(0, 40);
        }
        return id.isEmpty() ? "forge_mod" : id;
    }

    private static final String[] PROVIDED_CONTAINERS = {
        "dev.nyx.forge.UniMixins", "dev.nyx.forge.UniMixinsMixin", "dev.nyx.forge.UniMixinsCompat",
        "dev.nyx.forge.Mixingasm", "dev.nyx.forge.SpongeMixins", "dev.nyx.forge.MixinBooterLegacy",
        "dev.nyx.forge.GTNHMixins", "dev.nyx.forge.MixinExtras"
    };

    private static void registerContainers() {
        try {
            Class<?> data = Class.forName("cpw.mods.fml.relauncher.FMLInjectionData", false,
                    ForgeMixins.class.getClassLoader());
            List<String> containers = staticField(data, "containers");
            for (String container : PROVIDED_CONTAINERS) {
                if (!containers.contains(container)) {
                    containers.add(container);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            NyxRuntime.log("Could not register the built-in Mixin mods: " + error);
        }
    }

    public static void registerEarly() {
        long start = System.currentTimeMillis();
        registerContainers();
        int before = configCount;
        List<String> loaded;
        List<String> reparsed;
        try {
            Class<?> manager = coreModManager();
            loaded = staticField(manager, "loadedCoremods");
            reparsed = staticField(manager, "reparsedCoremods");
        } catch (ReflectiveOperationException error) {
            NyxRuntime.log("Forge Mixin support disabled: " + error);
            return;
        }
        synchronized (TWEAK_JARS) {
            for (File jar : TWEAK_JARS) {
                if (containsMod(jar, attributes(jar))) {
                    loaded.remove(jar.getName());
                    if (!reparsed.contains(jar.getName())) {
                        reparsed.add(jar.getName());
                    }
                }
            }
        }
        for (File jar : modJars()) {
            if (isProvided(jar) || hasEntry(jar, "fabric.mod.json") || hasEntry(jar, "nyx.mod.properties")) {
                continue;
            }
            Attributes attributes = attributes(jar);
            String configs = attributes == null ? null : attributes.getValue("MixinConfigs");
            String connector = attributes == null ? null : attributes.getValue("MixinConnector");
            if (configs == null && connector == null) {
                continue;
            }
            String name = jar.getName();
            try {
                if (!loaded.contains(name) && !reparsed.contains(name) && !TWEAK_JARS.contains(jar.getAbsoluteFile())) {
                    Launch.classLoader.addURL(jar.toURI().toURL());
                    reparsed.add(name);
                }
            } catch (java.net.MalformedURLException error) {
                NyxRuntime.log("Could not add " + name + " to the class path: " + error);
                continue;
            }
            if (configs != null) {
                for (String config : configs.split(",")) {
                    addConfig(config, owner(jar));
                }
            }
            if (connector != null && !connector.trim().isEmpty()) {
                connect(connector.trim(), jar);
            }
        }
        Set<String> coreMods = loadedCoreMods();
        debug("Loaded core mods: " + coreMods);
        for (Object instance : coreModInstances()) {
            try {
                if (instance instanceof com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader) {
                    com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader early =
                            (com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader) instance;
                    String config = early.getMixinConfig();
                    List<String> mixins = early.getMixins(Collections.unmodifiableSet(coreMods));
                    OVERRIDES.put(config, new ArrayList<>(mixins == null ? Collections.<String>emptyList() : mixins));
                    addConfig(config, owner(instance));
                }
                if (instance instanceof io.github.tox1cozz.mixinbooterlegacy.IEarlyMixinLoader) {
                    io.github.tox1cozz.mixinbooterlegacy.IEarlyMixinLoader early =
                            (io.github.tox1cozz.mixinbooterlegacy.IEarlyMixinLoader) instance;
                    for (String config : early.getMixinConfigs()) {
                        if (early.shouldMixinConfigQueue(config) && addConfig(config, owner(instance))) {
                            early.onMixinConfigQueued(config);
                        }
                    }
                }
            } catch (Throwable error) {
                report("Early mixins of " + instance.getClass().getName() + " failed", error);
            }
        }
        if (configCount > before) {
            NyxRuntime.log("Forge mods: " + (configCount - before) + " Mixin config(s) added in "
                    + (System.currentTimeMillis() - start) + " ms");
        }
    }

    private static void report(String message, Throwable error) {
        Throwable root = error;
        while ((root instanceof java.lang.reflect.InvocationTargetException || root instanceof ExceptionInInitializerError)
                && root.getCause() != null) {
            root = root.getCause();
        }
        NyxRuntime.log(message + ": " + root);
        java.io.StringWriter text = new java.io.StringWriter();
        error.printStackTrace(new java.io.PrintWriter(text));
        debug(text.toString());
    }

    public static void decorateUnknown(Config raw) {
        IMixinConfig config = raw.getConfig();
        if (config.hasDecoration(FabricUtil.KEY_MOD_ID)) {
            return;
        }
        String owner = OWNERS.get(raw.getName());
        try {
            config.decorate(FabricUtil.KEY_MOD_ID, modId(owner != null ? owner : raw.getName().replace(".json", "")));
            if (!config.hasDecoration(FabricUtil.KEY_COMPATIBILITY)) {
                config.decorate(FabricUtil.KEY_COMPATIBILITY, FabricUtil.COMPATIBILITY_LATEST);
            }
        } catch (IllegalArgumentException ignored) {
            debug("Mixin config " + raw.getName() + " was already decorated");
        }
    }

    public static void selectPhase(MixinEnvironment.Phase phase, boolean onlyIfIdle) {
        try {
            Object transformer = NyxLaunch.mixinTransformer();
            if (transformer == null) {
                return;
            }
            Field field = transformer.getClass().getDeclaredField("processor");
            field.setAccessible(true);
            Object processor = field.get(transformer);
            Field environmentField = processor.getClass().getDeclaredField("currentEnvironment");
            environmentField.setAccessible(true);
            if (onlyIfIdle && environmentField.get(processor) != null) {
                return;
            }
            Method select = processor.getClass().getDeclaredMethod("select", MixinEnvironment.class);
            select.setAccessible(true);
            synchronized (processor) {
                select.invoke(processor, MixinEnvironment.getEnvironment(phase));
            }
        } catch (Throwable error) {
            report("Could not prepare the " + phase + " mixins", error);
        }
    }

    private static void connect(String className, File jar) {
        try {
            Object connector = Class.forName(className, true, Launch.classLoader).getDeclaredConstructor().newInstance();
            ((org.spongepowered.asm.mixin.connect.IMixinConnector) connector).connect();
            debug("Mixin connector " + className + " of " + jar.getName() + " connected");
        } catch (Throwable error) {
            NyxRuntime.log("Mixin connector " + className + " of " + jar.getName() + " failed: " + error);
        }
    }

    private static Set<String> loadedCoreMods() {
        Set<String> names = new HashSet<>();
        for (Object instance : coreModInstances()) {
            names.add(instance.getClass().getName());
        }
        names.addAll(TWEAKERS);
        for (String[] entry : MANUAL_COREMODS) {
            if (Launch.classLoader.findResource(entry[0].replace('.', '/') + ".class") != null) {
                names.add(entry[1]);
            }
        }
        return names;
    }

    public static void beforeState(Object state, Object[] data) {
        if (lateDone || !(state instanceof Enum) || !"CONSTRUCTING".equals(((Enum<?>) state).name())) {
            return;
        }
        lateDone = true;
        if (data == null || data.length < 2 || data[1] == null) {
            return;
        }
        long start = System.currentTimeMillis();
        int before = configCount;
        Object modClassLoader = data[0];
        Object table = data[1];
        Set<String> mods = loadedMods();
        debug("Loaded mods: " + mods);
        for (String annotation : LATE_ANNOTATIONS) {
            Set<?> found;
            try {
                found = (Set<?>) table.getClass().getMethod("getAll", String.class).invoke(table, annotation);
            } catch (ReflectiveOperationException error) {
                NyxRuntime.log("Could not read the mod annotations: " + error);
                return;
            }
            for (Object entry : found) {
                String className = null;
                try {
                    Object candidate = entry.getClass().getMethod("getCandidate").invoke(entry);
                    File container = (File) candidate.getClass().getMethod("getModContainer").invoke(candidate);
                    if (modClassLoader != null && container != null) {
                        modClassLoader.getClass().getMethod("addFile", File.class).invoke(modClassLoader, container);
                    }
                    className = ((String) entry.getClass().getMethod("getClassName").invoke(entry)).replace('/', '.');
                    Object instance = Class.forName(className, true, Launch.classLoader).getDeclaredConstructor()
                            .newInstance();
                    if (instance instanceof com.gtnewhorizon.gtnhmixins.ILateMixinLoader) {
                        com.gtnewhorizon.gtnhmixins.ILateMixinLoader late =
                                (com.gtnewhorizon.gtnhmixins.ILateMixinLoader) instance;
                        String config = late.getMixinConfig();
                        List<String> mixins = late.getMixins(Collections.unmodifiableSet(mods));
                        OVERRIDES.put(config, new ArrayList<>(mixins == null ? Collections.<String>emptyList() : mixins));
                        addConfig(config, container == null ? className : owner(container));
                    } else if (instance instanceof io.github.tox1cozz.mixinbooterlegacy.ILateMixinLoader) {
                        io.github.tox1cozz.mixinbooterlegacy.ILateMixinLoader late =
                                (io.github.tox1cozz.mixinbooterlegacy.ILateMixinLoader) instance;
                        for (String config : late.getMixinConfigs()) {
                            if (late.shouldMixinConfigQueue(config)
                                    && addConfig(config, container == null ? className : owner(container))) {
                                late.onMixinConfigQueued(config);
                            }
                        }
                    } else {
                        NyxRuntime.log("Class " + className + " has @LateMixin but is not a late mixin loader");
                    }
                } catch (Throwable error) {
                    report("Late mixins of " + className + " failed", error);
                }
            }
        }
        if (configCount > before) {
            try {
                selectNow();
                NyxRuntime.log("Forge mods: " + (configCount - before) + " late Mixin config(s) added in "
                        + (System.currentTimeMillis() - start) + " ms");
            } catch (Throwable error) {
                NyxRuntime.log("Could not apply late mixins: " + error);
            }
        }
    }

    private static Set<String> loadedMods() {
        Set<String> result = new HashSet<>();
        try {
            Class<?> loader = Class.forName("cpw.mods.fml.common.Loader", false, Launch.classLoader);
            Object instance = loader.getMethod("instance").invoke(null);
            Map<?, ?> mods = (Map<?, ?>) loader.getMethod("getIndexedModList").invoke(instance);
            for (Object key : mods.keySet()) {
                result.add(String.valueOf(key));
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            NyxRuntime.log("Could not list the Forge mods: " + error);
        }
        return result;
    }

    private static void selectNow() throws ReflectiveOperationException {
        Object transformer = NyxLaunch.mixinTransformer();
        if (transformer == null) {
            return;
        }
        Field field = transformer.getClass().getDeclaredField("processor");
        field.setAccessible(true);
        Object processor = field.get(transformer);
        Field environmentField = processor.getClass().getDeclaredField("currentEnvironment");
        environmentField.setAccessible(true);
        Object environment = environmentField.get(processor);
        if (environment == null) {
            return;
        }
        Method select = processor.getClass().getDeclaredMethod("select", MixinEnvironment.class);
        select.setAccessible(true);
        synchronized (processor) {
            select.invoke(processor, environment);
        }
    }

    public static String applyOverride(String name, String text) {
        List<String> mixins = OVERRIDES.get(name);
        if (mixins == null) {
            return text;
        }
        Object parsed;
        try {
            parsed = dev.nyx.loader.fabric.Json.parse(text);
        } catch (RuntimeException error) {
            NyxRuntime.log("Could not read Mixin config " + name + ": " + error.getMessage());
            return text;
        }
        if (!(parsed instanceof Map)) {
            return text;
        }
        Map<Object, Object> map = new LinkedHashMap<>((Map<?, ?>) parsed);
        map.put("mixins", new ArrayList<>(mixins));
        StringBuilder out = new StringBuilder();
        write(map, out);
        debug("Mixin config " + name + " uses " + mixins);
        return out.toString();
    }

    private static void write(Object value, StringBuilder out) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof Map) {
            out.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                writeString(String.valueOf(entry.getKey()), out);
                out.append(':');
                write(entry.getValue(), out);
            }
            out.append('}');
        } else if (value instanceof List) {
            out.append('[');
            boolean first = true;
            for (Object item : (List<?>) value) {
                if (!first) {
                    out.append(',');
                }
                first = false;
                write(item, out);
            }
            out.append(']');
        } else if (value instanceof Double) {
            double number = (Double) value;
            if (number == Math.rint(number) && !Double.isInfinite(number)) {
                out.append((long) number);
            } else {
                out.append(number);
            }
        } else if (value instanceof Number || value instanceof Boolean) {
            out.append(value);
        } else {
            writeString(String.valueOf(value), out);
        }
    }

    private static void writeString(String text, StringBuilder out) {
        out.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c < 0x20) {
                out.append(String.format("\\u%04x", (int) c));
            } else {
                out.append(c);
            }
        }
        out.append('"');
    }

    public static File findModJar(String prefix) {
        for (File jar : modJars()) {
            if (jar.getName().startsWith(prefix)) {
                return jar;
            }
        }
        return null;
    }

    public static boolean isOnClassPath(String prefix) {
        LaunchClassLoader loader = Launch.classLoader;
        if (loader == null) {
            return false;
        }
        for (java.net.URL url : loader.getSources()) {
            String path = url.getPath();
            String file = path.substring(path.lastIndexOf('/') + 1);
            if (file.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    public static void addJar(File jar) throws Exception {
        Launch.classLoader.addURL(jar.toURI().toURL());
    }
}
