package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.cache.OreDictCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "gregtech.loaders.OreDictionaryLoader", remap = false)
public abstract class MixinGregTechOreDict {

    @Inject(method = "init", at = @At("HEAD"), cancellable = true, require = 0)
    private static void nomiturbo$tryHydrateOreDict(CallbackInfo ci) {
        if (!NomiTurboConfig.oreDictBinaryCache) return;
        if (OreDictCache.tryHydrate()) {
            ci.cancel();
        }
    }
}
