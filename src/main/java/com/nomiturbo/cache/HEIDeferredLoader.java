package com.nomiturbo.cache;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboMod;
import com.nomiturbo.NomiTurboStats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.lang.reflect.Method;

/**
 * Defers Had Enough Items (HEI) startup completely out of Minecraft's boot sequence
 * (saving ~26s and ~250MB+ RAM on the Main Menu) and triggers it on-demand on the
 * Client thread at EventPriority.HIGHEST the first time the player opens an inventory
 * or container (or on world join if configured).
 */
public final class HEIDeferredLoader {

    private static final HEIDeferredLoader INSTANCE = new HEIDeferredLoader();

    private static volatile boolean deferred = false;
    private static volatile boolean startingNow = false;
    private static volatile boolean started = false;

    private static Object savedProxy;
    private static FMLLoadCompleteEvent savedEvent;

    private HEIDeferredLoader() {}

    public static boolean shouldDeferNow() {
        return !startingNow && !started && !deferred;
    }

    public static void capture(Object proxy, FMLLoadCompleteEvent event) {
        savedProxy = proxy;
        savedEvent = event;
        deferred = true;
        MinecraftForge.EVENT_BUS.register(INSTANCE);
        NomiTurboMod.LOG.info(
            "Deferred Had Enough Items startup out of boot (trigger: {}). Main menu will load without waiting for HEI.",
            NomiTurboConfig.heiDeferredTrigger
        );
    }

    public static boolean isStarted() {
        return started;
    }

    public static void triggerNow(String reason) {
        if (!deferred || started || startingNow) {
            return;
        }
        Object proxy = savedProxy;
        FMLLoadCompleteEvent event = savedEvent;
        if (proxy == null || event == null) {
            started = true;
            return;
        }

        startingNow = true;
        MinecraftForge.EVENT_BUS.unregister(INSTANCE);

        long t0 = System.nanoTime();
        NomiTurboMod.LOG.info("Loading deferred Had Enough Items on-demand (trigger: {})...", reason);
        try {
            HEIIngredientMetaCache.prepareBeforeHeiStart();
            Method loadComplete = proxy.getClass().getMethod("loadComplete", FMLLoadCompleteEvent.class);
            loadComplete.invoke(proxy, event);
            started = true;
            NomiTurboStats.hit("HEIOnDemandLoaded");
            long elapsedMs = (System.nanoTime() - t0) / 1_000_000L;
            NomiTurboMod.LOG.info("On-demand Had Enough Items load finished in {} ms.", elapsedMs);
            HEITooltipCache.flushIfRecording();
            HEIIngredientMetaCache.flushAsyncIfRecording();
        } catch (Throwable t) {
            NomiTurboMod.LOG.error("Failed to run deferred HEI loadComplete: {}", t.toString(), t);
        } finally {
            startingNow = false;
            savedProxy = null;
            savedEvent = null;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onGuiOpen(GuiOpenEvent event) {
        if (!deferred || started || startingNow) {
            return;
        }
        if ("WORLD_JOIN".equalsIgnoreCase(NomiTurboConfig.heiDeferredTrigger)) {
            return;
        }
        if (event.getGui() instanceof GuiContainer) {
            triggerNow("first inventory/container open");
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (!deferred || started || startingNow) {
            return;
        }
        if (!"WORLD_JOIN".equalsIgnoreCase(NomiTurboConfig.heiDeferredTrigger)) {
            return;
        }
        if (event.getWorld() != null && event.getWorld().isRemote
            && event.getEntity() == Minecraft.getMinecraft().player) {
            triggerNow("world join");
        }
    }
}
