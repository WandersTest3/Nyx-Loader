package net.legacyfabric.fabric.api.logger.v1;

import net.legacyfabric.fabric.impl.logger.NyxLogger;

public interface Logger {

    static Logger get(String context, String... subContexts) {
        return NyxLogger.create(context, subContexts);
    }

    void info(String format);

    void info(String format, Object... data);

    void info(String format, Throwable exc);

    void error(String format);

    void error(String format, Object... data);

    void error(String format, Throwable exc);

    void warn(String format);

    void warn(String format, Object... data);

    void warn(String format, Throwable exc);

    void debug(String format);

    void debug(String format, Object... data);

    void debug(String format, Throwable exc);

    void trace(String format);

    void trace(String format, Object... data);

    void trace(String format, Throwable exc);
}
