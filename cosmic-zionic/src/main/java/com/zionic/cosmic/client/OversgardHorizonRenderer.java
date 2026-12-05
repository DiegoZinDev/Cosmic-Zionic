package com.zionic.cosmic.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zionic.cosmic.dimension.SgardiosPedestalBlockEntity;
import com.zionic.cosmic.dimension.ZioDimensions;
import com.zionic.core.color.ZioPalette;
import com.zionic.fx.render.ZioFxRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Renders the floating Sgardios rune orb above the Sgardios Pedestal and, inside
 * THE OVERSGARD, projects 6 Gargantua black holes and 5 expanding pre-supernova
 * supergiant stars around the 360° horizon using Iris/Complementary/Bliss-safe
 * native RenderTypes.
 */
public class OversgardHorizonRenderer implements BlockEntityRenderer<SgardiosPedestalBlockEntity, OversgardHorizonRenderState> {
    private record BlackHoleSpec(float angleRad, float distance, float elevationY, float radius, float spinSpeed, int haloColor) {}
    private record SupernovaSpec(float angleRad, float distance, float elevationY, float baseRadius, float phaseOffset) {}

    private static final BlackHoleSpec[] BLACK_HOLES = {
        new BlackHoleSpec(0.00f, 196.0f, 26.0f, 14.5f,  0.025f, ZioPalette.SGARDIAN_MAGENTA),
        new BlackHoleSpec(1.05f, 234.0f, 78.0f, 21.0f, -0.020f, ZioPalette.SGARDIAN_PURPLE),
        new BlackHoleSpec(2.08f, 210.0f, 44.0f, 16.0f,  0.032f, ZioPalette.SGARDIAN_STAR_WHITE),
        new BlackHoleSpec(3.14f, 242.0f, 92.0f, 22.0f, -0.018f, ZioPalette.SGARDIAN_MAGENTA),
        new BlackHoleSpec(4.22f, 188.0f, 20.0f, 12.5f,  0.028f, ZioPalette.SGARDIAN_PURPLE),
        new BlackHoleSpec(5.25f, 224.0f, 64.0f, 18.5f, -0.024f, ZioPalette.SGARDIAN_STAR_WHITE)
    };

    private static final SupernovaSpec[] SUPERNOVA_STARS = {
        new SupernovaSpec(0.52f, 218.0f,  54.0f, 18.0f, 0.00f),
        new SupernovaSpec(1.56f, 192.0f, 106.0f, 23.5f, 1.25f),
        new SupernovaSpec(2.62f, 240.0f,  32.0f, 14.5f, 2.50f),
        new SupernovaSpec(3.68f, 205.0f,  84.0f, 20.5f, 3.75f),
        new SupernovaSpec(4.74f, 230.0f,  68.0f, 16.5f, 5.00f)
    };

    public OversgardHorizonRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public OversgardHorizonRenderState createRenderState() {
        return new OversgardHorizonRenderState();
    }

    @Override
    public void extractRenderState(
        SgardiosPedestalBlockEntity be,
        OversgardHorizonRenderState state,
        float partialTick,
        Vec3 cameraPos,
        ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderState.extractBase(be, state, crumblingOverlay);
        state.inOversgard = be.getLevel() != null && be.getLevel().dimension().equals(ZioDimensions.THE_OVERSGARD);
        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.renderTime = (gameTime % 24000L) + partialTick;
    }

    @Override
    public void submit(
        OversgardHorizonRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState
    ) {
        // 1. Floating glowing amber/purple rune orb ~1.1m above the pedestal
        float bob = Mth.sin(state.renderTime * 0.08f) * 0.07f;
        poseStack.pushPose();
        poseStack.translate(0.5f, 1.65f + bob, 0.5f);
        ZioFxRenderer.submitGlowingSphere(collector, poseStack, 0.08f, ZioPalette.SGARDIAN_STAR_WHITE, true);
        ZioFxRenderer.submitGlowingSphere(collector, poseStack, 0.14f, ZioPalette.withAlpha(ZioPalette.SGARDIAN_RUNE_AMBER, 225), true);
        ZioFxRenderer.submitGlowingSphere(collector, poseStack, 0.23f, ZioPalette.withAlpha(ZioPalette.SGARDIAN_PURPLE, 140), false);
        poseStack.popPose();

        if (!state.inOversgard) {
            return;
        }

        // 2. Distant Horizon Cosmos: 6 Colossal Gargantua Black Holes
        for (BlackHoleSpec hole : BLACK_HOLES) {
            float x = 0.5f + Mth.cos(hole.angleRad()) * hole.distance();
            float z = 0.5f + Mth.sin(hole.angleRad()) * hole.distance();
            poseStack.pushPose();
            poseStack.translate(x, hole.elevationY(), z);
            ZioFxRenderer.submitSingularityBlackHole(
                collector,
                poseStack,
                hole.radius(),
                state.renderTime * hole.spinSpeed(),
                hole.haloColor()
            );
            poseStack.popPose();
        }

        // 3. Distant Horizon Cosmos: 5 Expanding Pre-Supernova Supergiant Stars
        for (SupernovaSpec star : SUPERNOVA_STARS) {
            float x = 0.5f + Mth.cos(star.angleRad()) * star.distance();
            float z = 0.5f + Mth.sin(star.angleRad()) * star.distance();
            float wave = Mth.sin(state.renderTime * 0.045f + star.phaseOffset());
            float radius = star.baseRadius() * (1.0f + 0.28f * wave);

            poseStack.pushPose();
            poseStack.translate(x, star.elevationY(), z);
            ZioFxRenderer.submitGlowingSphere(collector, poseStack, radius * 0.42f, ZioPalette.SGARDIAN_STAR_WHITE, true);
            ZioFxRenderer.submitGlowingSphere(collector, poseStack, radius * 0.74f, ZioPalette.withAlpha(ZioPalette.SOLARIS_PRIMARY, 215), true);
            ZioFxRenderer.submitGlowingSphere(collector, poseStack, radius, ZioPalette.withAlpha(ZioPalette.SGARDIAN_MAGENTA, 120), false);
            poseStack.popPose();
        }
    }

    @Override
    public int getViewDistance() {
        return 1024;
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }
}
