package com.nomiturbo.mixin.early;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Caps total active particles across all layers so GregTech/EnderIO/torch particle
 * storms cannot saturate mobile vertex buffer uploads on GL4ES.
 * Uses public getStatistics() once per tick (zero shadowed internal collections).
 */
@Mixin(ParticleManager.class)
public abstract class MixinParticleThrottle {

    @Shadow
    public abstract String getStatistics();

    @Unique
    private int nomiturbo$activeCount = 0;

    @Unique
    private int nomiturbo$spawnedThisTick = 0;

    @Inject(method = "updateEffects", at = @At("TAIL"))
    private void nomiturbo$refreshParticleCount(CallbackInfo ci) {
        nomiturbo$spawnedThisTick = 0;
        if (!NomiTurboConfig.throttleParticles) {
            return;
        }
        try {
            nomiturbo$activeCount = Integer.parseInt(this.getStatistics());
        } catch (NumberFormatException ignored) {
            nomiturbo$activeCount = 0;
        }
    }

    @Inject(method = "addEffect", at = @At("HEAD"), cancellable = true)
    private void nomiturbo$capParticles(Particle effect, CallbackInfo ci) {
        if (!NomiTurboConfig.throttleParticles || effect == null) {
            return;
        }
        int cap = NomiTurboConfig.maxParticles;
        if (cap <= 0) {
            NomiTurboStats.record("ParticleThrottled");
            ci.cancel();
            return;
        }
        if ((nomiturbo$activeCount + nomiturbo$spawnedThisTick) >= cap) {
            NomiTurboStats.record("ParticleThrottled");
            ci.cancel();
            return;
        }
        nomiturbo$spawnedThisTick++;
    }
}
