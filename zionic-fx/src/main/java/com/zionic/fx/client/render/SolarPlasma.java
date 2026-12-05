package com.zionic.fx.client.render;

import com.geckolib.cache.model.GeoBone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zionic.fx.ZionicFXMod;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.joml.Matrix4f;

final class SolarPlasma implements SubmitNodeCollector.CustomGeometryRenderer {
    private static final SolarPlasma DRAW = new SolarPlasma();
    private static final ThreadLocal<Matrix4f> TRANSFORM = ThreadLocal.withInitial(Matrix4f::new);

    private SolarPlasma() {}

    static void submit(PoseStack stack, GeoBone blade, SubmitNodeCollector collector) {
        float bob = blade.frameSnapshot == null ? 0 : blade.frameSnapshot.getTranslateY();
        float scale = 1;
        for (GeoBone sibling : blade.parent().children()) {
            if (sibling.name().equals("guard_gem") && sibling.frameSnapshot != null)
                scale = sibling.frameSnapshot.getScaleY();
        }
        float start = SolarEnergy.bridgeStart(scale, bob);
        stack.pushPose();
        stack.mulPose(TRANSFORM.get().identity().m11(SolarEnergy.bridgeSpan(start)).m31(start / 16));
        collector.order(3).submitCustomGeometry(stack, SwordRenderTypes.additive(SwordRenderTypes.LIGHT_ATLAS), DRAW);
        stack.popPose();
    }

    @Override
    public void render(PoseStack.Pose pose, VertexConsumer buffer) {
        double time = SolarBladeLayer.time();
        float gain = ZionicFXMod.AURA_INTENSITY.get().floatValue();
        for (int strand = 0; strand < SolarEnergy.STRANDS; strand++) {
            double angle = strand * Math.TAU / SolarEnergy.STRANDS;
            float x = SolarEnergy.x(angle, 0, time), z = SolarEnergy.z(angle, 0, time);
            int color = color(0, strand, time, gain);
            for (int i = 1; i <= SolarEnergy.SEGMENTS; i++) {
                float t = (float)i / SolarEnergy.SEGMENTS, previous = (float)(i - 1) / SolarEnergy.SEGMENTS;
                float nextX = SolarEnergy.x(angle, t, time), nextZ = SolarEnergy.z(angle, t, time);
                float width = .16f - .077f * t;
                int nextColor = color(t, strand, time, gain);
                for (int face = -1; face <= 1; face += 2) {
                    strip(pose, buffer, x, previous, z, nextX, t, nextZ, face * width, 0, color, nextColor);
                    strip(pose, buffer, x, previous, z, nextX, t, nextZ, 0, face * width, color, nextColor);
                }
                x = nextX;
                z = nextZ;
                color = nextColor;
            }
        }
    }

    private static int color(float t, int strand, double time, float gain) {
        double path = .8 + t * 1.62;
        float intensity = (float)(.54 + .36 * SolarEnergy.wave(path, time + strand * 2));
        return SwordRenderTypes.premultiply(SolarEnergy.cyan(path, strand * .27, time, gain * intensity));
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float tx, float ty,
                              float tz, float wx, float wz, int from, int to) {
        vertex(pose, out, x - wx, y, z - wz, 0, from);
        vertex(pose, out, x + wx, y, z + wz, 1, from);
        vertex(pose, out, tx + wx, ty, tz + wz, 1, to);
        vertex(pose, out, tx - wx, ty, tz - wz, 0, to);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, int color) {
        SwordRenderTypes.vertex(pose, out, x / 16, y / 16, z / 16, u, .5f, color);
    }
}
