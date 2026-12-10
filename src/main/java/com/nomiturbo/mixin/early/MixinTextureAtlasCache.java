package com.nomiturbo.mixin.early;

import com.nomiturbo.cache.TextureAtlasCache;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

/**
 * Hooks TextureMap#loadTextureAtlas to restore the pre-stitched 4096x4096 texture atlas
 * from disk on Boot #2+ or snapshot it asynchronously after stitching on Boot #1.
 */
@Mixin(TextureMap.class)
public abstract class MixinTextureAtlasCache {

    @Shadow @Final private String basePath;
    @Shadow private int mipmapLevels;
    @Shadow @Final private TextureAtlasSprite missingImage;
    @Shadow @Final private Map<String, TextureAtlasSprite> mapRegisteredSprites;
    @Shadow @Final private Map<String, TextureAtlasSprite> mapUploadedSprites;
    @Shadow @Final private List<TextureAtlasSprite> listAnimatedSprites;

    @Unique
    private boolean nomiturbo$restoredFromCache = false;

    @Inject(method = "loadTextureAtlas", at = @At("HEAD"), cancellable = true)
    private void nomiturbo$tryRestoreCachedAtlas(IResourceManager resourceManager, CallbackInfo ci) {
        this.nomiturbo$restoredFromCache = false;
        TextureMap self = (TextureMap) (Object) this;
        if (TextureAtlasCache.tryRestoreAtlas(
            self,
            resourceManager,
            this.basePath,
            this.mipmapLevels,
            this.missingImage,
            this.mapRegisteredSprites,
            this.mapUploadedSprites,
            this.listAnimatedSprites
        )) {
            this.nomiturbo$restoredFromCache = true;
            ci.cancel();
        }
    }

    @Inject(method = "loadTextureAtlas", at = @At("RETURN"))
    private void nomiturbo$recordAtlasAfterStitch(IResourceManager resourceManager, CallbackInfo ci) {
        if (!this.nomiturbo$restoredFromCache) {
            TextureAtlasCache.recordAtlasAsync(
                this.basePath,
                this.mipmapLevels,
                this.missingImage,
                this.mapRegisteredSprites,
                this.mapUploadedSprites
            );
        }
    }
}
