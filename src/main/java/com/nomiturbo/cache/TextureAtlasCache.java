package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboMod;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.client.renderer.texture.PngSizeInfo;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Full binary disk cache ("NMTA" v1) for Minecraft's stitched TextureMap atlas (4096x4096).
 *
 * Boot #1 (record): snapshots all stitched sprite UV bounds + frame-0 ARGB pixels into a
 * flat binary file asynchronously after vanilla/VintageFix finishes stitching.
 *
 * Boot #2+ (replay): verifies a 64-bit FNV-1a fingerprint over all registered sprite names
 * and mipmap level, loads the stitched pixel sheet in one sequential read, uploads the entire
 * atlas in a single TextureUtil.uploadTextureMipmap call, restores every sprite's UV bounds,
 * and reloads only the small set of animated sprites so animations keep working identically.
 */
public final class TextureAtlasCache {

    private static final int MAGIC = 0x41544D4E; // "NMTA"
    private static final int VERSION = 1;

    private TextureAtlasCache() {}

    public static File getCacheFile(String basePath) {
        String safe = (basePath == null ? "textures" : basePath).replaceAll("[^a-zA-Z0-9._-]", "_");
        return new File(CacheManager.getCacheDir(), "atlas_" + safe + ".bin");
    }

    public static long computeFingerprint(Map<String, TextureAtlasSprite> registered, int mipmapLevels) {
        List<String> keys = new ArrayList<>(registered.keySet());
        Collections.sort(keys);
        long hash = 0xcbf29ce484222325L;
        hash ^= mipmapLevels;
        hash *= 0x100000001b3L;
        hash ^= keys.size();
        hash *= 0x100000001b3L;
        for (String key : keys) {
            int len = key.length();
            for (int i = 0; i < len; i++) {
                hash ^= key.charAt(i);
                hash *= 0x100000001b3L;
            }
            hash ^= 0xff;
            hash *= 0x100000001b3L;
        }
        return hash;
    }

