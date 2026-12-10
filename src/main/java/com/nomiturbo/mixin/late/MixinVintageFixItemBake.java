package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Disables VintageFix's 20.13-second background item pre-baking thread on mobile.
 * Items still render normally via VintageFix's on-demand LRU model cache without saturating CPU cores.
 */
@Pseudo
@Mixin(targets = "org.embeddedt.vintagefix.dynamicresources.ItemBakeThread", remap = false)
public abstract class MixinVintageFixItemBake {

    @Inject(method = "run", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$skipBgItemBake(CallbackInfo ci) {
        if (NomiTurboConfig.disableVintageFixBgItemBake) {
            NomiTurboStats.hit("VintageFixBgBakeSkip");
            ci.cancel();
        }
    }
}
