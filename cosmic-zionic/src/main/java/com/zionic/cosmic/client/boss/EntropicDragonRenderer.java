package com.zionic.cosmic.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zionic.cosmic.boss.EntropicDragonEntity;
import com.zionic.core.color.ZioPalette;
import com.zionic.fx.render.ZioFxRenderer;
import com.zionic.fx.render.ZioSkeletalPrimitives;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * Colossal (~42m wingspan) articulated 3D renderer for the Entropic Dragon boss.
 * Built with hierarchical PoseStack bone transforms, ZioSkeletalPrimitives, and an embedded
 * spinning Singularity Black Hole in the chest cavity.
 */
public class EntropicDragonRenderer extends EntityRenderer<EntropicDragonEntity, EntropicDragonRenderState> {
    private static final int OBSIDIAN_PURPLE_SCALE = 0xFF2A0845;
    private static final int HIGHLIGHT_VIOLET_PLATE = ZioPalette.SGARDIAN_PURPLE; // #7B2CBF
    private static final int MAGENTA_ARMOR = ZioPalette.SGARDIAN_MAGENTA;
    private static final int STARLIGHT_WHITE = ZioPalette.SGARDIAN_STAR_WHITE;  // #F8FAFC
    private static final int EYE_GLOW = ZioPalette.PROTO_ZIO_PRIMARY;

