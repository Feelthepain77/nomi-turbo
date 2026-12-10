package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import com.nomiturbo.cache.HEITooltipCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;

/**
 * Eliminates HEI's 26.62s blocking [tooltip] search tree build:
 * - When heiSkipTooltipTree=true (default): returns empty set immediately (<0.1s build, -200 MB RAM).
 * - When heiSkipTooltipTree=false & heiDiskTooltipCache=true: caches tooltip sets on Launch 1
 *   and replays them from disk on Launch 2+ without calling ItemStack.getTooltip() 30,000 times.
 */
@Pseudo
@Mixin(targets = "mezz.jei.ingredients.IngredientListElement", remap = false)
public abstract class MixinHEITooltipCache {

    @Inject(method = "getTooltipStrings()Ljava/util/Set;", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$beforeGetTooltipSet(CallbackInfoReturnable<Set<String>> cir) {
        if (NomiTurboConfig.heiSkipTooltipTree) {
            NomiTurboStats.hit("HEITooltipSkip");
            cir.setReturnValue(Collections.emptySet());
            return;
        }
        if (NomiTurboConfig.heiDiskTooltipCache && HEITooltipCache.isReplaying()) {
            NomiTurboStats.hit("HEITooltipDiskReplay");
            cir.setReturnValue(HEITooltipCache.nextReplayedSet());
        }
    }

    @Inject(method = "getTooltipStrings()Ljava/util/Set;", at = @At("RETURN"), require = 0)
    private void nomiturbo$afterGetTooltipSet(CallbackInfoReturnable<Set<String>> cir) {
        if (!NomiTurboConfig.heiSkipTooltipTree && NomiTurboConfig.heiDiskTooltipCache && !HEITooltipCache.isReplaying()) {
            HEITooltipCache.recordSet(cir.getReturnValue());
        }
    }

    @Inject(method = "getTooltipStrings()Ljava/util/Collection;", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$beforeGetTooltipCollection(CallbackInfoReturnable<Collection<String>> cir) {
        if (NomiTurboConfig.heiSkipTooltipTree) {
            NomiTurboStats.hit("HEITooltipSkip");
            cir.setReturnValue(Collections.emptySet());
            return;
        }
        if (NomiTurboConfig.heiDiskTooltipCache && HEITooltipCache.isReplaying()) {
            NomiTurboStats.hit("HEITooltipDiskReplay");
            cir.setReturnValue(HEITooltipCache.nextReplayedSet());
        }
    }

    @Inject(method = "getTooltipStrings()Ljava/util/Collection;", at = @At("RETURN"), require = 0)
    private void nomiturbo$afterGetTooltipCollection(CallbackInfoReturnable<Collection<String>> cir) {
        if (!NomiTurboConfig.heiSkipTooltipTree && NomiTurboConfig.heiDiskTooltipCache && !HEITooltipCache.isReplaying()) {
            HEITooltipCache.recordSet(cir.getReturnValue());
        }
    }
}
