package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "io.dogboy.serializationisbad.core.SerializationIsBad", remap = false)
public abstract class MixinSerializationIsBad {

    @Inject(method = "readRemoteConfig", at = @At("HEAD"), cancellable = true, require = 0)
    private static void nomiturbo$skipRemoteConfig(CallbackInfo ci) {
        if (NomiTurboConfig.killOfflineNetwork) {
            NomiTurboStats.hit("SerializationIsBadNet");
            ci.cancel();
        }
    }
}
