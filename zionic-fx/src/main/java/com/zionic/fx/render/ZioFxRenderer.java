package com.zionic.fx.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zionic.core.color.ZioPalette;
import com.zionic.fx.mesh.ProceduralMeshCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Pure Minecraft 26.1.2 SubmitNodeCollector procedural geometry renderer.
 * Uses native RenderTypes.lightning() and RenderTypes.debugQuads() so Complementary, Unbound,
 * and Bliss Shaders on Iris apply natural HDR Bloom without custom OpenGL state corruption.
 */
public final class ZioFxRenderer {
    private ZioFxRenderer() {}

    /**
     * Submits a dual-layered volumetric plasma beam between local start and end coordinates.
     * Inner core renders starlight-white; outer sheath renders in tier plasma color.
     */
    public static void submitPlasmaBeam(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        Vector3f from,
        Vector3f to,
        float radius,
        int outerArgb,
        int innerArgb
    ) {
        Vector3f dir = new Vector3f(to).sub(from);
        float len = dir.length();
        if (len < 1.0e-4f) return;
        dir.div(len);

        Vector3f upRef = Math.abs(dir.y) > 0.92f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        Vector3f sideA = new Vector3f(dir).cross(upRef).normalize();
        Vector3f sideB = new Vector3f(dir).cross(sideA).normalize();

        final Vector3f f = new Vector3f(from);
        final Vector3f t = new Vector3f(to);

        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
            // Outer glowing plasma sheath (crossed ribbons)
            emitBeamRibbon(pose, vc, f, t, sideA, radius, outerArgb);
            emitBeamRibbon(pose, vc, f, t, sideB, radius, outerArgb);

            // Inner white-hot core
            float innerR = radius * 0.42f;
            emitBeamRibbon(pose, vc, f, t, sideA, innerR, innerArgb);
            emitBeamRibbon(pose, vc, f, t, sideB, innerR, innerArgb);
        });
    }

    private static void emitBeamRibbon(
        PoseStack.Pose pose,
        VertexConsumer vc,
        Vector3f from,
        Vector3f to,
        Vector3f axis,
        float halfWidth,
        int argb
    ) {
        float ox = axis.x * halfWidth;
        float oy = axis.y * halfWidth;
        float oz = axis.z * halfWidth;

        // Front face
        vc.addVertex(pose, from.x - ox, from.y - oy, from.z - oz).setColor(argb);
        vc.addVertex(pose, from.x + ox, from.y + oy, from.z + oz).setColor(argb);
        vc.addVertex(pose, to.x + ox, to.y + oy, to.z + oz).setColor(argb);
        vc.addVertex(pose, to.x - ox, to.y - oy, to.z - oz).setColor(argb);

        // Back face (so ribbon is visible from both sides regardless of culling)
        vc.addVertex(pose, to.x - ox, to.y - oy, to.z - oz).setColor(argb);
        vc.addVertex(pose, to.x + ox, to.y + oy, to.z + oz).setColor(argb);
        vc.addVertex(pose, from.x + ox, from.y + oy, from.z + oz).setColor(argb);
        vc.addVertex(pose, from.x - ox, from.y - oy, from.z - oz).setColor(argb);
    }

    /**
     * Submits a glowing procedural energy sphere (used for Fusion Crafting cores and Energy Cores).
     */
    public static void submitGlowingSphere(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        float radius,
        int argb,
        boolean highDetail
    ) {
        float[] mesh = highDetail ? ProceduralMeshCache.sphereMed() : ProceduralMeshCache.sphereLow();
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
            emitScaledMesh(pose, vc, mesh, radius, argb);
        });
    }

    /**
     * Submits a Gargantua / Singularity-style relativistic Black Hole:
     * Pitch-black event horizon sphere surrounded by a tilted, glowing white/accretion lensing halo.
     */
    public static void submitSingularityBlackHole(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        float horizonRadius,
        float spinAngleRad,
        int haloArgb
    ) {
        float[] sphere = ProceduralMeshCache.sphereLow();
        float[] ring = ProceduralMeshCache.accretionRing();

        // 1. Pitch-black event horizon core + thin white photon sphere shell
        collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vc) -> {
            emitScaledMesh(pose, vc, sphere, horizonRadius, ZioPalette.HELL_ANNIHILATOR_BLACK);
        });

        // 2. Glowing relativistic accretion disk + perpendicular gravitational lensing halo
        poseStack.pushPose();
        poseStack.mulPose(new Quaternionf().rotateZ(0.38f).rotateY(spinAngleRad));
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
            emitDoubleSidedMesh(pose, vc, ring, horizonRadius, haloArgb);
            emitScaledMesh(pose, vc, sphere, horizonRadius * 1.06f, ZioPalette.withAlpha(haloArgb, 90));
        });
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(new Quaternionf().rotateX(1.32f).rotateY(-spinAngleRad * 0.6f));
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) -> {
            emitDoubleSidedMesh(pose, vc, ring, horizonRadius * 0.82f, ZioPalette.withAlpha(ZioPalette.SGARDIAN_STAR_WHITE, 190));
        });
        poseStack.popPose();
    }

    private static void emitScaledMesh(PoseStack.Pose pose, VertexConsumer vc, float[] quads, float scale, int argb) {
        for (int i = 0; i < quads.length; i += 12) {
            vc.addVertex(pose, quads[i] * scale, quads[i + 1] * scale, quads[i + 2] * scale).setColor(argb);
            vc.addVertex(pose, quads[i + 3] * scale, quads[i + 4] * scale, quads[i + 5] * scale).setColor(argb);
            vc.addVertex(pose, quads[i + 6] * scale, quads[i + 7] * scale, quads[i + 8] * scale).setColor(argb);
            vc.addVertex(pose, quads[i + 9] * scale, quads[i + 10] * scale, quads[i + 11] * scale).setColor(argb);
        }
    }

    private static void emitDoubleSidedMesh(PoseStack.Pose pose, VertexConsumer vc, float[] quads, float scale, int argb) {
        emitScaledMesh(pose, vc, quads, scale, argb);
        for (int i = 0; i < quads.length; i += 12) {
            vc.addVertex(pose, quads[i + 9] * scale, quads[i + 10] * scale, quads[i + 11] * scale).setColor(argb);
            vc.addVertex(pose, quads[i + 6] * scale, quads[i + 7] * scale, quads[i + 8] * scale).setColor(argb);
            vc.addVertex(pose, quads[i + 3] * scale, quads[i + 4] * scale, quads[i + 5] * scale).setColor(argb);
            vc.addVertex(pose, quads[i] * scale, quads[i + 1] * scale, quads[i + 2] * scale).setColor(argb);
        }
    }
}
