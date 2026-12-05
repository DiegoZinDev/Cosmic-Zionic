package com.zionic.cosmic.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zionic.cosmic.boss.SgardiosEntity;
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
 * 10-meter articulated Cosmic Knight renderer for Sgardios, The Cosmos Killer.
 * Features Highlight-Purple armor inlaid with Golden-Amber runes, a horned faceless T-visor helm,
 * a billowing black Universe Cape studded with stars, the colossal ~7.5m Hell Annihilator,
 * and up to 4 orbiting Singularity Black Holes.
 */
public class SgardiosRenderer extends EntityRenderer<SgardiosEntity, SgardiosRenderState> {
    private static final int HIGHLIGHT_PURPLE = ZioPalette.SGARDIAN_PURPLE;       // 0xFF7B2CBF
    private static final int OBSIDIAN_UNDERSUIT = ZioPalette.OBSIDIAN_PURPLE_DARK;
    private static final int RUNE_AMBER = ZioPalette.SGARDIAN_RUNE_AMBER;          // 0xFFFFB300
    private static final int VISOR_VOID_BLACK = 0xFF050508;
    private static final int CAPE_VOID_BLACK = 0xFF06020E;
    private static final int HORN_OBSIDIAN = 0xFF1A1026;
    private static final int HORN_SILVER = 0xFFD8E2F0;
    private static final int EMERALD_EYE = 0xFF00E676;
    private static final int STAR_WHITE = ZioPalette.SGARDIAN_STAR_WHITE;
    private static final int COSMIC_CYAN = ZioPalette.PROTO_ZIO_PRIMARY;
    private static final int COSMIC_MAGENTA = ZioPalette.SGARDIAN_MAGENTA;

    private static final int[] CAPE_STAR_COLORS = {
        STAR_WHITE, COSMIC_CYAN, RUNE_AMBER, COSMIC_MAGENTA
    };

