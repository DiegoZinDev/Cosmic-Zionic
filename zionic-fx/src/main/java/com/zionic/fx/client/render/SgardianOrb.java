package com.zionic.fx.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.zionic.fx.client.render.SgardianBladeLayer.*;
import static com.zionic.fx.client.render.SgardianMotion.*;

enum SgardianOrb {
    WORLD(false), INVENTORY(true);

    private static final float[] ORB = SgardianLayout.ORB;
    private static final float[] SIN = new float[LONGITUDES + 1], COS = new float[LONGITUDES + 1];
    private static final float[] LAT_R = new float[LATITUDES + 1], LAT_Y = new float[LATITUDES + 1];
    private static final int CLOUD_GRID = 4, BODY_GRID = 2;
    // Each entry is x, y, sprite half-size, layer, tile.
    static final float[] BODIES = {
        -.32f, .19f, .38f, 0, 2,
        .29f, -.13f, .34f, 1, 4,
        .43f, .52f, .21f, 2, 9,
        -.21f, -.53f, .23f, 2, 6,
        -.64f, -.18f, .18f, 1, 7,
        .12f, .35f, .20f, 1, 3,
        .15f, -.63f, .17f, 0, 10,
        -.39f, .57f, .20f, 1, 5,
        .54f, -.47f, .16f, 0, 11,
        -.61f, .31f, .075f, 2, 8,
        .67f, .10f, .10f, 1, 8,
        -.48f, -.44f, .07f, 2, 8,
        -.12f, .67f, .095f, 0, 8,
        .01f, -.29f, .075f, 2, 8,
        .32f, .69f, .08f, 1, 8,
        -.68f, .03f, .08f, 1, 8
    };

    private final Matrix4f inverse = new Matrix4f();
    private final Vector3f eye = new Vector3f(), right = new Vector3f(), up = new Vector3f(), reflection = new Vector3f();
    private final boolean gui;
    private final SubmitNodeCollector.CustomGeometryRenderer background = this::background;
    private final SubmitNodeCollector.CustomGeometryRenderer clouds = this::clouds;
    private final SubmitNodeCollector.CustomGeometryRenderer silhouettes = (pose, out) -> bodies(pose, out, true);
    private final SubmitNodeCollector.CustomGeometryRenderer stars = (pose, out) -> bodies(pose, out, false);
    private final SubmitNodeCollector.CustomGeometryRenderer glass = this::glass;

    static {
        for (int i = 0; i <= LONGITUDES; i++) {
            float turn = (float)(i % LONGITUDES) / LONGITUDES;
            SIN[i] = wave(turn);
            COS[i] = wave(turn + .25f);
        }
        for (int i = 0; i <= LATITUDES; i++) {
            LAT_R[i] = wave(.5f * i / LATITUDES);
            LAT_Y[i] = -wave(.25f + .5f * i / LATITUDES);
        }
        LAT_R[LATITUDES] = 0;
    }

    SgardianOrb(boolean gui) {
        this.gui = gui;
    }

    void submit(PoseStack pose, SubmitNodeCollector collector) {
        collector.order(2).submitCustomGeometry(pose, SwordRenderTypes.cloud(SgardianCosmos.SPACE), background);
        collector.order(3).submitCustomGeometry(pose, SwordRenderTypes.additive(SgardianCosmos.LIGHT), clouds);
        collector.order(4).submitCustomGeometry(pose, SwordRenderTypes.cloud(SgardianCosmos.SPACE), silhouettes);
        collector.order(5).submitCustomGeometry(pose, SwordRenderTypes.additive(SgardianCosmos.LIGHT), stars);
        collector.order(6).submitCustomGeometry(pose, SwordRenderTypes.additive(SgardianCosmos.LIGHT), glass);
    }

    private void prepareView(PoseStack.Pose pose) {
        inverse.set(pose.pose()).invertAffine();
        if (gui) inverse.transformDirection(0, 0, 1, eye);
        else inverse.transformPosition(0, 0, 0, eye).sub(0, ORB[2] / 16, 0);
        if (eye.lengthSquared() < .000001f) eye.set(0, 0, 1);
        eye.normalize();
        inverse.transformDirection(1, 0, 0, right);
        if (eye.cross(right, up).lengthSquared() < .000001f) {
            inverse.transformDirection(0, 1, 0, right);
            eye.cross(right, up);
        }
        up.normalize();
        up.cross(eye, right);
    }

    private void background(PoseStack.Pose pose, VertexConsumer out) {
        prepareView(pose);
        shell(pose, out, ORB[0] + .026f, false);
    }

    private void glass(PoseStack.Pose pose, VertexConsumer out) {
        prepareView(pose);
        reflection.set(eye).fma(-.45f, right).fma(.57f, up).normalize();
        shell(pose, out, ORB[1], true);
    }

