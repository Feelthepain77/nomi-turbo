package com.nomiturbo.core;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.Launch;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight IClassTransformer registered by NomiTurboCoreMod that wraps the
 * heaviest verified pure-function ASM transformers in Launch.classLoader's
 * transformer list with CachingTransformerWrapper as soon as they appear.
 */
public final class NomiTurboTransformerBootstrapper implements IClassTransformer {

    private static final Map<String, String> TARGET_TRANSFORMERS = new HashMap<>();

    static {
        // Exact top transformers verified in loading-log.log (~13.1 s total)
        TARGET_TRANSFORMERS.put("net.minecraftforge.fml.common.asm.transformers.EventSubscriptionTransformer", "est");
        TARGET_TRANSFORMERS.put("com.enderio.core.common.transform.SimpleMixinPatcher", "smp");
        TARGET_TRANSFORMERS.put("net.minecraftforge.fml.common.asm.transformers.SideTransformer", "side");
        TARGET_TRANSFORMERS.put("com.creativemd.littletiles.LittleTilesTransformer", "lt");
        TARGET_TRANSFORMERS.put("com.nomiceu.nomilabs.core.LabsTransformer", "labs");
        TARGET_TRANSFORMERS.put("gregtech.asm.GregTechTransformer", "gt");
        TARGET_TRANSFORMERS.put("io.dogboy.serializationisbad.legacyforge.SIBTransformer", "sib");
        TARGET_TRANSFORMERS.put("com.teamwizardry.librarianlib.asm.LibLibTransformer", "liblib");
        TARGET_TRANSFORMERS.put("appeng.core.transformer.AE2ELTransformer", "ae2");
        TARGET_TRANSFORMERS.put("team.chisel.ctm.client.asm.CTMTransformer", "ctm");
    }

    private volatile int lastListSize = -1;
    private volatile Field cachedTransformersField = null;
    private volatile boolean fieldLookupFailed = false;

    public NomiTurboTransformerBootstrapper() {
        TransformerDiskCache.init();
        wrapIfNeeded();
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (NomiTurboConfig.cacheAsmTransformers && !fieldLookupFailed) {
            wrapIfNeeded();
        }
        return basicClass;
    }

    @SuppressWarnings("unchecked")
    private void wrapIfNeeded() {
        if (!NomiTurboConfig.cacheAsmTransformers || Launch.classLoader == null) return;
        try {
            Field f = cachedTransformersField;
            if (f == null) {
                f = findTransformersField(Launch.classLoader.getClass());
                if (f == null) {
                    fieldLookupFailed = true;
                    return;
                }
                f.setAccessible(true);
                cachedTransformersField = f;
            }

            Object obj = f.get(Launch.classLoader);
            if (!(obj instanceof List)) return;
            List<IClassTransformer> list = (List<IClassTransformer>) obj;

            int size = list.size();
            if (size == lastListSize) return;

            synchronized (this) {
                size = list.size();
                if (size == lastListSize) return;
                for (int i = 0; i < list.size(); i++) {
                    IClassTransformer t = list.get(i);
                    if (t == null || t instanceof CachingTransformerWrapper || t == this) continue;
                    String clsName = t.getClass().getName();
                    String shortId = TARGET_TRANSFORMERS.get(clsName);
                    if (shortId != null) {
                        list.set(i, new CachingTransformerWrapper(t, shortId));
                        NomiTurboStats.hit("AsmWrapped_" + shortId);
                    }
                }
                lastListSize = list.size();
            }
        } catch (Throwable ignored) {
            fieldLookupFailed = true;
        }
    }

    private static Field findTransformersField(Class<?> cls) {
        Class<?> c = cls;
        while (c != null && c != Object.class) {
            try {
                return c.getDeclaredField("transformers");
            } catch (NoSuchFieldException ignored) {
                c = c.getSuperclass();
            }
        }
        return null;
    }
}
