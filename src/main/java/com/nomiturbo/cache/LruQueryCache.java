package com.nomiturbo.cache;

import java.util.LinkedHashMap;
import java.util.Map;

public final class LruQueryCache {

    private final int maxEntries;
    private final LinkedHashMap<String, int[]> map;

    public LruQueryCache(int maxEntries) {
        this.maxEntries = Math.max(16, maxEntries);
        this.map = new LinkedHashMap<String, int[]>(this.maxEntries, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, int[]> eldest) {
                return size() > LruQueryCache.this.maxEntries;
            }
        };
    }

    public synchronized int[] get(String key) {
        return map.get(key);
    }

    public synchronized void put(String key, int[] value) {
        map.put(key, value);
    }

    public synchronized void clear() {
        map.clear();
    }
}
