package com.nomiturbo;

import com.nomiturbo.cache.CacheManager;
import com.nomiturbo.cache.HEIIngredientMetaCache;
import com.nomiturbo.cache.HEITooltipCache;
import com.nomiturbo.core.Log4jTurboKiller;
import com.nomiturbo.nativeengine.NativeBridge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(
    modid = NomiTurboMod.MODID,
    name = NomiTurboMod.NAME,
    version = NomiTurboMod.VERSION,
    clientSideOnly = true,
    acceptableRemoteVersions = "*"
)
public class NomiTurboMod {

    public static final String MODID = "nomiturbo";
    public static final String NAME = "NomiTurbo";
    public static final String VERSION = "1.6.0";
    public static final Logger LOG = LogManager.getLogger(NAME);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        NomiTurboConfig.ensureLoaded();
        Log4jTurboKiller.apply();
        CacheManager.init();
        if (!NomiTurboConfig.heiDeferredStart) {
            HEIIngredientMetaCache.prepareBeforeHeiStart();
        }
        boolean nativeOk = NomiTurboConfig.enableNativeEngine && NativeBridge.init();
        LOG.info("NomiTurbo v{} initialized (native C++17 JNI: {}, heiDeferred: {} [{}], atlasCache: {}, spriteCache: {})",
            VERSION, nativeOk ? "ACTIVE" : "JAVA-FALLBACK",
            NomiTurboConfig.heiDeferredStart,
            NomiTurboConfig.heiDeferredTrigger,
            NomiTurboConfig.cacheTextureAtlas,
            NomiTurboConfig.cacheVintageFixSprites);
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        HEITooltipCache.flushIfRecording();
        HEIIngredientMetaCache.flushAsyncIfRecording();
        NomiTurboConfig.clearRebuildFlag();
        LOG.info("NomiTurbo v{} fired hooks: [{}]", VERSION, NomiTurboStats.summary());
    }
}
