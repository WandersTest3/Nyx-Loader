package dev.nyx.loader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;

public final class ErrorJournal {

    private static final String NAME = "NyxErrorJournal";
    private static final int CAPACITY = 64;
    private static final long RECHECK = 5000L;

    private static final List<Entry> ENTRIES = new ArrayList<Entry>();
    private static final Set<Entry> NOTIFIED = new HashSet<Entry>();
    private static final Appender APPENDER = create();

    private static long lastCheck;

    private ErrorJournal() {
    }

    public static final class Entry {
        public final long time;
        public final String level;
        public final String logger;
        public final String thread;
        public final String message;
        public final Throwable thrown;
        public final boolean fatal;
        public final boolean linkage;
        public int count = 1;

        Entry(long time, String level, String logger, String thread, String message, Throwable thrown) {
            this.time = time;
            this.level = level;
            this.logger = logger;
            this.thread = thread;
            this.message = message;
            this.thrown = thrown;
            this.fatal = "FATAL".equals(level);
            this.linkage = hasLinkage(thrown);
        }

        boolean sameAs(Entry other) {
            return level.equals(other.level) && String.valueOf(logger).equals(String.valueOf(other.logger))
                    && String.valueOf(message).equals(String.valueOf(other.message))
                    && signature(thrown).equals(signature(other.thrown));
        }
    }

    private static Appender create() {
        try {
            return new AbstractAppender(NAME, null, null) {
                public void append(LogEvent event) {
                    try {
                        Level level = event.getLevel();
                        if (level != null && level.isAtLeastAsSpecificAs(Level.ERROR)) {
                            String message = event.getMessage() == null ? null : event.getMessage().getFormattedMessage();
                            record(level.name(), event.getLoggerName(), event.getThreadName(), message,
                                    event.getThrown(), event.getMillis());
                        }
                    } catch (Throwable ignored) {
                        return;
                    }
                }
            };
        } catch (Throwable error) {
            return null;
        }
    }

    public static void install() {
        install(null);
    }

    public static void install(ClassLoader loader) {
        if (APPENDER == null) {
            return;
        }
        try {
            if (!APPENDER.isStarted()) {
                APPENDER.start();
            }
            attach(LogManager.getContext(false));
            if (loader != null) {
                attach(LogManager.getContext(loader, false));
            }
        } catch (Throwable ignored) {
            return;
        }
    }

    private static void attach(Object context) {
        if (!(context instanceof LoggerContext)) {
            return;
        }
        Configuration config = ((LoggerContext) context).getConfiguration();
        if (config == null) {
            return;
        }
        List<LoggerConfig> configs = new ArrayList<LoggerConfig>();
        Collection<LoggerConfig> named = config.getLoggers().values();
        configs.addAll(named);
        LoggerConfig root = config.getLoggerConfig("");
        if (root != null && !configs.contains(root)) {
            configs.add(root);
        }
        for (LoggerConfig target : configs) {
            if (!target.getAppenders().containsKey(NAME)) {
                target.addAppender(APPENDER, null, null);
            }
        }
    }

    public static void check() {
        long now = System.currentTimeMillis();
        if (now - lastCheck < RECHECK) {
            return;
        }
        lastCheck = now;
        install(dev.nyx.loader.launch.NyxLaunch.gameClassLoader());
    }

    public static void report(String level, String message, Throwable thrown) {
        record(level, "Nyx", Thread.currentThread().getName(), message, thrown, System.currentTimeMillis());
    }

    private static void record(String level, String logger, String thread, String message, Throwable thrown,
            long time) {
        Entry entry = new Entry(time, level, logger, thread, message, thrown);
        synchronized (ENTRIES) {
            for (Entry existing : ENTRIES) {
                if (existing.sameAs(entry)) {
                    existing.count++;
                    return;
                }
            }
            ENTRIES.add(entry);
            while (ENTRIES.size() > CAPACITY) {
                Entry removed = ENTRIES.remove(0);
                NOTIFIED.remove(removed);
            }
        }
    }

    public static List<Entry> since(long time) {
        List<Entry> result = new ArrayList<Entry>();
        synchronized (ENTRIES) {
            for (Entry entry : ENTRIES) {
                if (entry.time >= time) {
                    result.add(entry);
                }
            }
        }
        return result;
    }

    public static List<Entry> takeNotices() {
        List<Entry> result = new ArrayList<Entry>();
        synchronized (ENTRIES) {
            for (Entry entry : ENTRIES) {
                if ((entry.fatal || entry.linkage) && NOTIFIED.add(entry)) {
                    result.add(entry);
                }
            }
        }
        return result;
    }

    public static Throwable root(Throwable error) {
        Throwable current = error;
        Set<Throwable> seen = new HashSet<Throwable>();
        while (current != null && current.getCause() != null && seen.add(current)) {
            current = current.getCause();
        }
        return current;
    }

    private static boolean hasLinkage(Throwable error) {
        Set<Throwable> seen = new HashSet<Throwable>();
        for (Throwable current = error; current != null && seen.add(current); current = current.getCause()) {
            if (current instanceof LinkageError) {
                return true;
            }
        }
        return false;
    }

    private static String signature(Throwable error) {
        Throwable root = root(error);
        if (root == null) {
            return "";
        }
        StackTraceElement[] trace = root.getStackTrace();
        return root.getClass().getName() + ":" + root.getMessage() + (trace.length > 0 ? "@" + trace[0] : "");
    }
}
