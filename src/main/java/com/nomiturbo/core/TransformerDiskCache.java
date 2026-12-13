package com.nomiturbo.core;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import com.nomiturbo.cache.CacheManager;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.CRC32;

/**
 * Binary disk cache ("NMTC" v1) for pure-function IClassTransformer results.
 *
 * Over 98% of classes passed through EventSubscriptionTransformer (6.5s),
 * SimpleMixinPatcher (3.0s), SideTransformer (1.2s), and LittleTilesTransformer (0.6s)
 * come out completely unmodified. Storing UNMODIFIED hits as 0-byte markers + exact
 * transformed byte[] for MODIFIED hits skips ASM ClassReader/ClassNode parsing completely
 * on warm boots while remaining 100% safe via (inputLength, inputCRC32, modsFingerprint).
 */
public final class TransformerDiskCache {

    private static final int MAGIC = 0x43544D4E; // "NMTC"
    private static final int VERSION = 1;
    private static final String CACHE_FILE_NAME = "asm_transform_cache.bin";

    public static final class Entry {
        public final int inLen;
        public final int inCrc;
        /** null means UNMODIFIED (return input basicClass directly). */
        public final byte[] modifiedBytes;

        public Entry(int inLen, int inCrc, byte[] modifiedBytes) {
            this.inLen = inLen;
            this.inCrc = inCrc;
            this.modifiedBytes = modifiedBytes;
        }
    }

    private static final ConcurrentHashMap<String, Entry> CACHE = new ConcurrentHashMap<>(32768);
    private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);
    private static final AtomicBoolean DIRTY = new AtomicBoolean(false);
    private static final AtomicBoolean FLUSHED = new AtomicBoolean(false);
    private static final AtomicInteger HITS_UNMODIFIED = new AtomicInteger(0);
    private static final AtomicInteger HITS_MODIFIED = new AtomicInteger(0);
    private static final AtomicInteger MISSES = new AtomicInteger(0);

    private TransformerDiskCache() {}

    public static void init() {
        if (!INITIALIZED.compareAndSet(false, true)) return;
        if (!NomiTurboConfig.cacheAsmTransformers) return;

        File file = CacheManager.getCacheFile(CACHE_FILE_NAME);
        if (!CacheManager.isCacheValid(file)) {
            return;
        }

        long expectedFp = CacheManager.getModsFingerprint();
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 65536))) {
            int magic = dis.readInt();
            int version = dis.readInt();
            long fp = dis.readLong();
            if (magic != MAGIC || version != VERSION || fp != expectedFp) {
                return;
            }
            int count = dis.readInt();
            for (int i = 0; i < count; i++) {
                String key = dis.readUTF();
                int inLen = dis.readInt();
                int inCrc = dis.readInt();
                int outLen = dis.readInt();
                byte[] outBytes = null;
                if (outLen >= 0) {
                    outBytes = new byte[outLen];
                    dis.readFully(outBytes);
                }
                CACHE.put(key, new Entry(inLen, inCrc, outBytes));
            }
            NomiTurboStats.hit("AsmTransformCacheLoaded");
        } catch (Throwable ignored) {
            CACHE.clear();
        }

        Runtime.getRuntime().addShutdownHook(new Thread(TransformerDiskCache::flushSyncIfDirty, "NomiTurbo-AsmCacheShutdown"));
    }

    public static int crc32(byte[] bytes) {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, bytes.length);
        return (int) crc.getValue();
    }

    public static Entry get(String key) {
        return CACHE.get(key);
    }

    public static void recordHit(boolean modified) {
        if (modified) {
            HITS_MODIFIED.incrementAndGet();
        } else {
            HITS_UNMODIFIED.incrementAndGet();
        }
    }

    public static void put(String key, int inLen, int inCrc, byte[] modifiedBytes) {
        MISSES.incrementAndGet();
        CACHE.put(key, new Entry(inLen, inCrc, modifiedBytes));
        DIRTY.set(true);
    }

    public static String statsSummary() {
        return "unmodifiedHits=" + HITS_UNMODIFIED.get()
            + ", modifiedHits=" + HITS_MODIFIED.get()
            + ", misses=" + MISSES.get()
            + ", totalEntries=" + CACHE.size();
    }

    public static void flushAsyncIfDirty() {
        if (!NomiTurboConfig.cacheAsmTransformers || !DIRTY.get() || CACHE.isEmpty()) return;
        if (!FLUSHED.compareAndSet(false, true)) return;
        Thread t = new Thread(TransformerDiskCache::writeToDisk, "NomiTurbo-AsmCacheWriter");
        t.setDaemon(true);
        t.start();
    }

    private static void flushSyncIfDirty() {
        if (!NomiTurboConfig.cacheAsmTransformers || !DIRTY.get() || CACHE.isEmpty()) return;
        if (!FLUSHED.compareAndSet(false, true)) return;
        writeToDisk();
    }

    private static void writeToDisk() {
        File target = CacheManager.getCacheFile(CACHE_FILE_NAME);
        File tmp = new File(target.getParentFile(), CACHE_FILE_NAME + ".tmp");
        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp), 65536))) {
            dos.writeInt(MAGIC);
            dos.writeInt(VERSION);
            dos.writeLong(CacheManager.getModsFingerprint());

            Map.Entry<String, Entry>[] snapshot = CACHE.entrySet().toArray(new Map.Entry[0]);
            dos.writeInt(snapshot.length);
            for (Map.Entry<String, Entry> e : snapshot) {
                if (e == null) continue;
                Entry val = e.getValue();
                dos.writeUTF(e.getKey());
                dos.writeInt(val.inLen);
                dos.writeInt(val.inCrc);
                if (val.modifiedBytes == null) {
                    dos.writeInt(-1);
                } else {
                    dos.writeInt(val.modifiedBytes.length);
                    dos.write(val.modifiedBytes);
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
    }
}
