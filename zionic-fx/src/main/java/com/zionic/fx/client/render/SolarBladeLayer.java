package com.zionic.fx.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.base.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zionic.core.model.HybridGeoConfig;
import com.zionic.core.model.ObjSubMesh;
import com.zionic.fx.ZionicFXMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;

import java.util.HashMap;
import java.util.Map;

public final class SolarBladeLayer<T extends GeoAnimatable, O, R extends GeoRenderState>
        extends ZionicHybridGeoLayer<T, O, R> {
    private static final Identifier DISC = SwordRenderTypes.texture("solar_halo");
    private static final Identifier CYAN = SwordRenderTypes.texture("solaris_guard_current");
    private final Identifier flowTexture;
    private final Map<String, SurfaceFlow> flows = new HashMap<>();

    public SolarBladeLayer(GeoRenderer<T, O, R> renderer, HybridGeoConfig config) {
        super(renderer, config);
        flowTexture = config.baseTexture().withPath(p -> p.replace(".png", "_current.png"));
    }

    @Override
    protected int glowColor(R state, ObjSubMesh mesh, int color) {
        if (!mesh.name().equals("blade_core")) return super.glowColor(state, mesh, color);
        double gain = Math.min(1, ZionicFXMod.AURA_INTENSITY.get());
        double coverage = .85 + gain * (.15 + .6 * (SolarBlade.edge(time()) - 1));
        return (int)Math.round((color >>> 24) * coverage) << 24 | (color & 0xffffff);
    }

    static double time() {
        Minecraft client = Minecraft.getInstance();
        return client.level == null ? 0 : (double)client.level.getGameTime()
            + client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    @Override
    protected void submit(RenderPassInfo<R> info, GeoBone bone, SubmitNodeCollector collector, ObjSubMesh mesh) {
        super.submit(info, bone, collector, mesh);
        float gain = ZionicFXMod.AURA_INTENSITY.get().floatValue();
        ItemDisplayContext view = info.getGeckolibData(DataTickets.ITEM_RENDER_PERSPECTIVE);
        if (gain <= 0 || SwordRenderTypes.shadowPass() || view == null
                || !(view.firstPerson() || view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                    || view == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)) return;
        String name = mesh.name();
        double time = time();
        PoseStack stack = info.poseStack();
        stack.pushPose();
        bone.translateAwayFromPivotPoint(stack);
        if (name.equals("blade_core")) {
            SolarPlasma.submit(stack, bone, collector);
            collector.order(2).submitCustomGeometry(stack, SwordRenderTypes.emissiveCloud(flowTexture),
                surfaceFlow(mesh, false));
            collector.order(3).submitCustomGeometry(stack, SwordRenderTypes.additive(DISC),
                (pose, buffer) -> halos(pose, buffer, time, gain));
        } else if (name.equals("hilt_group") || name.equals("guard_gem") || name.equals("blade_runes")) {
            collector.order(2).submitCustomGeometry(stack, SwordRenderTypes.emissiveCloud(CYAN),
                surfaceFlow(mesh, true));
        }
        stack.popPose();
    }

    private SurfaceFlow surfaceFlow(ObjSubMesh mesh, boolean cyan) {
        SurfaceFlow flow = flows.get(mesh.name());
        if (flow == null || flow.mesh != mesh) {
            flow = new SurfaceFlow(mesh, cyan);
            flows.put(mesh.name(), flow);
        }
        return flow;
    }

    private static final class SurfaceFlow implements SubmitNodeCollector.CustomGeometryRenderer {
        private final ObjSubMesh mesh;
        private final SolarSurfaceColors colors;

        private SurfaceFlow(ObjSubMesh mesh, boolean cyan) {
            this.mesh = mesh;
            colors = new SolarSurfaceColors(mesh.data(), cyan);
        }

        @Override
        public void render(PoseStack.Pose pose, VertexConsumer buffer) {
            colors.update(time(), ZionicFXMod.AURA_INTENSITY.get().floatValue());
            float[] data = mesh.data();
            for (int vertex = 0; vertex < mesh.vertexCount(); vertex++) {
                int i = vertex * ObjSubMesh.STRIDE;
                buffer.addVertex(pose, data[i], data[i + 1], data[i + 2]).setColor(colors.color(vertex))
                    .setUv(data[i + 3], data[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(15728880).setNormal(pose, data[i + 5], data[i + 6], data[i + 7]);
            }
        }
    }

    private static void halos(PoseStack.Pose pose, VertexConsumer buffer, double time, float gain) {
        int color = SwordRenderTypes.premultiply(Math.min(255, Math.round(234 * gain)) << 24 | 0xffeb26);
        for (int i = 0; i < SolarBlade.count(); i++) {
            float radius = SolarBlade.radius(i, time);
            // Mount one disc on each physical face, beyond the central ridge.
            for (int face = -1; face <= 1; face += 2) {
                for (int corner = 0; corner < 4; corner++) {
                    float u = corner == 1 || corner == 2 ? 1 : 0;
                    float v = corner < 2 ? 1 : 0;
                    float x = SolarBlade.x(i) + face * (2*u - 1) * radius;
                    float y = SolarBlade.y(i) + (1 - 2*v) * radius;
                    SwordRenderTypes.vertex(pose, buffer, x / 16, y / 16, face * .55f / 16, u, v, color);
                }
            }
        }
    }
}
