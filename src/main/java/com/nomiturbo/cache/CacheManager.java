package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboConfig;

import java.io.File;

public final class CacheManager {

    private static final File CACHE_DIR = new File("config/nomiturbo/cache");

    private CacheManager() {}

    public static void init() {
        if (!CACHE_DIR.exists()) {
            //noinspection ResultOfMethodCallIgnored
            CACHE_DIR.mkdirs();
        }
        if (NomiTurboConfig.rebuildCache) {
            File[] files = CACHE_DIR.listFiles();
            if (files != null) {
                for (File f : files) {
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                }
            }
        }
    }

    public static File getCacheFile(String name) {
        if (!CACHE_DIR.exists()) {
            //noinspection ResultOfMethodCallIgnored
            CACHE_DIR.mkdirs();
        }
        return new File(CACHE_DIR, name);
    }

    public static boolean isCacheValid(File file) {
        return !NomiTurboConfig.rebuildCache && file.exists() && file.length() > 16;
    }
}
