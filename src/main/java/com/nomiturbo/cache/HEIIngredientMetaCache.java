package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboMod;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deterministic key-based binary disk cache (NMHM v1) for HEI ingredient OreDict sets.
 * Keyed by registryName + metadata + NBT hash (never positional) so it cannot desync
 * across launches. Records once on Boot #1 and replays directly from disk on Boot #2+.
 */
public final class HEIIngredientMetaCache {

    private static final int MAGIC = 0x4E4D484D; // "NMHM"
    private static final int VERSION = 1;

    private static volatile boolean initialized = false;
    private static volatile boolean replaying = false;
    private static volatile boolean dirty = false;

    private static final ConcurrentHashMap<String, Set<String>> OREDICT_MAP = new ConcurrentHashMap<>(32768);

    private HEIIngredientMetaCache() {}

    public static File getCacheFile() {
        return new File(CacheManager.getCacheDir(), "hei_oredict_meta.bin");
    }

    public static synchronized void prepareBeforeHeiStart() {
        if (initialized || !NomiTurboConfig.heiDiskMetaCache) {
            return;
        }
        initialized = true;
        File file = getCacheFile();
        if (!CacheManager.isCacheValid(file)) {
            replaying = false;
            return;
        }
        long t0 = System.nanoTime();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 65536))) {
            int magic = in.readInt();
            int ver = in.readInt();
            if (magic != MAGIC || ver != VERSION) {
                replaying = false;
                return;
            }
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                String key = in.readUTF();
                int len = in.readUnsignedShort();
                if (len == 0) {
                    OREDICT_MAP.put(key, Collections.emptySet());
                } else {
                    Set<String> set = new HashSet<>(len * 2);
                    for (int j = 0; j < len; j++) {
                        set.add(in.readUTF());
                    }
                    OREDICT_MAP.put(key, Collections.unmodifiableSet(set));
                }
            }
            replaying = true;
            NomiTurboStats.hit("HEIMetaCacheLoaded");
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            NomiTurboMod.LOG.info("Loaded {} cached HEI ingredient OreDict entries from disk in {} ms.", count, ms);
        } catch (Throwable t) {
            OREDICT_MAP.clear();
            replaying = false;
            NomiTurboMod.LOG.warn("Failed to read HEI meta cache, will rebuild: {}", t.toString());
        }
    }

    public static String computeKey(Object ingredient) {
        if (ingredient instanceof ItemStack) {
            ItemStack stack = (ItemStack) ingredient;
            if (stack.isEmpty()) {
                return null;
            }
            Item item = stack.getItem();
            ResourceLocation rl = item.getRegistryName();
            if (rl == null) {
                return null;
            }
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null || tag.getSize() == 0) {
                return "i:" + rl.toString() + "@" + stack.getMetadata();
            }
            return "i:" + rl.toString() + "@" + stack.getMetadata() + "#" + tag.toString().hashCode();
        }
        if (ingredient instanceof FluidStack) {
            FluidStack fs = (FluidStack) ingredient;
            Fluid fluid = fs.getFluid();
            if (fluid == null) {
                return null;
            }
            if (fs.tag == null || fs.tag.getSize() == 0) {
                return "f:" + fluid.getName();
            }
            return "f:" + fluid.getName() + "#" + fs.tag.toString().hashCode();
        }
        return null;
    }

    public static Set<String> getCachedOreDict(String key) {
        if (!replaying || key == null) {
            return null;
        }
        return OREDICT_MAP.get(key);
    }

    public static void recordOreDict(String key, Collection<String> values) {
        if (key == null || values == null || replaying) {
            return;
        }
        Set<String> copy = values.isEmpty()
            ? Collections.emptySet()
            : Collections.unmodifiableSet(new HashSet<>(values));
        OREDICT_MAP.put(key, copy);
        dirty = true;
    }

    public static void flushAsyncIfRecording() {
        if (!NomiTurboConfig.heiDiskMetaCache || replaying || !dirty || OREDICT_MAP.isEmpty()) {
            return;
        }
        dirty = false;
        final File outFile = getCacheFile();
        final Map<String, Set<String>> snapshot = new ConcurrentHashMap<>(OREDICT_MAP);
        Thread writer = new Thread(() -> {
            long t0 = System.nanoTime();
            File tmp = new File(outFile.getParentFile(), outFile.getName() + ".tmp");
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp), 65536))) {
                out.writeInt(MAGIC);
                out.writeInt(VERSION);
                out.writeInt(snapshot.size());
                for (Map.Entry<String, Set<String>> e : snapshot.entrySet()) {
                    out.writeUTF(e.getKey());
                    Set<String> set = e.getValue();
                    int n = Math.min(set.size(), 65535);
                    out.writeShort(n);
                    int written = 0;
                    for (String s : set) {
                        if (written++ >= n) break;
                        out.writeUTF(s != null ? s : "");
                    }
                }
                out.flush();
                if (outFile.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    outFile.delete();
                }
                //noinspection ResultOfMethodCallIgnored
                tmp.renameTo(outFile);
                NomiTurboStats.hit("HEIMetaCacheSaved");
                long ms = (System.nanoTime() - t0) / 1_000_000L;
                NomiTurboMod.LOG.info("Saved {} HEI ingredient OreDict entries to disk in {} ms.", snapshot.size(), ms);
            } catch (Throwable t) {
                NomiTurboMod.LOG.warn("Failed to write HEI meta cache: {}", t.toString());
            }
        }, "NomiTurbo-HEIMetaWriter");
        writer.setDaemon(true);
        writer.start();
    }
}
