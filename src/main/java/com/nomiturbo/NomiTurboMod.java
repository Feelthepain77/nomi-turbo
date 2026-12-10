package com.nomiturbo;

import com.nomiturbo.cache.CacheManager;
import com.nomiturbo.cache.OreDictCache;
import com.nomiturbo.nativeengine.NativeBridge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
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
    public static final String VERSION = "1.0.0";
    public static final Logger LOG = LogManager.getLogger(NAME);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        NomiTurboConfig.ensureLoaded();
        CacheManager.init();
        boolean nativeOk = NomiTurboConfig.enableNativeEngine && NativeBridge.init();
        LOG.info("NomiTurbo v{} initialized (native C++17 JNI: {}, staticModlist: {})",
            VERSION, nativeOk ? "ACTIVE" : "JAVA-FALLBACK", NomiTurboConfig.assumeStaticModlist);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        if (NomiTurboConfig.oreDictBinaryCache && OreDictCache.needsDump()) {
            OreDictCache.dumpCurrentOreDict();
        }
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        NomiTurboConfig.clearRebuildFlag();
        LOG.info("NomiTurbo v1 load-complete hooks finished.");
    }
}
