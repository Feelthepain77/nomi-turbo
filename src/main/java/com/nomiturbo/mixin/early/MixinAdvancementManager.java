package com.nomiturbo.mixin.early;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.advancements.AdvancementManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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
                NomiTurboStats.hit("FTBLibAdvancementDedup");
                ci.cancel();
                return;
            }
        }
    }
}
