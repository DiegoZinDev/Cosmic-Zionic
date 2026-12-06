package com.zionic.fx.client.render;

import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.cache.model.GeoBone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

final class SgardianRivers {
    private static final Identifier BODY = SwordRenderTypes.texture("sgardian_river_body");
    private static final Identifier LIGHT = SwordRenderTypes.texture("sgardian_river");
    private static final int SIDES = 8, STRIDE = 6;
    private static final float[] WIDTH = new float[SIDES + 1], DEPTH = new float[SIDES + 1];
    private static final List<SgardianRivers> DRAWS = new ArrayList<>();
    private static int used;

    private final Matrix4f transform = new Matrix4f();
    private final Vector3f start = new Vector3f();
    private final Vector3f[] ends = new Vector3f[SgardianLayout.RIVERS.length / 4];
    private final float[] strip = new float[(SgardianMotion.RIVER_STEPS + 1) * STRIDE];
    private final SubmitNodeCollector.CustomGeometryRenderer body = (pose, out) -> render(pose, out, false);
    private final SubmitNodeCollector.CustomGeometryRenderer light = (pose, out) -> render(pose, out, true);
    private int present;
    private float phase, gain;

    static {
        for (int side = 0; side <= SIDES; side++) {
            float angle = (float)(side % SIDES) / SIDES;
            WIDTH[side] = SgardianMotion.wave(angle + .25f);
            DEPTH[side] = SgardianMotion.wave(angle);
        }
    }

    private SgardianRivers() {
        for (int i = 0; i < ends.length; i++) ends[i] = new Vector3f();
    }

    static void beginFrame() {
        used = 0;
    }

    static void submit(GeoBone hilt, PoseStack pose, SubmitNodeCollector collector, float phase, float gain) {
        // GeckoLib clears the poses before the collector consumes the geometry.
        if (used == DRAWS.size()) DRAWS.add(new SgardianRivers());
        SgardianRivers draw = DRAWS.get(used++);
        draw.phase = phase;
        draw.gain = gain;
        draw.present = 0;
        boolean source = false;
        for (GeoBone child : hilt.children()) {
            switch (child.name()) {
                case "black_hole" -> {
                    anchor(child, draw.transform, draw.start, SgardianLayout.RIVERS[0], SgardianLayout.RIVERS[1]);
                    source = true;
                }
                case "blade_core" -> {
                    draw.target(child, 0);
                    draw.target(child, 1);
                    draw.target(child, 2);
                }
                case "guard_shard_l" -> draw.target(child, 3);
                case "guard_shard_r" -> draw.target(child, 4);
                default -> { }
            }
        }
        if (source && draw.present != 0) {
            collector.order(2).submitCustomGeometry(pose, SwordRenderTypes.vfxBody(BODY, true), draw.body);
            collector.order(3).submitCustomGeometry(pose, SwordRenderTypes.additiveFlow(LIGHT), draw.light);
        }
    }

    private void target(GeoBone child, int index) {
        int i = index * 4;
        anchor(child, transform, ends[index], SgardianLayout.RIVERS[i + 2], SgardianLayout.RIVERS[i + 3]);
        present |= 1 << index;
    }

    static void anchor(GeoBone bone, Matrix4f matrix, Vector3f out, float x, float y) {
        // Same local transform as GeckoLib's prepMatrixForBone, using JOML's in-place Euler rotation.
        BoneSnapshot snapshot = bone.frameSnapshot;
        float rx = bone.baseRotX(), ry = bone.baseRotY(), rz = bone.baseRotZ();
        float px = bone.pivotX(), py = bone.pivotY(), pz = bone.pivotZ();
        matrix.identity();
        if (snapshot != null) {
            matrix.translate(-snapshot.getTranslateX(), snapshot.getTranslateY(), snapshot.getTranslateZ());
            rx += snapshot.getRotX();
            ry += snapshot.getRotY();
            rz += snapshot.getRotZ();
        }
        matrix.translate(px, py, pz).rotateZYX(rz, ry, rx);
        if (snapshot != null) matrix.scale(snapshot.getScaleX(), snapshot.getScaleY(), snapshot.getScaleZ());
        matrix.transformPosition(-x - px, y - py, -pz, out);
    }

    private void render(PoseStack.Pose pose, VertexConsumer out, boolean glow) {
        float exposure = SwordRenderTypes.shaderPackActive() ? 1 : .77f;
        for (int i = 0; i < ends.length; i++) {
            if ((present & (1 << i)) == 0) continue;
            prepare(ends[i], i);
            if (glow) {
                for (int track = 1; track <= 3; track++) emit(pose, out, i, track, exposure);
            } else {
                emit(pose, out, i, 0, 1);
            }
        }
    }

    private void prepare(Vector3f end, int index) {
        int steps = SgardianMotion.RIVER_STEPS;
        float dx = end.x - start.x, dy = end.y - start.y, dz = end.z - start.z;
        for (int i = 0; i <= steps; i++) {
            float t = (float)i / steps;
            int at = i * STRIDE;
            strip[at] = start.x + dx * t + SgardianMotion.riverArc(t, phase, index, dx, true);
            strip[at + 1] = start.y + dy * t + SgardianMotion.riverArc(t, phase, index, dx, false);
            strip[at + 2] = start.z + dz * t;
            strip[at + 3] = SgardianMotion.riverWidth(t, index);
        }
        for (int i = 0; i <= steps; i++) {
            int at = i * STRIDE;
            int left = Math.max(0, i - 1) * STRIDE, right = Math.min(steps, i + 1) * STRIDE;
            float tx = strip[right] - strip[left], ty = strip[right + 1] - strip[left + 1];
            float length = Math.max(.0001f, (float)Math.hypot(tx, ty));
            strip[at + 4] = -ty / length;
            strip[at + 5] = tx / length;
        }
    }

    private void emit(PoseStack.Pose pose, VertexConsumer out, int index, int track, float exposure) {
        int steps = SgardianMotion.RIVER_STEPS;
        for (int step = 0; step < steps; step++) {
            for (int side = 0; side < SIDES; side++) {
                for (int i = 0; i < 4; i++) {
                    int node = step + (i >= 2 ? 1 : 0);
                    int rim = side + (i == 1 || i == 2 ? 1 : 0);
                    int at = node * STRIDE;
                    float t = (float)node / steps;
                    float w = strip[at + 3] + (track == 0 ? 0 : .045f);
                    float u = .5f + .5f * WIDTH[rim];
                    float v = SgardianMotion.riverV(t, phase, track) + index * .19f;
                    if (track > 0) u = ((track - 1) * 170 + .5f + 169 * u) / 512;
                    float alpha = exposure * gain * Math.min(1, t * 12);
                    int color = track == 0 ? SgardianCosmos.opacity(alpha)
                        : SgardianBladeLayer.tint(0xffe0ff, alpha * (track == 1 ? .96f : .82f));
                    SgardianBladeLayer.vertex(pose, out, strip[at] + WIDTH[rim] * w * strip[at + 4],
                        strip[at + 1] + WIDTH[rim] * w * strip[at + 5], strip[at + 2] + DEPTH[rim] * w * .46f,
                        u, v, color);
                }
            }
        }
    }

    static int vertices() {
        return SgardianLayout.RIVERS.length / 4 * SgardianMotion.RIVER_STEPS * SIDES * 4 * 4;
    }
}