    public SgardiosRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 2.2f;
    }

    @Override
    protected boolean affectedByCulling(SgardiosEntity entity) {
        return false;
    }

    @Override
    public SgardiosRenderState createRenderState() {
        return new SgardiosRenderState();
    }

    @Override
    public void extractRenderState(SgardiosEntity entity, SgardiosRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yRot = entity.getViewYRot(partialTick);
        state.animState = entity.getAnimState();
        state.moveProgress = entity.getMoveProgress();
        state.orbitingOrbs = entity.getOrbitingOrbCount();
        state.ageInTicks = entity.tickCount + partialTick;
    }

    @Override
    public void submit(
        SgardiosRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState
    ) {
        float t = state.ageInTicks;

        poseStack.pushPose();
        // Align +Z local axis with Sgardios's facing yaw
        poseStack.mulPose(new Quaternionf().rotateY(-state.yRot * Mth.DEG_TO_RAD));

        // Slight menacing forward lean during Hell Annihilator Charge dash
        if (state.animState == SgardiosEntity.ANIM_HITKILL_ANNIHILATOR_CHARGE && state.moveProgress > 0.58f) {
            poseStack.mulPose(new Quaternionf().rotateX(14.0f * Mth.DEG_TO_RAD));
        }

        renderLegsAndBoots(collector, poseStack, state, t);
        renderChestplateAndPauldrons(collector, poseStack, t);
        renderHelmAndHorns(collector, poseStack);
        renderUniverseCape(collector, poseStack, state, t);
        renderLeftArm(collector, poseStack, state, t);
        renderRightArmAndHellAnnihilator(collector, poseStack, state, t);
        renderOrbitingSingularities(collector, poseStack, state, t);

        poseStack.popPose();
        super.submit(state, poseStack, collector, cameraState);
    }

    /** Armored Legs & Boots spanning 0.0m .. 4.2m. */
    private void renderLegsAndBoots(SubmitNodeCollector collector, PoseStack poseStack, SgardiosRenderState state, float t) {
        float stride = (state.animState == SgardiosEntity.ANIM_SWORD_COMBO)
            ? Mth.sin(t * 0.25f) * 14.0f
            : Mth.sin(t * 0.07f) * 5.0f;

        for (int side = -1; side <= 1; side += 2) {
            float legPitch = side * stride;
            poseStack.pushPose();
            poseStack.translate(side * 0.72f, 4.20f, 0.0f);
            poseStack.mulPose(new Quaternionf().rotateX(legPitch * Mth.DEG_TO_RAD));

            // Thigh cuisse (2.25m .. 4.20m)
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -0.95f, 0.0f, 0.48f, 0.98f, 0.52f, HIGHLIGHT_PURPLE);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, side * 0.49f, -0.95f, 0.0f, 0.03f, 0.76f, 0.14f, RUNE_AMBER);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, -0.95f, 0.53f, 0.10f, 0.72f, 0.03f, RUNE_AMBER);

            // Armored knee guard (at y ~ 2.25m)
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -1.95f, 0.18f, 0.44f, 0.30f, 0.46f, OBSIDIAN_UNDERSUIT);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, -1.95f, 0.65f, 0.20f, 0.16f, 0.03f, RUNE_AMBER);

            // Shin greave (0.70m .. 2.25m)
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -2.95f, 0.0f, 0.42f, 0.85f, 0.46f, HIGHLIGHT_PURPLE);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, -2.95f, 0.47f, 0.08f, 0.68f, 0.03f, RUNE_AMBER);

            // Heavy armored sabaton / boot (0.0m .. 0.70m)
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -3.85f, 0.18f, 0.48f, 0.35f, 0.68f, HIGHLIGHT_PURPLE);
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -4.08f, 0.18f, 0.50f, 0.12f, 0.72f, OBSIDIAN_UNDERSUIT);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, -3.72f, 0.87f, 0.30f, 0.08f, 0.03f, RUNE_AMBER);

            poseStack.popPose();
        }
    }

    /** Broad Chestplate, Waist Tassets, & Layered Pauldrons spanning 4.2m .. 7.8m. */
    private void renderChestplateAndPauldrons(SubmitNodeCollector collector, PoseStack poseStack, float t) {
        // Waist & armored tassets (4.20m .. 5.05m)
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 4.62f, 0.0f, 1.12f, 0.46f, 0.66f, OBSIDIAN_UNDERSUIT);
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 4.65f, 0.0f, 1.20f, 0.22f, 0.72f, HIGHLIGHT_PURPLE);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 4.65f, 0.73f, 0.32f, 0.18f, 0.04f, RUNE_AMBER);
        // Side tasset plates
        for (int side = -1; side <= 1; side += 2) {
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, side * 1.24f, 4.10f, 0.0f, 0.18f, 0.58f, 0.62f, HIGHLIGHT_PURPLE);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, side * 1.43f, 4.10f, 0.0f, 0.03f, 0.46f, 0.36f, RUNE_AMBER);
        }

        // Massive broad breastplate (5.05m .. 7.65m)
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 6.35f, 0.0f, 1.42f, 1.32f, 0.80f, HIGHLIGHT_PURPLE);
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 6.55f, 0.14f, 1.26f, 0.96f, 0.74f, HIGHLIGHT_PURPLE);
        // Collar / gorget rim (7.55m .. 7.80m)
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 7.68f, 0.0f, 0.96f, 0.22f, 0.74f, OBSIDIAN_UNDERSUIT);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 7.68f, 0.75f, 0.72f, 0.06f, 0.04f, RUNE_AMBER);

        // Luminous Golden-Amber (#FFB300) Chest Runes & Trim Lines (front & back)
        float runePulse = 0.82f + 0.18f * Mth.sin(t * 0.12f);
        int amberRune = ZioSkeletalPrimitives.scaleBrightness(RUNE_AMBER, runePulse);

        // Central vertical chest rune spine & reactor core sigil
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 6.35f, 0.89f, 0.10f, 1.05f, 0.04f, amberRune);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 6.65f, 0.91f, 0.34f, 0.24f, 0.04f, amberRune);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 6.65f, 0.93f, 0.14f, 0.10f, 0.04f, STAR_WHITE);

        // Angled V-chevron chest rune ribs & dorsal runes
        for (int side = -1; side <= 1; side += 2) {
            poseStack.pushPose();
            poseStack.translate(side * 0.62f, 6.85f, 0.89f);
            poseStack.mulPose(new Quaternionf().rotateZ(side * 28.0f * Mth.DEG_TO_RAD));
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 0.0f, 0.0f, 0.56f, 0.07f, 0.04f, amberRune);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.translate(side * 0.54f, 6.10f, 0.89f);
            poseStack.mulPose(new Quaternionf().rotateZ(side * 22.0f * Mth.DEG_TO_RAD));
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 0.0f, 0.0f, 0.44f, 0.06f, 0.04f, amberRune);
            poseStack.popPose();

            // Back armor rune lines
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, side * 0.55f, 6.45f, -0.82f, 0.08f, 0.92f, 0.03f, amberRune);
        }

        // Broad Layered Pauldrons (7.05m .. 7.95m)
        for (int side = -1; side <= 1; side += 2) {
            poseStack.pushPose();
            poseStack.translate(side * 1.82f, 7.35f, 0.0f);
            poseStack.mulPose(new Quaternionf().rotateZ(side * -14.0f * Mth.DEG_TO_RAD));

            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.0f, 0.0f, 0.68f, 0.52f, 0.84f, HIGHLIGHT_PURPLE);
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, side * 0.14f, 0.34f, 0.0f, 0.62f, 0.22f, 0.78f, HIGHLIGHT_PURPLE);
            // Golden-Amber luminous pauldron trim & horn crest
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, side * 0.14f, 0.57f, 0.0f, 0.60f, 0.05f, 0.80f, amberRune);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, side * 0.69f, 0.0f, 0.0f, 0.04f, 0.44f, 0.78f, amberRune);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, side * 0.45f, 0.76f, 0.0f, 0.10f, 0.26f, 0.14f, STAR_WHITE);

            poseStack.popPose();
        }
    }

    /** Horned Faceless Knight Helm spanning 7.8m .. 9.8m with twin horns reaching 10.4m. */
    private void renderHelmAndHorns(SubmitNodeCollector collector, PoseStack poseStack) {
        // Neck & lower collar (7.78m .. 8.05m)
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 7.92f, 0.0f, 0.52f, 0.20f, 0.52f, OBSIDIAN_UNDERSUIT);

        // Main Knight Helm cranium (8.05m .. 9.75m -> center y=8.90, hy=0.85 -> top 9.75m)
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 8.90f, 0.0f, 0.74f, 0.86f, 0.78f, HIGHLIGHT_PURPLE);
        // Crown crest ridge reaching 9.80m
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 9.65f, -0.04f, 0.22f, 0.16f, 0.82f, HIGHLIGHT_PURPLE);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 9.82f, -0.04f, 0.08f, 0.06f, 0.78f, RUNE_AMBER);

        // Golden-Amber brow trim above the visor
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 9.32f, 0.80f, 0.76f, 0.08f, 0.05f, RUNE_AMBER);
        // Side cheek plates with amber trim
        for (int side = -1; side <= 1; side += 2) {
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, side * 0.68f, 8.65f, 0.14f, 0.16f, 0.56f, 0.68f, HIGHLIGHT_PURPLE);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, side * 0.85f, 8.85f, 0.0f, 0.03f, 0.52f, 0.12f, RUNE_AMBER);
        }

        // Pitch-Black Faceless T-Cross Visor Shadow (0xFF050508)
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 8.96f, 0.79f, 0.54f, 0.16f, 0.05f, VISOR_VOID_BLACK);
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 8.54f, 0.79f, 0.16f, 0.44f, 0.05f, VISOR_VOID_BLACK);

        // Twin upward-curving Silver / Obsidian Horns reaching 10.4m
        for (int side = -1; side <= 1; side += 2) {
            poseStack.pushPose();
            poseStack.translate(side * 0.68f, 9.18f, 0.08f);

            // Base horn segment (obsidian root)
            poseStack.mulPose(new Quaternionf().rotateZ(side * -24.0f * Mth.DEG_TO_RAD).rotateX(-10.0f * Mth.DEG_TO_RAD));
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.28f, 0.0f, 0.15f, 0.30f, 0.15f, HORN_OBSIDIAN);

            // Mid horn segment (curves up & inward, silver)
            poseStack.translate(0.0f, 0.55f, 0.0f);
            poseStack.mulPose(new Quaternionf().rotateZ(side * 22.0f * Mth.DEG_TO_RAD).rotateX(-12.0f * Mth.DEG_TO_RAD));
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.26f, 0.0f, 0.12f, 0.28f, 0.12f, HORN_SILVER);

            // Upper horn tip reaching ~10.4m (silver-white tip)
            poseStack.translate(0.0f, 0.50f, 0.0f);
            poseStack.mulPose(new Quaternionf().rotateZ(side * 16.0f * Mth.DEG_TO_RAD).rotateX(-8.0f * Mth.DEG_TO_RAD));
            ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.20f, 0.0f, 0.08f, 0.22f, 0.08f, HORN_SILVER);

            poseStack.popPose();
        }
    }

    /**
     * Flowing Black Universe Cape hanging from shoulders (7.6m) down to 1.2m behind him,
     * billowing dynamically with sin(ageInTicks) and overlaid with glowing cosmic stars & galaxies.
     */
    private void renderUniverseCape(SubmitNodeCollector collector, PoseStack poseStack, SgardiosRenderState state, float t) {
        final int segments = 6;
        final float segLen = (7.6f - 1.2f) / segments; // ~1.066m per segment -> reaches 1.2m

        poseStack.pushPose();
        poseStack.translate(0.0f, 7.60f, -0.82f);

        // Slight extra backward flare during dashes or combos
        float baseFlareDeg = (state.animState == SgardiosEntity.ANIM_HITKILL_ANNIHILATOR_CHARGE) ? 26.0f : 12.0f;
        poseStack.mulPose(new Quaternionf().rotateX(baseFlareDeg * Mth.DEG_TO_RAD));

        for (int s = 0; s < segments; s++) {
            float waveDeg = Mth.sin(t * 0.11f - s * 0.65f) * (3.8f + s * 0.9f);
            poseStack.mulPose(new Quaternionf().rotateX(waveDeg * Mth.DEG_TO_RAD));

            float topHalfW = 1.48f + s * 0.14f;
            float botHalfW = 1.48f + (s + 1) * 0.14f;

            // Pitch-black void cloth (0xFF06020E) double-sided quad
            ZioSkeletalPrimitives.submitDoubleSidedQuad(
                collector, poseStack,
                -topHalfW, 0.0f, 0.0f,
                topHalfW, 0.0f, 0.0f,
                botHalfW, -segLen, -0.06f,
                -botHalfW, -segLen, -0.06f,
                CAPE_VOID_BLACK,
                false
            );

            // Overlaid cosmic stars & mini-galaxies pinned to each billowing cape segment
            for (int k = 0; k < 4; k++) {
                float u = (((s * 7 + k * 13) % 19) / 18.0f) * 2.0f - 1.0f;
                float starX = u * (topHalfW * 0.84f);
                float starY = -segLen * (0.22f + 0.20f * k);
                float starZ = -0.03f - 0.015f * k;
                float twinkle = 0.65f + 0.35f * Mth.sin(t * 0.18f + s * 1.9f + k * 2.3f);
                int baseCol = CAPE_STAR_COLORS[(s + k) % CAPE_STAR_COLORS.length];
                int starCol = ZioSkeletalPrimitives.scaleBrightness(baseCol, twinkle);
                float size = (k == 0 && s % 2 == 1) ? 0.09f : 0.045f;

                ZioSkeletalPrimitives.submitEmissiveBox(
                    collector, poseStack,
                    starX, starY, starZ - 0.04f,
                    size, size, 0.02f,
                    starCol
                );
            }

            poseStack.translate(0.0f, -segLen, -0.06f);
        }

        poseStack.popPose();
    }

    /** Articulated Left Arm (+X side). */
    private void renderLeftArm(SubmitNodeCollector collector, PoseStack poseStack, SgardiosRenderState state, float t) {
        float shoulderPitch = -10.0f + Mth.sin(t * 0.08f) * 4.0f;
        float elbowPitch = -22.0f;

        if (state.animState == SgardiosEntity.ANIM_SINGULARITY_THROW
            || state.animState == SgardiosEntity.ANIM_HITKILL_CONVERGENCE) {
            shoulderPitch = -112.0f;
            elbowPitch = -12.0f;
        } else if (state.animState == SgardiosEntity.ANIM_HITKILL_WHITE_HOLE) {
            shoulderPitch = -145.0f;
            elbowPitch = -18.0f;
        } else if (state.animState == SgardiosEntity.ANIM_SWORD_COMBO) {
            shoulderPitch = 16.0f + Mth.sin(state.moveProgress * Mth.PI * 3.0f) * 22.0f;
            elbowPitch = -35.0f;
        }

        poseStack.pushPose();
        poseStack.translate(1.74f, 7.15f, 0.0f);
        poseStack.mulPose(new Quaternionf()
            .rotateX(shoulderPitch * Mth.DEG_TO_RAD)
            .rotateZ(10.0f * Mth.DEG_TO_RAD));

        // Upper arm
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -0.78f, 0.0f, 0.38f, 0.80f, 0.40f, OBSIDIAN_UNDERSUIT);
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.05f, -0.75f, 0.0f, 0.40f, 0.58f, 0.42f, HIGHLIGHT_PURPLE);

        // Forearm gauntlet
        poseStack.translate(0.0f, -1.55f, 0.0f);
        poseStack.mulPose(new Quaternionf().rotateX(elbowPitch * Mth.DEG_TO_RAD));
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -0.74f, 0.0f, 0.40f, 0.76f, 0.42f, HIGHLIGHT_PURPLE);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.41f, -0.74f, 0.0f, 0.03f, 0.62f, 0.14f, RUNE_AMBER);
        // Fist
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -1.62f, 0.0f, 0.34f, 0.24f, 0.34f, OBSIDIAN_UNDERSUIT);

        poseStack.popPose();
    }

    /** Articulated Right Arm (-X side) wielding the colossal ~7.5m HELL ANNIHILATOR. */
    private void renderRightArmAndHellAnnihilator(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        SgardiosRenderState state,
        float t
    ) {
        float shoulderPitch = -28.0f + Mth.sin(t * 0.08f) * 3.5f;
        float shoulderRoll = -12.0f;
        float elbowPitch = -24.0f;
        float bladePitch = 62.0f; // Angles blade forward/up in ready stance

        switch (state.animState) {
            case SgardiosEntity.ANIM_SWORD_COMBO -> {
                float swing = Mth.sin(state.moveProgress * Mth.PI * 4.0f);
                shoulderPitch = -68.0f + swing * 52.0f;
                shoulderRoll = -24.0f + swing * 32.0f;
                elbowPitch = -18.0f;
                bladePitch = 78.0f;
            }
            case SgardiosEntity.ANIM_HITKILL_ANNIHILATOR_CHARGE -> {
                if (state.moveProgress < 0.54f) {
                    // Raised overhead blazing during charge windup
                    shoulderPitch = -162.0f;
                    shoulderRoll = -8.0f;
                    elbowPitch = -14.0f;
                    bladePitch = 12.0f;
                } else {
                    // Blazing forward cosmic cleave dash
                    shoulderPitch = -86.0f;
                    shoulderRoll = 18.0f;
                    elbowPitch = -8.0f;
                    bladePitch = 88.0f;
                }
            }
            case SgardiosEntity.ANIM_HITKILL_WHITE_HOLE -> {
                // Plunged downward into the arena
                shoulderPitch = -35.0f;
                shoulderRoll = -4.0f;
                elbowPitch = -10.0f;
                bladePitch = 148.0f;
            }
            case SgardiosEntity.ANIM_HITKILL_CONVERGENCE -> {
                shoulderPitch = -48.0f;
                shoulderRoll = -28.0f;
                elbowPitch = -20.0f;
                bladePitch = 45.0f;
            }
            default -> {}
        }

        poseStack.pushPose();
        poseStack.translate(-1.74f, 7.15f, 0.0f);
        poseStack.mulPose(new Quaternionf()
            .rotateX(shoulderPitch * Mth.DEG_TO_RAD)
            .rotateZ(shoulderRoll * Mth.DEG_TO_RAD));

        // Upper arm
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -0.78f, 0.0f, 0.38f, 0.80f, 0.40f, OBSIDIAN_UNDERSUIT);
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, -0.05f, -0.75f, 0.0f, 0.40f, 0.58f, 0.42f, HIGHLIGHT_PURPLE);

        // Forearm gauntlet
        poseStack.translate(0.0f, -1.55f, 0.0f);
        poseStack.mulPose(new Quaternionf().rotateX(elbowPitch * Mth.DEG_TO_RAD));
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -0.74f, 0.0f, 0.40f, 0.76f, 0.42f, HIGHLIGHT_PURPLE);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, -0.41f, -0.74f, 0.0f, 0.03f, 0.62f, 0.14f, RUNE_AMBER);

        // Hand gripping Hell Annihilator
        poseStack.translate(0.0f, -1.56f, 0.0f);
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -0.08f, 0.0f, 0.34f, 0.24f, 0.34f, OBSIDIAN_UNDERSUIT);

        poseStack.mulPose(new Quaternionf().rotateX(bladePitch * Mth.DEG_TO_RAD));
        renderHellAnnihilator(collector, poseStack, state, t);

        poseStack.popPose();
    }

    /**
     * Renders the colossal ~7.5m HELL ANNIHILATOR along the local +Y hand axis:
     * white-hole pommel, obsidian hilt, emerald-green crossguard eye with white pupil,
     * pitch-black core, glowing white runes, cosmic edge, and blazing white flames.
     */
    private void renderHellAnnihilator(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        SgardiosRenderState state,
        float t
    ) {
        // White-Hole Pommel at hilt base (y = -0.95m)
        poseStack.pushPose();
        poseStack.translate(0.0f, -0.95f, 0.0f);
        ZioFxRenderer.submitGlowingSphere(collector, poseStack, 0.24f, STAR_WHITE, true);
        ZioFxRenderer.submitGlowingSphere(collector, poseStack, 0.34f, ZioPalette.withAlpha(STAR_WHITE, 130), false);
        poseStack.popPose();

        // Hilt grip (-0.75m .. +0.35m)
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, -0.20f, 0.0f, 0.14f, 0.58f, 0.14f, ZioPalette.HELL_ANNIHILATOR_BLACK);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, -0.58f, 0.0f, 0.17f, 0.06f, 0.17f, RUNE_AMBER);

        // Crossguard (y = 0.45m) with Emerald-Green Eye (0xFF00E676) + White Pupil
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.45f, 0.0f, 1.05f, 0.24f, 0.28f, OBSIDIAN_UNDERSUIT);
        ZioSkeletalPrimitives.submitShadedBox(collector, poseStack, 0.0f, 0.45f, 0.0f, 0.88f, 0.28f, 0.24f, HIGHLIGHT_PURPLE);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 0.45f, 0.29f, 0.26f, 0.22f, 0.04f, EMERALD_EYE);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 0.45f, 0.32f, 0.09f, 0.11f, 0.04f, STAR_WHITE);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 0.45f, -0.29f, 0.26f, 0.22f, 0.04f, EMERALD_EYE);
        ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, 0.45f, -0.32f, 0.09f, 0.11f, 0.04f, STAR_WHITE);

        // Colossal ~7.5m Blade (y = 0.70m .. 8.20m)
        final float bladeBase = 0.70f;
        final float bladeLen = 7.50f;
        final float bladeMid = bladeBase + bladeLen * 0.5f;

        // Pitch-black blade core
        ZioSkeletalPrimitives.submitShadedBox(
            collector, poseStack,
            0.0f, bladeMid, 0.0f,
            0.36f, bladeLen * 0.5f, 0.10f,
            ZioPalette.HELL_ANNIHILATOR_BLACK
        );

        // Tapered cosmic tip
        ZioSkeletalPrimitives.submitShadedBox(
            collector, poseStack,
            0.0f, bladeBase + bladeLen + 0.35f, 0.0f,
            0.18f, 0.38f, 0.07f,
            ZioPalette.HELL_ANNIHILATOR_BLACK
        );
        ZioSkeletalPrimitives.submitEmissiveBox(
            collector, poseStack,
            0.0f, bladeBase + bladeLen + 0.78f, 0.0f,
            0.08f, 0.22f, 0.05f,
            STAR_WHITE
        );

        // Cosmic sharp outer edge along both blade edges
        for (int side = -1; side <= 1; side += 2) {
            ZioSkeletalPrimitives.submitEmissiveBox(
                collector, poseStack,
                side * 0.40f, bladeMid, 0.0f,
                0.05f, bladeLen * 0.5f, 0.05f,
                STAR_WHITE
            );
            ZioSkeletalPrimitives.submitEmissiveBox(
                collector, poseStack,
                side * 0.44f, bladeMid, 0.0f,
                0.03f, bladeLen * 0.49f, 0.03f,
                COSMIC_MAGENTA
            );
        }

        // Glowing white runes etched along the central fuller + flickering white flames
        boolean blazing = state.animState == SgardiosEntity.ANIM_HITKILL_ANNIHILATOR_CHARGE
            || state.animState == SgardiosEntity.ANIM_SWORD_COMBO;
        float flameBoost = blazing ? 1.55f : 1.0f;

        for (int i = 0; i < 9; i++) {
            float ry = bladeBase + 0.55f + i * 0.78f;
            // White runic glyphs on both faces
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, ry, 0.11f, 0.16f, 0.18f, 0.02f, STAR_WHITE);
            ZioSkeletalPrimitives.submitEmissiveBox(collector, poseStack, 0.0f, ry, -0.11f, 0.16f, 0.18f, 0.02f, STAR_WHITE);

            // Flickering white cosmic flames along the edges
            float flicker = (0.14f + 0.10f * Mth.sin(t * 0.55f + i * 1.4f)) * flameBoost;
            int side = (i % 2 == 0) ? 1 : -1;
            ZioSkeletalPrimitives.submitEmissiveBox(
                collector, poseStack,
                side * (0.48f + flicker * 0.35f), ry + 0.12f, 0.0f,
                flicker, 0.26f * flameBoost, 0.06f,
                ZioPalette.withAlpha(STAR_WHITE, 210)
            );
        }
    }

    /**
     * Renders Sgardios's 0..4 orbiting Singularity Black Holes in a halo arc behind his shoulders
     * (height 6.2m .. 9.2m, radius 0.68f).
     */
    private void renderOrbitingSingularities(
        SubmitNodeCollector collector,
        PoseStack poseStack,
        SgardiosRenderState state,
        float t
    ) {
        int count = Math.clamp(state.orbitingOrbs, 0, 4);
        if (count == 0) return;

        for (int i = 0; i < count; i++) {
            // Arc spanning -68 deg .. +68 deg behind shoulders (y: 6.2m .. 9.2m)
            float frac = (count == 1) ? 0.5f : (float) i / (float) (count - 1);
            float arcAngle = Mth.lerp(frac, -1.18f, 1.18f);
            float haloX = Mth.sin(arcAngle) * 2.55f;
            float haloY = 6.20f + Mth.cos(arcAngle * 0.85f) * 3.00f + Mth.sin(t * 0.10f + i * 1.4f) * 0.18f;
            float haloZ = -1.45f;

            poseStack.pushPose();
            poseStack.translate(haloX, haloY, haloZ);
            ZioFxRenderer.submitSingularityBlackHole(
                collector,
                poseStack,
                0.68f,
                t * 0.24f + i * 1.1f,
                STAR_WHITE
            );
            poseStack.popPose();
        }
    }
}
