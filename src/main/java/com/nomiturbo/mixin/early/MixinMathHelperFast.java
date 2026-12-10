package com.nomiturbo.mixin.early;

import com.nomiturbo.NomiTurboConfig;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces vanilla MathHelper.atan2 (sqrt + bit-twiddling + 2 table lookups)
 * with a fast rational approximation (max error < 0.0047 rad) for entity AI,
 * look vectors, and particle physics on ARM64.
 */
@Mixin(MathHelper.class)
public abstract class MixinMathHelperFast {

    private static final double HALF_PI = 1.5707963267948966D;
    private static final double PI = 3.141592653589793D;

    @Inject(method = "atan2(DD)D", at = @At("HEAD"), cancellable = true)
    private static void nomiturbo$fastAtan2(double y, double x, CallbackInfoReturnable<Double> cir) {
        if (!NomiTurboConfig.fastMathAtan2) {
            return;
        }
        if (x == 0.0D) {
            if (y > 0.0D) {
                cir.setReturnValue(HALF_PI);
            } else if (y < 0.0D) {
                cir.setReturnValue(-HALF_PI);
            } else {
                cir.setReturnValue(0.0D);
            }
            return;
        }
        double z = y / x;
        double atan;
        if (Math.abs(z) < 1.0D) {
            atan = z / (1.0D + 0.28D * z * z);
            if (x < 0.0D) {
                atan = (y < 0.0D) ? (atan - PI) : (atan + PI);
            }
        } else {
            atan = HALF_PI - z / (z * z + 0.28D);
            if (y < 0.0D) {
                atan -= PI;
            }
        }
        cir.setReturnValue(atan);
    }
}
