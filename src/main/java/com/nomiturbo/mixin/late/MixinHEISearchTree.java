package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboMod;
import com.nomiturbo.cache.DiskBackedSearchIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts Had Enough Items (HEI) [tooltip] search tree startup (26.62s baseline stall).
 * Pairs with DiskBackedSearchIndex (C++17 mmap NMTI v1 + LRU query cache).
 */
@Pseudo
@Mixin(targets = "mezz.jei.search.PrefixedSearchable", remap = false)
public abstract class MixinHEISearchTree {

    @Unique
    private static DiskBackedSearchIndex nomiturbo$tooltipIndex;

    @Inject(method = "start", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$onSearchTreeStart(CallbackInfo ci) {
        if (!NomiTurboConfig.heiDiskCache) return;

        String self = this.toString();
        if (self != null && self.toLowerCase().contains("tooltip")) {
            if (nomiturbo$tooltipIndex == null) {
                nomiturbo$tooltipIndex = new DiskBackedSearchIndex("hei_tooltip.nmti");
            }
            if (nomiturbo$tooltipIndex.hasValidCache() && nomiturbo$tooltipIndex.openExisting()) {
                NomiTurboMod.LOG.info("Mounted disk-backed HEI [tooltip] index via mmap.");
                ci.cancel();
            }
        }
    }
}
