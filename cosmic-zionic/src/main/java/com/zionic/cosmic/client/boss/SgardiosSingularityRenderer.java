package com.zionic.cosmic.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zionic.cosmic.boss.SgardiosSingularityEntity;
import com.zionic.core.color.ZioPalette;
import com.zionic.fx.mesh.ProceduralMeshCache;
import com.zionic.fx.render.ZioFxRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Quaternionf;

/**
 * Renders Sgardios's Singularity Black Hole projectiles (with starlight-white accretion halo)
 * and the glowing White-Hole Cataclysm sphere with luminous white accretion rings.
 */
public class SgardiosSingularityRenderer extends EntityRenderer<SgardiosSingularityEntity, SgardiosSingularityRenderState> {
    public SgardiosSingularityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected boolean affectedByCulling(SgardiosSingularityEntity entity) {
        return false;
    }

    @Override
    public SgardiosSingularityRenderState createRenderState() {
        return new SgardiosSingularityRenderState();
    }

    @Override
    public void extractRenderState(SgardiosSingularityEntity entity, SgardiosSingularityRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.radius = entity.getRadius();
        state.whiteHole = entity.isWhiteHole();
        state.spinRad = (entity.tickCount + partialTick) * (state.whiteHole ? 0.42f : 0.28f);
    }

    @Override
    public void submit(
        SgardiosSingularityRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState
    ) {
        poseStack.pushPose();
        if (state.whiteHole) {
            renderWhiteHole(collector, poseStack, state.radius, state.spinRad);
        } else {
            ZioFxRenderer.submitSingularityBlackHole(
                collector,
                poseStack,
                state.radius,
                state.spinRad,
                ZioPalette.SGARDIAN_STAR_WHITE
            );
        }
        poseStack.popPose();
        super.submit(state, poseStack, collector, cameraState);
    }

    private static void renderWhiteHole(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        float radius,
        float spinRad
    ) {
        ZioFxRenderer.submitGlowingSphere(collector, poseStack, radius * 1.42f,
            ZioPalette.withAlpha(ZioPalette.SOLARIS_PRIMARY, 95), false);
        ZioFxRenderer.submitGlowingSphere(collector, poseStack, radius, ZioPalette.SGARDIAN_STAR_WHITE, true);
        ZioFxRenderer.submitGlowingSphere(
            collector,
            poseStack,
            radius * 1.18f,
            ZioPalette.withAlpha(ZioPalette.SGARDIAN_STAR_WHITE, 150),
            false
        );

        float[] ring = ProceduralMeshCache.accretionRing();

        poseStack.pushPose();
        poseStack.mulPose(new Quaternionf().rotateZ(0.38f).rotateY(spinRad));
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) ->
            emitDoubleSidedRing(pose, vc, ring, radius * 1.12f, ZioPalette.SGARDIAN_STAR_WHITE)
        );
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(new Quaternionf().rotateX(1.32f).rotateY(-spinRad * 0.7f));
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, vc) ->
            emitDoubleSidedRing(pose, vc, ring, radius * 0.92f, ZioPalette.withAlpha(ZioPalette.SGARDIAN_STAR_WHITE, 210))
        );
        poseStack.popPose();
    }

    private static void emitDoubleSidedRing(PoseStack.Pose pose, VertexConsumer vc, float[] quads, float scale, int argb) {
        for (int i = 0; i < quads.length; i += 12) {
            vc.addVertex(pose, quads[i] * scale, quads[i + 1] * scale, quads[i + 2] * scale).setColor(argb);
            vc.addVertex(pose, quads[i + 3] * scale, quads[i + 4] * scale, quads[i + 5] * scale).setColor(argb);
            vc.addVertex(pose, quads[i + 6] * scale, quads[i + 7] * scale, quads[i + 8] * scale).setColor(argb);
            vc.addVertex(pose, quads[i + 9] * scale, quads[i + 10] * scale, quads[i + 11] * scale).setColor(argb);
        }
        for (int i = 0; i < quads.length; i += 12) {
            vc.addVertex(pose, quads[i + 9] * scale, quads[i + 10] * scale, quads[i + 11] * scale).setColor(argb);
            vc.addVertex(pose, quads[i + 6] * scale, quads[i + 7] * scale, quads[i + 8] * scale).setColor(argb);
            vc.addVertex(pose, quads[i + 3] * scale, quads[i + 4] * scale, quads[i + 5] * scale).setColor(argb);
            vc.addVertex(pose, quads[i] * scale, quads[i + 1] * scale, quads[i + 2] * scale).setColor(argb);
        }
    }
}
