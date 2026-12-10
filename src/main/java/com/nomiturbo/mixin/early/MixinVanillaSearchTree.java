package com.nomiturbo.mixin.early;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.util.SearchTreeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips vanilla 1.12.2's redundant Creative Tab & Recipe Book suffix tree rebuild on startup
 * (saves ~2-4s and ~40-60 MB heap since Had Enough Items replaces search in Nomi-CEu).
 */
@Mixin(SearchTreeManager.class)
public abstract class MixinVanillaSearchTree {

    @Inject(method = "onResourceManagerReload", at = @At("HEAD"), cancellable = true)
    private void nomiturbo$skipVanillaSearchTree(IResourceManager resourceManager, CallbackInfo ci) {
        if (NomiTurboConfig.skipVanillaSearchTree) {
            NomiTurboStats.hit("VanillaSearchTreeSkip");
            ci.cancel();
        }
    }
}
