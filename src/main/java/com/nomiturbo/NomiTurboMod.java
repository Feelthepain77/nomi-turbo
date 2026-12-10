package com.nomiturbo;

import com.nomiturbo.cache.CacheManager;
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
    public static final String VERSION = "1.5.0";
    public static final Logger LOG = LogManager.getLogger(NAME);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        NomiTurboConfig.ensureLoaded();
        Log4jTurboKiller.apply();
        CacheManager.init();
        boolean nativeOk = NomiTurboConfig.enableNativeEngine && NativeBridge.init();
        LOG.info("NomiTurbo v{} initialized (native C++17 JNI: {}, atlasCache: {}, spriteCache: {}, tesrCap: {}m, entityCap: {}m, maxParticles: {})",
            VERSION, nativeOk ? "ACTIVE" : "JAVA-FALLBACK",
            NomiTurboConfig.cacheTextureAtlas,
            NomiTurboConfig.cacheVintageFixSprites,
            NomiTurboConfig.maxTileEntityRenderDistance,
            NomiTurboConfig.maxEntityRenderDistance,
            NomiTurboConfig.maxParticles);
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        HEITooltipCache.flushIfRecording();
        NomiTurboConfig.clearRebuildFlag();
        LOG.info("NomiTurbo v{} fired hooks: [{}]", VERSION, NomiTurboStats.summary());
    }
}
