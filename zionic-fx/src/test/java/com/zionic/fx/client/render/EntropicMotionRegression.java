package com.zionic.fx.client.render;

public final class EntropicMotionRegression {
    public static void main(String[] args) {
        assert EntropicMotion.RUNE_GLOW_Z - EntropicGeometryData.RUNE_FACE_Z >= .001f;
        assert EntropicMotion.RUNE_GLOW_Z < EntropicMotion.SHARD_CONTOUR_Z;

        for (int i = 0; i < 4; i++) {
            assert EntropicMotion.quadIndex(i, false) == i;
            assert EntropicMotion.quadIndex(i, true) == EntropicMotion.quadIndex(3 - i, false);
        }

        for (double ticks : new double[]{-110, 0, 13.5, 58.25, 181.25})
            assert Math.abs(EntropicMotion.vortexFrame(ticks) - EntropicMotion.vortexFrame(ticks + 88)) < .00001;
        assert (int)EntropicMotion.vortexFrame(87.999) == EntropicGeometryData.VORTEX_FRAMES - 1;
        assert EntropicMotion.vortexFrame(88) == 0;
        for (float opacity : new float[]{.12f, .96f, 1f}) {
            for (float mix : new float[]{0, .25f, .5f, .99f, 1}) {
                float next = opacity * mix;
                assert close(EntropicMotion.vortexBaseOpacity(opacity, next) * (1 - next) + next, opacity);
            }
        }

        float[][] vortex = EntropicGeometryData.VORTEX;
        float[] spine = EntropicGeometryData.SPINE;
        assert vortex.length * 4 - 2 == spine.length;
        for (int i = 0; i < vortex.length; i++) {
            float[] row = vortex[i];
            assert row[0] >= 0 && row[0] <= Math.abs(spine[i * 2]);
            assert close(row[1], spine[i * 2 + 1]);
            assert row[2] >= 0 && row[2] <= .5f && row[3] >= 0 && row[3] <= 1;
            if (i > 0) assert row[1] > vortex[i - 1][1] && row[3] < vortex[i - 1][3];
        }
        assert vortex[vortex.length - 1][0] == 0 && vortex[vortex.length - 1][2] == .5f;

        assert EntropicGeometryData.PIECES.length == 21;   // manual edit 2026-12-04: 9 shards, 8 plates, 4 chips
        assert EntropicPieces.bones().size() == 21;
        int plates = 0, chips = 0, edges = 0;
        for (int i = 0; i < EntropicGeometryData.PIECES.length; i++) {
            String piece = EntropicGeometryData.PIECES[i];
            assert EntropicMotion.shardIndex(piece) == i;
            assert EntropicPieces.bones().get(i).equals(piece);
            float[] bounds = EntropicGeometryData.RUNES[i];
            assert bounds[0] < bounds[2] && bounds[1] < bounds[3];
            assert bounds[4] < bounds[6] && bounds[5] < bounds[7];
            if (!EntropicMotion.hasContour(piece)) {
                plates++;
                assert EntropicGeometryData.ARCS[i].length == 0;
            } else if (EntropicMotion.chip(piece)) {
                chips++;
                assert EntropicGeometryData.ARCS[i].length == 1;
            } else {
                edges++;
            }
            float[] contour = EntropicGeometryData.OUTLINES[i];
            var joins = new float[contour.length];
            for (int vertex = 0; vertex < contour.length; vertex += 2) {
                EntropicMotion.join(contour, vertex, joins);
                assert Math.hypot(joins[vertex], joins[vertex + 1]) <= 2;
            }
        }
        assert plates == 8 && chips == 4 && edges == 9;
        assert EntropicMotion.shardIndex("blade_core") == -1;
        assert EntropicMotion.wingScroll(88) == 0;
        assert EntropicMotion.wingScroll(17) == EntropicMotion.wingScroll(105);
        assert EntropicMotion.wingScroll(17.4) > EntropicMotion.wingScroll(17);
        int arcCount = 0, freeCount = 0;
        for (int shard = 0; shard < EntropicGeometryData.ARCS.length; shard++) {
            float[] outline = EntropicGeometryData.OUTLINES[shard];
            for (EntropicGeometryData.Arc arc : EntropicGeometryData.ARCS[shard]) {
                assert hasVertex(outline, arc.x0(), arc.y0());
                if (arc.target() == EntropicGeometryData.SPINE_TARGET) {
                    assert arc.y1() >= vortex[0][1] && arc.y1() <= vortex[vortex.length - 1][1];
                    assert Math.abs(arc.x1()) <= Math.abs(spine[0]);
                } else if (arc.target() == EntropicGeometryData.FREE_TARGET) {
                    freeCount++;
                    float reach = 0;
                    for (int i = 0; i < outline.length; i += 2) {
                        reach = Math.max(reach, arc.y1() > vortex[vortex.length - 1][1]
                            ? outline[i + 1] : Math.abs(outline[i]));
                    }
                    assert Math.abs(arc.x1()) > reach || arc.y1() > reach;
                } else {
                    assert arc.target() != shard;
                    assert hasVertex(EntropicGeometryData.OUTLINES[arc.target()], arc.x1(), arc.y1());
                }
                arcCount++;
            }
        }
        assert arcCount >= 16 && freeCount >= 4;
        for (int step = 1; step <= 4; step++) {
            assert close(EntropicMotion.arcBend(0, step, 4, 1), EntropicMotion.arcBend(0, step, 5, 0));
            assert EntropicMotion.arcBend(0, step, 4, .5f) * (step % 2 == 0 ? 1 : -1) > 0;
        }

        for (int phase = 1; phase < 16; phase++)
            assert EntropicMotion.echoLife(phase) > EntropicMotion.echoLife(phase + 1);
        assert EntropicMotion.echoLife(16) == 0 && EntropicMotion.echoLife(100) == 0;
        assert EntropicMotion.collapse(.92f);
        assert !EntropicMotion.collapse(1.12f);
        assert !EntropicMotion.returnWave(1) && EntropicMotion.returnWave(1.06f);

        // Wing vortex: inside the wing face (inside the knife edge), outside the eye guard, CCW, flowing to the eye.
        float[] wing = EntropicGeometryData.WING_VORTEX, face = EntropicGeometryData.WING_FACE;
        float[] eye = EntropicGeometryData.EYE_GUARD;
        assert wing.length > 0 && wing.length % 15 == 0;
        float eyeY = 3.2f, faceArea = Math.abs(area(face)), covered = 0;
        for (int t = 0; t < wing.length; t += 15) {
            float ax = wing[t], ay = wing[t + 1], bx = wing[t + 5], by = wing[t + 6], cx = wing[t + 10], cy = wing[t + 11];
            float cross = (bx - ax) * (cy - ay) - (cx - ax) * (by - ay);
            assert cross > 0 : "wing vortex triangle must be CCW";
            covered += cross / 2;
            assert inside(face, (ax + bx + cx) / 3, (ay + by + cy) / 3);
            assert !inside(eye, (ax + bx + cx) / 3, (ay + by + cy) / 3);
            for (int k = t; k < t + 15; k += 5) {
                assert inside(face, wing[k], wing[k + 1]) || onEdge(face, wing[k], wing[k + 1]);
                assert !inside(eye, wing[k], wing[k + 1]) || onEdge(eye, wing[k], wing[k + 1]);
                assert wing[k + 2] >= 0 && wing[k + 2] <= 1 && wing[k + 3] >= 0
                    && wing[k + 3] <= EntropicGeometryData.WING_V_EYE + .00001f;
                assert wing[k + 4] >= 0 && wing[k + 4] <= 1;
            }
        }
        assert covered <= faceArea + .001f && covered > faceArea * .5f;
        // The atlas stars converge on V = WING_V_EYE: V must grow toward the eye, so the flow runs into it.
        for (int i = 0; i < wing.length; i += 5) {
            for (int j = i + 5; j < wing.length; j += 5) {
                float ri = (float)Math.hypot(wing[i], wing[i + 1] - eyeY), rj = (float)Math.hypot(wing[j], wing[j + 1] - eyeY);
                if (ri < rj - .01f) assert wing[i + 3] >= wing[j + 3];
            }
        }
    }

