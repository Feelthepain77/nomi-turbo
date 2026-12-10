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
 * Skips registering EnderIO's ~30,000 redundant fluid-tank fill/empty recipes into HEI/JEI.
 * Cuts HEI's "Building recipe registry" time and significantly reduces startup heap churn.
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
        if (recipes.size() > 1000) {
            String lower = recipeCategoryUid.toLowerCase(Locale.ROOT);
            if (lower.contains("enderio") && lower.contains("tank")) {
                NomiTurboStats.hit("HEISkipEnderIOTankRecipes");
                ci.cancel();
            }
        }
    }
}
