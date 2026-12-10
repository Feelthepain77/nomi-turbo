package com.nomiturbo.mixin.early;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips vanilla per-entity ground blob shadows.
 * Each shadow runs a block-AABB scan under the entity, binds the shadow texture,
 * toggles GL_BLEND/GL_DEPTH_MASK, and submits an unbatched draw call on GL4ES.
 */
@Mixin(Render.class)
public abstract class MixinEntityShadowSkip {

    @Inject(
        method = "renderShadow(Lnet/minecraft/entity/Entity;DDDFF)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void nomiturbo$skipEntityShadow(
        Entity entityIn,
        double x,
        double y,
        double z,
        float shadowAlpha,
        float partialTicks,
        CallbackInfo ci
    ) {
        if (NomiTurboConfig.disableEntityShadows) {
            NomiTurboStats.record("EntityShadowSkip");
            ci.cancel();
        }
    }
}