    public static boolean tryRestoreAtlas(
        TextureMap map,
        IResourceManager resourceManager,
        String basePath,
        int mipmapLevels,
        TextureAtlasSprite missingImage,
        Map<String, TextureAtlasSprite> mapRegisteredSprites,
        Map<String, TextureAtlasSprite> mapUploadedSprites,
        List<TextureAtlasSprite> listAnimatedSprites
    ) {
        if (!NomiTurboConfig.cacheTextureAtlas || NomiTurboConfig.rebuildCache) return false;
        if (!"textures".equals(basePath) || mapRegisteredSprites.size() < 500) return false;

        File file = getCacheFile(basePath);
        if (!file.exists() || !file.isFile() || file.length() < 64) return false;

        long startMs = System.currentTimeMillis();
        long expectedFp = computeFingerprint(mapRegisteredSprites, mipmapLevels);

        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 1 << 18))) {
            int magic = in.readInt();
            int version = in.readInt();
            long fp = in.readLong();
            int atlasW = in.readInt();
            int atlasH = in.readInt();
            int cachedMipmaps = in.readInt();
            int spriteCount = in.readInt();

            if (magic != MAGIC || version != VERSION || fp != expectedFp || cachedMipmaps != mipmapLevels) {
                NomiTurboMod.LOG.info("NomiTurbo AtlasCache mismatch (will rebuild on this boot).");
                return false;
            }
            if (atlasW <= 0 || atlasH <= 0 || atlasW > 16384 || atlasH > 16384 || spriteCount <= 0) {
                return false;
            }

            List<SpriteRecord> records = new ArrayList<>(spriteCount);
            for (int i = 0; i < spriteCount; i++) {
                String name = in.readUTF();
                int ox = in.readInt();
                int oy = in.readInt();
                int w = in.readInt();
                int h = in.readInt();
                byte flags = in.readByte();
                records.add(new SpriteRecord(name, ox, oy, w, h, (flags & 1) != 0, (flags & 2) != 0));
            }

            int pixelCount = atlasW * atlasH;
            byte[] rawBytes = new byte[pixelCount * 4];
            in.readFully(rawBytes);

            int[] pixels = new int[pixelCount];
            IntBuffer ib = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
            ib.get(pixels);
            rawBytes = null;

            // 1. Allocate GL texture and upload the entire stitched atlas in one shot
            TextureUtil.allocateTextureImpl(map.getGlTextureId(), mipmapLevels, atlasW, atlasH);
            int[][] mipData = new int[mipmapLevels + 1][];
            mipData[0] = pixels;
            if (mipmapLevels > 0) {
                mipData = TextureUtil.generateMipmapData(mipmapLevels, atlasW, mipData);
            }
            TextureUtil.uploadTextureMipmap(mipData, atlasW, atlasH, 0, 0, false, false);
            // Release big pixel arrays immediately
            mipData = null;
            pixels = null;

            // 2. Restore sprite metadata & mapUploadedSprites
            mapUploadedSprites.clear();
            listAnimatedSprites.clear();

            int animatedReloaded = 0;
            for (SpriteRecord rec : records) {
                TextureAtlasSprite sprite;
                if ("missingno".equals(rec.name)) {
                    sprite = missingImage;
                } else {
                    sprite = mapRegisteredSprites.get(rec.name);
                }
                if (sprite == null) continue;

                sprite.setIconWidth(rec.w);
                sprite.setIconHeight(rec.h);
                sprite.initSprite(atlasW, atlasH, rec.ox, rec.oy, rec.rotated);
                mapUploadedSprites.put(rec.name, sprite);

                if (rec.animated && !"missingno".equals(rec.name)) {
                    if (reloadAnimatedSprite(resourceManager, basePath, sprite, mipmapLevels, mapUploadedSprites)) {
                        listAnimatedSprites.add(sprite);
                        animatedReloaded++;
                    }
                }
            }

            // Ensure every registered sprite has at least missingImage fallback if not in uploaded map
            for (Map.Entry<String, TextureAtlasSprite> entry : mapRegisteredSprites.entrySet()) {
                if (!mapUploadedSprites.containsKey(entry.getKey())) {
                    mapUploadedSprites.put(entry.getKey(), missingImage);
                }
            }

            long elapsed = System.currentTimeMillis() - startMs;
            NomiTurboStats.hit("TextureAtlasCacheHit");
            NomiTurboMod.LOG.info(
                "NomiTurbo AtlasCache HIT: restored {}x{} atlas ({} sprites, {} animated) in {} ms!",
                atlasW, atlasH, records.size(), animatedReloaded, elapsed
            );
            return true;
        } catch (Throwable t) {
            NomiTurboMod.LOG.warn("NomiTurbo AtlasCache load failed, falling back to vanilla stitch: {}", t.toString());
            return false;
        }
    }

    private static boolean reloadAnimatedSprite(
        IResourceManager resourceManager,
        String basePath,
        TextureAtlasSprite sprite,
        int mipmapLevels,
        Map<String, TextureAtlasSprite> mapUploadedSprites
    ) {
        try {
            ResourceLocation loc = new ResourceLocation(sprite.getIconName());
            if (sprite.hasCustomLoader(resourceManager, loc)) {
                sprite.load(resourceManager, loc, rl -> mapUploadedSprites.get(rl.toString()));
                if (sprite.getFrameCount() > 0) {
                    sprite.generateMipmaps(mipmapLevels);
                    return sprite.hasAnimationMetadata();
                }
                return false;
            }
            ResourceLocation fullPath = new ResourceLocation(
                loc.getNamespace(),
                String.format("%s/%s.png", basePath, loc.getPath())
            );
            try (IResource res = resourceManager.getResource(fullPath)) {
                PngSizeInfo sizeInfo = PngSizeInfo.makeFromResource(res);
                boolean hasAnim = res.getMetadata("animation") != null;
                sprite.loadSprite(sizeInfo, hasAnim);
                sprite.loadSpriteFrames(res, mipmapLevels + 1);
                sprite.generateMipmaps(mipmapLevels);
                return sprite.hasAnimationMetadata();
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void recordAtlasAsync(
        String basePath,
        int mipmapLevels,
        TextureAtlasSprite missingImage,
        Map<String, TextureAtlasSprite> mapRegisteredSprites,
        Map<String, TextureAtlasSprite> mapUploadedSprites
    ) {
        if (!NomiTurboConfig.cacheTextureAtlas) return;
        if (!"textures".equals(basePath) || mapUploadedSprites.size() < 500) return;

        try {
            int atlasW = 0;
            int atlasH = 0;
            for (TextureAtlasSprite s : mapUploadedSprites.values()) {
                if (s == null) continue;
                int right = s.getOriginX() + s.getIconWidth();
                int bottom = s.getOriginY() + s.getIconHeight();
                if (right > atlasW) atlasW = right;
                if (bottom > atlasH) atlasH = bottom;
            }
            // Also infer exact power-of-2 sheet dimensions from missingImage UV span
            if (missingImage != null && missingImage.getMaxU() > missingImage.getMinU()) {
                int inferredW = Math.round(missingImage.getIconWidth() / (missingImage.getMaxU() - missingImage.getMinU()));
                int inferredH = Math.round(missingImage.getIconHeight() / (missingImage.getMaxV() - missingImage.getMinV()));
                if (inferredW >= atlasW && inferredW <= 16384) atlasW = inferredW;
                if (inferredH >= atlasH && inferredH <= 16384) atlasH = inferredH;
            }
            atlasW = nextPowerOfTwo(atlasW);
            atlasH = nextPowerOfTwo(atlasH);
            if (atlasW <= 0 || atlasH <= 0 || atlasW > 16384 || atlasH > 16384) return;

            final int finalW = atlasW;
            final int finalH = atlasH;
            final long fp = computeFingerprint(mapRegisteredSprites, mipmapLevels);
            final int[] sheet = new int[finalW * finalH];
            final List<SpriteRecord> records = new ArrayList<>(mapUploadedSprites.size() + 1);

            // Snapshot missingImage + all uploaded sprites synchronously BEFORE LoliASM evicts pixel data
            captureSprite("missingno", missingImage, finalW, finalH, sheet, records);
            for (Map.Entry<String, TextureAtlasSprite> entry : mapUploadedSprites.entrySet()) {
                String name = entry.getKey();
                TextureAtlasSprite s = entry.getValue();
                if (s == null || s == missingImage || "missingno".equals(name)) continue;
                captureSprite(name, s, finalW, finalH, sheet, records);
            }

            final File outFile = getCacheFile(basePath);
            Thread writer = new Thread(() -> writeCacheFile(outFile, fp, finalW, finalH, mipmapLevels, records, sheet),
                "NomiTurbo-AtlasCacheWriter");
            writer.setDaemon(true);
            writer.start();
            NomiTurboStats.hit("TextureAtlasCacheRecorded");
        } catch (Throwable t) {
            NomiTurboMod.LOG.warn("NomiTurbo AtlasCache record skipped: {}", t.toString());
        }
    }

    private static void captureSprite(
        String name,
        TextureAtlasSprite s,
        int atlasW,
        int atlasH,
        int[] sheet,
        List<SpriteRecord> records
    ) {
        if (s == null) return;
        int ox = s.getOriginX();
        int oy = s.getOriginY();
        int w = s.getIconWidth();
        int h = s.getIconHeight();
        if (w <= 0 || h <= 0) return;

        float du = s.getMaxU() - s.getMinU();
        boolean rotated = (w != h) && (Math.abs(du * atlasW - h) < Math.abs(du * atlasW - w));
        boolean animated = s.hasAnimationMetadata();
        records.add(new SpriteRecord(name, ox, oy, w, h, rotated, animated));

        if (s.getFrameCount() > 0) {
            int[][] frame0 = s.getFrameTextureData(0);
            if (frame0 != null && frame0.length > 0 && frame0[0] != null) {
                int[] src = frame0[0];
                if (src.length >= w * h) {
                    for (int y = 0; y < h; y++) {
                        int dstY = oy + y;
                        if (dstY < 0 || dstY >= atlasH) continue;
                        int copyW = Math.min(w, atlasW - ox);
                        if (copyW > 0 && ox >= 0) {
                            System.arraycopy(src, y * w, sheet, dstY * atlasW + ox, copyW);
                        }
                    }
                }
            }
        }
    }

    private static void writeCacheFile(
        File outFile,
        long fp,
        int atlasW,
        int atlasH,
        int mipmapLevels,
        List<SpriteRecord> records,
        int[] sheet
    ) {
        File tmp = new File(outFile.getParentFile(), outFile.getName() + ".tmp");
        try {
            File parent = outFile.getParentFile();
            if (parent != null && !parent.exists()) {
                //noinspection ResultOfMethodCallIgnored
                parent.mkdirs();
            }
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(tmp), 1 << 18))) {
                out.writeInt(MAGIC);
                out.writeInt(VERSION);
                out.writeLong(fp);
                out.writeInt(atlasW);
                out.writeInt(atlasH);
                out.writeInt(mipmapLevels);
                out.writeInt(records.size());
                for (SpriteRecord rec : records) {
                    out.writeUTF(rec.name);
                    out.writeInt(rec.ox);
                    out.writeInt(rec.oy);
                    out.writeInt(rec.w);
                    out.writeInt(rec.h);
                    byte flags = (byte) ((rec.rotated ? 1 : 0) | (rec.animated ? 2 : 0));
                    out.writeByte(flags);
                }
                // Write pixels in 256KB chunks to keep memory flat
                byte[] chunk = new byte[1 << 18];
                ByteBuffer bb = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN);
                int idx = 0;
                int total = sheet.length;
                while (idx < total) {
                    int n = Math.min(chunk.length / 4, total - idx);
                    bb.clear();
                    for (int i = 0; i < n; i++) {
                        bb.putInt(sheet[idx + i]);
                    }
                    out.write(chunk, 0, n * 4);
                    idx += n;
                }
            }
            if (outFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                outFile.delete();
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(outFile);
            NomiTurboMod.LOG.info("NomiTurbo AtlasCache saved {}x{} ({} sprites) to {}", atlasW, atlasH, records.size(), outFile.getName());
        } catch (Throwable t) {
            NomiTurboMod.LOG.warn("NomiTurbo AtlasCache write failed: {}", t.toString());
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
    }

    private static int nextPowerOfTwo(int v) {
        if (v <= 1) return 1;
        int p = 1;
        while (p < v && p < 16384) p <<= 1;
        return p;
    }

    private static final class SpriteRecord {
        final String name;
        final int ox, oy, w, h;
        final boolean rotated;
        final boolean animated;

        SpriteRecord(String name, int ox, int oy, int w, int h, boolean rotated, boolean animated) {
            this.name = name;
            this.ox = ox;
            this.oy = oy;
            this.w = w;
            this.h = h;
            this.rotated = rotated;
            this.animated = animated;
        }
    }
}
