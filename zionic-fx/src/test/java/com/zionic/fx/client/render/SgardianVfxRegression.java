package com.zionic.fx.client.render;

import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.cache.model.GeoLocator;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.util.RenderUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zionic.core.model.ObjMeshParser;
import com.zionic.core.model.ObjSubMesh;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SgardianVfxRegression {
    public static void main(String[] args) throws Exception {
        loop();
        flameShell();
        flameMargin();
        flameBranches();
        flameContinuity();
        anchors();
        shardClipping();
        blendAndBudget();
    }

    private static void loop() {
        float period = SgardianMotion.PERIOD;
        for (int i = 0; i < 88 * 8; i++) {
            double t = i / 8.0;
            float p = SgardianMotion.phase(t);
            assert SgardianMotion.phase(t + period) == p;
            assert SgardianMotion.phase(t - period) == p;
        }
        assert Math.abs(SgardianMotion.supernova(.9999f) - SgardianMotion.supernova(.0001f)) < 1e-6f;
        float[] rows = SgardianLayout.RUNE_Y;
        for (int i = 0; i < rows.length; i++) {
            assert SgardianMotion.rune(0, rows[i]) == 0;
            assert SgardianMotion.rune(.99999f, rows[i]) == 0;
            float peak = (rows[i] - rows[0] + 2) / (rows[rows.length - 1] - rows[0] + 7);
            assert SgardianMotion.rune(peak, rows[i]) > .999f;
            if (i > 0) assert SgardianMotion.rune(peak, rows[i - 1]) == 0;
        }
        for (float z : SgardianMotion.DEPTHS) assert z >= .02f && z + .003f <= .28f;
        float last = 0;
        for (int track = 0; track < 4; track++) {
            float v = SgardianMotion.riverV(.45f, 0, track);
            float drift = v - SgardianMotion.riverV(.45f, 1, track);
            assert drift > 0 && Math.abs(drift - Math.round(drift)) < .00001f;
            assert SgardianMotion.riverV(.5f, 0, track) > v;
            if (track >= 2) assert Math.abs(drift - last) > .5f;
            last = drift;
        }
        flameMotion();
    }

    private static void flameMotion() {
        assert SgardianFlame.life(0) == 0 && SgardianFlame.life(1) == 0;
        assert SgardianFlame.life(.001f) < .001f && SgardianFlame.life(.999f) < .001f;
        // The geometrical and luminous tips both close within the cutting-edge clearance.
        assert SgardianFlame.TOP > SgardianFlame.TIP && SgardianFlame.TOP <= SgardianFlame.TIP + SgardianFlame.TIP_CLEARANCE;
        assert SgardianFlame.fade(0, SgardianFlame.TIP - 1.75f) == 1;
        assert SgardianFlame.fade(0, SgardianFlame.TIP - 1) > 0 && SgardianFlame.fade(0, SgardianFlame.FADE_END) == 0;
        assert SgardianFlame.extent(SgardianFlame.TIP, 0, 1) < .27f;
        assert SgardianFlame.extent(SgardianFlame.TOP, 0, 1) == 0;
        float step = .05f;
        for (int side : new int[]{-1, 1}) {
            for (int tick = 0; tick < 1200; tick++) {
                float seconds = tick / 20f;
                assert SgardianFlame.extent(SgardianFlame.BASE, seconds, side) > 7.2f;
                // Around the point the flame stays wider than the blade (half width .55 at 27, 1.08 at 26).
                assert SgardianFlame.extent(27, seconds, side) > SgardianFlame.inner(27) + .04f : seconds;
                assert SgardianFlame.extent(26, seconds, side) > 1.5f : seconds;
                // One continuous contour, in height and between frames: nothing detaches from the mass.
                for (float y = SgardianFlame.BASE; y < SgardianFlame.TOP; y += step) {
                    float edge = SgardianFlame.extent(y, seconds, side);
                    assert edge >= 0 && edge <= SgardianFlame.HALF_GUARD;
                    if (y < SgardianFlame.FADE_END) assert edge > SgardianFlame.inner(y);
                    assert Math.abs(SgardianFlame.extent(y + step, seconds, side) - edge) < .25f : y + " @ " + seconds;
                    // No popping: the contour moves at a bounded speed (units per second) between nearby instants.
                    assert Math.abs(SgardianFlame.extent(y, seconds + .002f, side) - edge) < 45 * .002f : y + " @ " + seconds;
                }
            }
            for (int lick = 0; lick < SgardianFlame.LICKS; lick++) {
                int shown = 0;
                for (int tick = 0; tick < 1200; tick++) {
                    float seconds = tick / 20f;
                    float age = SgardianFlame.age(seconds, lick, side);
                    float next = SgardianFlame.age(seconds + .001f, lick, side);
                    if (next > age) assert SgardianFlame.root(next) > SgardianFlame.root(age);
                    else assert SgardianFlame.life(age) < .001f && SgardianFlame.life(next) < .001f;
                    // The tongue grows out of the contour at its root and stays joined to it up to the tip.
                    float root = SgardianFlame.root(age);
                    assert SgardianFlame.tongue(root, seconds, lick, side) == 0;
                    float peak = 0, tip = root;
                    for (float y = root; y < SgardianFlame.TOP; y += step) {
                        float reach = SgardianFlame.tongue(y, seconds, lick, side);
                        assert Math.abs(SgardianFlame.tongue(y + step, seconds, lick, side) - reach) < .25f;
                        if (reach > peak) {
                            peak = reach;
                            tip = y;
                        }
                    }
                    if (SgardianFlame.life(age) > .9f && tip < 24) {
                        assert peak > .5f && tip > root + 1.5f : lick + " @ " + seconds;
                        shown++;
                    }
                }
                assert shown > 200 : "tongue " + lick + " rarely visible";
            }
        }
        assert Math.abs(SgardianFlame.extent(16, 0, -1) - SgardianFlame.extent(16, 0, 1)) > .1f;
        // The band next to the guard flows like the rest instead of standing still.
        for (float y : new float[]{SgardianFlame.BASE, SgardianFlame.BASE + .6f, 7.5f}) {
            float low = Float.MAX_VALUE, high = 0;
            for (int tick = 0; tick < 600; tick++) {
                float edge = SgardianFlame.extent(y, tick / 20f, 1);
                low = Math.min(low, edge);
                high = Math.max(high, edge);
            }
            assert high - low > .35f : "base still at " + y + ": " + (high - low);
        }
        assert Math.abs(SgardianFlame.extent(16, 0, 1) - SgardianFlame.extent(16, 4.4f, 1)) > .1f;
        flameBase();
    }

    private static void flameBase() {
        float[] arm = SgardianLayout.GUARD_TOP;
        float low = Float.MAX_VALUE, high = 0;
        for (int i = 0; i < arm.length; i += 2) {
            float floor = SgardianFlame.floor(arm[i]);
            // Starts right above the arm's upper edge, touching it without covering it (ajuste 07).
            assert floor > arm[i + 1] + .02f && floor < arm[i + 1] + .12f : arm[i] + ": " + floor;
            assert SgardianFlame.fade(arm[i], arm[i + 1] + .35f) > .45f : arm[i];
            low = Math.min(low, floor);
            high = Math.max(high, floor);
        }
        // The lower edge follows the arc of the arms instead of a straight cut above the guard.
        assert high - low > .8f && SgardianFlame.floor(5.3f) < 6.1f;
        for (int side : new int[]{-1, 1}) {
            for (int tick = 0; tick < 600; tick += 7) {
                float y = SgardianFlame.BASE, x = 0;
                for (int pass = 0; pass < 6; pass++) {
                    x = SgardianFlame.extent(y, tick / 20f, side);
                    y = SgardianFlame.floor(x);
                }
                // The outer contour lands on the large arm, close to its tip.
                assert x > 7.2f && x < arm[arm.length - 2] : x;
            }
        }
    }

    /** The flame is geometry of the sword: the same local vertices for any eye, starting on the arms' upper edge. */
    private static void flameShell() throws Exception {
        PoseStack near = new PoseStack(), far = new PoseStack();
        far.translate(.3f, -1.2f, 2.5f);
        far.mulPose(new Quaternionf().rotationXYZ(.4f, 2.1f, -.3f));
        far.scale(1.3f, 1.3f, 1.3f);
        Matrix4f back = new Matrix4f(far.last().pose()).invert();
        for (boolean light : new boolean[]{false, true}) {
            for (double seconds : new double[]{0, 7.3, 41.65}) {
                Recorder a = new Recorder(), b = new Recorder();
                SgardianFlame.draw(near.last(), a, light, seconds, 1);
                SgardianFlame.draw(far.last(), b, light, seconds, 1);
                assert a.count == b.count && a.count > 0;
                Vector3f local = new Vector3f();
                for (int i = 0; i < a.count; i++) {
                    back.transformPosition(b.xyz[i * 3], b.xyz[i * 3 + 1], b.xyz[i * 3 + 2], local);
                    assert local.distance(a.xyz[i * 3], a.xyz[i * 3 + 1], a.xyz[i * 3 + 2]) < 1e-4f : i + " @ " + seconds;
                }
                if (light) {
                    assert a.count + SgardianFlame.bodyVertices() == SgardianFlame.vertices();
                } else {
                    assert a.count == SgardianFlame.bodyVertices();
                }
            }
        }
        // The wing starts outside the blade's metal edge and is no thicker than the cutting edge there.
        float gap = Float.MAX_VALUE;
        try (var reader = Files.newBufferedReader(Path.of(
            "cosmic-zionic/src/main/resources/assets/cosmiczionic/zionic_mesh/item/sgardian_sword.obj"))) {
            String group = "";
            for (String line; (line = reader.readLine()) != null; ) {
                if (line.startsWith("o ") || line.startsWith("g ")) group = line.substring(2).trim();
                else if (group.equals("blade_core") && line.startsWith("v ")) {
                    String[] v = line.trim().split("\\s+");
                    float x = Math.abs(Float.parseFloat(v[1]) * 16), y = Float.parseFloat(v[2]) * 16;
                    // Every metal vertex of the blade and arms lies inside the flame's margin, at least .02 deep.
                    SgardianFlame.clear(1, x, y);
                    gap = Math.min(gap, (float)Math.hypot(SgardianFlame.clearX() - x, SgardianFlame.clearY() - y));
                }
            }
        }
        assert gap >= .02f : "flame margin crosses the metal by " + gap;
        for (float span = 0; span < 9; span += .5f) assert SgardianFlame.thickness(0, span) <= .121f;
        for (int tick = 0; tick < 600; tick += 13) {
            SgardianFlame.shape(tick / 20.0);
            for (int side = -1; side <= 1; side += 2) {
                // The base row sits on the margin over the arm, from the blade root to the contour.
                for (int k = 0; k <= SgardianFlame.SPAN; k++) {
                    int at = SgardianFlame.point(0, side, k);
                    float x = SgardianFlame.GRID_X[at], y = SgardianFlame.GRID_Y[at];
                    assert Math.abs(y - SgardianFlame.floor(x)) < .02f : x + ", " + y;
                    assert y < 7.5f : "base above the guard at " + x + ", " + y;
                }
                // The base row starts where the blade's fillet meets the arm; the root column climbs from there.
                float root = Math.abs(SgardianFlame.GRID_X[SgardianFlame.point(0, side, 0)]);
                assert root < 5.4f : "base starts away from the blade: " + root;
                for (int row = 1; row <= SgardianFlame.ROWS; row++) {
                    int at = SgardianFlame.point(row, side, 0);
                    float x = Math.abs(SgardianFlame.GRID_X[at]), y = SgardianFlame.GRID_Y[at];
                    assert Math.abs(x - SgardianFlame.inner(y)) < .01f : "root column off the blade at " + x + ", " + y;
                }
            }
        }
    }

    /**
     * Ajuste 07: no flame vertex (wing, branches, rim glow) lies inside the blade's outer contour plus one edge
     * (.02 u), in front view, at any instant of a cycle. Positions are eye-independent (flameShell), so local ones do.
     */
    private static void flameMargin() {
        float[] blade = SgardianLayout.BLADE_EDGE;
        int n = blade.length / 2;
        // Right half of the metal seen from the front: blade edge and arm's upper edge, closed far below the guard.
        float[] px = new float[n + 2], py = new float[n + 2];
        for (int i = 0; i < n; i++) {
            px[i] = blade[i * 2];
            py[i] = blade[i * 2 + 1];
        }
        px[n] = blade[n * 2 - 2];
        py[n] = -20;
        py[n + 1] = -20;
        PoseStack pose = new PoseStack();
        float worst = Float.MAX_VALUE;
        for (boolean light : new boolean[]{false, true}) {
            for (int tick = 0; tick < 1200; tick += 3) {
                Recorder r = new Recorder();
                SgardianFlame.draw(pose.last(), r, light, tick / 20.0, 1);
                int pointVertices = 0;
                for (int i = 0; i < r.count; i++) {
                    float x = Math.abs(r.xyz[i * 3]) * 16, y = r.xyz[i * 3 + 1] * 16;
                    assert y <= SgardianFlame.TIP + SgardianFlame.TIP_CLEARANCE : "flame above the tip: " + y;
                    if (y >= SgardianFlame.FADE_END) assert r.alpha[i] == 0;
                    if (y >= SgardianFlame.TOP - .0001f) {
                        assert x < .001f && Math.abs(r.xyz[i * 3 + 2]) * 16 < .001f && r.alpha[i] == 0;
                        pointVertices++;
                    }
                    assert !inside(px, py, x, y) : "flame over the blade at " + x + ", " + y + " @ " + tick;
                    float d = Float.MAX_VALUE;
                    for (int k = 0; k + 1 < n; k++) d = Math.min(d, segment(x, y, px[k], py[k], px[k + 1], py[k + 1]));
                    worst = Math.min(worst, d);
                    assert d >= .02f : "flame on the cutting edge at " + x + ", " + y + " @ " + tick + ": " + d;
                }
                assert pointVertices > 0;
            }
        }
        assert worst < .2f : "flame no longer touches the blade: " + worst;
    }

    /** The roots stay fixed in the wing's coordinates and move with its wave in sword space. */
    private static void flameBranches() {
        var branches = SgardianFlame.BRANCH;
        float[] rootY = new float[branches.length];
        float[] firstX = new float[branches.length];
        float[] min = new float[branches.length], max = new float[branches.length];
        boolean[] moved = new boolean[branches.length], emerged = new boolean[branches.length], forked = new boolean[branches.length];
        for (int tick = 0; tick < 1200; tick++) {
            SgardianFlame.shape(tick / 20.0);
            for (int slot = 0; slot < branches.length; slot++) {
                int side = slot < SgardianFlame.BRANCHES ? -1 : 1;
                var branch = branches[slot];
                var twig = SgardianFlame.TWIG[slot];
                float x = branch.rootX, y = branch.rootY;
                float inner = SgardianFlame.inner(y);
                float edge = SgardianFlame.extent(y, tick / 20.0, side);
                if (tick == 0) {
                    rootY[slot] = y;
                    firstX[slot] = x;
                    min[slot] = 1;
                }
                assert y == rootY[slot] && x > inner && x < edge : slot;
                assert Math.abs(x - (inner + .78f * (edge - inner))) < .00001f : "root out of phase: " + slot;
                moved[slot] |= Math.abs(x - firstX[slot]) > .10f;
                float width = edge + SgardianFlame.extent(y, tick / 20.0, -side) - 2 * inner;
                float ratio = branch.length / width;
                assert ratio >= .25f && ratio <= .45f : slot + ": " + ratio;
                min[slot] = Math.min(min[slot], ratio);
                max[slot] = Math.max(max[slot], ratio);
                assert branch.x(1) > x && branch.tipY > y && branch.tipY < SgardianFlame.TIP - .7f;
                assert branch.reach(y) == 0 && branch.reach(branch.tipY + branch.length) == 0;
                assert twig.rootX == branch.x(SgardianFlame.FORK) && twig.rootY == branch.y(SgardianFlame.FORK);
                assert twig.length < .51f * branch.length && twig.tipY < SgardianFlame.TIP - .7f;
                emerged[slot] |= branch.reach(branch.tipY) > .15f;
                forked[slot] |= twig.reach(twig.tipY) > .04f;
            }
        }
        for (int slot = 0; slot < branches.length; slot++) {
            assert max[slot] - min[slot] > .14f && moved[slot] && emerged[slot] && forked[slot] : slot;
        }
    }

    private static boolean inside(float[] px, float[] py, float x, float y) {
        boolean in = false;
        for (int i = 0, j = px.length - 1; i < px.length; j = i++) {
            if ((py[i] > y) != (py[j] > y) && x < (px[j] - px[i]) * (y - py[i]) / (py[j] - py[i]) + px[i]) in = !in;
        }
        return in;
    }

    private static float segment(float x, float y, float ax, float ay, float bx, float by) {
        float dx = bx - ax, dy = by - ay;
        float t = Math.clamp(((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy), 0, 1);
        return (float)Math.hypot(x - ax - t * dx, y - ay - t * dy);
    }

    private static final class Recorder implements VertexConsumer {
        final float[] xyz = new float[3 * 8192];
        final int[] alpha = new int[8192];
        int count;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            xyz[count * 3] = x;
            xyz[count * 3 + 1] = y;
            xyz[count * 3 + 2] = z;
            count++;
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) {
            alpha[count - 1] = a;
            return this;
        }
        @Override public VertexConsumer setColor(int argb) {
            alpha[count - 1] = argb >>> 24;
            return this;
        }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
    }

    private static void flameContinuity() {
        float shoulder = SgardianLayout.FLAME_SHOULDER[0];
        assert Math.abs(SgardianFlame.floor(shoulder - .0001f) - SgardianFlame.floor(shoulder + .0001f)) < .005f;
        int rate = 240;
        float upper = SgardianFlame.BASE + .75f * (SgardianFlame.TOP - SgardianFlame.BASE);
        PoseStack.Pose pose = new PoseStack().last();
        Recorder previous = new Recorder(), current = new Recorder();
        float[] velocity = new float[previous.xyz.length];
        float[] speed = new float[2], change = new float[2];
        float[] height = new float[2];
        double[] time = new double[2];
        for (int frame = 0; frame <= 24 * rate; frame++) {
            current.count = 0;
            SgardianFlame.draw(pose, current, true, (double)frame / rate, 1);
            if (frame > 0) {
                for (int vertex = 0; vertex < current.count; vertex++) {
                    int i = 3 * vertex;
                    float y = current.xyz[i + 1] * 16;
                    int band = y >= upper ? 1 : 0;
                    float dx = (current.xyz[i] - previous.xyz[i]) * (16 * rate);
                    float dy = (current.xyz[i + 1] - previous.xyz[i + 1]) * (16 * rate);
                    float dz = (current.xyz[i + 2] - previous.xyz[i + 2]) * (16 * rate);
                    speed[band] = Math.max(speed[band], distance(dx, dy, dz));
                    float step = distance(dx - velocity[i], dy - velocity[i + 1], dz - velocity[i + 2]);
                    if (frame > 1 && step > change[band]) {
                        change[band] = step;
                        height[band] = y;
                        time[band] = (double)frame / rate;
                    }
                    velocity[i] = dx;
                    velocity[i + 1] = dy;
                    velocity[i + 2] = dz;
                }
            }
            Recorder scratch = previous;
            previous = current;
            current = scratch;
        }
        for (int band = 0; band < speed.length; band++) {
            System.out.printf(java.util.Locale.ROOT, "Flame band %d: peak speed %.3f u/s; adjacent-frame change %.3f u/s at %.4f s, y %.3f u%n",
                band, speed[band], change[band], time[band], height[band]);
        }
        // The upper quarter can move up to 25% faster than the naturally moving rows and still read as one flame.
        float limit = 1.25f * speed[0];
        assert speed[1] <= limit : "upper flame speed: " + speed[1] + " > " + limit;
        assert change[1] <= limit : "upper flame velocity jump: " + change[1] + " > " + limit;
    }

    private static float distance(float x, float y, float z) {
        return (float)Math.sqrt(x * x + y * y + z * z);
    }

    private static void anchors() {
        float[] data = SgardianLayout.RIVERS;
        assert data.length == 20;
        assert data[2] == 0 && data[3] > 6;
        assert data[6] > 4 && data[6] == -data[10] && data[7] == data[11] && data[7] < 3.9f;
        assert data[14] < -3 && data[14] == -data[18] && data[15] == data[19];
        checkAnchor(0, 2.5f, data[0], data[1]);
        for (int i = 0; i < data.length; i += 4) {
            float pivotX = i == 12 ? 4.173f : i == 16 ? -4.173f : 0;
            checkAnchor(pivotX, i < 12 ? 5.12f : 1.287f, data[i + 2], data[i + 3]);
            int river = i / 4;
            float dx = data[i + 2] - data[0];
            for (float phase : new float[]{0, .37f, .92f}) {
                for (boolean x : new boolean[]{false, true}) {
                    assert SgardianMotion.riverArc(0, phase, river, dx, x) == 0;
                    assert SgardianMotion.riverArc(1, phase, river, dx, x) == 0;
                }
                if (river > 0) assert SgardianMotion.riverArc(.5f, phase, river, dx, false) < -.35f;
            }
            assert SgardianMotion.riverWidth(0, river) < SgardianMotion.riverWidth(.5f, river);
            assert SgardianMotion.riverWidth(1, river) > (river < 3 ? .45f : .31f);
        }
        assert insideShard(Math.abs(data[14]), data[15]);
        assert insideShard(Math.abs(data[18]), data[19]);
    }

    private static void shardClipping() {
        float[] quads = SgardianLayout.SHARD;
        for (int i = 0; i < quads.length; i += 8) {
            for (int step = 0; step < 4; step++) {
                int j = i + step * 2, k = i + (step + 1) % 4 * 2;
                for (int sample = 0; sample <= 10; sample++) {
                    float t = sample / 10f;
                    assert insideShard(quads[j] + t * (quads[k] - quads[j]),
                        quads[j + 1] + t * (quads[k + 1] - quads[j + 1]));
                }
            }
        }
        float[] bodies = SgardianLayout.SHARD_BODIES;
        for (int i = 0; i < bodies.length; i += 6) {
            float radius = bodies[i + 2] * (float)Math.sqrt(2) + .024f;
            for (int angle = 0; angle < 32; angle++) {
                float turn = angle / 32f;
                assert insideShard(bodies[i] + radius * SgardianMotion.wave(turn),
                    bodies[i + 1] + radius * SgardianMotion.wave(turn + .25f));
            }
        }
    }

    private static boolean insideShard(float x, float y) {
        float[] face = SgardianLayout.SHARD_FACE;
        boolean inside = false;
        for (int i = 0, j = face.length - 2; i < face.length; j = i, i += 2) {
            float yi = face[i + 1], yj = face[j + 1];
            if ((yi > y) != (yj > y) && x < face[i] + (y - yi) * (face[j] - face[i]) / (yj - yi)) {
                inside = !inside;
            }
        }
        return inside;
    }

    private static void checkAnchor(float pivotX, float pivotY, float x, float y) {
        GeoBone bone = new TestBone(pivotX, pivotY);
        BoneSnapshot.create(bone).setTranslation(.14f, -.18f, .03f).setRotation(.17f, -.11f, -.07f)
            .setScale(.92f, 1.05f, .98f).apply();
        PoseStack stack = new PoseStack();
        RenderUtil.prepMatrixForBone(stack, bone);
        Vector3f expected = stack.last().pose().transformPosition(-x / 16, y / 16, 0, new Vector3f()).mul(16);
        Vector3f actual = new Vector3f();
        SgardianRivers.anchor(bone, new Matrix4f(), actual, x, y);
        assert actual.distance(expected) < .00001f : actual + " vs " + expected;
        assert actual.distance(new Vector3f(-x, y, 0)) > .03f;
    }

    private static void blendAndBudget() throws Exception {
        Path textures = Path.of("zionic-fx/src/main/resources/assets/zionicfx/textures/effect");
        for (String name : new String[]{"cosmos", "current", "glow", "runes", "river", "flame_light", "river_body", "flame", "space"}) {
            var image = ImageIO.read(textures.resolve("sgardian_" + name + ".png").toFile());
            assert image.getWidth() == 512 && image.getHeight() == 512;
            boolean straight = name.equals("space") || name.equals("flame") || name.equals("river_body");
            boolean lit = false;
            for (int pixel : image.getRGB(0, 0, 512, 512, null, 0, 512)) {
                int alpha = pixel >>> 24;
                if (!straight) {
                    assert (pixel >> 16 & 255) <= alpha && (pixel >> 8 & 255) <= alpha && (pixel & 255) <= alpha : name;
                }
                lit |= alpha > 150;
            }
            assert lit : name;
            if (name.equals("space")) {
                assert image.getRGB(64, 64) >>> 24 >= 245;
                assert image.getRGB(64, 192) >>> 24 >= 245 && (image.getRGB(64, 192) & 255) < 10;
            }
            if (name.equals("river_body")) {
                int pixel = image.getRGB(256, 256);
                assert pixel >>> 24 >= 200 && pixel >>> 24 < 255;
                assert (pixel & 255) > (pixel >> 16 & 255) && (pixel >> 8 & 255) < 40;
            }
            if (name.equals("flame")) {
                assert image.getRGB(10, 10) >>> 24 == 255 && (image.getRGB(10, 10) & 255) < 40;
                assert (image.getRGB(125, 381) & 255) > 145;
                assert (image.getRGB(349, 156) & 255) > 145;
                // Black holes: dark shadow inside a bright photon ring.
                for (int[] hole : new int[][]{{154, 243, 13}, {338, 125, 10}, {105, 439, 10}}) {
                    assert (image.getRGB(hole[0], hole[1]) & 0xffffff) < 0x0a0a0a : "hole " + hole[0];
                    assert (image.getRGB(hole[0] + hole[2] + 1, hole[1]) >> 16 & 255) > 150 : "ring " + hole[0];
                }
            }
        }
        Path obj = Path.of("cosmic-zionic/src/main/resources/assets/cosmiczionic/zionic_mesh/item/sgardian_sword.obj");
        try (var reader = Files.newBufferedReader(obj)) {
            var meshes = ObjMeshParser.parse(reader);
            int base = meshes.values().stream().mapToInt(ObjSubMesh::vertexCount).sum();
            int runes = 4 * SgardianBladeLayer.runeQuads(meshes.get("blade_core")).length;
            int effects = SgardianMotion.extraVertices(runes, false);
            int gui = SgardianMotion.extraVertices(runes, true);
            assert runes > 0 && gui < effects;
            assert effects - gui == runes + SgardianMotion.DISK_STEPS * 8 + SgardianMotion.GRIP_ROWS * SgardianMotion.LONGITUDES * 4
                + SgardianRivers.vertices() + SgardianFlame.vertices();
            assert effects <= 30_000 && 2 * base + effects < 138_232;
            System.out.printf("Sgardian vertices: %d base, %d glow, %d effects (%d GUI), %d total (%d GUI)%n",
                base, base, effects, gui, 2 * base + effects, 2 * base + gui);
        }
    }

    private static final class TestBone extends GeoBone {
        TestBone(float x, float y) {
            super(null, "anchor", new GeoBone[0], new GeoLocator[0], x, y, 0, .08f, 0, 0);
        }

        @Override
        public <R extends GeoRenderState> void render(RenderPassInfo<R> info, PoseStack pose,
                                                      VertexConsumer out, int light, int overlay, int color) {}
    }
}
