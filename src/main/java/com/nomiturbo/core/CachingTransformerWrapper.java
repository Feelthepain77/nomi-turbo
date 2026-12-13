package com.nomiturbo.core;

import net.minecraft.launchwrapper.IClassTransformer;

import java.util.Arrays;

/**
 * Wraps a whitelisted pure-function IClassTransformer with TransformerDiskCache.
 * Validates exact input length and CRC32 before returning any cached result.
 */
public final class CachingTransformerWrapper implements IClassTransformer {

    private final IClassTransformer delegate;
    private final String shortId;

    public CachingTransformerWrapper(IClassTransformer delegate, String shortId) {
        this.delegate = delegate;
        this.shortId = shortId;
    }

    public IClassTransformer getDelegate() {
        return delegate;
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null || basicClass.length == 0 || transformedName == null) {
            return delegate.transform(name, transformedName, basicClass);
        }

        // Never cache NomiTurbo's own classes or LaunchWrapper/Mixin internals
        if (transformedName.startsWith("com.nomiturbo.")
            || transformedName.startsWith("org.spongepowered.")
            || transformedName.startsWith("net.minecraft.launchwrapper.")) {
            return delegate.transform(name, transformedName, basicClass);
        }

        int inLen = basicClass.length;
        int inCrc = TransformerDiskCache.crc32(basicClass);
        String key = shortId + '|' + transformedName;

        TransformerDiskCache.Entry cached = TransformerDiskCache.get(key);
        if (cached != null && cached.inLen == inLen && cached.inCrc == inCrc) {
            if (cached.modifiedBytes == null) {
                TransformerDiskCache.recordHit(false);
                return basicClass;
            } else {
                TransformerDiskCache.recordHit(true);
                return cached.modifiedBytes.clone();
            }
        }

        byte[] result = delegate.transform(name, transformedName, basicClass);
        if (result == null) {
            return null;
        }

        if (result == basicClass || (result.length == inLen && Arrays.equals(result, basicClass))) {
            TransformerDiskCache.put(key, inLen, inCrc, null);
        } else {
            TransformerDiskCache.put(key, inLen, inCrc, result.clone());
        }
        return result;
    }
}
