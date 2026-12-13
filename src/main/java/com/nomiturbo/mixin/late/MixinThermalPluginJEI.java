package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboStats;
import com.nomiturbo.cache.HEIDeferredLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Guards Thermal Expansion's JEIPluginTE#refresh while HEI startup is still deferred.
 */
@Pseudo
@Mixin(targets = "cofh.thermalexpansion.plugins.jei.JEIPluginTE", remap = false)
public abstract class MixinThermalPluginJEI {

    @Inject(method = "refresh()V", at = @At("HEAD"), cancellable = true, require = 0)
    private static void nomiturbo$skipPluginRefreshWhileDeferred(CallbackInfo ci) {
        if (HEIDeferredLoader.isDeferredPending()) {
            NomiTurboStats.hit("ThermalJeiRefreshDeferred");
            ci.cancel();
        }
    }
}
