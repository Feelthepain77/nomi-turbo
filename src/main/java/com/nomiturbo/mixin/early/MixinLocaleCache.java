package com.nomiturbo.mixin.early;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.cache.LocaleCache;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.Locale;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

/**
 * Caches the merged translation map produced by Locale#loadLocaleDataFiles so warm boots
 * skip opening and parsing 170+ mod .lang files across Android storage.
 */
@Mixin(Locale.class)
public abstract class MixinLocaleCache {

    @Unique
    private boolean nomiturbo$loadedFromCache = false;

    @Inject(method = "loadLocaleDataFiles", at = @At("HEAD"), cancellable = true)
    private void nomiturbo$tryLoadCachedLocale(IResourceManager resourceManager, List<String> languageList, CallbackInfo ci) {
        this.nomiturbo$loadedFromCache = false;
        if (!NomiTurboConfig.cacheLocaleData) return;

        LocaleCache.LoadedLocale cached = LocaleCache.tryLoad(languageList);
        if (cached == null) return;

        Map<String, String> props = nomiturbo$getPropertiesMap(this);
        if (props == null) return;

        props.clear();
        props.putAll(cached.entries);
        nomiturbo$setUnicode(this, cached.unicode);
        this.nomiturbo$loadedFromCache = true;
        ci.cancel();
    }

    @Inject(method = "loadLocaleDataFiles", at = @At("RETURN"))
    private void nomiturbo$saveLoadedLocale(IResourceManager resourceManager, List<String> languageList, CallbackInfo ci) {
        if (this.nomiturbo$loadedFromCache || !NomiTurboConfig.cacheLocaleData) return;
        Map<String, String> props = nomiturbo$getPropertiesMap(this);
        if (props != null && props.size() >= 500) {
            boolean unicode = nomiturbo$getUnicode(this);
            LocaleCache.saveAsync(languageList, props, unicode);
        }
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static Map<String, String> nomiturbo$getPropertiesMap(Object localeObj) {
        for (String name : new String[] { "field_135032_a", "properties" }) {
            try {
                Field f = Locale.class.getDeclaredField(name);
                f.setAccessible(true);
                Object v = f.get(localeObj);
                if (v instanceof Map) {
                    return (Map<String, String>) v;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    @Unique
    private static boolean nomiturbo$getUnicode(Object localeObj) {
        for (String name : new String[] { "field_135029_d", "unicode" }) {
            try {
                Field f = Locale.class.getDeclaredField(name);
                f.setAccessible(true);
                return f.getBoolean(localeObj);
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    @Unique
    private static void nomiturbo$setUnicode(Object localeObj, boolean val) {
        for (String name : new String[] { "field_135029_d", "unicode" }) {
            try {
                Field f = Locale.class.getDeclaredField(name);
                f.setAccessible(true);
                f.setBoolean(localeObj, val);
                return;
            } catch (Throwable ignored) {
            }
        }
    }
}
