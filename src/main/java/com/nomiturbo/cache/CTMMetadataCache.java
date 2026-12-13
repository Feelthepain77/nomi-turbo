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
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Negative disk cache ("NMCM" v1) for Chisel CTM's ResourceUtil.getMetadata(ResourceLocation).
 *
 * Over 99% of Minecraft's 15,600+ stitched sprites have no CTM .mcmeta section, yet CTM
 * performs a JAR/FUSE resource lookup and JSON metadata check on every single sprite during
 * TextureMap.registerSprite (accounting for ~4s of stitch time and ~4.5s of SpriteCache replay).
 * Caching known-empty ResourceLocations eliminates thousands of redundant Android FUSE reads.
 */
public final class CTMMetadataCache {

    private static final int MAGIC = 0x4D434D4E; // "NMCM"
    private static final int VERSION = 1;
    private static final String FILE_NAME = "ctm_empty_meta.bin";

    private static final Set<String> EMPTY_LOCATIONS = ConcurrentHashMap.newKeySet(16384);
    private static final AtomicBoolean LOADED = new AtomicBoolean(false);
    private static final AtomicBoolean DIRTY = new AtomicBoolean(false);
    private static final AtomicBoolean FLUSHED = new AtomicBoolean(false);

    private CTMMetadataCache() {}

    public static void ensureLoaded() {
        if (!LOADED.compareAndSet(false, true)) return;
        if (!NomiTurboConfig.cacheCtmMetadata) return;

        File file = CacheManager.getCacheFile(FILE_NAME);
        if (!CacheManager.isCacheValid(file)) return;

        long expectedFp = CacheManager.getModsFingerprint();
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 32768))) {
            int magic = dis.readInt();
            int version = dis.readInt();
            long fp = dis.readLong();
            if (magic != MAGIC || version != VERSION || fp != expectedFp) {
                return;
            }
            int count = dis.readInt();
            for (int i = 0; i < count; i++) {
                EMPTY_LOCATIONS.add(dis.readUTF());
            }
            if (!EMPTY_LOCATIONS.isEmpty()) {
                NomiTurboStats.hit("CTMMetadataCacheLoaded");
            }
        } catch (Throwable ignored) {
            EMPTY_LOCATIONS.clear();
        }
    }

    public static boolean isKnownEmpty(String locationKey) {
        if (!NomiTurboConfig.cacheCtmMetadata || locationKey == null) return false;
        ensureLoaded();
        if (EMPTY_LOCATIONS.contains(locationKey)) {
            NomiTurboStats.hit("CTMMetadataNegHit");
            return true;
        }
        return false;
    }

    public static void markEmpty(String locationKey) {
        if (!NomiTurboConfig.cacheCtmMetadata || locationKey == null) return;
        ensureLoaded();
        if (EMPTY_LOCATIONS.add(locationKey)) {
            DIRTY.set(true);
        }
    }

    public static void flushAsyncIfDirty() {
        if (!NomiTurboConfig.cacheCtmMetadata || !DIRTY.get() || EMPTY_LOCATIONS.isEmpty()) return;
        if (!FLUSHED.compareAndSet(false, true)) return;

        Thread t = new Thread(() -> {
            File target = CacheManager.getCacheFile(FILE_NAME);
            File tmp = new File(target.getParentFile(), FILE_NAME + ".tmp");
            try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp), 32768))) {
                dos.writeInt(MAGIC);
                dos.writeInt(VERSION);
                dos.writeLong(CacheManager.getModsFingerprint());
                String[] snapshot = EMPTY_LOCATIONS.toArray(new String[0]);
                dos.writeInt(snapshot.length);
                for (String s : snapshot) {
                    if (s != null) {
                        dos.writeUTF(s);
                    }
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
            DIRTY.set(false);
        }, "NomiTurbo-CTMMetaWriter");
        t.setDaemon(true);
        t.start();
    }
}
