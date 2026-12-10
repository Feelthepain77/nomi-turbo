package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents GregTech's WorldGenRegistry from reloading ore generation configs twice
 * (once in Init and again in PostInit).
 */
@Pseudo
@Mixin(targets = "gregtech.api.worldgen.config.WorldGenRegistry", remap = false)
public abstract class MixinGTWorldGenDedup {

    @Unique
    private static boolean nomiturbo$loadedOnce = false;

    @Inject(method = "reinitializeRegisteredVeins", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$skipDuplicateOreGenReload(CallbackInfo ci) {
        if (!NomiTurboConfig.skipDuplicateGTWorldGen) return;
        if (!nomiturbo$loadedOnce) {
            nomiturbo$loadedOnce = true;
            return;
        }
        NomiTurboStats.hit("GTOreGenDedup");
        ci.cancel();
    }
}