    public EntropicDragonRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 4.5f;
    }

    @Override
    protected boolean affectedByCulling(EntropicDragonEntity entity) {
        // Never frustum-clip the colossal ~42m wingspan
        return false;
    }

    @Override
    public EntropicDragonRenderState createRenderState() {
        return new EntropicDragonRenderState();
    }

    @Override
    public void extractRenderState(EntropicDragonEntity entity, EntropicDragonRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yRot = entity.getViewYRot(partialTick);
        state.animState = entity.getAnimState();
        state.moveProgress = entity.getMoveProgress();
        state.ageInTicks = entity.tickCount + partialTick;
    }

    @Override
    public void submit(
        EntropicDragonRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState
    ) {
        float t = state.ageInTicks;
        float hoverBob = Mth.sin(t * 0.08f) * 0.35f;

        poseStack.pushPose();
        // Align +Z local axis with the dragon's facing yaw
        poseStack.mulPose(new Quaternionf().rotateY(-state.yRot * Mth.DEG_TO_RAD));
        poseStack.translate(0.0f, 5.25f + hoverBob, 0.0f);
        poseStack.mulPose(new Quaternionf().rotateX(-75.0f * Mth.DEG_TO_RAD));

        if (state.animState == EntropicDragonEntity.ANIM_ABYSSAL_DIVE && state.moveProgress > 0.35f) {
            poseStack.mulPose(new Quaternionf().rotateX(22.0f * Mth.DEG_TO_RAD));
        } else if (state.animState == EntropicDragonEntity.ANIM_SINGULARITY_ROAR) {
            poseStack.mulPose(new Quaternionf().rotateX(-12.0f * Mth.DEG_TO_RAD));
        }

        renderTorsoAndChestSingularity(collector, poseStack, t);
        renderNeckAndHead(collector, poseStack, state, t);
        renderWings(collector, poseStack, state, t);
        renderTail(collector, poseStack, t);
        renderLegs(collector, poseStack, t);
        renderArms(collector, poseStack, t);

        poseStack.popPose();
        super.submit(state, poseStack, collector, cameraState);
    }

    private void renderTorsoAndChestSingularity(SubmitNodeCollector collector, PoseStack poseStack, float t) {
        // ~8m long core torso (half-extent hz = 4.0m)
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.0f, 0.0f, 1.65f, 1.45f, 4.0f, OBSIDIAN_PURPLE_SCALE);
        // Layered Highlight-Violet (#7B2CBF) armored chest & dorsal carapace plates
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 1.15f, 0.35f, 1.40f, 0.45f, 3.5f, HIGHLIGHT_VIOLET_PLATE);
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -0.95f, 1.20f, 1.35f, 0.45f, 2.2f, HIGHLIGHT_VIOLET_PLATE);
        // Framed magenta chest panels lead the eye to the singularity.
        for (int side = -1; side <= 1; side += 2) {
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, side * 1.08f, -0.65f, 2.4f,
                0.28f, 0.58f, 1.05f, MAGENTA_ARMOR);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, side * 1.38f, -0.55f, 2.45f,
                0.08f, 0.38f, 0.72f, STARLIGHT_WHITE);
        }
        // Broad shoulder girdle
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.45f, 2.55f, 2.20f, 1.15f, 1.35f, OBSIDIAN_PURPLE_SCALE);
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.90f, 2.55f, 2.35f, 0.40f, 1.15f, HIGHLIGHT_VIOLET_PLATE);

        // Starlight-White dorsal spines running down the back
        for (int i = 0; i < 6; i++) {
            float sz = 3.1f - i * 1.25f;
            float sh = 0.65f - i * 0.04f;
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 1.75f + sh * 0.4f, sz, 0.16f, sh, 0.32f, STARLIGHT_WHITE);
        }

        // Live spinning Singularity Black Hole embedded directly in the chest cavity!
        poseStack.pushPose();
        poseStack.translate(0.0f, -0.35f, 2.10f);
        ZioFxRenderer.submitSingularityBlackHole(collector, poseStack, 1.45f, t * 0.14f, ZioPalette.ENTROPIC_PRIMARY);
        poseStack.popPose();
    }

    private void renderNeckAndHead(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        EntropicDragonRenderState state,
        float t
    ) {
        float neckBob = Mth.sin(t * 0.09f) * 4.0f;
        float roarLift = state.animState == EntropicDragonEntity.ANIM_SINGULARITY_ROAR ? -14.0f : 0.0f;

        poseStack.pushPose();
        poseStack.translate(0.0f, 0.55f, 4.0f);
        poseStack.mulPose(new Quaternionf().rotateX((-10.0f + neckBob + roarLift * 0.5f) * Mth.DEG_TO_RAD));

        // Neck segment 1
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.0f, 1.20f, 0.95f, 0.90f, 1.35f, OBSIDIAN_PURPLE_SCALE);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 1.15f, 1.20f, 0.14f, 0.45f, 0.28f, STARLIGHT_WHITE);

        // Neck segment 2
        poseStack.translate(0.0f, 0.20f, 2.40f);
        poseStack.mulPose(new Quaternionf().rotateX((8.0f - neckBob * 0.5f + roarLift * 0.5f) * Mth.DEG_TO_RAD));
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.0f, 1.10f, 0.85f, 0.82f, 1.25f, HIGHLIGHT_VIOLET_PLATE);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 1.05f, 1.10f, 0.14f, 0.42f, 0.26f, STARLIGHT_WHITE);

        // Draconic Head
        poseStack.translate(0.0f, 0.15f, 2.35f);
        // Cranium & upper snout
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.30f, 0.90f, 1.15f, 0.72f, 1.10f, OBSIDIAN_PURPLE_SCALE);
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.15f, 2.35f, 0.78f, 0.45f, 0.95f, HIGHLIGHT_VIOLET_PLATE);
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.6f, 0.9f, 0.82f, 0.20f, 0.86f, MAGENTA_ARMOR);
        // Crest plate
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.95f, 0.55f, 0.95f, 0.25f, 0.90f, HIGHLIGHT_VIOLET_PLATE);

        // Twin glowing Starlight-White horns sweeping up and back
        for (int side = -1; side <= 1; side += 2) {
            poseStack.pushPose();
            poseStack.translate(side * 0.85f, 0.95f, 0.20f);
            poseStack.mulPose(new Quaternionf().rotateX(-38.0f * Mth.DEG_TO_RAD).rotateZ(side * -18.0f * Mth.DEG_TO_RAD));
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 0.95f, -0.35f, 0.18f, 1.05f, 0.22f, STARLIGHT_WHITE);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 2.15f, -0.55f, 0.11f, 0.65f, 0.14f, STARLIGHT_WHITE);
            poseStack.popPose();

            // Glowing eyes
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, side * 0.96f, 0.45f, 1.45f, 0.22f, 0.14f, 0.28f, EYE_GLOW);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, side * 1.02f, 0.45f, 1.50f, 0.09f, 0.08f, 0.12f, STARLIGHT_WHITE);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, side * 0.54f, -0.35f, 2.65f,
                0.09f, 0.24f, 0.10f, STARLIGHT_WHITE);
        }

        // Hinged Lower Jaw — opens wide during ANIM_SINGULARITY_ROAR!
        float jawOpenDeg = state.animState == EntropicDragonEntity.ANIM_SINGULARITY_ROAR
            ? 44.0f + 8.0f * Mth.sin(t * 0.65f)
            : 6.0f + 3.0f * Mth.sin(t * 0.12f);
        poseStack.pushPose();
        poseStack.translate(0.0f, -0.32f, 0.80f);
        poseStack.mulPose(new Quaternionf().rotateX(jawOpenDeg * Mth.DEG_TO_RAD));
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -0.18f, 1.25f, 0.68f, 0.26f, 1.25f, OBSIDIAN_PURPLE_SCALE);
        // Incandescent white fangs on lower jaw
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, -0.48f, 0.12f, 2.15f, 0.08f, 0.20f, 0.08f, STARLIGHT_WHITE);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.48f, 0.12f, 2.15f, 0.08f, 0.20f, 0.08f, STARLIGHT_WHITE);
        poseStack.popPose();

        poseStack.popPose();
    }

    private void renderWings(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        EntropicDragonRenderState state,
        float t
    ) {
        float innerAngleDeg;
        float outerAngleDeg;
        float sweepYawDeg = -8.0f;

        if (state.animState == EntropicDragonEntity.ANIM_SINGULARITY_ROAR) {
            innerAngleDeg = 18.0f + 3.0f * Mth.sin(t * 0.4f);
            outerAngleDeg = -8.0f;
            sweepYawDeg = 6.0f;
        } else if (state.animState == EntropicDragonEntity.ANIM_WING_TEMPEST
            || state.animState == EntropicDragonEntity.ANIM_SINGULARITY_SPIN) {
            innerAngleDeg = Mth.sin(t * 0.36f) * 30.0f;
            outerAngleDeg = Mth.sin(t * 0.36f - 0.85f) * 24.0f;
        } else if (state.animState == EntropicDragonEntity.ANIM_ABYSSAL_DIVE) {
            innerAngleDeg = 12.0f + Mth.sin(t * 0.2f) * 8.0f;
            outerAngleDeg = -18.0f;
            sweepYawDeg = -28.0f;
        } else {
            innerAngleDeg = Mth.sin(t * 0.14f) * 22.0f;
            outerAngleDeg = Mth.sin(t * 0.14f - 0.75f) * 18.0f;
        }

        final float innerLen = 9.5f;   // 9.5m inner wing bone
        final float outerLen = 11.5f;  // 11.5m outer wing bone -> ~21m per wing = ~42m total wingspan!

        for (int side = -1; side <= 1; side += 2) {
            poseStack.pushPose();
            poseStack.translate(side * 1.65f, 1.05f, 2.15f);
            poseStack.mulPose(new Quaternionf()
                .rotateY(side * sweepYawDeg * Mth.DEG_TO_RAD)
                .rotateZ(side * innerAngleDeg * Mth.DEG_TO_RAD));

            // Inner wing armored spar
            ZioSkeletalPrimitives.submitShadedBox(
                collector, poseStack,
                side * (innerLen * 0.5f), 0.0f, 0.0f,
                innerLen * 0.5f, 0.28f, 0.36f,
                HIGHLIGHT_VIOLET_PLATE
            );
            ZioSkeletalPrimitives.submitEmissiveBox(
                collector, poseStack,
                side * innerLen, 0.0f, 0.15f,
                0.35f, 0.35f, 0.45f,
                STARLIGHT_WHITE
            );

            // Inner Starlight-White emissive wing membrane (#F8FAFC)
            float ix0 = 0.0f;
            float ix1 = side * innerLen;
            ZioSkeletalPrimitives.submitDoubleSidedQuad(
                collector, poseStack,
                ix0, 0.0f, 0.20f,
                ix1, 0.0f, 0.20f,
                ix1, -0.35f, -5.60f,
                ix0, -0.25f, -5.20f,
                STARLIGHT_WHITE,
                true
            );

            // Outer articulated wing bone (~11.5m to reach ~21m per wing)
            poseStack.translate(side * innerLen, 0.0f, 0.0f);
            poseStack.mulPose(new Quaternionf()
                .rotateY(side * -14.0f * Mth.DEG_TO_RAD)
                .rotateZ(side * outerAngleDeg * Mth.DEG_TO_RAD));

            ZioSkeletalPrimitives.submitShadedBox(
                collector, poseStack,
                side * (outerLen * 0.5f), 0.0f, 0.0f,
                outerLen * 0.5f, 0.20f, 0.26f,
                OBSIDIAN_PURPLE_SCALE
            );

            // Primary outer white wing membrane + extended feather ribs
            float ox1 = side * outerLen;
            ZioSkeletalPrimitives.submitDoubleSidedQuad(
                collector, poseStack,
                0.0f, 0.0f, 0.15f,
                ox1, 0.0f, -0.85f,
                side * (outerLen * 0.75f), -0.45f, -5.80f,
                0.0f, -0.35f, -5.60f,
                STARLIGHT_WHITE,
                true
            );
            // Wingtip starlight flare quad
            ZioSkeletalPrimitives.submitDoubleSidedQuad(
                collector, poseStack,
                side * (outerLen * 0.65f), 0.0f, -0.40f,
                ox1, 0.0f, -0.85f,
                ox1 + side * 0.6f, -0.25f, -4.40f,
                side * (outerLen * 0.75f), -0.45f, -5.80f,
                STARLIGHT_WHITE,
                true
            );

            poseStack.popPose();
        }
    }

    private void renderTail(SubmitNodeCollector collector, PoseStack poseStack, float t) {
        poseStack.pushPose();
        poseStack.translate(0.0f, 0.15f, -4.0f);

        for (int seg = 0; seg < 5; seg++) {
            float swayYaw = Mth.sin(t * 0.12f - seg * 0.72f) * 11.0f;
            float swayPitch = Mth.cos(t * 0.10f - seg * 0.6f) * 4.5f;
            poseStack.mulPose(new Quaternionf()
                .rotateY(swayYaw * Mth.DEG_TO_RAD)
                .rotateX(swayPitch * Mth.DEG_TO_RAD));

            float len = 1.85f - seg * 0.12f;
            float radius = 0.85f - seg * 0.12f;
            int col = (seg % 2 == 0) ? OBSIDIAN_PURPLE_SCALE : HIGHLIGHT_VIOLET_PLATE;

            ZioSkeletalPrimitives.submitShadedBox(
                collector, poseStack,
                0.0f, 0.0f, -len * 0.5f,
                radius, radius * 0.85f, len * 0.5f,
                col
            );
            // White tail-blade dorsal spike on each segment
            ZioSkeletalPrimitives.submitEmissiveBox(
                collector, poseStack,
                0.0f, radius + 0.35f, -len * 0.5f,
                0.12f, 0.45f, 0.35f,
                STARLIGHT_WHITE
            );

            if (seg == 4) {
                // Terminal starlight tail-blade spear
                ZioSkeletalPrimitives.submitEmissiveBox(
                    collector, poseStack,
                    0.0f, 0.0f, -len - 0.65f,
                    0.55f, 0.14f, 0.85f,
                    STARLIGHT_WHITE
                );
            }

            poseStack.translate(0.0f, 0.0f, -len);
        }

        poseStack.popPose();
    }

    private void renderLegs(SubmitNodeCollector collector, PoseStack poseStack, float t) {
        float legTuck = Mth.sin(t * 0.08f) * 6.0f;
        float[] legZ = { -2.55f };
        float[] legX = { 1.45f };

        for (int pair = 0; pair < 1; pair++) {
            for (int side = -1; side <= 1; side += 2) {
                poseStack.pushPose();
                poseStack.translate(side * legX[pair], -0.85f, legZ[pair]);
                poseStack.mulPose(new Quaternionf()
                    .rotateX((28.0f + legTuck) * Mth.DEG_TO_RAD)
                    .rotateZ(side * -10.0f * Mth.DEG_TO_RAD));

                // Upper thigh
                ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -0.70f, 0.0f, 0.46f, 0.75f, 0.48f, OBSIDIAN_PURPLE_SCALE);
                // Lower shin
                poseStack.translate(0.0f, -1.35f, 0.0f);
                poseStack.mulPose(new Quaternionf().rotateX(-36.0f * Mth.DEG_TO_RAD));
                ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -0.60f, 0.0f, 0.34f, 0.65f, 0.36f, HIGHLIGHT_VIOLET_PLATE);

                // 3 White-tipped draconic claws
                for (int c = -1; c <= 1; c++) {
                    ZioSkeletalPrimitives.submitEmissiveBox(
                        collector, poseStack,
                        c * 0.24f, -1.25f, 0.38f,
                        0.08f, 0.12f, 0.32f,
                        STARLIGHT_WHITE
                    );
                }

                poseStack.popPose();
            }
        }
    }

    private void renderArms(SubmitNodeCollector collector, PoseStack poseStack, float t) {
        for (int side = -1; side <= 1; side += 2) {
            poseStack.pushPose();
            poseStack.translate(side * 2.15f, -0.6f, 2.0f);
            poseStack.mulPose(new Quaternionf().rotateZ(side * (18.0f + 4.0f * Mth.sin(t * 0.10f)) * Mth.DEG_TO_RAD));
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -1.2f, 0.0f,
                0.55f, 1.4f, 0.55f, HIGHLIGHT_VIOLET_PLATE);
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -2.8f, 0.2f,
                0.42f, 0.9f, 0.45f, OBSIDIAN_PURPLE_SCALE);
            for (int claw = -1; claw <= 1; claw++) {
                ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, claw * 0.27f, -3.8f, 0.48f,
                    0.11f, 0.38f, 0.14f, STARLIGHT_WHITE);
            }
            poseStack.popPose();
        }
    }
}
