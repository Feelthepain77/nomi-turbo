package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.brandon3055.draconicevolution.client.gui.modwiki.moddata.WikiDownloadManager$DownloadThread", remap = false)
public abstract class MixinDEWikiDownload {

    @Inject(method = "run", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$skipWikiDownload(CallbackInfo ci) {
        if (NomiTurboConfig.killOfflineNetwork) {
            NomiTurboStats.hit("DEWikiNet");
            ci.cancel();
        }
    }
}
