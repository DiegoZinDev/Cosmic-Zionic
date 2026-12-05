package com.zionic.cosmic.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zionic.cosmic.reactor.SingularityReactorCoreBlockEntity;
import com.zionic.core.color.ZioPalette;
import com.zionic.fx.render.ZioFxRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Renders the central Singularity Black Hole and 4 stabilizer containment beams for a formed Singularity Reactor.
 */
public class SingularityReactorRenderer implements BlockEntityRenderer<SingularityReactorCoreBlockEntity, SingularityReactorRenderState> {
    public SingularityReactorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public SingularityReactorRenderState createRenderState() {
        return new SingularityReactorRenderState();
    }

    @Override
    public void extractRenderState(
        SingularityReactorCoreBlockEntity be,
        SingularityReactorRenderState state,
        float partialTick,
        Vec3 cameraPos,
        ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderState.extractBase(be, state, crumblingOverlay);
        state.formed = be.isFormed();
        state.active = be.getFuel() > 0;
        state.tier = be.getActiveTier();
        state.temperatureRatio = (float) Math.clamp((be.getTemperatureK() - 300.0) / 17_700.0, 0.0, 1.0);
        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.renderTime = (gameTime % 24000L) + partialTick;
    }

    @Override
    public void submit(
        SingularityReactorRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState
    ) {
        if (!state.formed) {
            return;
        }

        Vector3f coreCenter = new Vector3f(0.5f, 0.5f, 0.5f);
        int haloArgb = state.tier.getPrimaryArgb();
        int beamOuter = ZioPalette.withAlpha(haloArgb, state.active ? 200 : 120);
        int beamInner = state.tier.getCoreArgb();
        float beamRadius = state.active ? (0.075f + state.temperatureRatio * 0.055f) : 0.05f;

        // 4 containment plasma beams from cardinal stabilizers (±4 + 0.5f, 0.5f, ±4 + 0.5f) into the core
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            Vector3f from = new Vector3f(
                dir.getStepX() * SingularityReactorCoreBlockEntity.STABILIZER_OFFSET + 0.5f,
                0.5f,
                dir.getStepZ() * SingularityReactorCoreBlockEntity.STABILIZER_OFFSET + 0.5f
            );
            ZioFxRenderer.submitPlasmaBeam(collector, poseStack, from, coreCenter, beamRadius, beamOuter, beamInner);
        }

        // Central Singularity Black Hole singularity
        poseStack.pushPose();
        poseStack.translate(coreCenter.x, coreCenter.y, coreCenter.z);
        float horizonRadius = state.active ? (0.38f + state.temperatureRatio * 0.24f) : 0.28f;
        float spinAngleRad = state.renderTime * (state.active ? 0.14f : 0.04f);
        ZioFxRenderer.submitSingularityBlackHole(collector, poseStack, horizonRadius, spinAngleRad, haloArgb);
        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
