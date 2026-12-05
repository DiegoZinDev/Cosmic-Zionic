package com.zionic.fx.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.GeoRenderer;
import com.geckolib.renderer.base.PerBoneRender;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.GeoRenderLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zionic.core.client.model.ZionicObjRegistry;
import com.zionic.core.model.HybridGeoConfig;
import com.zionic.core.model.ObjSubMesh;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.ToDoubleFunction;

/**
 * Replaces the cubes of configured bones with their OBJ sub-mesh: a lit base pass plus a full-bright glowmask pass.
 * Bones without a loaded sub-mesh keep their GeckoLib cubes, so a missing or broken OBJ stays visible.
 */
public class ZionicHybridGeoLayer<T extends GeoAnimatable, O, R extends GeoRenderState> extends GeoRenderLayer<T, O, R> {
    private static final int FULL_BRIGHT = 15728880;

    private final HybridGeoConfig config;
    private final ToDoubleFunction<R> glowIntensity;

    public ZionicHybridGeoLayer(GeoRenderer<T, O, R> renderer, HybridGeoConfig config) {
        this(renderer, config, state -> 0.85 + 0.15 * Math.sin(state.getAnimatableAge() * (Math.PI * 2 / 50)));
    }

    /** @param glowIntensity emissive multiplier in 0..1, e.g. an idle pulse or an item's charge level */
    public ZionicHybridGeoLayer(GeoRenderer<T, O, R> renderer, HybridGeoConfig config, ToDoubleFunction<R> glowIntensity) {
        super(renderer);
        this.config = config;
        this.glowIntensity = glowIntensity;
    }

    @Override
    public void preRender(RenderPassInfo<R> info, SubmitNodeCollector collector) {
        Map<String, ObjSubMesh> meshes = ZionicObjRegistry.get(config.mesh());
        info.addBoneUpdater((pass, snapshots) -> {
            for (String bone : config.meshBones()) {
                if (meshes.containsKey(bone)) {
                    snapshots.ifPresent(bone, snapshot -> snapshot.skipRender(true));
                }
            }
        });
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<R> info, BiConsumer<GeoBone, PerBoneRender<R>> consumer) {
        if (!info.willRender()) return;
        Map<String, ObjSubMesh> meshes = ZionicObjRegistry.get(config.mesh());
        for (String name : config.meshBones()) {
            ObjSubMesh mesh = meshes.get(name);
            if (mesh != null) {
                info.model().getBone(name).ifPresent(bone ->
                    consumer.accept(bone, (pass, posed, collector) -> submit(pass, posed, collector, mesh)));
            }
        }
    }

    protected int glowColor(R state, ObjSubMesh mesh, int color) {
        float glow = (float) Math.clamp(glowIntensity.applyAsDouble(state), 0.0, 1.0);
        return ARGB.color(ARGB.alpha(color), (int) (ARGB.red(color) * glow),
            (int) (ARGB.green(color) * glow), (int) (ARGB.blue(color) * glow));
    }

    protected void submit(RenderPassInfo<R> info, GeoBone bone, SubmitNodeCollector collector, ObjSubMesh mesh) {
        PoseStack poseStack = info.poseStack();
        int overlay = info.packedOverlay();
        int light = info.packedLight();
        int color = info.renderColor();

        poseStack.pushPose();
        // The per-bone pose sits on the pivot; mesh vertices are in model space.
        bone.translateAwayFromPivotPoint(poseStack);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(config.baseTexture()),
            (pose, buffer) -> emit(pose, buffer, mesh, color, overlay, light));
        if (!SwordRenderTypes.shadowPass()) {
            int glowColor = glowColor(info.renderState(), mesh, color);
            collector.order(1).submitCustomGeometry(poseStack, SwordRenderTypes.glow(config.glowTexture()),
                (pose, buffer) -> emit(pose, buffer, mesh, glowColor, overlay, FULL_BRIGHT));
        }
        poseStack.popPose();
    }

    private static void emit(PoseStack.Pose pose, VertexConsumer buffer, ObjSubMesh mesh, int color, int overlay,
                             int light) {
        float[] d = mesh.data();
        for (int i = 0; i < d.length; i += ObjSubMesh.STRIDE) {
            buffer.addVertex(pose, d[i], d[i + 1], d[i + 2])
                .setColor(color)
                .setUv(d[i + 3], d[i + 4])
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, d[i + 5], d[i + 6], d[i + 7]);
        }
    }
}
