package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboConfig;

import java.io.File;
import java.util.Arrays;

public final class CacheManager {

    private static final File CACHE_DIR = new File("config/nomiturbo/cache");
    private static volatile boolean initialized = false;
    private static volatile long cachedModsFingerprint = 0L;

    private CacheManager() {}

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;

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

    public static File getCacheDir() {
        if (!CACHE_DIR.exists()) {
            //noinspection ResultOfMethodCallIgnored
            CACHE_DIR.mkdirs();
        }
        return CACHE_DIR;
    }

    public static File getCacheFile(String name) {
        return new File(getCacheDir(), name);
    }

    public static boolean isCacheValid(File file) {
        return !NomiTurboConfig.rebuildCache && file.exists() && file.length() > 16;
    }

    /**
     * Fast 64-bit FNV-1a fingerprint over the mods/ directory (sorted filenames + file sizes).
     * When assumeStaticModlist=true, caches stay valid until mods are added/removed/resized
     * or rebuildCache=true is set.
     */
    public static long getModsFingerprint() {
        long fp = cachedModsFingerprint;
        if (fp != 0L) return fp;

        long hash = 0xcbf29ce484222325L;
        File modsDir = new File("mods");
        File[] files = modsDir.isDirectory() ? modsDir.listFiles() : null;
        if (files != null) {
            Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
            for (File f : files) {
                if (!f.isFile()) continue;
                String name = f.getName();
                for (int i = 0; i < name.length(); i++) {
                    hash ^= name.charAt(i);
                    hash *= 0x100000001b3L;
                }
                long len = f.length();
                hash ^= len;
                hash *= 0x100000001b3L;
            }
        }
        if (hash == 0L) hash = 1L;
        cachedModsFingerprint = hash;
        return hash;
    }
}
