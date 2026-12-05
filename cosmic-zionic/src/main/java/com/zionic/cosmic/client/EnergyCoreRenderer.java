package com.zionic.cosmic.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zionic.cosmic.energy.EnergyCoreBlockEntity;
import com.zionic.fx.render.ZioFxRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

public final class EnergyCoreRenderer implements BlockEntityRenderer<EnergyCoreBlockEntity, EnergyCoreRenderer.State> {
    public static final class State extends BlockEntityRenderState { boolean formed; int tier; float time; }
    public EnergyCoreRenderer(BlockEntityRendererProvider.Context context) {}
    public State createRenderState() { return new State(); }
    public void extractRenderState(EnergyCoreBlockEntity be, State state, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderState.extractBase(be, state, overlay);
        state.formed = be.formed(); state.tier = be.tier();
        state.time = (be.getLevel() == null ? 0 : be.getLevel().getGameTime() % 24000) + partial;
    }
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.formed) return;
        int color = state.tier <= 3 ? 0xB000E5FF : state.tier <= 6 ? 0xB0FFB300 : state.tier <= 8 ? 0xB0FF1744 : 0xB0D500F9;
        pose.pushPose(); pose.translate(0.5, 1.5, 0.5);
        float radius = 0.5f + state.tier * 0.06f;
        ZioFxRenderer.submitGlowingSphere(collector, pose, radius * 0.65f, 0xFFF8FAFC, true);
        ZioFxRenderer.submitGlowingSphere(collector, pose, radius, color, false);
        for (int i = 0; i < 4; i++) {
            double angle = state.time * 0.025 + i * Math.PI / 2;
            pose.pushPose(); pose.translate(Math.cos(angle) * (radius + 0.35), Math.sin(angle * 2) * 0.15, Math.sin(angle) * (radius + 0.35));
            ZioFxRenderer.submitGlowingSphere(collector, pose, 0.09f, color | 0xFF000000, true);
            pose.popPose();
        }
        pose.popPose();
    }
    public int getViewDistance() { return 96; }
}
