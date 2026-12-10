package com.nomiturbo;

import com.nomiturbo.cache.CacheManager;
import com.nomiturbo.cache.HEITooltipCache;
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
    public static final String VERSION = "1.1.0";
    public static final Logger LOG = LogManager.getLogger(NAME);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        NomiTurboConfig.ensureLoaded();
        CacheManager.init();
        boolean nativeOk = NomiTurboConfig.enableNativeEngine && NativeBridge.init();
        LOG.info("NomiTurbo v{} initialized (native C++17 JNI: {}, heiSkipTooltipTree: {})",
            VERSION, nativeOk ? "ACTIVE" : "JAVA-FALLBACK", NomiTurboConfig.heiSkipTooltipTree);
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        HEITooltipCache.flushIfRecording();
        NomiTurboConfig.clearRebuildFlag();
        LOG.info("NomiTurbo v{} fired hooks: [{}]", VERSION, NomiTurboStats.summary());
    }
}
