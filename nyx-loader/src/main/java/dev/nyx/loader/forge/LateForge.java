package dev.nyx.loader.forge;

import dev.nyx.loader.NyxRuntime;
import dev.nyx.loader.launch.NyxLaunch;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public final class LateForge {

    private static final String FML = "cpw.mods.fml.common.";
    private static final Set<String> PROVIDED = new HashSet<String>(Arrays.asList("forge", "fml", "mcp", "minecraft",
            "nyx"));
    private static final String[] CONTENT_TYPES = {
        "net/minecraft/block/Block", "net/minecraft/item/Item", "net/minecraft/world/biome/BiomeGenBase",
        "net/minecraft/enchantment/Enchantment", "net/minecraft/potion/Potion", "net/minecraft/world/WorldProvider",
        "net/minecraft/tileentity/TileEntity", "net/minecraftforge/fluids/Fluid", "net/minecraft/world/WorldType"
    };
    private static final Set<String> CONTENT_OWNERS = new HashSet<String>(Arrays.asList(
            "cpw/mods/fml/common/registry/GameRegistry", "cpw/mods/fml/common/registry/EntityRegistry",
            "net/minecraftforge/fluids/FluidRegistry", "net/minecraftforge/common/DimensionManager",
            "net/minecraftforge/common/BiomeManager", "net/minecraftforge/oredict/OreDictionary",
            "cpw/mods/fml/common/registry/VillagerRegistry"));

    private static final ThreadLocal<Boolean> PRELOADING = new ThreadLocal<Boolean>();

    private LateForge() {
    }

    public enum Kind {
        LIGHT, CONTENT, RESTART
    }

    public static final class Plan {
        public final File file;
        public Kind kind = Kind.LIGHT;
        public String reason;
        public boolean assets;
        public final List<String> ids = new ArrayList<String>();
        public final Set<String> requires = new HashSet<String>();
        final List<String> classes = new ArrayList<String>();
        final List<Object> containers = new ArrayList<Object>();
        Object table;
        int preloaded;

        Plan(File file) {
            this.file = file;
        }

        public int total() {
            return classes.size();
        }

        public int done() {
            return preloaded;
        }

        void restart(String why) {
            if (kind != Kind.RESTART) {
                kind = Kind.RESTART;
                reason = why;
            }
        }
    }

    public static Plan analyze(File file) throws IOException {
        Plan plan = new Plan(file);
        try (JarFile jar = new JarFile(file)) {
            Manifest manifest = jar.getManifest();
            Attributes attributes = manifest == null ? null : manifest.getMainAttributes();
            if (attributes != null) {
                if (attributes.getValue("FMLCorePlugin") != null || attributes.getValue("TweakClass") != null) {
                    plan.restart(attributes.getValue("MixinConfigs") != null ? "mixins" : "coremod");
                } else if (attributes.getValue("MixinConfigs") != null) {
                    plan.restart("mixins");
                } else if (attributes.getValue("FMLAT") != null) {
                    plan.restart("access transformer");
                } else if (attributes.getValue("ContainedDeps") != null) {
                    plan.restart("nested jars");
                }
            }
            for (Enumeration<JarEntry> entries = jar.entries(); entries.hasMoreElements();) {
                JarEntry entry = entries.nextElement();
                String name = entry.getName();
                if (name.startsWith("assets/")) {
                    plan.assets = true;
                }
                if (!name.endsWith(".class") || name.startsWith("META-INF/")) {
                    continue;
                }
                plan.classes.add(name.substring(0, name.length() - 6).replace('/', '.'));
                try (InputStream input = jar.getInputStream(entry)) {
                    scan(input.readAllBytes(), plan);
                } catch (RuntimeException unreadable) {
                    NyxRuntime.log("Could not inspect " + name + " in " + file.getName() + ": " + unreadable);
                }
            }
        }
        if (plan.ids.isEmpty()) {
            plan.restart("forge");
        }
        for (String id : plan.ids) {
            if (isLoaded(id)) {
                plan.kind = Kind.RESTART;
                plan.reason = "already loaded";
            }
        }
        return plan;
    }

    public static boolean isProvided(String id) {
        return PROVIDED.contains(id.toLowerCase(Locale.ROOT)) || isLoaded(id);
    }

    private static void scan(byte[] bytes, final Plan plan) {
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            public void visit(int version, int access, String name, String signature, String superName,
                    String[] interfaces) {
                if (superName != null && isContentType(superName)) {
                    content(plan);
                }
            }

            public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                if (!"Lcpw/mods/fml/common/Mod;".equals(descriptor)) {
                    return null;
                }
                return new AnnotationVisitor(Opcodes.ASM9) {
                    public void visit(String key, Object value) {
                        if ("modid".equals(key)) {
                            plan.ids.add(String.valueOf(value));
                        } else if ("dependencies".equals(key)) {
                            requirements(String.valueOf(value), plan.requires);
                        }
                    }
                };
            }

            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature,
                    String[] exceptions) {
                if (plan.kind != Kind.LIGHT) {
                    return null;
                }
                return new MethodVisitor(Opcodes.ASM9) {
                    public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean itf) {
                        if (CONTENT_OWNERS.contains(owner) && registers(method)) {
                            content(plan);
                        }
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }

    private static boolean registers(String method) {
        return method.startsWith("register") || method.startsWith("add") || method.startsWith("init")
                || method.startsWith("replace");
    }

    private static boolean isContentType(String name) {
        for (String type : CONTENT_TYPES) {
            if (name.startsWith(type)) {
                return true;
            }
        }
        return false;
    }

    private static void content(Plan plan) {
        if (plan.kind == Kind.LIGHT) {
            plan.kind = Kind.CONTENT;
        }
    }

    private static void requirements(String text, Set<String> into) {
        for (String part : text.split(";")) {
            int colon = part.indexOf(':');
            if (colon < 0 || !part.trim().startsWith("required")) {
                continue;
            }
            String id = part.substring(colon + 1).trim();
            int at = id.indexOf('@');
            if (at >= 0) {
                id = id.substring(0, at);
            }
            if (!id.isEmpty() && !"*".equals(id)) {
                into.add(id);
            }
        }
    }

    public static boolean isPreloading() {
        return PRELOADING.get() != null;
    }

    public static boolean isLoaded(String id) {
        try {
            return ((Boolean) type(FML + "Loader").getMethod("isModLoaded", String.class).invoke(null, id)).booleanValue();
        } catch (Throwable error) {
            return false;
        }
    }

    public static boolean isIdle() {
        try {
            Object controller = get(loader(), "modController");
            Object available = enumValue(FML + "LoaderState", "AVAILABLE");
            Method method = find(controller.getClass(), "isInState", 1);
            return ((Boolean) method.invoke(controller, available)).booleanValue();
        } catch (Throwable error) {
            return false;
        }
    }

    public static void prepare(Plan plan) throws Throwable {
        if (plan.table != null) {
            return;
        }
        Object table = type(FML + "discovery.ASMDataTable").getConstructor().newInstance();
        Object jarType = enumValue(FML + "discovery.ContainerType", "JAR");
        Object candidate = type(FML + "discovery.ModCandidate")
                .getConstructor(File.class, File.class, jarType.getClass().isEnum() ? jarType.getClass()
                        : jarType.getClass().getSuperclass())
                .newInstance(plan.file, plan.file, jarType);
        List<?> found = (List<?>) call(candidate, "explore", table);
        if (found == null || found.isEmpty()) {
            throw new IOException("no @Mod found in " + plan.file.getName());
        }
        mergeOptionals(table);
        Object classLoader = get(loader(), "modClassLoader");
        call(classLoader, "addFile", plan.file);
        call(classLoader, "clearNegativeCacheFor", new HashSet<String>(plan.classes));
        plan.containers.addAll(found);
        plan.table = table;
    }

    public static boolean preloadStep(Plan plan, long nanos) {
        long end = System.nanoTime() + nanos;
        ClassLoader classLoader = NyxLaunch.gameClassLoader();
        while (plan.preloaded < plan.classes.size()) {
            String name = plan.classes.get(plan.preloaded++);
            PRELOADING.set(Boolean.TRUE);
            try {
                Class.forName(name, false, classLoader);
            } catch (Throwable optional) {
                ForgeMixins.debug("Not preloaded: " + name + " (" + optional + ")");
            } finally {
                PRELOADING.remove();
            }
            if (System.nanoTime() >= end) {
                break;
            }
        }
        return plan.preloaded >= plan.classes.size();
    }

    private static void mergeOptionals(Object table) throws Throwable {
        Object manager = type(FML + "ModAPIManager").getField("INSTANCE").get(null);
        Object transformer = get(manager, "transformer");
        if (transformer == null) {
            return;
        }
        Object before = get(transformer, "optionals");
        call(transformer, "initTable", table);
        Object after = get(transformer, "optionals");
        if (before != null && after != null && before != after) {
            find(after.getClass(), "putAll", 1).invoke(after, before);
        }
    }

    public static void thawRegistries() {
        try {
            field(type(FML + "registry.GameData"), "frozen").set(null, null);
        } catch (Throwable error) {
            NyxRuntime.log("Could not open the Forge registries: " + unwrap(error));
        }
    }

    public static void freezeRegistries() {
        try {
            type(FML + "registry.GameData").getMethod("freezeData").invoke(null);
        } catch (Throwable error) {
            NyxRuntime.log("Could not close the Forge registries: " + unwrap(error));
        }
    }

    public static void apply(List<Plan> plans, Map<Plan, Throwable> failures) {
        List<Plan> active = new ArrayList<Plan>();
        for (Plan plan : plans) {
            try {
                prepare(plan);
                register(plan);
                active.add(plan);
            } catch (Throwable error) {
                failures.put(plan, unwrap(error));
            }
        }
        try {
            Object loader = loader();
            Object configDir = get(loader, "canonicalConfigDir");
            Object classLoader = get(loader, "modClassLoader");
            Object reverse = get(loader, "reverseDependencies");
            Object holders = enumValue(FML + "registry.ObjectHolderRegistry", "INSTANCE");
            Object stacks = enumValue(FML + "registry.ItemStackHolderInjector", "INSTANCE");
            each(active, failures, plan -> event("FMLConstructionEvent", classLoader, plan.table, reverse));
            for (Plan plan : active) {
                own(plan);
            }
            each(active, failures, plan -> {
                call(holders, "findObjectHolders", plan.table);
                call(stacks, "findHolders", plan.table);
                return event("FMLPreInitializationEvent", plan.table, configDir);
            });
            call(holders, "applyObjectHolders");
            call(stacks, "inject");
            each(active, failures, plan -> event("FMLInitializationEvent"));
            each(active, failures, plan -> type(FML + "event.FMLInterModComms$IMCEvent").getConstructor().newInstance());
            call(stacks, "inject");
            each(active, failures, plan -> event("FMLPostInitializationEvent"));
            each(active, failures, plan -> event("FMLLoadCompleteEvent"));
            finishClient(active);
        } catch (Throwable error) {
            Throwable cause = unwrap(error);
            for (Plan plan : active) {
                failures.putIfAbsent(plan, cause);
            }
        }
    }

    private interface EventSource {
        Object create(Plan plan) throws Throwable;
    }

    private static void each(List<Plan> active, Map<Plan, Throwable> failures, EventSource source) {
        for (Plan plan : new ArrayList<Plan>(active)) {
            Throwable problem = null;
            try {
                Object event = source.create(plan);
                Object controller = get(loader(), "modController");
                Method send = find(controller.getClass(), "sendEventToModContainer", 2);
                for (Object container : plan.containers) {
                    send.invoke(controller, event, container);
                    Object errors = get(controller, "errors");
                    Collection<?> raised = (Collection<?>) find(errors.getClass(), "removeAll", 1).invoke(errors,
                            id(container));
                    if (raised != null && !raised.isEmpty()) {
                        problem = (Throwable) raised.iterator().next();
                    }
                }
            } catch (Throwable error) {
                problem = error;
            }
            if (problem != null) {
                failures.put(plan, unwrap(problem));
                active.remove(plan);
                unregister(plan);
            }
        }
    }

    private static Object event(String name, Object... data) throws Throwable {
        return type(FML + "event." + name).getConstructor(Object[].class).newInstance((Object) data);
    }

    private static String id(Object container) throws Throwable {
        return String.valueOf(call(container, "getModId"));
    }

    private static void register(Plan plan) throws Throwable {
        Object loader = loader();
        Object controller = get(loader, "modController");
        Class<?> busType = Class.forName("com.google.common.eventbus.EventBus", true, controller.getClass()
                .getClassLoader());
        Map<Object, Object> channels = new LinkedHashMap<Object, Object>((Map<?, ?>) get(controller, "eventChannels"));
        Map<Object, Object> named = new LinkedHashMap<Object, Object>((Map<?, ?>) get(loader, "namedMods"));
        List<Object> mods = new ArrayList<Object>((List<?>) get(loader, "mods"));
        Collection<Object> activeMods = collection(get(controller, "activeModList"));
        Object states = get(controller, "modStates");
        Object unloaded = enumValue(FML + "LoaderState$ModState", "UNLOADED");
        for (Object container : plan.containers) {
            String id = id(container);
            if (named.containsKey(id)) {
                throw new IOException("mod id already in use: " + id);
            }
            Object bus = busType.getConstructor(String.class).newInstance(id);
            call(container, "setEnabledState", Boolean.TRUE);
            if (!((Boolean) call(container, "registerBus", bus, controller)).booleanValue()) {
                throw new IOException("mod disabled: " + id);
            }
            channels.put(id, bus);
            named.put(id, container);
            mods.add(container);
        }
        set(controller, "eventChannels", immutable("ImmutableMap", Map.class, channels, controller));
        set(loader, "namedMods", immutable("ImmutableMap", Map.class, named, controller));
        set(loader, "mods", immutable("ImmutableList", Collection.class, mods, controller));
        Object handler = type(FML + "FMLCommonHandler").getMethod("instance").invoke(null);
        for (Object container : plan.containers) {
            activeMods.add(container);
            find(states.getClass(), "put", 2).invoke(states, id(container), unloaded);
            call(handler, "addModToResourcePack", container);
        }
    }

    private static void unregister(Plan plan) {
        try {
            Object loader = loader();
            Object controller = get(loader, "modController");
            collection(get(controller, "activeModList")).removeAll(plan.containers);
            List<Object> mods = new ArrayList<Object>((List<?>) get(loader, "mods"));
            mods.removeAll(plan.containers);
            set(loader, "mods", immutable("ImmutableList", Collection.class, mods, controller));
            Map<Object, Object> named = new LinkedHashMap<Object, Object>((Map<?, ?>) get(loader, "namedMods"));
            named.values().removeAll(plan.containers);
            set(loader, "namedMods", immutable("ImmutableMap", Map.class, named, controller));
            Object network = enumValue(FML + "network.NetworkRegistry", "INSTANCE");
            ((Map<?, ?>) get(network, "registry")).keySet().removeAll(plan.containers);
            silence(plan, call(type(FML + "FMLCommonHandler").getMethod("instance").invoke(null), "bus"));
            Class<?> forge = type("net.minecraftforge.common.MinecraftForge");
            for (String bus : new String[] {"EVENT_BUS", "TERRAIN_GEN_BUS", "ORE_GEN_BUS"}) {
                silence(plan, forge.getField(bus).get(null));
            }
        } catch (Throwable error) {
            NyxRuntime.log("Could not unregister " + plan.file.getName() + ": " + unwrap(error));
        }
    }

    private static void silence(Plan plan, Object bus) throws Throwable {
        for (Map.Entry<?, ?> entry : new ArrayList<Map.Entry<?, ?>>(((Map<?, ?>) get(bus, "listenerOwners"))
                .entrySet())) {
            if (plan.containers.contains(entry.getValue())) {
                call(bus, "unregister", entry.getKey());
            }
        }
    }

    private static void own(Plan plan) throws Throwable {
        Object controller = get(loader(), "modController");
        Object owners = get(controller, "packageOwners");
        Map<Object, Object> objects = new LinkedHashMap<Object, Object>();
        Object current = get(controller, "modObjectList");
        if (current != null) {
            objects.putAll((Map<?, ?>) current);
        }
        for (Object container : plan.containers) {
            Object instance = call(container, "getMod");
            if (instance == null) {
                continue;
            }
            objects.put(container, instance);
            for (Object name : (List<?>) call(container, "getOwnedPackages")) {
                if (owners != null) {
                    find(owners.getClass(), "put", 2).invoke(owners, name, container);
                }
            }
        }
        set(controller, "modObjectList", immutable("ImmutableBiMap", Map.class, objects, controller));
    }

    private static void finishClient(List<Plan> active) {
        try {
            Object client = type("cpw.mods.fml.client.FMLClientHandler").getMethod("instance").invoke(null);
            Object minecraft = get(client, "client");
            Object rendering = type("cpw.mods.fml.client.registry.RenderingRegistry").getMethod("instance").invoke(null);
            Object manager = renderManager("net.minecraft.client.renderer.entity.RenderManager");
            Object renderers = manager == null ? null : renderMap(manager);
            if (renderers != null) {
                call(rendering, "loadEntityRenderers", renderers);
            }
            Object factories = get(client, "guiFactories");
            for (Plan plan : active) {
                for (Object container : plan.containers) {
                    Object name = call(container, "getGuiClassName");
                    if (name == null || String.valueOf(name).isEmpty() || factories == null) {
                        continue;
                    }
                    try {
                        Object factory = type(String.valueOf(name)).getDeclaredConstructor().newInstance();
                        call(factory, "initialize", minecraft);
                        find(factories.getClass(), "put", 2).invoke(factories, container, factory);
                    } catch (Throwable error) {
                        NyxRuntime.log("Settings screen of " + id(container) + " failed: " + unwrap(error));
                    }
                }
            }
        } catch (Throwable error) {
            NyxRuntime.log("Could not finish the client side of the new mods: " + unwrap(error));
        }
    }

    private static Object renderManager(String name) throws Throwable {
        Class<?> type = type(name);
        for (Field field : type.getDeclaredFields()) {
            if (field.getType() == type && java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                field.setAccessible(true);
                return field.get(null);
            }
        }
        return null;
    }

    private static Object renderMap(Object manager) throws Throwable {
        for (Field field : manager.getClass().getDeclaredFields()) {
            if (Map.class.isAssignableFrom(field.getType())) {
                field.setAccessible(true);
                return field.get(manager);
            }
        }
        return null;
    }

    private static Object loader() throws Throwable {
        return type(FML + "Loader").getMethod("instance").invoke(null);
    }

    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(name, true, NyxLaunch.gameClassLoader());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object enumValue(String name, String constant) throws ClassNotFoundException {
        return Enum.valueOf((Class) type(name), constant);
    }

    @SuppressWarnings("unchecked")
    private static Collection<Object> collection(Object value) {
        return (Collection<Object>) value;
    }

    private static Object immutable(String kind, Class<?> source, Object value, Object anchor) throws Throwable {
        return Class.forName("com.google.common.collect." + kind, true, anchor.getClass().getClassLoader())
                .getMethod("copyOf", source).invoke(null, value);
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        for (Class<?> current = owner; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                continue;
            }
        }
        throw new NoSuchFieldException(name + " in " + owner.getName());
    }

    private static Object get(Object target, String name) throws Throwable {
        return field(target.getClass(), name).get(target);
    }

    private static void set(Object target, String name, Object value) throws Throwable {
        field(target.getClass(), name).set(target, value);
    }

    private static Object call(Object target, String name, Object... args) throws Throwable {
        return find(target.getClass(), name, args.length).invoke(target, args);
    }

    private static Method find(Class<?> owner, String name, int parameters) throws NoSuchMethodException {
        for (Class<?> current = owner; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == parameters && !method.isBridge()) {
                    method.setAccessible(true);
                    return method;
                }
            }
        }
        for (Method method : owner.getMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == parameters) {
                method.setAccessible(true);
                return method;
            }
        }
        throw new NoSuchMethodException(name + "/" + parameters + " in " + owner.getName());
    }

    private static Throwable unwrap(Throwable error) {
        Throwable current = error;
        while (current instanceof InvocationTargetException && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }
}
