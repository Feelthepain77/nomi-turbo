package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.Locale;

/**
 * Skips registering EnderIO's ~29,952 redundant fluid-tank fill/empty recipes into HEI/JEI.
 * EnderIO registers under UID "Tank" (not "EnderIO.Tank"), so we match any "tank" category
 * registering >5,000 recipes.
 */
@Pseudo
@Mixin(targets = "mezz.jei.startup.ModRegistry", remap = false)
public abstract class MixinHEIModRegistry {

    @Inject(
        method = "addRecipes(Ljava/util/Collection;Ljava/lang/String;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void nomiturbo$skipMassiveEnderIOTankRecipes(
        Collection<?> recipes,
        String recipeCategoryUid,
        CallbackInfo ci
    ) {
        if (!NomiTurboConfig.heiSkipEnderIOTankRecipes || recipes == null || recipeCategoryUid == null) {
            return;
        }
        if (recipes.size() > 5000 && recipeCategoryUid.toLowerCase(Locale.ROOT).contains("tank")) {
            NomiTurboStats.hit("HEISkipEnderIOTankRecipes");
            ci.cancel();
        }
    }
}
