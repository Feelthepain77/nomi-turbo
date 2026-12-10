package com.nomiturbo.mixin.early;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import net.minecraftforge.common.ForgeVersion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ForgeVersion.class, remap = false)
public abstract class MixinForgeVersionCheck {

    @Inject(method = "startVersionCheck", at = @At("HEAD"), cancellable = true, require = 0)
    private static void nomiturbo$skipForgeVersionCheck(CallbackInfo ci) {
        if (NomiTurboConfig.killOfflineNetwork) {
            NomiTurboStats.hit("ForgeVersionCheck");
            ci.cancel();
        }
    }
}
