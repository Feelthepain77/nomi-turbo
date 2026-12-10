package com.nomiturbo.mixin.late;

import com.nomiturbo.cache.VintageFixSpriteCache;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraftforge.client.event.TextureStitchEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Caches the sprite names registered by VintageFixClient#collectTextures(TextureStitchEvent.Pre)
 * so subsequent boots replay them in ~15ms instead of crawling 180 JARs over Android FUSE (~4.4s).
 */
@Pseudo
@Mixin(targets = "org.embeddedt.vintagefix.VintageFixClient", remap = false)
public abstract class MixinVintageFixSpriteCache {

    @Unique
    private Set<String> nomiturbo$beforeSprites = null;

    @Unique
    private boolean nomiturbo$replayed = false;

    @Inject(method = "collectTextures", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$tryReplaySpriteList(TextureStitchEvent.Pre event, CallbackInfo ci) {
        this.nomiturbo$replayed = false;
        this.nomiturbo$beforeSprites = null;
        if (event == null || event.getMap() == null) return;

        TextureMap map = event.getMap();
        if (VintageFixSpriteCache.tryReplayInto(map)) {
            this.nomiturbo$replayed = true;
            ci.cancel();
            return;
        }

        // Cache miss: snapshot existing sprites before VintageFix runs so we save only what it adds
        Map<String, TextureAtlasSprite> reg = nomiturbo$getRegisteredMap(map);
        if (reg != null) {
            this.nomiturbo$beforeSprites = new HashSet<>(reg.keySet());
        }
    }

    @Inject(method = "collectTextures", at = @At("RETURN"), require = 0)
    private void nomiturbo$recordSpriteList(TextureStitchEvent.Pre event, CallbackInfo ci) {
        if (this.nomiturbo$replayed || event == null || event.getMap() == null) return;

        Map<String, TextureAtlasSprite> reg = nomiturbo$getRegisteredMap(event.getMap());
        if (reg != null && !reg.isEmpty()) {
            Set<String> added = new HashSet<>(reg.keySet());
            if (this.nomiturbo$beforeSprites != null) {
                added.removeAll(this.nomiturbo$beforeSprites);
            }
            if (added.size() > 100) {
                VintageFixSpriteCache.saveSprites(added);
            }
        }
        this.nomiturbo$beforeSprites = null;
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static Map<String, TextureAtlasSprite> nomiturbo$getRegisteredMap(TextureMap map) {
        for (String fieldName : new String[] { "field_110574_e", "mapRegisteredSprites" }) {
            try {
                Field f = TextureMap.class.getDeclaredField(fieldName);
                f.setAccessible(true);
                return (Map<String, TextureAtlasSprite>) f.get(map);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
