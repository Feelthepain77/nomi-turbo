package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboMod;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Collection;

/**
 * Binary disk cache ("NMVF" v1) for VintageFix's 35,622-sprite discovery pass across 180 mod JARs.
 * Saves ~4.4s of slow Android FUSE ZIP walking on every launch under a static modlist.
 */
public final class VintageFixSpriteCache {

    private static final int MAGIC = 0x46564D4E; // "NMVF"
    private static final int VERSION = 1;

    private VintageFixSpriteCache() {}

    public static File getCacheFile() {
        return new File(CacheManager.getCacheDir(), "vf_sprites.bin");
    }

    public static boolean tryReplayInto(TextureMap map) {
        if (!NomiTurboConfig.cacheVintageFixSprites || NomiTurboConfig.rebuildCache) return false;
        File file = getCacheFile();
        if (!file.exists() || !file.isFile() || file.length() < 16) return false;

        long startMs = System.currentTimeMillis();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 65536))) {
            int magic = in.readInt();
            int version = in.readInt();
            int count = in.readInt();
            if (magic != MAGIC || version != VERSION || count <= 0 || count > 200000) {
                return false;
            }
            for (int i = 0; i < count; i++) {
                String loc = in.readUTF();
                map.registerSprite(new ResourceLocation(loc));
            }
            long elapsed = System.currentTimeMillis() - startMs;
            NomiTurboStats.hit("VintageFixSpriteCacheHit");
            NomiTurboMod.LOG.info("NomiTurbo SpriteCache HIT: replayed {} sprites in {} ms (skipped JAR crawl)!", count, elapsed);
            return true;
        } catch (Throwable t) {
            NomiTurboMod.LOG.warn("NomiTurbo SpriteCache replay failed: {}", t.toString());
            return false;
        }
    }

    public static void saveSprites(Collection<String> spriteNames) {
        if (!NomiTurboConfig.cacheVintageFixSprites || spriteNames == null || spriteNames.isEmpty()) return;
        File outFile = getCacheFile();
        File tmp = new File(outFile.getParentFile(), outFile.getName() + ".tmp");
        try {
            File parent = outFile.getParentFile();
            if (parent != null && !parent.exists()) {
                //noinspection ResultOfMethodCallIgnored
                parent.mkdirs();
            }
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp), 65536))) {
                out.writeInt(MAGIC);
                out.writeInt(VERSION);
                out.writeInt(spriteNames.size());
                for (String name : spriteNames) {
                    out.writeUTF(name);
                }
            }
            if (outFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                outFile.delete();
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(outFile);
            NomiTurboStats.hit("VintageFixSpriteCacheRecorded");
            NomiTurboMod.LOG.info("NomiTurbo SpriteCache saved {} sprites to {}", spriteNames.size(), outFile.getName());
        } catch (Throwable t) {
            NomiTurboMod.LOG.warn("NomiTurbo SpriteCache write failed: {}", t.toString());
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
    }
}
