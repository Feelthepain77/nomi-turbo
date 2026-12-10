package com.nomiturbo;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

public final class NomiTurboConfig {

    public static boolean assumeStaticModlist = true;
    public static boolean rebuildCache = false;
    public static boolean enableNativeEngine = true;

    // Log4j2 / Android FUSE I/O optimizations
    public static boolean disableDebugLogFile = true;
    public static boolean silenceStartupLogSpam = true;

    // HEI optimizations
    public static boolean heiSkipTooltipTree = true;
    public static boolean heiDiskTooltipCache = true;
    public static boolean heiSkipEnderIOTankRecipes = true;
    public static int heiLruCacheSize = 128;

    // Vanilla & VintageFix optimizations
    public static boolean skipVanillaSearchTree = true;
    public static boolean disableVintageFixBgItemBake = true;
    public static boolean fastFailMissingModels = true;
    public static boolean autoOptimizeVintageFixConfig = true;

    // Network & Pack-specific waste
    public static boolean killOfflineNetwork = true;
    public static boolean skipDuplicateGTWorldGen = true;
    public static boolean fixFtbLibDoubleAdvancementReload = true;

    private static boolean loaded = false;

    private NomiTurboConfig() {}

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;

        File configDir = new File("config");
        if (!configDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            configDir.mkdirs();
        }
        File file = new File(configDir, "nomiturbo.properties");
        Properties props = new Properties();

        if (file.exists()) {
            try (FileInputStream fis = new FileInputStream(file)) {
                props.load(fis);
            } catch (IOException ignored) {
            }
        }

        assumeStaticModlist = getBool(props, "assumeStaticModlist", true);
        rebuildCache = getBool(props, "rebuildCache", false);
        enableNativeEngine = getBool(props, "enableNativeEngine", true);

        disableDebugLogFile = getBool(props, "disableDebugLogFile", true);
        silenceStartupLogSpam = getBool(props, "silenceStartupLogSpam", true);

        heiSkipTooltipTree = getBool(props, "heiSkipTooltipTree", true);
        heiDiskTooltipCache = getBool(props, "heiDiskTooltipCache", true);
        heiSkipEnderIOTankRecipes = getBool(props, "heiSkipEnderIOTankRecipes", true);
        heiLruCacheSize = getInt(props, "heiLruCacheSize", 128);

        skipVanillaSearchTree = getBool(props, "skipVanillaSearchTree", true);
        disableVintageFixBgItemBake = getBool(props, "disableVintageFixBgItemBake", true);
        fastFailMissingModels = getBool(props, "fastFailMissingModels", true);
        autoOptimizeVintageFixConfig = getBool(props, "autoOptimizeVintageFixConfig", true);

        killOfflineNetwork = getBool(props, "killOfflineNetwork", true);
        skipDuplicateGTWorldGen = getBool(props, "skipDuplicateGTWorldGen", true);
        fixFtbLibDoubleAdvancementReload = getBool(props, "fixFtbLibDoubleAdvancementReload", true);

        save(file, props);
    }

    public static synchronized void clearRebuildFlag() {
        if (!rebuildCache) return;
        rebuildCache = false;
        File file = new File("config", "nomiturbo.properties");
        Properties props = new Properties();
        if (file.exists()) {
            try (FileInputStream fis = new FileInputStream(file)) {
                props.load(fis);
            } catch (IOException ignored) {
            }
        }
        props.setProperty("rebuildCache", "false");
        save(file, props);
    }

    private static void save(File file, Properties props) {
        try (FileOutputStream fos = new FileOutputStream(file)) {
            props.store(fos, "NomiTurbo v1.3 Configuration (100% AI-generated)");
        } catch (IOException ignored) {
        }
    }

    private static boolean getBool(Properties props, String key, boolean def) {
        String val = props.getProperty(key);
        if (val == null) {
            props.setProperty(key, Boolean.toString(def));
            return def;
        }
        return Boolean.parseBoolean(val.trim());
    }

    private static int getInt(Properties props, String key, int def) {
        String val = props.getProperty(key);
        if (val == null) {
            props.setProperty(key, Integer.toString(def));
            return def;
        }
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
