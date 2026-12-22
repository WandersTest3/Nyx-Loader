package dev.nyx.loader;

import java.io.File;
import java.net.JarURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CrashAnalyzer {

    private static final String[] IGNORED = {
        "java.", "javax.", "jdk.", "sun.", "com.sun.", "net.minecraft.", "cpw.mods.fml.", "net.minecraftforge.",
        "org.lwjgl.", "org.spongepowered.", "com.llamalad7.", "org.objectweb.asm.", "com.google.", "org.apache.",
        "io.netty.", "paulscode.", "com.mojang.", "LZMA.", "scala.", "dev.nyx.mc171.NyxCrash",
        "dev.nyx.mc171.NyxFrame", "dev.nyx.loader.launch.", "dev.nyx.loader.Hooks", "dev.nyx.loader.NyxRuntime", "dev.nyx.loader.fabric.NyxFabricLoader"
    };
    private static final String[] HANDLER_PREFIXES = {
        "handler$", "redirect$", "modify$", "localvar$", "constant$", "wrapOperation$", "wrapWithCondition$",
        "modifyExpressionValue$", "modifyReturnValue$", "modifyReceiver$"
    };
    private static final ModContainer NYX = new ModContainer("nyx", "Nyx Loader", dev.nyx.api.Nyx.VERSION, null,
            null, null, null, null, null, null, null, false, "nyx");
    private static final int EXCERPT = 8;

    private CrashAnalyzer() {
    }

    private static final long WINDOW = 15L * 60L * 1000L;
    private static final int MAX_EARLIER = 3;
    private static final int FINDING_FRAMES = 6;

    public static final class Finding {
        public final ErrorJournal.Entry entry;
        public final ModContainer mod;
        public final List<String> frames;
        final int score;

        Finding(ErrorJournal.Entry entry, ModContainer mod, List<String> frames, int score) {
            this.entry = entry;
            this.mod = mod;
            this.frames = Collections.unmodifiableList(frames);
            this.score = score;
        }

        public String title() {
            Throwable root = ErrorJournal.root(entry.thrown);
            String text = root != null ? root.toString() : String.valueOf(entry.message);
            return text;
        }
    }

    public static final class Result {
        public final Throwable top;
        public final Throwable root;
        public final List<ModContainer> suspects;
        public final List<ModContainer> crashSuspects;
        public final List<String> excerpt;
        public final List<Finding> earlier;
        public final boolean consequence;
        public final boolean touchesShaders;

        Result(Throwable top, Throwable root, List<ModContainer> suspects, List<ModContainer> crashSuspects,
                List<String> excerpt, List<Finding> earlier, boolean consequence, boolean touchesShaders) {
            this.top = top;
            this.root = root;
            this.suspects = Collections.unmodifiableList(suspects);
            this.crashSuspects = Collections.unmodifiableList(crashSuspects);
            this.excerpt = Collections.unmodifiableList(excerpt);
            this.earlier = Collections.unmodifiableList(earlier);
            this.consequence = consequence;
            this.touchesShaders = touchesShaders;
        }

        public Finding primary() {
            return earlier.isEmpty() ? null : earlier.get(0);
        }

        public String suspectNames() {
            if (suspects.isEmpty()) {
                return null;
            }
            StringBuilder text = new StringBuilder();
            for (ModContainer mod : suspects) {
                if (text.length() > 0) {
                    text.append(", ");
                }
                text.append(mod.name);
            }
            return text.toString();
        }

        public boolean blames(String id) {
            for (ModContainer mod : suspects) {
                if (id.equalsIgnoreCase(mod.id)) {
                    return true;
                }
            }
            return false;
        }
    }

    public static Result analyze(Throwable error) {
        return analyze(error, System.currentTimeMillis() - WINDOW);
    }

    public static Result analyze(Throwable error, long since) {
        List<Throwable> chain = chain(error);
        Throwable root = chain.get(chain.size() - 1);
        Map<File, ModContainer> files = InstalledMods.byFile();
        Map<String, ModContainer> byId = new HashMap<String, ModContainer>();
        for (ModContainer mod : files.values()) {
            byId.put(mod.id.toLowerCase(java.util.Locale.ROOT), mod);
        }
        Map<String, ModContainer> classCache = new HashMap<String, ModContainer>();
        LinkedHashMap<String, ModContainer> crashSuspects = new LinkedHashMap<String, ModContainer>();
        boolean shaders = false;
        for (int i = chain.size() - 1; i >= 0; i--) {
            for (StackTraceElement frame : chain.get(i).getStackTrace()) {
                if (frame.getClassName().startsWith("shadersmod.")) {
                    shaders = true;
                }
                ModContainer mixinOwner = mixinOwner(frame.getMethodName(), byId);
                if (mixinOwner != null) {
                    crashSuspects.putIfAbsent(mixinOwner.id, mixinOwner);
                }
                ModContainer owner = owner(frame.getClassName(), files, classCache);
                if (owner != null) {
                    crashSuspects.putIfAbsent(owner.id, owner);
                }
            }
        }
        List<Finding> findings = new ArrayList<Finding>();
        for (ErrorJournal.Entry entry : ErrorJournal.since(since)) {
            if (entry.thrown != null && sameError(entry.thrown, error)) {
                continue;
            }
            Finding finding = finding(entry, files, byId, classCache);
            if (finding.score >= 3 || finding.mod != null && !crashSuspects.containsKey(finding.mod.id)) {
                findings.add(finding);
            }
        }
        Collections.sort(findings, new java.util.Comparator<Finding>() {
            public int compare(Finding a, Finding b) {
                return b.score != a.score ? b.score - a.score : Long.compare(a.entry.time, b.entry.time);
            }
        });
        if (findings.size() > MAX_EARLIER) {
            findings = new ArrayList<Finding>(findings.subList(0, MAX_EARLIER));
        }
        boolean consequence = crashSuspects.isEmpty() && !findings.isEmpty();
        LinkedHashMap<String, ModContainer> suspects = new LinkedHashMap<String, ModContainer>();
        if (consequence) {
            for (Finding finding : findings) {
                if (finding.mod != null) {
                    suspects.putIfAbsent(finding.mod.id, finding.mod);
                }
            }
        } else {
            suspects.putAll(crashSuspects);
            for (Finding finding : findings) {
                if (finding.mod != null && finding.score >= 4) {
                    suspects.putIfAbsent(finding.mod.id, finding.mod);
                }
            }
        }
        return new Result(error, root, new ArrayList<ModContainer>(suspects.values()),
                new ArrayList<ModContainer>(crashSuspects.values()), excerpt(error, root), findings, consequence,
                shaders);
    }

    public static List<ModContainer> modsOf(Throwable error) {
        Map<File, ModContainer> files = InstalledMods.byFile();
        Map<String, ModContainer> cache = new HashMap<String, ModContainer>();
        LinkedHashMap<String, ModContainer> result = new LinkedHashMap<String, ModContainer>();
        for (Throwable link : chain(error)) {
            for (StackTraceElement frame : link.getStackTrace()) {
                ModContainer owner = owner(frame.getClassName(), files, cache);
                if (owner != null && owner != NYX) {
                    result.putIfAbsent(owner.id, owner);
                }
            }
        }
        return new ArrayList<ModContainer>(result.values());
    }

    private static boolean sameError(Throwable logged, Throwable crash) {
        Throwable a = ErrorJournal.root(logged);
        Throwable b = ErrorJournal.root(crash);
        return a == b || a != null && b != null && a.getClass() == b.getClass()
                && String.valueOf(a.getMessage()).equals(String.valueOf(b.getMessage()))
                && java.util.Arrays.equals(a.getStackTrace(), b.getStackTrace());
    }

    private static Finding finding(ErrorJournal.Entry entry, Map<File, ModContainer> files,
            Map<String, ModContainer> byId, Map<String, ModContainer> cache) {
        ModContainer mod = null;
        List<String> frames = new ArrayList<String>();
        for (Throwable link : chain(entry.thrown)) {
            for (StackTraceElement frame : link.getStackTrace()) {
                if (mod == null) {
                    mod = owner(frame.getClassName(), files, cache);
                    if (mod == NYX) {
                        mod = null;
                    }
                    if (mod == null) {
                        mod = mixinOwner(frame.getMethodName(), byId);
                    }
                }
            }
        }
        Throwable root = ErrorJournal.root(entry.thrown);
        if (root != null) {
            for (StackTraceElement frame : root.getStackTrace()) {
                if (frames.size() >= FINDING_FRAMES) {
                    break;
                }
                if (!frame.getClassName().startsWith("java.lang.reflect.")
                        && !frame.getClassName().startsWith("jdk.internal.reflect.")) {
                    frames.add(frame.toString());
                }
            }
        }
        if (mod == null && entry.logger != null) {
            String logger = entry.logger.toLowerCase(java.util.Locale.ROOT);
            for (ModContainer candidate : files.values()) {
                if (!candidate.library && (logger.equals(candidate.id.toLowerCase(java.util.Locale.ROOT))
                        || logger.equals(candidate.name.toLowerCase(java.util.Locale.ROOT)))) {
                    mod = candidate;
                    break;
                }
            }
        }
        int score = 1;
        if (entry.fatal) {
            score += 4;
        }
        if (entry.linkage) {
            score += 3;
        }
        if (entry.count > 1) {
            score += 1;
        }
        if (mod != null) {
            score += 1;
        }
        return new Finding(entry, mod, frames, score);
    }

    private static List<Throwable> chain(Throwable error) {
        List<Throwable> chain = new ArrayList<Throwable>();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
        Throwable current = error;
        while (current != null && seen.add(current)) {
            chain.add(current);
            current = current.getCause();
        }
        return chain;
    }

    private static List<String> excerpt(Throwable top, Throwable root) {
        List<String> lines = new ArrayList<String>();
        if (root != top) {
            lines.add(top.toString());
        }
        lines.add((root != top ? "Caused by: " : "") + root.toString());
        StackTraceElement[] trace = root.getStackTrace();
        for (int i = 0; i < trace.length && i < EXCERPT; i++) {
            lines.add("  at " + trace[i]);
        }
        if (trace.length > EXCERPT) {
            lines.add("  ... " + (trace.length - EXCERPT) + " more");
        }
        return lines;
    }

    private static ModContainer mixinOwner(String method, Map<String, ModContainer> byId) {
        for (String prefix : HANDLER_PREFIXES) {
            if (method.startsWith(prefix)) {
                String[] parts = method.split("\\$");
                if (parts.length >= 4) {
                    return byId.get(parts[2].toLowerCase(java.util.Locale.ROOT));
                }
                return null;
            }
        }
        return null;
    }

    private static ModContainer owner(String className, Map<File, ModContainer> files, Map<String, ModContainer> cache) {
        for (String prefix : IGNORED) {
            if (className.startsWith(prefix)) {
                return null;
            }
        }
        if (className.startsWith("dev.nyx.mc171.") || className.startsWith("dev.nyx.loader.")
                || className.startsWith("dev.nyx.api.")) {
            return NYX;
        }
        if (cache.containsKey(className)) {
            return cache.get(className);
        }
        String resource = className;
        int lambda = resource.indexOf("$$");
        if (lambda > 0) {
            resource = resource.substring(0, lambda);
        }
        ModContainer owner = null;
        try {
            ClassLoader loader = dev.nyx.loader.launch.NyxLaunch.gameClassLoader();
            URL url = loader.getResource(resource.replace('.', '/') + ".class");
            File jar = jarOf(url);
            if (jar != null) {
                owner = files.get(InstalledMods.canonical(jar));
            }
        } catch (Throwable ignored) {
            owner = null;
        }
        cache.put(className, owner);
        return owner;
    }

    private static File jarOf(URL url) {
        if (url == null) {
            return null;
        }
        try {
            if ("jar".equals(url.getProtocol())) {
                return new File(((JarURLConnection) url.openConnection()).getJarFileURL().toURI());
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }
}
