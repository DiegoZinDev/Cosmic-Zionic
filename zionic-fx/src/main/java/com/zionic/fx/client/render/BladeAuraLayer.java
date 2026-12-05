package com.zionic.fx.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.renderer.base.*;
import com.geckolib.renderer.layer.GeoRenderLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zionic.fx.ZionicFXMod;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;

import java.util.function.BiConsumer;

public final class BladeAuraLayer<T extends Item & GeoAnimatable>
        extends GeoRenderLayer<T, GeoItemRenderer.RenderData, GeoRenderState> implements PerBoneRender<GeoRenderState> {
    private static final DataTicket<Byte> PHASE = DataTicket.create("zionicfx:blade_phase", Byte.class);
    private final Frame[] frames = new Frame[BladeAura.PERIOD];

    public BladeAuraLayer(GeoItemRenderer<T> renderer, BladeAura aura) {
        super(renderer);
        for (int tick = 0; tick < frames.length; tick++) {
            Frame frame = new Frame(aura);
            aura.generate(tick, frame);
            frames[tick] = frame;
        }
    }

    @Override
    public void addRenderData(T item, GeoItemRenderer.RenderData data, GeoRenderState state, float partialTick) {
        int owner = data.itemOwner() instanceof Entity entity ? entity.getId() : 0;
        long instance = state.getOrDefaultGeckolibData(DataTickets.ANIMATABLE_INSTANCE_ID, 0L);
        int seed = owner * 31 + Long.hashCode(instance) + data.renderPerspective().ordinal() * 17;
        long tick = data.level() == null ? 0 : data.level().getGameTime();
        state.addGeckolibData(PHASE, (byte)Math.floorMod(tick + seed * 73L, frames.length));
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<GeoRenderState> info, BiConsumer<GeoBone, PerBoneRender<GeoRenderState>> consumer) {
        if (!info.willRender() || SwordRenderTypes.shadowPass() || ZionicFXMod.AURA_INTENSITY.get() <= 0) return;
        ItemDisplayContext view = info.getGeckolibData(DataTickets.ITEM_RENDER_PERSPECTIVE);
        if (view == null || !(view.firstPerson() || view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || view == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)) return;
        GeoBone bone = info.model().getBone("blade_core").orElse(null);
        if (bone != null) consumer.accept(bone, this);
    }

    @Override
    public void submitRenderTask(RenderPassInfo<GeoRenderState> info, GeoBone bone, SubmitNodeCollector collector) {
        int index = Byte.toUnsignedInt(info.getGeckolibData(PHASE));
        collector.order(3).submitCustomGeometry(info.poseStack(), SwordRenderTypes.additive(SwordRenderTypes.LIGHT_ATLAS), frames[index]);
    }

    /** Immutable after construction: deferred draws can share frames across hands and players. */
    private static final class Frame implements BladeAura.Ribbon, SubmitNodeCollector.CustomGeometryRenderer {
        private final float[] xyz;
        private final int[] colors;
        private int vertices;

        Frame(BladeAura aura) {
            int capacity = 8 * (8 + aura.density() * (aura.flares() ? 5 : 4));
            xyz = new float[capacity * 3];
            colors = new int[capacity];
            intensity = aura.intensity();
        }

        private final float intensity;

        public void line(float x, float y, float z, float tx, float ty, float tz, float radius, int rgb, int alpha) {
            float length = (float)Math.hypot(tx - x, ty - y);
            float dx = (ty - y) * radius / length, dy = (x - tx) * radius / length;
            int color = (alpha << 24) | (rgb & 0xffffff);
            vertex(x - dx, y - dy, z, color);
            vertex(x + dx, y + dy, z, color);
            vertex(tx + dx, ty + dy, tz, color);
            vertex(tx - dx, ty - dy, tz, color);
            vertex(tx - dx, ty - dy, tz, color);
            vertex(tx + dx, ty + dy, tz, color);
            vertex(x + dx, y + dy, z, color);
            vertex(x - dx, y - dy, z, color);
        }

        private void vertex(float x, float y, float z, int color) {
            int p = vertices * 3;
            xyz[p] = x / 16; xyz[p + 1] = y / 16; xyz[p + 2] = z / 16;
            colors[vertices++] = color;
        }

        public void render(PoseStack.Pose pose, VertexConsumer buffer) {
            float gain = ZionicFXMod.AURA_INTENSITY.get().floatValue() * intensity;
            for (int i = 0; i < vertices; i++) {
                int color = colors[i];
                int alpha = Math.min(255, (int)((color >>> 24) * gain));
                SwordRenderTypes.vertex(pose, buffer, xyz[3*i], xyz[3*i+1], xyz[3*i+2], .5f, .02f,
                    SwordRenderTypes.premultiply((alpha << 24) | (color & 0xffffff)));
            }
        }
    }
}
