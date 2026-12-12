package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import com.nomiturbo.cache.HEIIngredientMetaCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Set;

/**
 * Serves HEI IngredientListElement#getOreDictStrings directly from NomiTurbo's
 * key-based binary disk cache (hei_oredict_meta.bin) on Boot #2+.
 * Uses cached reflection for getIngredient() so it has zero @Shadow fragility.
 */
@Pseudo
@Mixin(targets = "mezz.jei.ingredients.IngredientListElement", remap = false)
public abstract class MixinHEIIngredientMetaCache {

    @Unique
    private static volatile Method nomiturbo$getIngredientMethod;

    @Unique
    private static volatile boolean nomiturbo$getIngredientChecked = false;

    @Unique
    private Object nomiturbo$safeGetIngredient() {
        Method m = nomiturbo$getIngredientMethod;
        if (m == null && !nomiturbo$getIngredientChecked) {
            nomiturbo$getIngredientChecked = true;
            try {
                m = this.getClass().getMethod("getIngredient");
                m.setAccessible(true);
                nomiturbo$getIngredientMethod = m;
            } catch (Throwable ignored) {
                return null;
            }
        }
        if (m == null) {
            return null;
        }
        try {
            return m.invoke(this);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Inject(method = "getOreDictStrings()Ljava/util/Collection;", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$beforeOreDictCol(CallbackInfoReturnable<Collection<String>> cir) {
        if (!NomiTurboConfig.heiDiskMetaCache) {
            return;
        }
        String key = HEIIngredientMetaCache.computeKey(nomiturbo$safeGetIngredient());
        Set<String> cached = HEIIngredientMetaCache.getCachedOreDict(key);
        if (cached != null) {
            NomiTurboStats.hit("HEIOreDictDiskHit");
            cir.setReturnValue(cached);
        }
    }

    @Inject(method = "getOreDictStrings()Ljava/util/Collection;", at = @At("RETURN"), require = 0)
    private void nomiturbo$afterOreDictCol(CallbackInfoReturnable<Collection<String>> cir) {
        if (!NomiTurboConfig.heiDiskMetaCache) {
            return;
        }
        String key = HEIIngredientMetaCache.computeKey(nomiturbo$safeGetIngredient());
        HEIIngredientMetaCache.recordOreDict(key, cir.getReturnValue());
    }

    @Inject(method = "getOreDictStrings()Ljava/util/Set;", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$beforeOreDictSet(CallbackInfoReturnable<Set<String>> cir) {
        if (!NomiTurboConfig.heiDiskMetaCache) {
            return;
        }
        String key = HEIIngredientMetaCache.computeKey(nomiturbo$safeGetIngredient());
        Set<String> cached = HEIIngredientMetaCache.getCachedOreDict(key);
        if (cached != null) {
            NomiTurboStats.hit("HEIOreDictDiskHit");
            cir.setReturnValue(cached);
        }
    }

    @Inject(method = "getOreDictStrings()Ljava/util/Set;", at = @At("RETURN"), require = 0)
    private void nomiturbo$afterOreDictSet(CallbackInfoReturnable<Set<String>> cir) {
        if (!NomiTurboConfig.heiDiskMetaCache) {
            return;
        }
        String key = HEIIngredientMetaCache.computeKey(nomiturbo$safeGetIngredient());
        HEIIngredientMetaCache.recordOreDict(key, cir.getReturnValue());
    }
}
