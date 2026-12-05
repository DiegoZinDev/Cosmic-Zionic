package com.zionic.cosmic.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.boss.SgardiosEntity;
import com.zionic.cosmic.dimension.ZioDimensions;
import com.zionic.core.color.ZioPalette;
import com.zionic.fx.render.ZioFxRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/** Camera-centered celestial geometry; the synced boss animation pulls bodies into real projectile attacks. */
@EventBusSubscriber(modid = CosmicZionicMod.MOD_ID, value = Dist.CLIENT)
public final class OversgardCosmos {
    private static final ContextKey<Scene> SCENE = new ContextKey<>(
        Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "oversgard_cosmos"));
    private static final Vec3 SUN = new Vec3(62, 48, -58);
    private static final Vec3 BLACK_HOLE = new Vec3(-58, 43, -61);

    private OversgardCosmos() {}

    private record Scene(float time, Vec3 boss, Vec3 convergence, int attack, float progress) {}

    @SubscribeEvent
    public static void extract(ExtractLevelRenderStateEvent event) {
        if (!event.getLevel().dimension().equals(ZioDimensions.THE_OVERSGARD)) {
            event.getRenderState().setRenderData(SCENE, new Scene(-1, null, null, SgardiosEntity.ANIM_IDLE_STANCE, 0));
            return;
        }
        Vec3 camera = event.getCamera().position();
        List<SgardiosEntity> bosses = event.getLevel().getEntitiesOfClass(
            SgardiosEntity.class, new AABB(camera, camera).inflate(128), SgardiosEntity::isAlive);
        SgardiosEntity boss = bosses.isEmpty() ? null : bosses.getFirst();
        event.getRenderState().setRenderData(SCENE, new Scene(event.getRenderTick(),
            boss == null ? null : boss.position().subtract(camera),
            boss == null ? null : boss.getConvergencePoint().subtract(camera),
            boss == null ? SgardiosEntity.ANIM_IDLE_STANCE : boss.getAnimState(),
            boss == null ? 0 : boss.getMoveProgress()));
    }

    @SubscribeEvent
    public static void submit(SubmitCustomGeometryEvent event) {
        Scene scene = event.getLevelRenderState().getRenderData(SCENE);
        if (scene == null || scene.time() < 0) return;
        PoseStack pose = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        float t = scene.time();

        // Distant, slowly drifting nebula volumes. Their motion is independent of the terrain.
        nebula(collector, pose, new Vec3(-18 + Mth.sin(t*.004f)*3, 39, -88), 18, 0xFF9C3DDB, t);
        nebula(collector, pose, new Vec3(58, 26 + Mth.cos(t*.003f)*2, 63), 13, 0xFF2BD8EB, -t*.7f);
        nebula(collector, pose, new Vec3(-72, 18, 49 + Mth.sin(t*.002f)*3), 15, 0xFFBB329A, t*.8f);

        Vec3 sun = SUN.add(0, Mth.sin(t*.013f)*1.5, 0);
        boolean solarPull = scene.boss() != null && scene.attack() == SgardiosEntity.ANIM_HITKILL_WHITE_HOLE;
        if (solarPull) {
            float p = smooth(scene.progress() / .63f);
            if (scene.progress() <= .63f) {
                sun = sun.lerp(scene.boss().add(0, 6.5, 0), p);
                sun(collector, pose, sun, Mth.lerp(p, 5.0f, 2.1f), t, 0xFFFFB300);
            }
        } else sun(collector, pose, sun, 5.0f, t, 0xFFFFB300);
        sun(collector, pose, new Vec3(-76, 30 + Mth.sin(t*.009f), 18), 3.3f, -t*.7f, 0xFF73DFFF);

        Vec3 hole = BLACK_HOLE;
        boolean blackPull = scene.boss() != null && scene.attack() == SgardiosEntity.ANIM_SINGULARITY_THROW;
        if (blackPull) {
            float p = smooth(scene.progress() / .36f);
            if (scene.progress() <= .36f) {
                hole = hole.lerp(scene.boss().add(0, 7.5, 0), p);
                blackHole(collector, pose, hole, Mth.lerp(p, 4.3f, 1.1f), t);
            }
        } else blackHole(collector, pose, hole, 4.3f, t);
        blackHole(collector, pose, new Vec3(21, 52, 75), 3.2f, -t*.75f);

        if (scene.boss() != null && scene.convergence() != null
            && scene.attack() == SgardiosEntity.ANIM_HITKILL_CONVERGENCE && scene.progress() < .174f) {
            float p = smooth(scene.progress() / .174f);
            for (int i = 0; i < 4; i++) {
                Vec3 start = scene.boss().add((i - 1.5) * 1.7, 7.1 + (i % 2) * 1.6, -1.5);
                Vec3 flight = start.lerp(scene.convergence(), p);
                blackHole(collector, pose, flight, Mth.lerp(p, .68f, .90f), t + i * 17);
            }
        }

        supernova(collector, pose, new Vec3(-19, 62, -69), t);
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0, 1);
        return x*x*(3-2*x);
    }

    private static void nebula(SubmitNodeCollector out, PoseStack pose, Vec3 center, float radius, int color, float t) {
        pose.pushPose();
        pose.translate(center.x, center.y, center.z);
        pose.mulPose(new Quaternionf().rotateY(t*.002f).rotateZ(.35f));
        pose.scale(1.5f, .55f, .42f);
        ZioFxRenderer.submitGlowingSphere(out, pose, radius, ZioPalette.withAlpha(color, 36), false);
        pose.translate(radius*.38f, radius*.18f, 0);
        ZioFxRenderer.submitGlowingSphere(out, pose, radius*.68f, ZioPalette.withAlpha(color, 55), false);
        pose.popPose();
    }

    private static void sun(SubmitNodeCollector out, PoseStack pose, Vec3 center, float radius, float t, int color) {
        pose.pushPose();
        pose.translate(center.x, center.y, center.z);
        pose.mulPose(new Quaternionf().rotateY(t*.014f).rotateZ(t*.004f));
        ZioFxRenderer.submitGlowingSphere(out, pose, radius*1.45f, ZioPalette.withAlpha(color, 35), false);
        ZioFxRenderer.submitGlowingSphere(out, pose, radius*1.12f, ZioPalette.withAlpha(color, 105), false);
        ZioFxRenderer.submitGlowingSphere(out, pose, radius, color, false);
        ZioFxRenderer.submitGlowingSphere(out, pose, radius*.68f, 0xFFFFF4CF, false);
        pose.popPose();
    }

    private static void blackHole(SubmitNodeCollector out, PoseStack pose, Vec3 center, float radius, float t) {
        pose.pushPose();
        pose.translate(center.x, center.y, center.z);
        ZioFxRenderer.submitSingularityBlackHole(out, pose, radius, t*.055f, ZioPalette.SGARDIAN_MAGENTA);
        pose.popPose();
    }

    private static void supernova(SubmitNodeCollector out, PoseStack pose, Vec3 center, float t) {
        pose.pushPose();
        pose.translate(center.x, center.y, center.z);
        float pulse = 1.0f + .18f*Mth.sin(t*.08f);
        ZioFxRenderer.submitGlowingSphere(out, pose, 3.8f*pulse, ZioPalette.withAlpha(0xFFB878FF, 90), false);
        ZioFxRenderer.submitGlowingSphere(out, pose, 2.1f, 0xFFFFFFFF, false);
        for (int i = 0; i < 8; i++) {
            float a = i * Mth.TWO_PI / 8 + t*.006f;
            Vector3f from = new Vector3f(Mth.cos(a)*2.5f, Mth.sin(a)*2.5f, 0);
            Vector3f to = new Vector3f(Mth.cos(a)*9*pulse, Mth.sin(a)*9*pulse, 0);
            ZioFxRenderer.submitPlasmaBeam(out, pose, from, to, .13f, 0xFFAD68FF, 0xFFFFFFFF);
        }
        pose.popPose();
    }
}
