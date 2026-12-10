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

    public static boolean heiDiskCache = true;
    public static int heiLruCacheSize = 128;

    public static boolean killOfflineNetwork = true;
    public static boolean fastFailMissingModels = true;
    public static boolean oreDictBinaryCache = true;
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
        heiDiskCache = getBool(props, "heiDiskCache", true);
        heiLruCacheSize = getInt(props, "heiLruCacheSize", 128);
        killOfflineNetwork = getBool(props, "killOfflineNetwork", true);
        fastFailMissingModels = getBool(props, "fastFailMissingModels", true);
        oreDictBinaryCache = getBool(props, "oreDictBinaryCache", true);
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
            props.store(fos, "NomiTurbo v1 Configuration (100% AI-generated)");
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
