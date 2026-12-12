package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import com.nomiturbo.cache.HEIDeferredLoader;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts Had Enough Items' ProxyCommonClient#loadComplete during game boot
 * so HEI takes 0 ms at startup and loads on-demand when the player first opens
 * an inventory or container.
 */
@Pseudo
@Mixin(targets = "mezz.jei.startup.ProxyCommonClient", remap = false)
public abstract class MixinHEIDeferredStart {

    @Inject(
        method = "loadComplete(Lnet/minecraftforge/fml/common/event/FMLLoadCompleteEvent;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void nomiturbo$deferHeiStartup(FMLLoadCompleteEvent event, CallbackInfo ci) {
        if (!NomiTurboConfig.heiDeferredStart) {
            return;
        }
        if (HEIDeferredLoader.shouldDeferNow()) {
            HEIDeferredLoader.capture(this, event);
            NomiTurboStats.hit("HEIStartupDeferred");
            ci.cancel();
        }
    }
}
