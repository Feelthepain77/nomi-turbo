package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboMod;
import com.nomiturbo.nativeengine.NativeBridge;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Disk-backed sequential cache for HEI IngredientListElement.getTooltipStrings().
 * On Launch 1 (when heiSkipTooltipTree=false), records tooltip sets and writes:
 *   1) hei_tooltips.bin  (for instant replay into HEI without 30,000 ItemStack.getTooltip calls)
 *   2) hei_tooltip.nmti  (off-heap C++17 mmap trigram index for native search queries)
 */
public final class HEITooltipCache {

    private static final int MAGIC = 0x48454954; // "HEIT"
    private static final int VERSION = 1;

    private static boolean initialized = false;
    private static boolean replayMode = false;
    private static List<Set<String>> loadedSets = null;
    private static int replayCursor = 0;

    private static List<Set<String>> recordedSets = null;

    private HEITooltipCache() {}

    public static synchronized void ensureInitialized() {
        if (initialized) return;
        initialized = true;

        File bin = CacheManager.getCacheFile("hei_tooltips.bin");
        if (CacheManager.isCacheValid(bin) && loadFromDisk(bin)) {
            replayMode = true;
            replayCursor = 0;
            NomiTurboMod.LOG.info("Loaded {} cached HEI tooltip sets from disk (skipping ItemStack.getTooltip).", loadedSets.size());
        } else {
            replayMode = false;
            recordedSets = new ArrayList<>(32768);
        }
    }

    public static boolean isReplaying() {
        ensureInitialized();
        return replayMode && loadedSets != null && replayCursor < loadedSets.size();
    }

    public static Set<String> nextReplayedSet() {
        if (loadedSets == null || replayCursor >= loadedSets.size()) {
            return Collections.emptySet();
        }
        return loadedSets.get(replayCursor++);
    }

    public static void recordSet(Collection<String> strings) {
        if (recordedSets == null) return;
        if (strings == null || strings.isEmpty()) {
            recordedSets.add(Collections.emptySet());
        } else {
            recordedSets.add(new HashSet<>(strings));
        }
    }

    public static synchronized void flushIfRecording() {
        if (loadedSets != null) {
            // Free replay memory once HEI finishes startup!
            loadedSets = null;
        }
        if (recordedSets == null || recordedSets.isEmpty()) return;

        File bin = CacheManager.getCacheFile("hei_tooltips.bin");
        File tmp = new File(bin.getAbsolutePath() + ".tmp");
        long t0 = System.nanoTime();

        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp), 65536))) {
            dos.writeInt(MAGIC);
            dos.writeInt(VERSION);
            dos.writeInt(recordedSets.size());
            for (Set<String> set : recordedSets) {
                dos.writeInt(set.size());
                for (String s : set) {
                    dos.writeUTF(s != null ? s : "");
                }
            }
            dos.flush();
        } catch (IOException e) {
            NomiTurboMod.LOG.warn("Failed to write HEI tooltip cache: {}", e.toString());
            recordedSets = null;
            return;
        }

        if (bin.exists()) {
            //noinspection ResultOfMethodCallIgnored
            bin.delete();
        }
        if (tmp.renameTo(bin)) {
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            NomiTurboMod.LOG.info("Wrote HEI tooltip cache ({} items, {} bytes) in {} ms",
                recordedSets.size(), bin.length(), ms);
        }

        // Also build the C++17 NMTI off-heap trigram index if native engine is active
        if (NativeBridge.isAvailable()) {
            String[] flat = new String[recordedSets.size()];
            for (int i = 0; i < recordedSets.size(); i++) {
                Set<String> set = recordedSets.get(i);
                if (set.isEmpty()) {
                    flat[i] = "";
                } else {
                    StringBuilder sb = new StringBuilder();
                    for (String s : set) {
                        if (sb.length() > 0) sb.append(' ');
                        sb.append(s);
                    }
                    flat[i] = sb.toString();
                }
            }
            File nmti = CacheManager.getCacheFile("hei_tooltip.nmti");
            NativeBridge.nativeCreateIndex(nmti.getAbsolutePath(), flat);
        }

        recordedSets = null;
    }

    private static boolean loadFromDisk(File file) {
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 65536))) {
            if (dis.readInt() != MAGIC || dis.readInt() != VERSION) return false;
            int count = dis.readInt();
            List<Set<String>> list = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                int sz = dis.readInt();
                if (sz == 0) {
                    list.add(Collections.emptySet());
                } else {
                    Set<String> set = new HashSet<>(sz * 2);
                    for (int j = 0; j < sz; j++) {
                        set.add(dis.readUTF());
                    }
                    list.add(set);
                }
            }
            loadedSets = list;
            return true;
        } catch (IOException e) {
            NomiTurboMod.LOG.warn("Failed to read HEI tooltip cache: {}", e.toString());
            return false;
        }
    }
}
