package net.legacyfabric.fabric.impl.logger;

import net.legacyfabric.fabric.api.logger.v1.Logger;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;

public final class NyxLogger implements Logger {

    private final org.apache.logging.log4j.Logger logger;
    private final String prefix;

    private NyxLogger(String context, String[] subContexts) {
        this.logger = LogManager.getLogger(context);
        StringBuilder builder = new StringBuilder();
        for (String sub : subContexts) {
            builder.append('[').append(sub).append(']');
        }
        this.prefix = builder.length() == 0 ? "" : builder.append(' ').toString();
    }

    public static Logger create(String context, String... subContexts) {
        return new NyxLogger(context, subContexts == null ? new String[0] : subContexts);
    }

    private void log(Level level, String format) {
        logger.log(level, prefix + format);
    }

    private void log(Level level, String format, Object... data) {
        logger.log(level, prefix + format(format, data));
    }

    private void log(Level level, String format, Throwable error) {
        logger.log(level, prefix + format, error);
    }

    private static String format(String format, Object[] data) {
        if (data == null || data.length == 0 || format == null) {
            return format;
        }
        StringBuilder builder = new StringBuilder();
        int index = 0;
        int start = 0;
        int marker;
        while (index < data.length && (marker = format.indexOf("{}", start)) >= 0) {
            builder.append(format, start, marker).append(data[index++]);
            start = marker + 2;
        }
        builder.append(format.substring(start));
        return builder.toString();
    }

    @Override
    public void info(String format) {
        log(Level.INFO, format);
    }

    @Override
    public void info(String format, Object... data) {
        log(Level.INFO, format, data);
    }

    @Override
    public void info(String format, Throwable exc) {
        log(Level.INFO, format, exc);
    }

    @Override
    public void error(String format) {
        log(Level.ERROR, format);
    }

    @Override
    public void error(String format, Object... data) {
        log(Level.ERROR, format, data);
    }

    @Override
    public void error(String format, Throwable exc) {
        log(Level.ERROR, format, exc);
    }

    @Override
    public void warn(String format) {
        log(Level.WARN, format);
    }

    @Override
    public void warn(String format, Object... data) {
        log(Level.WARN, format, data);
    }

    @Override
    public void warn(String format, Throwable exc) {
        log(Level.WARN, format, exc);
    }

    @Override
    public void debug(String format) {
        log(Level.DEBUG, format);
    }

    @Override
    public void debug(String format, Object... data) {
        log(Level.DEBUG, format, data);
    }

    @Override
    public void debug(String format, Throwable exc) {
        log(Level.DEBUG, format, exc);
    }

    @Override
    public void trace(String format) {
        log(Level.TRACE, format);
    }

    @Override
    public void trace(String format, Object... data) {
        log(Level.TRACE, format, data);
    }

    @Override
    public void trace(String format, Throwable exc) {
        log(Level.TRACE, format, exc);
    }
}
