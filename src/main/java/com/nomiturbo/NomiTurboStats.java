package com.nomiturbo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tracks exactly which Mixin hooks actually fired during startup so users can
 * verify every optimization in latest.log at a glance.
 */
public final class NomiTurboStats {

    private static final ConcurrentHashMap<String, AtomicInteger> HITS = new ConcurrentHashMap<>();

    private NomiTurboStats() {}

    public static void hit(String hookName) {
        HITS.computeIfAbsent(hookName, k -> new AtomicInteger()).incrementAndGet();
    }

    public static String summary() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, AtomicInteger> e : HITS.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.getKey()).append('=').append(e.getValue().get());
        }
        return sb.length() == 0 ? "none" : sb.toString();
    }
}
