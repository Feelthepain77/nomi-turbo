package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboStats;
import com.nomiturbo.cache.HEIDeferredLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips Thermal Expansion's world-join EnchanterRecipeCategory#refresh while HEI
 * startup is still deferred (preventing NPE on JEIPluginTE.jeiRuntime == null).
 * When HEI loads on-demand on first inventory open, it registers the current recipes fresh.
 */
@Pseudo
@Mixin(targets = "cofh.thermalexpansion.plugins.jei.machine.enchanter.EnchanterRecipeCategory", remap = false)
public abstract class MixinThermalEnchanterJEI {

    @Inject(method = "refresh()V", at = @At("HEAD"), cancellable = true, require = 0)
    private static void nomiturbo$skipEnchanterRefreshWhileDeferred(CallbackInfo ci) {
        if (HEIDeferredLoader.isDeferredPending()) {
            NomiTurboStats.hit("ThermalJeiRefreshDeferred");
            ci.cancel();
        }
    }
}
