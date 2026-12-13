package com.nomiturbo.core;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.cache.CacheManager;
import com.nomiturbo.cache.PackConfigOptimizer;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import zone.rong.mixinbooter.IEarlyMixinLoader;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@IFMLLoadingPlugin.Name("NomiTurboCore")
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.SortingIndex(1001)
public class NomiTurboCoreMod implements IFMLLoadingPlugin, IEarlyMixinLoader {

    public NomiTurboCoreMod() {
        NomiTurboConfig.ensureLoaded();
        CacheManager.init();
        TransformerDiskCache.init();
        Log4jTurboKiller.apply();
        PackConfigOptimizer.applyIfEnabled();
    }

    @Override
    public List<String> getMixinConfigs() {
        return Collections.singletonList("mixins.nomiturbo.early.json");
    }

    @Override
    public String[] getASMTransformerClass() {
        if (NomiTurboConfig.cacheAsmTransformers) {
            return new String[] { "com.nomiturbo.core.NomiTurboTransformerBootstrapper" };
        }
        return new String[0];
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Nullable
    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
