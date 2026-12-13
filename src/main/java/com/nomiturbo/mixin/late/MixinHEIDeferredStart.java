package com.nomiturbo.mixin.late;

import com.nomiturbo.NomiTurboConfig;
import com.nomiturbo.NomiTurboMod;
import com.nomiturbo.NomiTurboStats;
import com.nomiturbo.cache.HEIDeferredLoader;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/**
 * Intercepts Had Enough Items' ProxyCommonClient#loadComplete during game boot
 * so HEI takes 0 ms at startup and loads on-demand when the player first opens
 * an inventory or container.
 *
 * Also guards ProxyCommonClient#onClientConnectedToServer and
 * #onClientDisconnectionFromServer while HEI is still deferred, replaying the
 * connect event right after HEI initializes so world bookmarks stay intact.
 */
@Pseudo
@Mixin(targets = "mezz.jei.startup.ProxyCommonClient", remap = false)
public abstract class MixinHEIDeferredStart {

    @Inject(
        method = "loadComplete(Lnet/minecraftforge/fml/common/event/FMLLoadCompleteEvent;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void nomiturbo$deferHeiStartup(FMLLoadCompleteEvent event, CallbackInfo ci) {
        if (!NomiTurboConfig.heiDeferredStart) {
            return;
        }
        if (HEIDeferredLoader.shouldDeferNow()) {
            HEIDeferredLoader.capture(this, event);
            NomiTurboStats.hit("HEIStartupDeferred");
            ci.cancel();
        }
    }

    @Inject(
        method = "onClientConnectedToServer(Lnet/minecraftforge/fml/common/network/FMLNetworkEvent$ClientConnectedToServerEvent;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void nomiturbo$deferClientConnected(FMLNetworkEvent.ClientConnectedToServerEvent event, CallbackInfo ci) {
        if (!HEIDeferredLoader.isDeferredPending()) {
            return;
        }
        final Object self = this;
        final FMLNetworkEvent.ClientConnectedToServerEvent savedEvent = event;
        HEIDeferredLoader.addPostHeiCallback(() -> {
            try {
                Method m = self.getClass().getMethod("onClientConnectedToServer", FMLNetworkEvent.ClientConnectedToServerEvent.class);
                m.invoke(self, savedEvent);
            } catch (Throwable t) {
                NomiTurboMod.LOG.warn("Failed to replay HEI onClientConnectedToServer: {}", t.toString());
            }
        });
        NomiTurboStats.hit("HEIConnectEventDeferred");
        ci.cancel();
    }

    @Inject(
        method = "onClientDisconnectionFromServer(Lnet/minecraftforge/fml/common/network/FMLNetworkEvent$ClientDisconnectionFromServerEvent;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void nomiturbo$skipDisconnectWhileDeferred(FMLNetworkEvent.ClientDisconnectionFromServerEvent event, CallbackInfo ci) {
        if (HEIDeferredLoader.isDeferredPending()) {
            ci.cancel();
        }
    }
}
