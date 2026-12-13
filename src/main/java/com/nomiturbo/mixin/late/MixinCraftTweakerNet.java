package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cancels CraftTweaker's offline network check to blamejared.com during FMLConstructionEvent
 * (observed throwing UnknownHostException: blamejared.com in latestlog.txt).
 */
@Pseudo
@Mixin(targets = "crafttweaker.mc1120.CraftTweaker", remap = false)
public abstract class MixinCraftTweakerNet {

    @Inject(method = "lambda$onConstruction$1", at = @At("HEAD"), cancellable = true, require = 0)
    private static void nomiturbo$skipBlameJaredCheck(CallbackInfo ci) {
        if (NomiTurboConfig.killOfflineNetwork) {
            NomiTurboStats.hit("CraftTweakerNet");
            ci.cancel();
        }
    }
}
