package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import com.nomiturbo.cache.HEITooltipCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Fallback Mixin hook for JEI/HEI tooltip string extraction (paired with HEIConfigPatcher).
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

    @Inject(method = "getTooltipStrings()Ljava/util/List;", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$beforeGetTooltipList(CallbackInfoReturnable<List<String>> cir) {
        if (NomiTurboConfig.heiSkipTooltipTree) {
            NomiTurboStats.hit("HEITooltipSkip");
            cir.setReturnValue(Collections.emptyList());
            return;
        }
        if (NomiTurboConfig.heiDiskTooltipCache && HEITooltipCache.isReplaying()) {
            NomiTurboStats.hit("HEITooltipDiskReplay");
            cir.setReturnValue(new ArrayList<>(HEITooltipCache.nextReplayedSet()));
        }
    }

    @Inject(method = "getTooltipStrings()Ljava/util/List;", at = @At("RETURN"), require = 0)
    private void nomiturbo$afterGetTooltipList(CallbackInfoReturnable<List<String>> cir) {
        if (!NomiTurboConfig.heiSkipTooltipTree && NomiTurboConfig.heiDiskTooltipCache && !HEITooltipCache.isReplaying()) {
            HEITooltipCache.recordSet(cir.getReturnValue());
        }
    }
}
