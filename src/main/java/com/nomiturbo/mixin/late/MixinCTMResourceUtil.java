package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.cache.CTMMetadataCache;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Disk-caches negative hits from Chisel CTM's ResourceUtil#getMetadata(ResourceLocation).
 * Eliminates ~15,000+ JAR/FUSE lookups during TextureMap.registerSprite and dramatically
 * accelerates VintageFixSpriteCache replay on warm boots.
 */
@Pseudo
@Mixin(targets = "team.chisel.ctm.client.util.ResourceUtil", remap = false)
public abstract class MixinCTMResourceUtil {

    @Inject(method = "getMetadata", at = @At("HEAD"), cancellable = true, require = 0)
    private static void nomiturbo$shortCircuitEmptyMeta(ResourceLocation loc, CallbackInfoReturnable<Object> cir) {
        if (!NomiTurboConfig.cacheCtmMetadata || loc == null) return;
        if (CTMMetadataCache.isKnownEmpty(loc.toString())) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "getMetadata", at = @At("RETURN"), require = 0)
    private static void nomiturbo$recordEmptyMeta(ResourceLocation loc, CallbackInfoReturnable<Object> cir) {
        if (!NomiTurboConfig.cacheCtmMetadata || loc == null) return;
        if (cir.getReturnValue() == null) {
            CTMMetadataCache.markEmpty(loc.toString());
        }
    }
}
