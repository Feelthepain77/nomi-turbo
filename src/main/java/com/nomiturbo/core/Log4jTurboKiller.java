package com.nomiturbo.core;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Eliminates high-overhead synchronous file I/O from Log4j2 on Android FUSE storage:
 * 1. Detaches any Log4j2 appender writing to debug.log (matched by name or target path)
 *    while keeping latest.log intact.
 * 2. Silences known Nomi-CEu startup log-spam loggers.
 */
public final class Log4jTurboKiller {

    private static final String[] SPAM_LOGGERS = new String[] {
        "ForgeMicroBlockCBE",
        "bonsaitrees",
        "org.dave.bonsaitrees",
        "nuclearcraft"
    };

    private Log4jTurboKiller() {}

    public static void apply() {
        try {
            org.apache.logging.log4j.spi.LoggerContext rawCtx = LogManager.getContext(false);
            if (!(rawCtx instanceof LoggerContext)) {
                return;
            }
            LoggerContext ctx = (LoggerContext) rawCtx;
            Configuration config = ctx.getConfiguration();
            boolean changed = false;

            if (NomiTurboConfig.disableDebugLogFile) {
                if (removeDebugFileAppenders(config)) {
                    changed = true;
                    NomiTurboStats.hit("DebugLogFileDisabled");
                }
            }

            if (NomiTurboConfig.silenceStartupLogSpam) {
                boolean spamChanged = false;
                for (String loggerName : SPAM_LOGGERS) {
                    LoggerConfig existing = config.getLoggerConfig(loggerName);
                    if (existing == null || !loggerName.equals(existing.getName())) {
                        LoggerConfig custom = new LoggerConfig(loggerName, Level.ERROR, true);
                        config.addLogger(loggerName, custom);
                        spamChanged = true;
                    } else if (existing.getLevel().isLessSpecificThan(Level.WARN)) {
                        existing.setLevel(Level.ERROR);
                        spamChanged = true;
                    }
                }
                if (spamChanged) {
                    changed = true;
                    NomiTurboStats.hit("StartupLogSpamSilenced");
                }
            }

            if (changed) {
                ctx.updateLoggers();
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean removeDebugFileAppenders(Configuration config) {
        List<String> toRemove = new ArrayList<>();
        for (Map.Entry<String, Appender> entry : config.getAppenders().entrySet()) {
            String name = entry.getKey();
            Appender appender = entry.getValue();
            if (isDebugAppender(name, appender)) {
                toRemove.add(name);
            }
        }
        if (toRemove.isEmpty()) return false;

        boolean removed = false;
        LoggerConfig root = config.getRootLogger();
        for (String name : toRemove) {
            if (root != null && root.getAppenders().containsKey(name)) {
                root.removeAppender(name);
                removed = true;
            }
            for (LoggerConfig lc : config.getLoggers().values()) {
                if (lc.getAppenders().containsKey(name)) {
                    lc.removeAppender(name);
                    removed = true;
                }
            }
        }
        return removed;
    }

    private static boolean isDebugAppender(String name, Appender appender) {
        if (name != null && name.toLowerCase(Locale.ROOT).contains("debug")) {
            return true;
        }
        if (appender != null) {
            String desc = appender.toString();
            if (desc != null && desc.toLowerCase(Locale.ROOT).contains("debug.log")) {
                return true;
            }
        }
        return false;
    }
}
