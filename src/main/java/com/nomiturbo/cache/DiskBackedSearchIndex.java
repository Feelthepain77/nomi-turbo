package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboMod;
import com.nomiturbo.nativeengine.NativeBridge;

import java.io.File;

public final class DiskBackedSearchIndex implements AutoCloseable {

    private final File indexFile;
    private final LruQueryCache lru;
    private long nativeHandle = 0L;
    private JavaFallbackIndex fallback;

    public DiskBackedSearchIndex(String cacheName) {
        this.indexFile = CacheManager.getCacheFile(cacheName);
        this.lru = new LruQueryCache(NomiTurboConfig.heiLruCacheSize);
    }

    public boolean hasValidCache() {
        return CacheManager.isCacheValid(indexFile);
    }

    public boolean buildAndOpen(String[] entries) {
        close();
        long t0 = System.nanoTime();
        boolean built = NativeBridge.isAvailable()
            ? NativeBridge.nativeCreateIndex(indexFile.getAbsolutePath(), entries)
            : JavaFallbackIndex.write(indexFile, entries);

        if (!built) {
            NomiTurboMod.LOG.error("Failed to write disk search index: {}", indexFile.getName());
            return false;
        }
        long ms = (System.nanoTime() - t0) / 1_000_000L;
        NomiTurboMod.LOG.info("Built disk search index {} ({} entries) in {} ms",
            indexFile.getName(), entries.length, ms);
        return openExisting();
    }

    public boolean openExisting() {
        close();
        if (!indexFile.exists()) return false;

        if (NativeBridge.isAvailable()) {
            nativeHandle = NativeBridge.nativeOpenIndex(indexFile.getAbsolutePath());
            if (nativeHandle != 0L) return true;
        }
        fallback = new JavaFallbackIndex();
        return fallback.open(indexFile);
    }

    public int[] query(String queryStr, int maxResults) {
        if (queryStr == null || queryStr.isEmpty()) return new int[0];
        int[] cached = lru.get(queryStr);
        if (cached != null) return cached;

        int[] result;
        if (nativeHandle != 0L) {
            result = NativeBridge.nativeQueryIndex(nativeHandle, queryStr, maxResults);
        } else if (fallback != null) {
            result = fallback.query(queryStr, maxResults);
        } else {
            return new int[0];
        }

        lru.put(queryStr, result);
        return result;
    }

    @Override
    public void close() {
        lru.clear();
        if (nativeHandle != 0L) {
            NativeBridge.nativeCloseIndex(nativeHandle);
            nativeHandle = 0L;
        }
        if (fallback != null) {
            fallback.close();
            fallback = null;
        }
    }
}
