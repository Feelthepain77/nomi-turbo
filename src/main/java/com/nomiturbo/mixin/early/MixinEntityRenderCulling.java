package com.nomiturbo.mixin.early;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caps non-player, non-boss entity render distance to cut per-entity draw calls
 * and skinning/matrix overhead on GL4ES mobile GPUs.
 */
@Mixin(RenderManager.class)
public abstract class MixinEntityRenderCulling {

    @Inject(
        method = "shouldRender(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/renderer/culling/ICamera;DDD)Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private void nomiturbo$cullDistantEntity(
        Entity entityIn,
        ICamera camera,
        double camX,
        double camY,
        double camZ,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (!NomiTurboConfig.cullDistantEntities || entityIn == null) {
            return;
        }
        if (entityIn instanceof EntityPlayer || !entityIn.isNonBoss()) {
            return;
        }
        double maxDist = NomiTurboConfig.maxEntityRenderDistance;
        if (maxDist <= 0.0D) {
            return;
        }
        double dx = entityIn.posX - camX;
        double dy = entityIn.posY - camY;
        double dz = entityIn.posZ - camZ;
        if ((dx * dx + dy * dy + dz * dz) > (maxDist * maxDist)) {
            NomiTurboStats.record("EntityCulled");
            cir.setReturnValue(false);
        }
    }
}
