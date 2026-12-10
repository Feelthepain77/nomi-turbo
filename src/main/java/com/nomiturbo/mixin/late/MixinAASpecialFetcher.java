package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Kills Actually Additions' background Special People HTTP fetch thread on offline/mobile boots.
 */
@Pseudo
@Mixin(targets = "de.ellpeck.actuallyadditions.mod.misc.special.ThreadSpecialFetcher", remap = false)
public abstract class MixinAASpecialFetcher {

    @Inject(method = "run()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$skipAASpecialFetch(CallbackInfo ci) {
        if (NomiTurboConfig.killOfflineNetwork) {
            NomiTurboStats.hit("AASpecialFetcherNet");
            ci.cancel();
        }
    }
}
