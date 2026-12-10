package com.nomiturbo.nativeengine;

import com.nomiturbo.NomiTurboMod;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;

public final class NativeBridge {

    private static volatile boolean available = false;
    private static volatile boolean initialized = false;

    private NativeBridge() {}

    public static boolean isAvailable() {
        return available;
    }

    public static synchronized boolean init() {
        if (initialized) return available;
        initialized = true;

        String platform = detectPlatform();
        String libName = getLibraryFileName(platform);
        String resourcePath = "/META-INF/natives/" + platform + "/" + libName;

        try (InputStream is = NativeBridge.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                NomiTurboMod.LOG.warn("No bundled native library at {} — using Java MappedByteBuffer fallback.", resourcePath);
                return false;
            }

            File outDir = new File("config/nomiturbo/natives/" + platform);
            if (!outDir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                outDir.mkdirs();
            }
            File outFile = new File(outDir, libName);

            byte[] buf = new byte[16384];
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                int r;
                while ((r = is.read(buf)) != -1) {
                    fos.write(buf, 0, r);
                }
            }

            System.load(outFile.getAbsolutePath());
            available = true;
            NomiTurboMod.LOG.info("Loaded C++17 native engine for platform: {}", platform);
        } catch (Throwable t) {
            NomiTurboMod.LOG.warn("Failed to load native engine ({}) — using Java fallback: {}", platform, t.toString());
            available = false;
        }
        return available;
    }

    private static String detectPlatform() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);

        boolean isArm64 = arch.contains("aarch64") || arch.contains("arm64");
        boolean isAndroid = isAndroidRuntime();

        if (os.contains("win")) return "windows-x86_64";
        if (os.contains("mac") || os.contains("darwin")) return isArm64 ? "macos-aarch64" : "macos-x86_64";
        if (isAndroid && isArm64) return "android-aarch64";
        return isArm64 ? "linux-aarch64" : "linux-x86_64";
    }

    private static boolean isAndroidRuntime() {
        String vendor = System.getProperty("java.vendor", "").toLowerCase(Locale.ROOT);
        String runtime = System.getProperty("java.runtime.name", "").toLowerCase(Locale.ROOT);
        String osVersion = System.getProperty("os.version", "").toLowerCase(Locale.ROOT);
        return vendor.contains("android")
            || runtime.contains("android")
            || osVersion.contains("android")
            || System.getenv("ANDROID_ROOT") != null
            || new File("/system/build.prop").exists();
    }

    private static String getLibraryFileName(String platform) {
        if (platform.startsWith("windows")) return "nomiturbo_native.dll";
        if (platform.startsWith("macos")) return "libnomiturbo_native.dylib";
        return "libnomiturbo_native.so";
    }

    public static native boolean nativeCreateIndex(String path, String[] entries);
    public static native long nativeOpenIndex(String path);
    public static native int[] nativeQueryIndex(long handle, String query, int maxResults);
    public static native void nativeCloseIndex(long handle);
    public static native long nativeHashFile(String path);
}
