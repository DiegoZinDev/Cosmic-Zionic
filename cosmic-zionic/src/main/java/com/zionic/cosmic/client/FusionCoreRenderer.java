package com.zionic.cosmic.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zionic.core.energy.ZioTier;
import com.zionic.cosmic.fusion.FusionCoreBlockEntity;
import com.zionic.core.color.ZioPalette;
import com.zionic.fx.render.ZioFxRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Iris/Complementary/Bliss-compatible 3D BlockEntityRenderer for ZioNic Fusion Crafting:
 *  - Renders dual-layer volumetric plasma beams from all active Fusion Injectors into the Fusion Core
 *  - Renders a central levitating Plasma Orb (or Singularity Black Hole during Entropic/Sgardian fusions!)
 */
public class FusionCoreRenderer implements BlockEntityRenderer<FusionCoreBlockEntity, FusionCoreRenderState> {
    public FusionCoreRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public FusionCoreRenderState createRenderState() {
        return new FusionCoreRenderState();
    }

    @Override
    public void extractRenderState(
        FusionCoreBlockEntity be,
        FusionCoreRenderState state,
        float partialTick,
        Vec3 cameraPos,
        ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderState.extractBase(be, state, crumblingOverlay);
        state.hasCatalyst = !be.getCatalystStack().isEmpty();
        state.crafting = be.isCrafting();
        state.tier = be.getActiveTier();
        state.progress = be.getProgressRatio();
        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.renderTime = (gameTime % 24000L) + partialTick;
        state.injectorOffsets = be.getActiveInjectorOffsets();
    }

    @Override
    public void submit(
        FusionCoreRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState
    ) {
        if (!state.hasCatalyst && !state.crafting) {
            return;
        }

        float coreY = 0.72f + (float) Math.sin(state.renderTime * 0.09f) * 0.05f;
        Vector3f coreCenter = new Vector3f(0.5f, coreY, 0.5f);

        if (state.crafting) {
            int outerArgb = ZioPalette.withAlpha(state.tier.getPrimaryArgb(), 190);
            int innerArgb = state.tier.getCoreArgb();
            float beamWidth = 0.055f + state.progress * 0.065f;

            // 1. Render 3D Plasma Convergence Beams from every active Fusion Injector
            for (BlockPos rel : state.injectorOffsets) {
                Vector3f from = new Vector3f(rel.getX() + 0.5f, rel.getY() + 0.78f, rel.getZ() + 0.5f);
                ZioFxRenderer.submitPlasmaBeam(
                    collector,
                    poseStack,
                    from,
                    coreCenter,
                    beamWidth,
                    outerArgb,
                    innerArgb
                );
            }

            // 2. Render Central Singularity / Plasma Convergence Sphere
            poseStack.pushPose();
            poseStack.translate(coreCenter.x, coreCenter.y, coreCenter.z);
            float scaleRadius = 0.16f + state.progress * 0.22f;

            if (state.tier == ZioTier.ENTROPIC || state.tier == ZioTier.SGARDIAN) {
                float spinAngleRad = state.renderTime * 0.12f * (1.0f + state.progress * 2.5f);
                ZioFxRenderer.submitSingularityBlackHole(
                    collector,
                    poseStack,
                    scaleRadius,
                    spinAngleRad,
                    state.tier.getPrimaryArgb()
                );
            } else {
                ZioFxRenderer.submitGlowingSphere(collector, poseStack, scaleRadius * 0.65f, innerArgb, true);
                ZioFxRenderer.submitGlowingSphere(collector, poseStack, scaleRadius, ZioPalette.withAlpha(state.tier.getPrimaryArgb(), 145), false);
            }
            poseStack.popPose();
        } else {
            // Idle floating catalyst aura
            poseStack.pushPose();
            poseStack.translate(coreCenter.x, coreCenter.y, coreCenter.z);
            ZioFxRenderer.submitGlowingSphere(
                collector,
                poseStack,
                0.13f,
                ZioPalette.withAlpha(ZioPalette.PROTO_ZIO_PRIMARY, 140),
                false
            );
            poseStack.popPose();
        }
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
