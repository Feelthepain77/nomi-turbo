package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cancels JourneyMap's background CurseForge update-check thread during startup.
 */
@Pseudo
@Mixin(targets = "journeymap.common.version.VersionCheck$1", remap = false)
public abstract class MixinJourneyMapVersionCheck {

    @Inject(method = "run", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$skipJourneyMapUpdateCheck(CallbackInfo ci) {
        if (NomiTurboConfig.killOfflineNetwork) {
            NomiTurboStats.hit("JourneyMapVersionNet");
            ci.cancel();
        }
    }
}
