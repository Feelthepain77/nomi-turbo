package com.nomiturbo.core;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;

/**
 * Eliminates high-overhead synchronous file I/O from Log4j2 on Android FUSE storage:
 * 1. Detaches Forge/Cleanroom's "DebugFile" (debug.log) appender while preserving latest.log.
 * 2. Silences known Nomi-CEu startup log-spam loggers (ForgeMicroBlockCBE, bonsaitrees).
 */
public final class Log4jTurboKiller {

    private static final String[] SPAM_LOGGERS = new String[] {
        "ForgeMicroBlockCBE",
        "bonsaitrees",
        "org.dave.bonsaitrees"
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
                if (removeDebugFileAppender(config)) {
                    changed = true;
                    NomiTurboStats.hit("DebugLogFileDisabled");
                }
            }

            if (NomiTurboConfig.silenceStartupLogSpam) {
                for (String loggerName : SPAM_LOGGERS) {
                    LoggerConfig existing = config.getLoggerConfig(loggerName);
                    if (existing == null || !loggerName.equals(existing.getName())) {
                        LoggerConfig custom = new LoggerConfig(loggerName, Level.FATAL, true);
                        config.addLogger(loggerName, custom);
                        changed = true;
                    } else if (existing.getLevel() != Level.FATAL) {
                        existing.setLevel(Level.FATAL);
                        changed = true;
                    }
                }
                if (changed) {
                    NomiTurboStats.hit("StartupLogSpamSilenced");
                }
            }

            if (changed) {
                ctx.updateLoggers();
            }
        } catch (Throwable ignored) {
            // Never crash startup if Log4j2 internals differ
        }
    }

    private static boolean removeDebugFileAppender(Configuration config) {
        boolean removed = false;
        LoggerConfig root = config.getRootLogger();
        if (root != null && root.getAppenders().containsKey("DebugFile")) {
            root.removeAppender("DebugFile");
            removed = true;
        }
        for (LoggerConfig lc : config.getLoggers().values()) {
            if (lc.getAppenders().containsKey("DebugFile")) {
                lc.removeAppender("DebugFile");
                removed = true;
            }
        }
        return removed;
    }
}