    private void shell(PoseStack.Pose pose, VertexConsumer out, float radius, boolean glass) {
        float gain = gain(), phase = phase();
        int base = SgardianCosmos.opacity(gain);
        for (int row = 0; row < LATITUDES; row++) {
            for (int col = 0; col < LONGITUDES; col++) {
                for (int i = 0; i < 4; i++) {
                    int a = col + (i >= 2 ? 1 : 0);
                    int h = row + (i == 1 || i == 2 ? 1 : 0);
                    float x = LAT_R[h] * COS[a], y = LAT_Y[h], z = LAT_R[h] * SIN[a];
                    if (glass) {
                        float rim = 1 - Math.min(1, Math.abs(eye.dot(x, y, z)));
                        float spec = Math.max(0, reflection.dot(x, y, z));
                        float glint = .77f * spec * spec * spec * spec * spec * spec * spec * spec;
                        float rim2 = rim * rim;
                        int sheen = tint(0xe1d5ff, gain * (rim2 * (.25f * rim + .48f * rim2 * rim2 * rim2) + glint));
                        tileVertex(pose, out, x * radius, ORB[2] + y * radius, z * radius, 8, .5f, .5f, sheen);
                    } else {
                        float u = .5f + .36f * right.dot(x, y, z) + .055f * wave(phase);
                        float v = .5f - .36f * up.dot(x, y, z) + .055f * wave(phase + .25f);
                        tileVertex(pose, out, x * radius, ORB[2] + y * radius, z * radius, 1, u, v, base);
                    }
                }
            }
        }
    }

    private void clouds(PoseStack.Pose pose, VertexConsumer out) {
        prepareView(pose);
        float phase = phase(), gain = gain();
        sprite(pose, out, -.25f + .13f * wave(phase), .18f, .65f, .065f * wave(phase), .0f, 0,
            tint(0xffadff, gain * .78f));
        sprite(pose, out, .26f, -.30f + .12f * wave(2 * phase), .54f, .26f, 1, 1,
            tint(0xb2d9ff, gain * .84f));
    }

    private void bodies(PoseStack.Pose pose, VertexConsumer out, boolean dark) {
        prepareView(pose);
        float phase = phase(), gain = gain();
        for (int i = 0; i < BODIES.length; i += 5) {
            int tile = (int)BODIES[i + 4];
            if (dark && tile != SgardianCosmos.BLACK_HOLE) continue;
            float seed = i * .127f, layer = BODIES[i + 3];
            float pulse = SgardianCosmos.pulse(tile, phase + seed);
            float turn = SgardianCosmos.turns(tile, phase, seed);
            int color = dark ? SgardianCosmos.opacity(gain) : tint(0xffffff, gain * SgardianCosmos.brightness(tile, pulse));
            sprite(pose, out, BODIES[i] + .055f * wave(phase + seed), BODIES[i + 1] + .055f * wave(phase + seed + .25f),
                BODIES[i + 2] * SgardianCosmos.scale(tile, pulse), turn, layer, tile, color);
        }
    }

    private void sprite(PoseStack.Pose pose, VertexConsumer out, float cx, float cy, float half, float turn,
                        float layer, int tile, int color) {
        float radius = ORB[0] + .13f + .065f * layer;
        float limit = .94f * radius;
        int grid = tile < 2 ? CLOUD_GRID : BODY_GRID;
        float sine = wave(turn), cosine = wave(turn + .25f);
        float parallax = .075f + .095f * layer;
        cx += parallax * eye.x;
        cy += parallax * eye.y;
        for (int row = 0; row < grid; row++) {
            for (int col = 0; col < grid; col++) {
                for (int i = 0; i < 4; i++) {
                    float u = (col + (i == 1 || i == 2 ? 1f : 0f)) / grid;
                    float v = (row + (i < 2 ? 1f : 0f)) / grid;
                    float dx = half * (2 * u - 1), dy = half * (1 - 2 * v);
                    float x = cx + dx * cosine - dy * sine, y = cy + dx * sine + dy * cosine;
                    // Project into a depth shell so the sprites curve around the opaque art core.
                    float planar = x * x + y * y;
                    if (planar > limit * limit) {
                        float scale = limit / (float)Math.sqrt(planar);
                        x *= scale;
                        y *= scale;
                        planar = limit * limit;
                    }
                    float z = (float)Math.sqrt(radius * radius - planar);
                    tileVertex(pose, out, right.x * x + up.x * y + eye.x * z,
                        ORB[2] + right.y * x + up.y * y + eye.y * z, right.z * x + up.z * y + eye.z * z,
                        tile, u, v, color);
                }
            }
        }
    }

    static int vertices() {
        return 2 * LATITUDES * LONGITUDES * 4 + 2 * CLOUD_GRID * CLOUD_GRID * 4
            + (BODIES.length / 5 + 1) * BODY_GRID * BODY_GRID * 4;
    }
}
