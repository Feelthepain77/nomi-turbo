package com.nomiturbo.mixin.early;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hard-caps TileEntity Special Renderer (TESR) distance on GL4ES mobile GPUs.
 * GL4ES does not batch small glDraw calls, so distant GregTech/AE2/EnderIO/Storage Drawers
 * TESRs tank frame times in dense Nomi-CEu bases. Infinite-extent renderers (beacons,
 * multiblock previews) are always preserved.
 */
@Mixin(TileEntityRendererDispatcher.class)
public abstract class MixinTileEntityCulling {

    @Shadow
    public double entityX;

    @Shadow
    public double entityY;

    @Shadow
    public double entityZ;

    @Inject(
        method = "render(Lnet/minecraft/tileentity/TileEntity;FI)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void nomiturbo$cullDistantTileEntity(TileEntity tileentityIn, float partialTicks, int destroyStage, CallbackInfo ci) {
        if (!NomiTurboConfig.cullDistantTileEntities || tileentityIn == null) {
            return;
        }
        if (tileentityIn.getRenderBoundingBox() == TileEntity.INFINITE_EXTENT_AABB) {
            return;
        }
        double maxDist = NomiTurboConfig.maxTileEntityRenderDistance;
        if (maxDist <= 0.0D) {
            return;
        }
        BlockPos pos = tileentityIn.getPos();
        double dx = (pos.getX() + 0.5D) - this.entityX;
        double dy = (pos.getY() + 0.5D) - this.entityY;
        double dz = (pos.getZ() + 0.5D) - this.entityZ;
        if ((dx * dx + dy * dy + dz * dz) > (maxDist * maxDist)) {
            NomiTurboStats.hit("TileEntityCulled");
            ci.cancel();
        }
    }
}