    private static float area(float[] poly) {
        float a = 0;
        for (int i = 0; i < poly.length; i += 2) {
            int n = (i + 2) % poly.length;
            a += poly[i] * poly[n + 1] - poly[n] * poly[i + 1];
        }
        return a / 2;
    }

    private static boolean inside(float[] poly, float x, float y) {
        boolean in = false;
        for (int i = 0; i < poly.length; i += 2) {
            int n = (i + 2) % poly.length;
            float x0 = poly[i], y0 = poly[i + 1], x1 = poly[n], y1 = poly[n + 1];
            if ((y0 > y) != (y1 > y) && x < x0 + (y - y0) * (x1 - x0) / (y1 - y0)) in = !in;
        }
        return in;
    }

    private static boolean onEdge(float[] poly, float x, float y) {
        for (int i = 0; i < poly.length; i += 2) {
            int n = (i + 2) % poly.length;
            float x0 = poly[i], y0 = poly[i + 1], vx = poly[n] - x0, vy = poly[n + 1] - y0;
            float t = Math.max(0, Math.min(1, ((x - x0) * vx + (y - y0) * vy) / (vx * vx + vy * vy)));
            if (Math.hypot(x - x0 - t * vx, y - y0 - t * vy) < .002f) return true;
        }
        return false;
    }

    private static boolean hasVertex(float[] outline, float x, float y) {
        for (int i = 0; i < outline.length; i += 2)
            if (close(x, outline[i]) && close(y, outline[i + 1])) return true;
        return false;
    }

    private static boolean close(float a, float b) { return Math.abs(a - b) < .00001f; }
}
