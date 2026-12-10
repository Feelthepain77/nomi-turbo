package com.nomiturbo.mixin.early;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboMod;
import net.minecraft.advancements.AdvancementManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents FTBLibAPI.reloadServer() from double-reloading all 676 advancements
 * immediately after WorldServer.init() already loaded them.
 */
@Mixin(AdvancementManager.class)
public abstract class MixinAdvancementManager {

    @Unique
    private boolean nomiturbo$loadedOnce = false;

    @Inject(method = "reload", at = @At("HEAD"), cancellable = true)
    private void nomiturbo$skipRedundantFtbReload(CallbackInfo ci) {
        if (!NomiTurboConfig.fixFtbLibDoubleAdvancementReload) return;

        if (!nomiturbo$loadedOnce) {
            nomiturbo$loadedOnce = true;
            return;
        }

        for (StackTraceElement el : Thread.currentThread().getStackTrace()) {
            if (el.getClassName().contains("FTBLibAPI")) {
                NomiTurboMod.LOG.info("Skipped duplicate AdvancementManager.reload() triggered by FTBLibAPI.");
                ci.cancel();
                return;
            }
        }
    }
}
