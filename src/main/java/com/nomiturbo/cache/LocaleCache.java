package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Binary disk cache ("NMLC" v1) for Minecraft's merged Locale translation table.
 * Eliminates opening and parsing 170+ mod .lang files over Android FUSE on every
 * resource reload when the mod list and active language list are unchanged.
 */
public final class LocaleCache {

    private static final int MAGIC = 0x434C4D4E; // "NMLC"
    private static final int VERSION = 1;

    private LocaleCache() {}

    public static final class LoadedLocale {
        public final Map<String, String> entries;
        public final boolean unicode;

        public LoadedLocale(Map<String, String> entries, boolean unicode) {
            this.entries = entries;
            this.unicode = unicode;
        }
    }

    private static String langKey(List<String> languages) {
        if (languages == null || languages.isEmpty()) return "default";
        StringBuilder sb = new StringBuilder();
        for (String lang : languages) {
            if (sb.length() > 0) sb.append('_');
            sb.append(lang.replaceAll("[^a-zA-Z0-9_-]", "_"));
        }
        return sb.toString();
    }

    public static LoadedLocale tryLoad(List<String> languages) {
        if (!NomiTurboConfig.cacheLocaleData) return null;
        File file = CacheManager.getCacheFile("locale_" + langKey(languages) + ".bin");
        if (!CacheManager.isCacheValid(file)) return null;

        long expectedFp = CacheManager.getModsFingerprint();
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 65536))) {
            int magic = dis.readInt();
            int version = dis.readInt();
            long fp = dis.readLong();
            if (magic != MAGIC || version != VERSION || fp != expectedFp) {
                return null;
            }
            boolean unicode = dis.readBoolean();
            int count = dis.readInt();
            Map<String, String> map = new HashMap<>(Math.max(16, (int) (count / 0.75f) + 1));
            for (int i = 0; i < count; i++) {
                String k = dis.readUTF();
                String v = dis.readUTF();
                map.put(k, v);
            }
            if (map.size() < 500) {
                return null;
            }
            NomiTurboStats.hit("LocaleCacheHit");
            return new LoadedLocale(map, unicode);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void saveAsync(List<String> languages, Map<String, String> properties, boolean unicode) {
        if (!NomiTurboConfig.cacheLocaleData || properties == null || properties.size() < 500) return;
        final String key = langKey(languages);
        final Map<String, String> copy = new HashMap<>(properties);
        Thread t = new Thread(() -> {
            File target = CacheManager.getCacheFile("locale_" + key + ".bin");
            File tmp = new File(target.getParentFile(), "locale_" + key + ".bin.tmp");
            try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp), 65536))) {
                dos.writeInt(MAGIC);
                dos.writeInt(VERSION);
                dos.writeLong(CacheManager.getModsFingerprint());
                dos.writeBoolean(unicode);
                dos.writeInt(copy.size());
                for (Map.Entry<String, String> e : copy.entrySet()) {
                    String k = e.getKey();
                    String v = e.getValue();
                    dos.writeUTF(k == null ? "" : k);
                    dos.writeUTF(v == null ? "" : v);
                }
                dos.flush();
            } catch (Throwable ignored) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                return;
            }
            if (target.exists()) {
                //noinspection ResultOfMethodCallIgnored
                target.delete();
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(target);
        }, "NomiTurbo-LocaleCacheWriter");
        t.setDaemon(true);
        t.start();
    }
}
