package com.zionic.fx.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import static com.zionic.fx.client.render.SgardianBladeLayer.*;
import static com.zionic.fx.client.render.SgardianMotion.*;

final class SgardianSurfaces {
    private static final float[] GRIP = SgardianLayout.GRIP;
    private static final float[] DISK = SgardianLayout.DISK;
    private static final float[] SIN = new float[DISK_STEPS + 1], COS = new float[DISK_STEPS + 1];
    private static final float TILT_SIN = wave(DISK[2] / 360), TILT_COS = wave(DISK[2] / 360 + .25f);

    static {
        for (int i = 0; i <= DISK_STEPS; i++) {
            SIN[i] = wave((float)(i % DISK_STEPS) / DISK_STEPS);
            COS[i] = wave((float)(i % DISK_STEPS) / DISK_STEPS + .25f);
        }
    }

    private SgardianSurfaces() {}

    static void disk(PoseStack.Pose pose, VertexConsumer out) {
        float phase = phase(), gain = gain();
        float cy = SgardianLayout.RIVERS[1];
        for (int face = -1; face <= 1; face += 2) {
            float h = face * (DISK[3] + .012f);
            for (int i = 0; i < DISK_STEPS; i++) {
                for (int j = 0; j < 4; j++) {
                    int corner = face < 0 ? j : 3 - j;
                    int a = i + (corner >= 2 ? 1 : 0);
                    boolean inner = corner == 0 || corner == 3;
                    float r = inner ? DISK[0] - .025f : DISK[1] + .057f;
                    float angle = (float)a / DISK_STEPS;
                    float spiral = angle * 3 - phase * 2 + (inner ? .38f : 0);
                    float z = r * SIN[a];
                    int color = tint(0xffbc83, gain * (.82f + .18f * wave(angle * 3 - phase)));
                    vertex(pose, out, r * COS[a], cy + h * TILT_COS - z * TILT_SIN,
                        h * TILT_SIN + z * TILT_COS, inner ? 0 : 1, spiral, color);
                }
            }
        }
    }

    static void grip(PoseStack.Pose pose, VertexConsumer out) {
        float phase = phase();
        int color = tint(0xf8baff, .84f * gain());
        for (int row = 0; row < GRIP_ROWS; row++) {
            for (int col = 0; col < LONGITUDES; col++) {
                for (int i = 0; i < 4; i++) {
                    int a = (col + (i >= 2 ? 1 : 0)) * DISK_STEPS / LONGITUDES;
                    float h = (row + (i == 1 || i == 2 ? 1f : 0f)) / GRIP_ROWS;
                    float u = (float)a / DISK_STEPS;
                    float r = GRIP[2] + (GRIP[3] - GRIP[2]) * (2*h - 1) * (2*h - 1) + .016f;
                    vertex(pose, out, r * COS[a], GRIP[0] + (GRIP[1] - GRIP[0]) * h, r * SIN[a],
                        u, h * 2 + u - 2 * phase, color);
                }
            }
        }
    }
}
