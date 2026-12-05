package com.zionic.fx.client.render;

import com.geckolib.cache.model.GeoBone;
import com.geckolib.util.RenderUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

final class EntropicCrackArcs implements SubmitNodeCollector.CustomGeometryRenderer {
    private static final List<EntropicCrackArcs> FRAME_DRAWS = new ArrayList<>();
    private static int queuedDraws;

    private final PoseStack localPose = new PoseStack();
    private final Matrix4f[] shards = new Matrix4f[EntropicGeometryData.ARCS.length];
    private final Vector3f start = new Vector3f(), end = new Vector3f();
    private double time;
    private int activeShards;

    private EntropicCrackArcs() {
        for (int i = 0; i < shards.length; i++) shards[i] = new Matrix4f();
    }

    static void beginFrame() {
        queuedDraws = 0;
    }

    static void submit(GeoBone spine, PoseStack pose, SubmitNodeCollector collector) {
        // Custom geometry is consumed later in this frame, after GeckoLib clears the snapshots.
        if (queuedDraws == FRAME_DRAWS.size()) FRAME_DRAWS.add(new EntropicCrackArcs());
        EntropicCrackArcs draw = FRAME_DRAWS.get(queuedDraws++);
        draw.time = SolarBladeLayer.time();
        draw.activeShards = 0;
        for (GeoBone child : spine.children()) {
            int index = EntropicMotion.shardIndex(child.name());
            if (index < 0) continue;
            draw.localPose.setIdentity();
            RenderUtil.prepMatrixForBone(draw.localPose, child);
            draw.shards[index].set(draw.localPose.last().pose());
            draw.activeShards |= 1 << index;
        }
        collector.order(3).submitCustomGeometry(pose, EntropicRenderTypes.NEON, draw);
    }

    @Override
    public void render(PoseStack.Pose pose, VertexConsumer buffer) {
        for (int face = -1; face <= 1; face += 2) {
            float depth = face * .285f;
            for (int shard = 0; shard < shards.length; shard++) {
                if ((activeShards & (1 << shard)) == 0) continue;
                EntropicGeometryData.Arc[] arcs = EntropicGeometryData.ARCS[shard];
                for (int i = 0; i < arcs.length; i++) {
                    EntropicGeometryData.Arc arc = arcs[i];
                    if (arc.target() >= 0 && (activeShards & (1 << arc.target())) == 0) continue;
                    anchor(shards[shard], start, arc.x0(), arc.y0(), depth + EntropicGeometryData.PIECE_Z[shard]);
                    if (arc.target() == EntropicGeometryData.SPINE_TARGET) end.set(arc.x1(), arc.y1(), depth);
                    else {
                        int target = arc.target() < 0 ? shard : arc.target();
                        anchor(shards[target], end, arc.x1(), arc.y1(), depth + EntropicGeometryData.PIECE_Z[target]);
                    }
                    drawArc(pose, buffer, shard * 7 + i, face, EntropicMotion.chip(EntropicGeometryData.PIECES[shard]));
                }
            }
        }
    }

    private static void anchor(Matrix4f transform, Vector3f out, float x, float y, float z) {
        transform.transformPosition(x / 16, y / 16, z / 16, out).mul(16);
    }

    private void drawArc(PoseStack.Pose pose, VertexConsumer buffer, int seed, int face, boolean chip) {
        float dx = end.x - start.x, dy = end.y - start.y, dz = end.z - start.z;
        float length = (float)Math.hypot(dx, dy);
        if (length < .001f) return;
        float nx = -dy / length, ny = dx / length;
        float px = start.x, py = start.y, pz = start.z;
        float pulse = (chip ? .47f : 1) * (float)(.87 + .13 * Math.sin(time * .83 + seed));
        int halo = EntropicBladeLayer.color(seed % 3 == 0 ? 0xff328f : 0xff1744, .75f * pulse);
        int core = EntropicBladeLayer.color(0xffdfed, .98f * pulse);
        double shape = time * .36;
        int from = (int)shape;
        float amount = (float)(shape - from);
        for (int step = 1; step <= 5; step++) {
            float t = step / 5f;
            float shake = step == 5 ? 0 : EntropicMotion.arcBend(seed, step, from, amount) * Math.min(.29f, length * .31f);
            float x = start.x + dx * t + nx * shake;
            float y = start.y + dy * t + ny * shake;
            float z = start.z + dz * t;
            EntropicBladeLayer.stroke(pose, buffer, px, py, pz, x, y, z, .38f, halo, face);
            EntropicBladeLayer.stroke(pose, buffer, px, py, pz, x, y, z, .092f, core, face);
            if (step == 3) {
                float branch = (seed % 2 == 0 ? 1 : -1) * Math.min(.48f, length * .7f);
                float bx = x + nx * branch + dx * .19f, by = y + ny * branch + dy * .19f;
                EntropicBladeLayer.stroke(pose, buffer, x, y, z, bx, by, z, .25f, halo, face);
                EntropicBladeLayer.stroke(pose, buffer, x, y, z, bx, by, z, .067f, core, face);
            }
            px = x;
            py = y;
            pz = z;
        }
    }
}
