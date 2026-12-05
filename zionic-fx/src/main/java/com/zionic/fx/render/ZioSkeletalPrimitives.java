package com.zionic.fx.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/**
 * High-performance shaded & emissive 3D box/wing/cape primitive renderer on Minecraft 26.1.2's
 * SubmitNodeCollector. Enables monumental multi-bone articulated bosses (42m Entropic Dragon &
 * 10m Sgardios, The Cosmos Killer) with directional face shading and Iris HDR Bloom compatibility.
 */
public final class ZioSkeletalPrimitives {
    private ZioSkeletalPrimitives() {}

    /**
     * Submits a directionally shaded opaque 3D cuboid centered on X/Z around (cx, cy, cz) with half-extents (hx, hy, hz).
     */
    public static void submitShadedBox(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        float cx, float cy, float cz,
        float hx, float hy, float hz,
        int baseArgb
    ) {
        final int topCol = scaleBrightness(baseArgb, 1.22f);
        final int botCol = scaleBrightness(baseArgb, 0.58f);
        final int nsCol  = scaleBrightness(baseArgb, 0.92f);
        final int ewCol  = scaleBrightness(baseArgb, 0.76f);

        final float x0 = cx - hx, x1 = cx + hx;
        final float y0 = cy - hy, y1 = cy + hy;
        final float z0 = cz - hz, z1 = cz + hz;

        collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vc) -> {
            // Top (+Y)
            quad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, topCol);
            // Bottom (-Y)
            quad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, botCol);
            // South (+Z)
            quad(pose, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, nsCol);
            // North (-Z)
            quad(pose, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, nsCol);
            // East (+X)
            quad(pose, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, ewCol);
            // West (-X)
            quad(pose, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, ewCol);
        });
    }

    /**
     * Submits an HDR Bloom-compatible emissive 3D cuboid (for glowing runes, white horns, wing membranes, and Hell Annihilator).
     */
    public static void submitEmissiveBox(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        float cx, float cy, float cz,
        float hx, float hy, float hz,
        int emissiveArgb
    ) {
        final float x0 = cx - hx, x1 = cx + hx;
        final float y0 = cy - hy, y1 = cy + hy;
        final float z0 = cz - hz, z1 = cz + hz;

        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
            quad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, emissiveArgb);
            quad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, emissiveArgb);
            quad(pose, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, emissiveArgb);
            quad(pose, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, emissiveArgb);
            quad(pose, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, emissiveArgb);
            quad(pose, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, emissiveArgb);
        });
    }

    /**
     * Submits a double-sided emissive quad (ideal for colossal dragon wing membranes and Sgardios's Universe Cape).
     */
    public static void submitDoubleSidedQuad(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        float ax, float ay, float az,
        float bx, float by, float bz,
        float cx, float cy, float cz,
        float dx, float dy, float dz,
        int argb,
        boolean emissive
    ) {
        collector.submitCustomGeometry(
            poseStack,
            emissive ? RenderTypes.lightning() : RenderTypes.debugQuads(),
            (pose, vc) -> {
                quad(pose, vc, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, argb);
                quad(pose, vc, dx, dy, dz, cx, cy, cz, bx, by, bz, ax, ay, az, argb);
            }
        );
    }

    private static void quad(
        PoseStack.Pose pose,
        VertexConsumer vc,
        float x0, float y0, float z0,
        float x1, float y1, float z1,
        float x2, float y2, float z2,
        float x3, float y3, float z3,
        int argb
    ) {
        vc.addVertex(pose, x0, y0, z0).setColor(argb);
        vc.addVertex(pose, x1, y1, z1).setColor(argb);
        vc.addVertex(pose, x2, y2, z2).setColor(argb);
        vc.addVertex(pose, x3, y3, z3).setColor(argb);
    }

    public static int scaleBrightness(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.clamp(Math.round(((argb >>> 16) & 0xFF) * factor), 0, 255);
        int g = Math.clamp(Math.round(((argb >>> 8) & 0xFF) * factor), 0, 255);
        int b = Math.clamp(Math.round((argb & 0xFF) * factor), 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
