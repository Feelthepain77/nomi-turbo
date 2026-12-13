package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboMod;
import com.nomiturbo.NomiTurboStats;
import com.nomiturbo.cache.HEIDeferredLoader;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/**
 * Defers GregTech's JustEnoughItemsModule#loadComplete when HEI startup is deferred,
 * so setupInputHandler() runs right after HEI finishes initializing (preventing an NPE
 * on mezz.jei.Internal.getInputHandler() during boot).
 */
@Pseudo
@Mixin(targets = "gregtech.integration.jei.JustEnoughItemsModule", remap = false)
public abstract class MixinGTDeferredJEIHook {

    @Inject(
        method = "loadComplete(Lnet/minecraftforge/fml/common/event/FMLLoadCompleteEvent;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void nomiturbo$deferGtJeiLoadComplete(FMLLoadCompleteEvent event, CallbackInfo ci) {
        if (!HEIDeferredLoader.isDeferredPending()) {
            return;
        }
        final Object self = this;
        final FMLLoadCompleteEvent savedEvent = event;
        HEIDeferredLoader.addPostHeiCallback(() -> {
            try {
                Method m = self.getClass().getMethod("loadComplete", FMLLoadCompleteEvent.class);
                m.invoke(self, savedEvent);
            } catch (Throwable t) {
                NomiTurboMod.LOG.warn("Failed to run deferred GregTech JustEnoughItemsModule#loadComplete: {}", t.toString());
            }
        });
        NomiTurboStats.hit("GTJeiHookDeferred");
        ci.cancel();
    }
}
