package dev.nyx.mc171;

import dev.nyx.loader.ErrorJournal;
import dev.nyx.loader.HotLoader;
import dev.nyx.loader.InstalledMods;
import dev.nyx.loader.NyxRuntime;
import dev.nyx.loader.forge.LateForge;
import dev.nyx.loader.launch.NyxLaunch;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.class_1600;
import net.minecraft.class_388;
import net.minecraft.class_624;

final class NyxLateUi {

    private static final long STEP = 4000000L;
    private static final long MAX_STEP = 40000000L;
    private static final long SCAN = 2000L;

    private static final List<Job> JOBS = new ArrayList<Job>();
    private static final Set<File> SEEN = Collections.synchronizedSet(new HashSet<File>());

    private static volatile List<Item> found = new ArrayList<Item>();
    private static volatile boolean scanning;
    private static long nextScan;
    private static long lastFrame;
    private static boolean leaveAsked;
    private static boolean snapshot;

    private NyxLateUi() {
    }

    enum State {
        WAITING, PREPARING, READY, APPLIED, FAILED
    }

    static final class Item {
        final File file;
        LateForge.Kind kind;
        String reason;
        LateForge.Plan plan;
        boolean assets;
        final Set<String> ids = new HashSet<String>();
        final Set<String> requires = new HashSet<String>();

        Item(File file) {
            this.file = file;
        }

        String name() {
            String name = file.getName();
            return name.toLowerCase(Locale.ROOT).endsWith(".jar") ? name.substring(0, name.length() - 4) : name;
        }
    }

    static final class Job {
        final Item item;
        State state = State.WAITING;
        String error;

        Job(Item item) {
            this.item = item;
        }
    }

    static final class Outcome {
        final List<String> loaded = new ArrayList<String>();
        final List<String> waiting = new ArrayList<String>();
        final List<String> restart = new ArrayList<String>();
    }

    static List<Item> analyze(List<File> files) {
        List<Item> items = new ArrayList<Item>();
        for (File file : files) {
            items.add(inspect(file));
        }
        Set<String> present = new HashSet<String>();
        for (Item item : items) {
            for (String id : item.ids) {
                present.add(id.toLowerCase(Locale.ROOT));
            }
        }
        for (Job job : jobs()) {
            if (job.state != State.FAILED && job.state != State.APPLIED) {
                for (String id : job.item.ids) {
                    present.add(id.toLowerCase(Locale.ROOT));
                }
            }
        }
        for (Item item : items) {
            for (String id : item.requires) {
                if (item.kind != LateForge.Kind.RESTART && !provided(item, id)
                        && !present.contains(id.toLowerCase(Locale.ROOT))) {
                    item.kind = LateForge.Kind.RESTART;
                    item.reason = "missing " + id;
                }
            }
        }
        for (int round = 0; round < items.size(); round++) {
            for (Item item : items) {
                for (Item other : items) {
                    if (other != item && dependsOn(item, other)) {
                        inherit(item, other.kind, other);
                    }
                }
                for (Job job : jobs()) {
                    if (job.state != State.FAILED && job.state != State.APPLIED && dependsOn(item, job.item)) {
                        inherit(item, LateForge.Kind.CONTENT, job.item);
                    }
                }
            }
        }
        return sort(items);
    }

    private static void inherit(Item item, LateForge.Kind kind, Item other) {
        if (item.kind == LateForge.Kind.RESTART) {
            return;
        }
        if (kind == LateForge.Kind.RESTART && !"already loaded".equals(other.reason)) {
            item.kind = LateForge.Kind.RESTART;
            item.reason = "missing " + other.name();
        } else if (kind == LateForge.Kind.CONTENT) {
            item.kind = LateForge.Kind.CONTENT;
        }
    }

