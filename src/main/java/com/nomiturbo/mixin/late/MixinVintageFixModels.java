package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Fast-fails known missing/broken Nomi-CEu block & item models in VintageFix's DynamicModelProvider
 * before it walks disk/ZIP resource packs and throws FileNotFoundException stack traces.
 */
@Pseudo
@Mixin(targets = "org.embeddedt.vintagefix.dynamicresources.model.DynamicModelProvider", remap = false)
public abstract class MixinVintageFixModels {

    @Unique
    private static final Set<String> NOMI_BROKEN_EXACT = new HashSet<>(Arrays.asList(
        "minecraft:air#inventory",
        "minecraft:old_wood_slab#inventory",
        "advancedrocketry:biomechanger#inventory",
        "extrautils2:wateringcan#inventory",
        "extrautils2:itembuilderswand#inventory",
        "extrautils2:itemdestructionwand#inventory",
        "extrautils2:itemcreativebuilderswand#inventory",
        "extrautils2:itemcreativedestructionwand#inventory",
        "ae2wtlib:wut_creative#inventory"
    ));

    @Unique
    private static final String[] NOMI_BROKEN_PREFIXES = new String[] {
        "enderio:block_painted_",
        "framedcompactdrawers:framed_drawer_controller#",
        "framedcompactdrawers:framed_compact_drawer#",
        "storagedrawers:customdrawers#",
        "storagedrawers:framingtable#",
        "extrautils2:unstableingots"
    };

    @Inject(method = "loadModel", at = @At("HEAD"), cancellable = true, require = 0)
    private void nomiturbo$fastFailKnownBrokenModels(
        ResourceLocation location,
        Set<ResourceLocation> visited,
        CallbackInfoReturnable<IModel> cir
    ) {
        if (!NomiTurboConfig.fastFailMissingModels || location == null) return;

        String key = location.toString();
        if (NOMI_BROKEN_EXACT.contains(key) || matchesBrokenPrefix(key)) {
            NomiTurboStats.hit("BrokenModelFastFail");
            cir.setReturnValue(ModelLoaderRegistry.getMissingModel());
        }
    }

    @Unique
    private static boolean matchesBrokenPrefix(String key) {
        for (String prefix : NOMI_BROKEN_PREFIXES) {
            if (key.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
