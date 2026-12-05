package com.zionic.cosmic.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zionic.cosmic.boss.SingularityProjectileEntity;
import com.zionic.core.color.ZioPalette;
import com.zionic.fx.render.ZioFxRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/**
 * Renders the Entropic Dragon's charged Singularity Black Hole projectile using ZioFxRenderer.
 */
public class SingularityProjectileRenderer extends EntityRenderer<SingularityProjectileEntity, SingularityProjectileRenderState> {
    public SingularityProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected boolean affectedByCulling(SingularityProjectileEntity entity) {
        return false;
    }

    @Override
    public SingularityProjectileRenderState createRenderState() {
        return new SingularityProjectileRenderState();
    }

    @Override
    public void extractRenderState(SingularityProjectileEntity entity, SingularityProjectileRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.radius = entity.getRadius();
        float t = entity.tickCount + partialTick;
        state.spinRad = t * (entity.isLaunched() ? 0.34f : 0.18f);
    }

    @Override
    public void submit(
        SingularityProjectileRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState
    ) {
        poseStack.pushPose();
        poseStack.translate(0.0f, state.radius * 0.35f, 0.0f);
        ZioFxRenderer.submitSingularityBlackHole(collector, poseStack, state.radius, state.spinRad, ZioPalette.ENTROPIC_PRIMARY);
        poseStack.popPose();
        super.submit(state, poseStack, collector, cameraState);
    }
}
