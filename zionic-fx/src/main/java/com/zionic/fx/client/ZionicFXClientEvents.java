package com.zionic.fx.client;

import com.zionic.fx.ZionicFXMod;
import com.zionic.fx.camera.ZioCameraManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = ZionicFXMod.MOD_ID, value = Dist.CLIENT)
public final class ZionicFXClientEvents {
    private ZionicFXClientEvents() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        ZioCameraManager.clientTick();
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float pt = (float) event.getPartialTick();
        float dy = ZioCameraManager.computeYawOffset(pt);
        float dp = ZioCameraManager.computePitchOffset(pt);
        float dr = ZioCameraManager.computeRollOffset(pt);
        if (dy != 0.0f || dp != 0.0f || dr != 0.0f) {
            event.setYaw(event.getYaw() + dy);
            event.setPitch(event.getPitch() + dp);
            event.setRoll(event.getRoll() + dr);
        }
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        float offset = ZioCameraManager.getFovPulseOffset();
        if (offset != 0.0f) {
            event.setFOV(event.getFOV() + offset);
        }
    }
}
