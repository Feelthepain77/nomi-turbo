package com.nomiturbo.core;

import com.nomiturbo.NomiTurboConfig;
import zone.rong.mixinbooter.ILateMixinLoader;

import java.util.Collections;
import java.util.List;

public class NomiTurboLateMixins implements ILateMixinLoader {

    @Override
    public List<String> getMixinConfigs() {
        NomiTurboConfig.ensureLoaded();
        return Collections.singletonList("mixins.nomiturbo.late.json");
    }
}
