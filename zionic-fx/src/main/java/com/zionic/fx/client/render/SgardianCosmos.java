package com.zionic.fx.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;

import static com.zionic.fx.client.render.SgardianBladeLayer.*;
import static com.zionic.fx.client.render.SgardianMotion.*;

enum SgardianCosmos {
    BLADE(SgardianLayout.WINDOW, SgardianLayout.BODIES, 0),
    LEFT(SgardianLayout.SHARD, SgardianLayout.SHARD_BODIES, -1),
    RIGHT(SgardianLayout.SHARD, SgardianLayout.SHARD_BODIES, 1);

    static final int GALAXY = 2, PULSAR = 3, BLACK_HOLE = 4, SUPERNOVA = 5, QUASAR = 10;
    static final Identifier LIGHT = SwordRenderTypes.texture("sgardian_cosmos");
    static final Identifier SPACE = SwordRenderTypes.texture("sgardian_space");

    private final float[] quads, bodies;
    private final int shardSide;
    private final SubmitNodeCollector.CustomGeometryRenderer background = this::background;
    private final SubmitNodeCollector.CustomGeometryRenderer clouds = this::clouds;
    private final SubmitNodeCollector.CustomGeometryRenderer silhouettes = (pose, out) -> bodies(pose, out, true);
    private final SubmitNodeCollector.CustomGeometryRenderer stars = (pose, out) -> bodies(pose, out, false);

    SgardianCosmos(float[] quads, float[] bodies, int shardSide) {
        this.quads = quads;
        this.bodies = bodies;
        this.shardSide = shardSide;
    }

    void submit(PoseStack pose, SubmitNodeCollector collector) {
        collector.order(2).submitCustomGeometry(pose, SwordRenderTypes.cloud(SPACE), background);
        collector.order(3).submitCustomGeometry(pose, SwordRenderTypes.additive(LIGHT), clouds);
        collector.order(4).submitCustomGeometry(pose, SwordRenderTypes.cloud(SPACE), silhouettes);
        collector.order(5).submitCustomGeometry(pose, SwordRenderTypes.additive(LIGHT), stars);
    }

    private void background(PoseStack.Pose pose, VertexConsumer out) {
        sheet(pose, out, 0, 0, phase(), opacity(gain()));
    }

    private void clouds(PoseStack.Pose pose, VertexConsumer out) {
        float phase = phase(), gain = gain();
        sheet(pose, out, 1, 0, phase, tint(0xffd0ff, gain * .80f));
        sheet(pose, out, 2, 1, phase, tint(0xc0edff, gain * .63f));
    }

    private void sheet(PoseStack.Pose pose, VertexConsumer out, int depth, int tile, float phase, int color) {
        boolean shard = shardSide != 0;
        int side = shard ? shardSide : 1;
        float dx = (.022f + .022f * depth) * wave(phase * (depth == 2 ? 2 : 1) + depth * .31f + shardSide * .16f);
        float dy = (.024f + .022f * depth) * wave(phase - depth * .18f);
        for (int face = -1; face <= 1; face += 2) {
            float z = face * depth(depth);
            for (int q = 0; q < quads.length; q += 8) {
                for (int i = 0; i < 4; i++) {
                    int j = q + (face * side < 0 ? i : 3 - i) * 2;
                    float x = quads[j], y = quads[j + 1];
                    float u = .5f + face * (shard ? (x - 4.3f) * .18f : x * .049f) + dx;
                    float v = .5f - (shard ? (y - 1.1f) * .36f : (y - 15) * .033f) + dy;
                    tileVertex(pose, out, -side * x, y, z, tile, u, v, color);
                }
            }
        }
    }

    private float depth(int layer) {
        return shardSide == 0 ? DEPTHS[layer] : SgardianLayout.SHARD_Z[0] + .003f + layer * .003f;
    }

    private void bodies(PoseStack.Pose pose, VertexConsumer out, boolean dark) {
        float gain = gain(), phase = phase();
        int side = shardSide == 0 ? 1 : shardSide;
        for (int face = -1; face <= 1; face += 2) {
            for (int i = 0; i < bodies.length; i += 6) {
                int tile = (int)bodies[i + 5];
                if (dark && tile != BLACK_HOLE) continue;
                float seed = bodies[i + 3] + shardSide * .17f;
                int layer = (int)bodies[i + 4];
                float drift = shardSide == 0 ? .059f + layer * .011f : .024f;
                float x = -side * bodies[i] + drift * wave(phase + seed);
                float y = bodies[i + 1] + drift * wave(phase + seed + .25f);
                float z = face * (depth(layer) + .001f);
                float pulse = pulse(tile, phase + seed);
                float radius = bodies[i + 2] * scale(tile, pulse);
                float turns = turns(tile, phase, seed);
                float sine = wave(turns), cosine = wave(turns + .25f);
                int color = dark ? opacity(gain) : tint(0xffffff, gain * brightness(tile, pulse));
                for (int corner = 0; corner < 4; corner++) {
                    float u = corner == 1 || corner == 2 ? 1 : 0;
                    float v = corner < 2 ? 1 : 0;
                    float dx = face * (2 * u - 1) * radius, dy = (1 - 2 * v) * radius;
                    tileVertex(pose, out, x + dx * cosine - dy * sine, y + dx * sine + dy * cosine,
                        z, tile, u, v, color);
                }
            }
        }
    }

    static float pulse(int tile, float phase) {
        return tile == SUPERNOVA ? supernova(phase) : .86f + .14f * wave(phase);
    }

    static float scale(int tile, float pulse) {
        return tile == SUPERNOVA ? .74f + .38f * pulse : 1;
    }

    static float brightness(int tile, float pulse) {
        return tile == SUPERNOVA ? .42f + .58f * pulse : .67f + .33f * pulse;
    }

    static float turns(int tile, float phase, float seed) {
        return seed + switch (tile) {
            case PULSAR -> 2 * phase;
            case GALAXY, QUASAR -> phase;
            default -> 0;
        };
    }

    static int opacity(float gain) {
        return Math.clamp(Math.round(gain * 255), 0, 255) << 24 | 0xffffff;
    }
}
