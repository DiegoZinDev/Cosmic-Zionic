package com.zionic.fx.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zionic.core.model.HybridGeoConfig;
import com.zionic.core.model.ObjSubMesh;
import com.zionic.fx.ZionicFXMod;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;

import java.util.Arrays;

public final class SgardianBladeLayer<T extends Item & GeoAnimatable>
        extends ZionicHybridGeoLayer<T, GeoItemRenderer.RenderData, GeoRenderState> {
    static final Identifier CURRENT = SwordRenderTypes.texture("sgardian_current");
    private static final Identifier RUNES = SwordRenderTypes.texture("sgardian_runes");
    private static final Identifier GLOW = SwordRenderTypes.texture("sgardian_glow");

    private static final SubmitNodeCollector.CustomGeometryRenderer DISK = SgardianSurfaces::disk;
    private static final SubmitNodeCollector.CustomGeometryRenderer GRIP = SgardianSurfaces::grip;
    private RuneDraw runes;

    public SgardianBladeLayer(GeoItemRenderer<T> renderer, HybridGeoConfig config) {
        // The approved PNG is kept as drawn. This copy premultiplies its encoded RGB for shaderpacks.
        super(renderer, new HybridGeoConfig(config.assetId(), config.mesh(), config.baseTexture(), GLOW, config.meshBones()),
            state -> 1);
    }

    @Override
    protected int glowColor(GeoRenderState state, ObjSubMesh mesh, int color) {
        if (!mesh.name().startsWith("grip_helix_")) return color;
        float gain = Math.min(1, gain());
        float offset = mesh.name().endsWith("_a") ? 0 : .5f;
        float brightness = 1 - gain * (.15f - .15f * SgardianMotion.wave(phase() * 2 + offset));
        return ARGB.color(ARGB.alpha(color), (int)(ARGB.red(color) * brightness),
            (int)(ARGB.green(color) * brightness), (int)(ARGB.blue(color) * brightness));
    }

    @Override
    protected void submit(RenderPassInfo<GeoRenderState> info, GeoBone bone, SubmitNodeCollector collector, ObjSubMesh mesh) {
        super.submit(info, bone, collector, mesh);
        ItemDisplayContext view = info.getGeckolibData(DataTickets.ITEM_RENDER_PERSPECTIVE);
        float gain = gain();
        if (gain <= 0 || view == null || SwordRenderTypes.shadowPass()) return;
        boolean gui = view == ItemDisplayContext.GUI;
        PoseStack pose = info.poseStack();
        pose.pushPose();
        bone.translateAwayFromPivotPoint(pose);
        switch (mesh.name()) {
            case "blade_void" -> SgardianCosmos.BLADE.submit(pose, collector);
            case "guard_shard_l" -> SgardianCosmos.LEFT.submit(pose, collector);
            case "guard_shard_r" -> SgardianCosmos.RIGHT.submit(pose, collector);
            case "pommel_orb" -> (gui ? SgardianOrb.INVENTORY : SgardianOrb.WORLD).submit(pose, collector);
            case "blade_core" -> {
                if (!gui) {
                    if (runes == null || runes.mesh != mesh) runes = new RuneDraw(mesh);
                    SgardianFlame.submit(pose, collector);
                    collector.order(2).submitCustomGeometry(pose, SwordRenderTypes.additive(RUNES), runes);
                }
            }
            case "black_hole" -> {
                if (!gui) collector.order(2).submitCustomGeometry(pose, SwordRenderTypes.additiveFlow(CURRENT), DISK);
            }
            case "hilt_group" -> {
                if (!gui) {
                    collector.order(2).submitCustomGeometry(pose, SwordRenderTypes.additiveFlow(CURRENT), GRIP);
                    SgardianRivers.submit(bone, pose, collector, phase(), gain);
                }
            }
            default -> { }
        }
        pose.popPose();
    }

    static float phase() { return SgardianMotion.phase(SolarBladeLayer.time()); }
    static float gain() { return ZionicFXMod.AURA_INTENSITY.get().floatValue(); }

    static int tint(int rgb, float strength) {
        int alpha = Math.clamp(Math.round(strength * 255), 0, 255);
        // Keep alpha for the shader's discard and premultiply RGB for its ONE ONE blend.
        return SwordRenderTypes.premultiply(alpha << 24 | rgb);
    }

    static void tileVertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, int tile,
                           float u, float v, int color) {
        vertex(pose, out, x, y, z, ((tile % 4) * 128 + 3.5f + 121 * u) / 512,
            ((tile / 4) * 128 + 3.5f + 121 * v) / 512, color);
    }

    static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v, int color) {
        SwordRenderTypes.vertex(pose, out, x / 16, y / 16, z / 16, u, v, color);
    }

    static int[] runeQuads(ObjSubMesh mesh) {
        int stride = ObjSubMesh.STRIDE;
        int[] quads = new int[mesh.vertexCount() / 4];
        float[] data = mesh.data();
        int count = 0;
        for (int q = 0; q < data.length; q += stride * 4) {
            float low = Float.POSITIVE_INFINITY, high = Float.NEGATIVE_INFINITY;
            for (int j = q; j < q + stride * 4; j += stride) {
                low = Math.min(low, data[j + 1] * 16);
                high = Math.max(high, data[j + 1] * 16);
            }
            for (float y : SgardianLayout.RUNE_Y) {
                if (low <= y + .48f && high >= y - .48f) {
                    quads[count++] = q;
                    break;
                }
            }
        }
        return Arrays.copyOf(quads, count);
    }

    private static final class RuneDraw implements SubmitNodeCollector.CustomGeometryRenderer {
        private final ObjSubMesh mesh;
        private final int[] quads;

        private RuneDraw(ObjSubMesh mesh) {
            this.mesh = mesh;
            quads = runeQuads(mesh);
        }

        @Override
        public void render(PoseStack.Pose pose, VertexConsumer out) {
            float phase = phase(), gain = gain();
            float[] data = mesh.data();
            int stride = ObjSubMesh.STRIDE;
            for (int q : quads) {
                for (int i = q; i < q + stride * 4; i += stride) {
                    int color = tint(0xffdb8f, gain * SgardianMotion.rune(phase, data[i + 1] * 16));
                    SwordRenderTypes.vertex(pose, out, data[i], data[i + 1], data[i + 2], data[i + 3], data[i + 4], color);
                }
            }
        }
    }
}