    private static boolean dependsOn(Item item, Item other) {
        for (String required : item.requires) {
            for (String id : other.ids) {
                if (id.equalsIgnoreCase(required)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<Item> sort(List<Item> items) {
        List<Item> rest = new ArrayList<Item>(items);
        List<Item> result = new ArrayList<Item>();
        while (!rest.isEmpty()) {
            Item next = null;
            for (Item candidate : rest) {
                boolean blocked = false;
                for (Item other : rest) {
                    blocked |= other != candidate && dependsOn(candidate, other);
                }
                if (!blocked) {
                    next = candidate;
                    break;
                }
            }
            if (next == null) {
                next = rest.get(0);
            }
            rest.remove(next);
            result.add(next);
        }
        return result;
    }

    private static boolean provided(Item item, String id) {
        return item.plan != null ? LateForge.isProvided(id) : true;
    }

    private static Item inspect(File file) {
        Item item = new Item(file);
        try {
            HotLoader.Inspection other = HotLoader.inspect(file, Collections.<String>emptySet());
            if (other.nyx || other.fabric) {
                if (other.id != null) {
                    item.ids.add(other.id);
                }
                item.requires.addAll(other.requires);
                item.kind = other.blocker == null ? other.content ? LateForge.Kind.CONTENT : LateForge.Kind.LIGHT
                        : LateForge.Kind.RESTART;
                item.reason = other.blocker;
            } else if (NyxLaunch.isForge()) {
                item.plan = LateForge.analyze(file);
                item.kind = item.plan.kind;
                item.reason = item.plan.reason;
                item.ids.addAll(item.plan.ids);
                item.requires.addAll(item.plan.requires);
            } else {
                item.kind = LateForge.Kind.RESTART;
                item.reason = "forge";
            }
            item.assets = hasAssets(file);
        } catch (Throwable error) {
            NyxRuntime.log("Could not inspect " + file.getName() + ": " + error);
            item.kind = LateForge.Kind.RESTART;
            item.reason = error.getClass().getSimpleName() + ": " + error.getMessage();
        }
        return item;
    }

    private static boolean hasAssets(File file) throws IOException {
        try (ZipFile zip = new ZipFile(file)) {
            for (Enumeration<? extends ZipEntry> entries = zip.entries(); entries.hasMoreElements();) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!entry.isDirectory() && name.startsWith("assets/") && !name.endsWith("/icon.png")
                        && !name.endsWith("/logo.png")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<Job> jobs() {
        synchronized (JOBS) {
            return new ArrayList<Job>(JOBS);
        }
    }

    static List<Job> jobs(State state) {
        List<Job> result = new ArrayList<Job>();
        for (Job job : jobs()) {
            if (job.state == state) {
                result.add(job);
            }
        }
        return result;
    }

    static int pending() {
        return found.size() + jobs(State.WAITING).size() + jobs(State.READY).size();
    }

    static int progress() {
        List<Job> preparing = jobs(State.PREPARING);
        if (preparing.isEmpty()) {
            return -1;
        }
        int total = 0;
        int done = 0;
        for (Job job : jobs()) {
            if (job.state == State.PREPARING || job.state == State.READY) {
                int size = job.item.plan == null ? 1 : Math.max(1, job.item.plan.total());
                total += size;
                done += job.state == State.READY ? size : job.item.plan == null ? 0 : job.item.plan.done();
            }
        }
        return done * 100 / Math.max(1, total);
    }

    static Outcome accept(List<Item> items, class_388 parent) {
        Outcome outcome = new Outcome();
        boolean refresh = false;
        for (Item item : items) {
            if (!SEEN.add(InstalledMods.canonical(item.file)) && jobFor(item.file) != null) {
                outcome.waiting.add(item.name());
                continue;
            }
            if (item.kind == LateForge.Kind.LIGHT) {
                String problem = item.plan != null ? applyForge(Collections.singletonList(item.plan)).get(item.plan)
                        : hot(item.file, false);
                if (problem == null) {
                    outcome.loaded.add(item.name());
                    refresh |= item.assets;
                    NyxRuntime.log("Loaded " + item.file.getName() + " while the game is running");
                } else {
                    outcome.restart.add(item.name() + " (" + reason(problem) + ")");
                }
            } else if (item.kind == LateForge.Kind.CONTENT) {
                synchronized (JOBS) {
                    JOBS.add(new Job(item));
                }
                outcome.waiting.add(item.name());
            } else {
                outcome.restart.add(item.name() + " (" + reason(item.reason) + ")");
            }
        }
        if (refresh) {
            refreshResources();
        }
        if (!outcome.waiting.isEmpty()) {
            class_1600.method_2965().method_2928(new NyxLatePrompt(parent, false));
        }
        return outcome;
    }

    private static Job jobFor(File file) {
        File canonical = InstalledMods.canonical(file);
        for (Job job : jobs()) {
            if (InstalledMods.canonical(job.item.file).equals(canonical)) {
                return job;
            }
        }
        return null;
    }

    private static String hot(File file, boolean content) {
        HotLoader.Result result = HotLoader.load(file, content);
        return result.loaded ? null : result.reason == null ? "?" : result.reason;
    }

    private static Map<LateForge.Plan, String> applyForge(List<LateForge.Plan> plans) {
        Map<LateForge.Plan, Throwable> failures = new IdentityHashMap<LateForge.Plan, Throwable>();
        LateForge.apply(plans, failures);
        Map<LateForge.Plan, String> result = new IdentityHashMap<LateForge.Plan, String>();
        for (Map.Entry<LateForge.Plan, Throwable> failure : failures.entrySet()) {
            Throwable root = ErrorJournal.root(failure.getValue());
            ErrorJournal.report("ERROR", "Late loading of " + failure.getKey().file.getName() + " failed",
                    failure.getValue());
            NyxRuntime.log("Late loading of " + failure.getKey().file.getName() + " failed: " + root);
            failure.getValue().printStackTrace();
            result.put(failure.getKey(), root.getClass().getSimpleName() + ": " + root.getMessage());
        }
        return result;
    }

    static void loadNow() {
        leaveAsked = false;
        for (Job job : jobs(State.WAITING)) {
            job.state = State.PREPARING;
        }
    }

    static void manual(class_388 parent) {
        class_1600 minecraft = class_1600.method_2965();
        List<Item> items = found;
        found = new ArrayList<Item>();
        if (!items.isEmpty()) {
            Outcome outcome = accept(items, parent);
            if (!outcome.waiting.isEmpty()) {
                return;
            }
        }
        if (!jobs(State.WAITING).isEmpty()) {
            minecraft.method_2928(new NyxLatePrompt(parent, false));
        } else if (!jobs(State.READY).isEmpty() && minecraft.field_3803 != null) {
            minecraft.method_2928(new NyxLatePrompt(parent, true));
        }
    }

    static void frame(class_1600 minecraft) {
        if (!snapshot) {
            snapshot = true;
            for (File file : jars()) {
                SEEN.add(InstalledMods.canonical(file));
            }
        }
        if (JOBS.isEmpty()) {
            return;
        }
        class_388 screen = minecraft.field_3816;
        if (screen instanceof NyxLateApplyScreen) {
            NyxLateApplyScreen apply = (NyxLateApplyScreen) screen;
            if (apply.shouldApply()) {
                apply.finished(applyReady());
            }
            return;
        }
        List<Job> preparing = jobs(State.PREPARING);
        if (!preparing.isEmpty()) {
            long now = System.nanoTime();
            prepare(preparing.get(0), Math.max(STEP, Math.min(MAX_STEP, (now - lastFrame) / 4L)));
            lastFrame = now;
            return;
        }
        if (jobs(State.READY).isEmpty()) {
            return;
        }
        boolean nyxScreen = screen instanceof NyxModMenuScreen || screen instanceof NyxDownloadScreen;
        if (minecraft.field_3803 == null) {
            if ((screen instanceof class_624 || nyxScreen) && (!NyxLaunch.isForge() || LateForge.isIdle())) {
                minecraft.method_2928(new NyxLateApplyScreen(screen));
            }
        } else if (!leaveAsked && (screen == null || nyxScreen || isPause(screen))) {
            leaveAsked = true;
            minecraft.method_2928(new NyxLatePrompt(screen, true));
        }
    }

    private static boolean isPause(class_388 screen) {
        try {
            return Mc.cls("class_385").isInstance(screen);
        } catch (Throwable error) {
            return false;
        }
    }

    private static void prepare(Job job, long budget) {
        if (job.item.plan == null) {
            job.state = State.READY;
            return;
        }
        try {
            LateForge.prepare(job.item.plan);
            if (LateForge.preloadStep(job.item.plan, budget)) {
                job.state = State.READY;
            }
        } catch (Throwable error) {
            job.state = State.FAILED;
            job.error = String.valueOf(ErrorJournal.root(error));
            ErrorJournal.report("ERROR", "Could not prepare " + job.item.file.getName(), error);
            NyxRuntime.log("Could not prepare " + job.item.file.getName() + ": " + error);
        }
    }

    private static List<Job> applyReady() {
        List<Job> ready = jobs(State.READY);
        boolean forge = NyxLaunch.isForge();
        if (forge) {
            LateForge.thawRegistries();
        }
        try {
            List<LateForge.Plan> plans = new ArrayList<LateForge.Plan>();
            for (Job job : ready) {
                if (job.item.plan != null) {
                    plans.add(job.item.plan);
                }
            }
            Map<LateForge.Plan, String> failures = plans.isEmpty()
                    ? new IdentityHashMap<LateForge.Plan, String>() : applyForge(plans);
            for (Job job : ready) {
                job.error = job.item.plan != null ? failures.get(job.item.plan) : hot(job.item.file, true);
                job.state = job.error == null ? State.APPLIED : State.FAILED;
                NyxRuntime.log((job.error == null ? "Applied " : "Could not apply ") + job.item.file.getName()
                        + (job.error == null ? " without closing the game" : ": " + job.error));
            }
        } finally {
            if (forge) {
                LateForge.freezeRegistries();
            }
        }
        refreshResources();
        synchronized (JOBS) {
            JOBS.removeAll(ready);
        }
        return ready;
    }

    private static void refreshResources() {
        try {
            Mc.call(class_1600.method_2965(), "method_5576");
        } catch (Throwable error) {
            NyxRuntime.log("Could not reload the resources: " + error);
        }
    }

    static void leaveWorld() {
        class_1600 minecraft = class_1600.method_2965();
        try {
            Object world = minecraft.field_3803;
            if (world != null) {
                Mc.call(world, "method_3577");
                Mc.call(minecraft, "method_2929", (Object) null);
            }
        } catch (Throwable error) {
            NyxRuntime.log("Could not leave the world: " + error);
            error.printStackTrace();
        }
        minecraft.method_2928(new class_624());
    }

    private static List<File> jars() {
        List<File> result = new ArrayList<File>();
        File[] files = NyxRuntime.getModsDirectory().listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".jar")) {
                    result.add(file);
                }
            }
        }
        return result;
    }

    static void scan() {
        long now = System.currentTimeMillis();
        if (scanning || now < nextScan || !snapshot) {
            return;
        }
        nextScan = now + SCAN;
        final List<File> fresh = new ArrayList<File>();
        for (File file : jars()) {
            if (!SEEN.contains(InstalledMods.canonical(file)) && now - file.lastModified() > 1500L) {
                fresh.add(file);
            }
        }
        Set<File> known = new LinkedHashSet<File>();
        for (Item item : found) {
            known.add(item.file);
        }
        if (known.equals(new LinkedHashSet<File>(fresh))) {
            return;
        }
        scanning = true;
        Thread thread = new Thread(() -> {
            try {
                List<Item> usable = new ArrayList<Item>();
                for (Item item : analyze(fresh)) {
                    if (item.kind == LateForge.Kind.RESTART) {
                        SEEN.add(InstalledMods.canonical(item.file));
                        NyxRuntime.log(item.file.getName() + " needs a restart: " + item.reason);
                    } else {
                        usable.add(item);
                    }
                }
                found = usable;
            } finally {
                scanning = false;
            }
        }, "Nyx-Scan");
        thread.setDaemon(true);
        thread.start();
    }

    static String describe(Outcome outcome) {
        List<String> parts = new ArrayList<String>();
        if (!outcome.restart.isEmpty()) {
            parts.add(Lang.t("dl_restart") + " " + String.join(", ", outcome.restart));
        }
        if (!outcome.waiting.isEmpty()) {
            parts.add(Lang.t("late_waiting"));
        }
        if (parts.isEmpty()) {
            parts.add(Lang.t("dl_loaded"));
        }
        return String.join(" ", parts);
    }

    static String reason(String code) {
        if (code == null) {
            return "?";
        }
        if (code.equals("forge")) {
            return Lang.t("dl_reason_forge");
        }
        if (code.equals("coremod")) {
            return Lang.t("late_reason_coremod");
        }
        if (code.equals("nested jars")) {
            return Lang.t("late_reason_nested");
        }
        if (code.equals("language adapter")) {
            return Lang.t("late_reason_language");
        }
        if (code.equals("server only")) {
            return Lang.t("late_reason_server");
        }
        if (code.equals("access transformer")) {
            return Lang.t("late_reason_at");
        }
        if (code.startsWith("mixin: ")) {
            return Lang.t("dl_reason_mixin") + " " + code.substring(7);
        }
        if (code.equals("mixins") || code.equals("access widener")) {
            return Lang.t("dl_reason_mixins");
        }
        if (code.startsWith("entrypoint")) {
            return Lang.t("dl_reason_content");
        }
        if (code.startsWith("missing ")) {
            return Lang.t("dl_reason_missing") + " " + code.substring(8);
        }
        if (code.equals("already loaded")) {
            return Lang.t("dl_reason_loaded");
        }
        return code;
    }

    public static void devHandle(String paths) {
        List<File> files = new ArrayList<File>();
        for (String path : paths.split(",")) {
            files.add(new File(path.trim()));
        }
        Outcome outcome = accept(analyze(files), class_1600.method_2965().field_3816);
        NyxRuntime.log("[hottest] late loaded=" + outcome.loaded + " waiting=" + outcome.waiting + " restart="
                + outcome.restart);
    }
}
