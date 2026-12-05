package com.zionic.fx.camera;

import net.minecraft.world.phys.Vec3;

/**
 * Cinematic Cataclysm-grade client camera trauma, directional screen shake, and pre-supernova FOV pulse manager.
 */
public final class ZioCameraManager {
    private static volatile float shakeIntensity = 0.0f;
    private static volatile int shakeTicksRemaining = 0;
    private static volatile int shakeTotalTicks = 1;
    private static volatile float fovPulseOffset = 0.0f;
    private static long tickCounter = 0L;

    private ZioCameraManager() {}

    /**
     * Triggers screen shake attenuated by distance from the epicenter.
     */
    public static void triggerShakeAt(Vec3 sourcePos, Vec3 listenerPos, float maxIntensityDegrees, double maxRadius, int durationTicks) {
        double dist = sourcePos.distanceTo(listenerPos);
        if (dist >= maxRadius) return;
        float falloff = (float) Math.pow(1.0 - (dist / maxRadius), 1.65);
        triggerLocalShake(maxIntensityDegrees * falloff, durationTicks);
    }

    public static void triggerLocalShake(float intensityDegrees, int durationTicks) {
        if (intensityDegrees >= shakeIntensity || shakeTicksRemaining <= 0) {
            shakeIntensity = Math.min(intensityDegrees, 18.0f);
            shakeTicksRemaining = Math.max(durationTicks, 1);
            shakeTotalTicks = shakeTicksRemaining;
        }
    }

    /**
     * Convenience trauma helper (0.0 .. 1.0+) that triggers proportional screen shake + subtle FOV punch.
     */
    public static void addTrauma(float trauma) {
        float clamped = Math.clamp(trauma, 0.05f, 2.5f);
        triggerLocalShake(clamped * 5.5f, Math.max(8, Math.round(clamped * 22.0f)));
        if (clamped >= 0.35f) {
            triggerFovPulse(clamped * 4.5f);
        }
    }

    public static void triggerFovPulse(float deltaFov) {
        fovPulseOffset = Math.clamp(fovPulseOffset + deltaFov, -25.0f, 35.0f);
    }

    public static void clientTick() {
        tickCounter++;
        if (shakeTicksRemaining > 0) {
            shakeTicksRemaining--;
            if (shakeTicksRemaining == 0) {
                shakeIntensity = 0.0f;
            }
        }
        fovPulseOffset *= 0.84f;
        if (Math.abs(fovPulseOffset) < 0.05f) {
            fovPulseOffset = 0.0f;
        }
    }

    public static float computeYawOffset(float partialTick) {
        if (shakeTicksRemaining <= 0 || shakeIntensity <= 0.001f) return 0.0f;
        float decay = Math.max(0.0f, (shakeTicksRemaining - partialTick) / (float) shakeTotalTicks);
        double t = (tickCounter + partialTick) * 1.9;
        return (float) (Math.sin(t) * Math.cos(t * 0.7) * shakeIntensity * decay * decay);
    }

    public static float computePitchOffset(float partialTick) {
        if (shakeTicksRemaining <= 0 || shakeIntensity <= 0.001f) return 0.0f;
        float decay = Math.max(0.0f, (shakeTicksRemaining - partialTick) / (float) shakeTotalTicks);
        double t = (tickCounter + partialTick) * 2.3 + 1.1;
        return (float) (Math.sin(t) * shakeIntensity * 0.85f * decay * decay);
    }

    public static float computeRollOffset(float partialTick) {
        if (shakeTicksRemaining <= 0 || shakeIntensity <= 0.001f) return 0.0f;
        float decay = Math.max(0.0f, (shakeTicksRemaining - partialTick) / (float) shakeTotalTicks);
        double t = (tickCounter + partialTick) * 1.4 + 2.4;
        return (float) (Math.cos(t) * shakeIntensity * 0.45f * decay * decay);
    }

    public static float getFovPulseOffset() {
        return fovPulseOffset;
    }
}
