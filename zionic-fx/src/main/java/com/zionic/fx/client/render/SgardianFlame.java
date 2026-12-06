package com.zionic.fx.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;

import static com.zionic.fx.client.render.SgardianBladeLayer.*;

final class SgardianFlame {
    static final float BASE = 5.53f, HALF_GUARD = 8.49f;
    static final float TIP = SgardianLayout.BLADE_EDGE[1];
    static final float TOP = SgardianLayout.FLAME_EDGE[1] + .10f;
    static final float TIP_CLEARANCE = .22f;
    private static final float WAVE_TOP = 28.75f;
    private static final float TAPER_START = TIP - 3.0f;
    static final float FADE_END = TIP - .25f;
    /**
     * The flame is a fixed shell in the sword's space: one lens-shaped wing on each side of the blade, from the blade's
     * cutting edge (outside it, touching it) out to the contour. Nothing depends on the eye, so it stays attached to the
     * sword from any camera. Branches share the wing's surface, freeing their vertices for more rows.
     */
    static final int ROWS = 52, SPAN = 4, LICKS = 5, SAMPLES = 160;
    static final int BRANCHES = 6;
    private static final float BRANCH_ROOT = .78f;
    static final float FORK = .61f;
    /** Half thickness of the wing where it touches the blade: the cutting edge's own (FRAME_PROFILE at f = 1). */
    static final float ROOT = .12f;
    /** Offset of the light layer over the body surface, so it passes the depth the body wrote. */
    private static final float LIFT = .06f;
    /**
     * The blade's outer contour and the large arm's upper edge (tip to arm tip, right half) pushed FLAME_GAP outward:
     * no flame vertex ever lies inside it, so the flame touches the cutting edge without covering it (ajuste 07).
     */
    private static final float[] MARGIN = SgardianLayout.FLAME_EDGE;
    /** Index of the margin's lowest point: the blade edge runs before it (y falls), the arm's upper edge after (x grows). */
    private static final int LOW;
    /** Half width where the straight cutting edge ends: closer to the axis, the flame does not fade in from below. */
    private static final float SHOULDER_X = SgardianLayout.FLAME_SHOULDER[0];
    private static final float SHOULDER_Y = SgardianLayout.FLAME_SHOULDER[1];
    private static final float[] SPREAD = new float[SPAN + 1];
    private static final float[] PROFILE = {8.05f, 6.95f, 6.15f, 5.47f, 4.98f, 4.41f, 4.08f, 3.68f, 3.24f, 2.38f, 0};
    private static final float[] EDGES = new float[(SAMPLES + 1) * 2];
    private static final float[] OUTLINE = new float[EDGES.length];
    static final float[] GRID_X = new float[(ROWS + 1) * 2 * (SPAN + 1)], GRID_Y = new float[GRID_X.length];
    private static final float[] GRID_Z = new float[GRID_X.length], GRID_ALPHA = new float[GRID_X.length];
    static final Branch[] BRANCH = new Branch[2 * BRANCHES], TWIG = new Branch[BRANCH.length];
    private static final Identifier SKY = SwordRenderTypes.texture("sgardian_flame");
    private static final Identifier LIGHT = SwordRenderTypes.texture("sgardian_flame_light");
    private static final SubmitNodeCollector.CustomGeometryRenderer BODY = (pose, out) -> render(pose, out, false);
    private static final SubmitNodeCollector.CustomGeometryRenderer GLOW = (pose, out) -> render(pose, out, true);
    private static float driftX, driftY, gain, clearX, clearY;
    private static double time, shapedAt = Double.NaN;

    static {
        // Columns gather toward the contour, where the smoke fades out.
        for (int k = 0; k <= SPAN; k++) SPREAD[k] = 1 - (float)Math.pow(1 - (float)k / SPAN, 1.4);
        int low = 0;
        for (int i = 1; i < MARGIN.length / 2; i++) if (MARGIN[i * 2 + 1] < MARGIN[low * 2 + 1]) low = i;
        LOW = low;
        for (int slot = 0; slot < BRANCH.length; slot++) {
            BRANCH[slot] = new Branch();
            TWIG[slot] = new Branch();
        }
    }

    private SgardianFlame() {}

    static void submit(PoseStack pose, SubmitNodeCollector collector) {
        collector.order(2).submitCustomGeometry(pose, SwordRenderTypes.vfxBody(SKY, false), BODY);
        collector.order(3).submitCustomGeometry(pose, SwordRenderTypes.additive(LIGHT), GLOW);
    }

    /**
     * Half width of the flame at height {@code y}. The rising tongues are waves of this contour, so every tongue is
     * part of the mass at every instant instead of a ribbon drawn over it.
     */
    static float extent(float y, double time, int side) {
        float h = Math.clamp((y - BASE) / (WAVE_TOP - BASE), 0, 1);
        // The base flows as much as the body: only the arm's tip caps how far it swells, never a frozen band.
        float turbulence = .55f + .45f * smooth(0, .45f, h);
        float taper = 1 - smooth(.93f, 1, h);
        // Long waves travelling up the contour, so the edge reads as a rising current rather than a jagged cone.
        float ripples = .52f * wave(3.1f * h - .52f * time + .185f * side)
            + .30f * wave(6.2f * h - .87f * time - .243f * side)
            + .09f * wave(10.7f * h - 1.31f * time + .157f * side);
        float tongues = 0;
        for (int lick = 0; lick < LICKS; lick++) tongues = Math.max(tongues, tongue(y, time, lick, side));
        float swell = profile(h) + taper * (turbulence * ripples + smooth(0, .03f, h) * tongues);
        // Soft ceiling at the arm's tip, so a swelling base rounds off instead of being cut flat.
        float over = Math.max(0, swell - (HALF_GUARD - .45f));
        swell = swell - over + .45f * over / (.45f + over);
        if (y <= TAPER_START) return swell;
        float margin = inner(y);
        return margin + Math.max(0, swell - margin) * pointTaper(y);
    }

    /**
     * One rising tongue as an outward offset of the contour: it widens slowly up to its tip and closes quickly above
     * it, so the silhouette reads as a flame wave pointing up.
     */
    static float tongue(float y, double time, int lick, int side) {
        float age = age(time, lick, side);
        float seed = .39f * lick + .21f * side;
        float length = (3.0f + 3.4f * age) * (.90f + .20f * wave(seed));
        float along = (y - root(age)) / length;
        if (along <= 0 || along >= 1.3f) return 0;
        float curl = .5f + .5f * wave(time * .28f + seed);
        float reach = (.80f + .55f * curl) * (1 - .35f * age) * life(age);
        return reach * smooth(0, 1, along) * (1 - smooth(1, 1.3f, along));
    }

    static float age(double seconds, int lick, int side) {
        double elapsed = seconds * lickSpeed(lick) + lick * .237f + (side < 0 ? .31f : 0);
        return (float)(elapsed - Math.floor(elapsed));
    }

    static float lickSpeed(int lick) {
        return 1 / (2.51f + .219f * lick);
    }

    static float root(float age) {
        return BASE + .30f + age * (WAVE_TOP - BASE - .50f);
    }

    static float life(float age) {
        return smooth(.012f, .07f, age) * (1 - smooth(.80f, 1, age));
    }

    /** Half width of the margin at height {@code y}: the cutting edge plus the gap (the arm's inner end below it). */
    static float inner(float y) {
        if (y >= MARGIN[1]) return 0;
        if (y <= MARGIN[LOW * 2 + 1]) return MARGIN[LOW * 2];
        int i = 0;
        while (MARGIN[i * 2 + 3] > y) i++;
        return lerp(MARGIN[i * 2], MARGIN[i * 2 + 2], (MARGIN[i * 2 + 1] - y) / (MARGIN[i * 2 + 1] - MARGIN[i * 2 + 3]));
    }

    /** Height of the margin over the large arm at half width {@code ax} (from its inner end on); no limit before it. */
    private static float arm(float ax) {
        int last = MARGIN.length - 2;
        if (ax < MARGIN[LOW * 2]) return -Float.MAX_VALUE;
        if (ax >= MARGIN[last]) return MARGIN[last + 1] + .45f * (ax - MARGIN[last]);
        int i = LOW;
        while (MARGIN[i * 2 + 2] < ax) i++;
        return lerp(MARGIN[i * 2 + 1], MARGIN[i * 2 + 3], (ax - MARGIN[i * 2]) / (MARGIN[i * 2 + 2] - MARGIN[i * 2]));
    }

    /** The fillet and arm set the grid floor. The cutting edge above the shoulder only constrains width. */
    static float floor(float x) {
        float ax = Math.abs(x);
        if (ax <= SHOULDER_X) return SHOULDER_Y;
        if (ax > MARGIN[LOW * 2]) return arm(ax);
        for (int i = LOW; MARGIN[i * 2 + 1] < SHOULDER_Y; i--) {
            float left = MARGIN[i * 2 - 2], right = MARGIN[i * 2];
            if (left <= ax) {
                return lerp(MARGIN[i * 2 - 1], MARGIN[i * 2 + 1], (ax - left) / (right - left));
            }
        }
        return SHOULDER_Y;
    }

    /**
     * Pushes a point at half width {@code ax} out of the margin (sideways off the blade, then up off the arm) into
     * {@link #clearX} (signed by {@code side}) and {@link #clearY}. Outward pushes never re-enter: the margin's
     * half width only shrinks upward, and the arm limit only exists past the arm's inner end.
     */
    static void clear(int side, float ax, float y) {
        ax = Math.max(ax, inner(y));
        clearY = Math.max(y, arm(ax));
        clearX = side * ax;
    }

    /**
     * Opacity from the arm-shaped base to the point, where the whole section fades to zero.
     */
    static float fade(float x, float y) {
        float base = Math.abs(x) < SHOULDER_X ? 1 : smooth(floor(x), floor(x) + .35f, y);
        return base * (1 - smooth(TIP - 1.75f, FADE_END, y));
    }

    private static float pointTaper(float y) {
        return 1 - smooth(TAPER_START, FADE_END, y);
    }

    static float clearX() {
        return clearX;
    }

    static float clearY() {
        return clearY;
    }

    /**
     * Half thickness of the wing at {@code spread} (0 at the blade, 1 at the contour) for a wing {@code span} wide.
     * Concave, so the cross-section is a convex lens and back-face culling leaves one layer per pixel.
     */
    static float thickness(float spread, float span) {
        return (1 - spread * spread) * (ROOT + .35f * spread * span);
    }

    static int point(int row, int side, int k) {
        return (row * 2 + (side > 0 ? 1 : 0)) * (SPAN + 1) + k;
    }

    private static float profile(float h) {
        float at = h * (PROFILE.length - 1);
        int i = Math.min((int)at, PROFILE.length - 2);
        float t = at - i;
        float p0 = PROFILE[Math.max(i - 1, 0)], p1 = PROFILE[i], p2 = PROFILE[i + 1];
        float p3 = PROFILE[Math.min(i + 2, PROFILE.length - 1)];
        // Catmull-Rom keeps the outline free of corners between the profile keys.
        return .5f * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t
            + (3 * p1 - p0 - 3 * p2 + p3) * t * t * t);
    }

    private static float smooth(float from, float to, float value) {
        float f = Math.clamp((value - from) / (to - from), 0, 1);
        return f * f * (3 - 2 * f);
    }

    private static float lerp(float from, float to, float amount) {
        return from + (to - from) * amount;
    }

    private static float wave(double turns) {
        return (float)Math.sin(2 * Math.PI * (turns - Math.floor(turns)));
    }

    private static float edge(float[] widths, float y, int side) {
        float at = Math.clamp((y - BASE) / (TOP - BASE), 0, 1) * SAMPLES;
        int i = Math.min((int)at, SAMPLES - 1);
        int column = side > 0 ? 1 : 0;
        return lerp(widths[i * 2 + column], widths[i * 2 + 2 + column], at - i);
    }

    private static float bodyEdge(float y, int side) {
        return edge(EDGES, y, side);
    }

    /** The silhouette depends only on time, so both passes and every sword on screen share it. */
    static void shape(double now) {
        if (now == shapedAt) return;
        shapedAt = now;
        for (int i = 0; i <= SAMPLES; i++) {
            float y = lerp(BASE, TOP, (float)i / SAMPLES);
            EDGES[i * 2] = extent(y, now, -1);
            EDGES[i * 2 + 1] = extent(y, now, 1);
        }
        for (int side = -1; side <= 1; side += 2) {
            int column = side > 0 ? 1 : 0;
            int first = column * BRANCHES;
            for (int slot = first; slot < first + BRANCHES; slot++) branch(now, side, slot);
            for (int i = 0; i <= SAMPLES; i++) {
                float y = lerp(BASE, TOP, (float)i / SAMPLES);
                float reach = 0;
                for (int slot = first; slot < first + BRANCHES; slot++) {
                    reach = Math.max(reach, BRANCH[slot].reach(y) + TWIG[slot].reach(y));
                }
                int at = i * 2 + column;
                OUTLINE[at] = Math.min(HALF_GUARD, EDGES[at] + reach * pointTaper(y));
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k <= SPAN; k++) {
                float s = SPREAD[k];
                for (int row = 0; row <= ROWS; row++) {
                    float t = (float)row / ROWS;
                    float y = lerp(BASE, TOP, t), x = 0;
                    if (k == 0) {
                        // The root column runs on the margin itself, evenly in height from the arm's inner end up the
                        // fillet and the cutting edge: the wing touches the metal all along without covering it.
                        y = lerp(MARGIN[LOW * 2 + 1], TOP, t);
                        x = inner(y);
                    } else {
                        // Each column starts on the margin right under it; the passes settle where the contour meets
                        // the arm. Points that land over the metal are then pushed out onto the margin.
                        for (int pass = 0; pass < 3; pass++) {
                            float from = inner(y);
                            x = from + s * Math.max(0, edge(OUTLINE, y, side) - from);
                            y = lerp(floor(x), TOP, t);
                        }
                    }
                    clear(side, x, y);
                    x = clearX;
                    y = clearY;
                    int at = point(row, side, k);
                    GRID_X[at] = x;
                    GRID_Y[at] = y;
                    float baseEdge = bodyEdge(y, side);
                    float span = Math.max(0, baseEdge - inner(y));
                    float bulge = Math.max(0, edge(OUTLINE, y, side) - baseEdge);
                    float smoke = 1 - smooth(.86f - .25f * smooth(0, 1, bulge), 1, s);
                    GRID_Z[at] = thickness(s, span) * pointTaper(y);
                    GRID_ALPHA[at] = fade(x, y) * smoke;
                }
            }
        }
    }

    private static void branch(double now, int side, int slot) {
        int b = slot % BRANCHES;
        float seed = .618034f * (slot + 1);
        seed -= (float)Math.floor(seed);
        float y = lerp(BASE + 3.0f, TIP - 4.9f, (b + .13f + .74f * seed) / BRANCHES);
        float from = inner(y);
        float x = lerp(from, extent(y, now, side), BRANCH_ROOT);
        float width = extent(y, now, 1) + extent(y, now, -1) - 2 * from;
        float pulse = .5f + .5f * wave(now * (.19f + .08f * seed) + seed);
        float length = width * (.25f + .05f * seed + .15f * pulse);
        float angle = .53f + .22f * seed;
        float bend = .08f + .43f * wave(now * (.27f + .05f * b) + 1.7f * seed);
        Branch branch = BRANCH[slot];
        branch.set(x, y, length, angle, bend, side);

        Branch twig = TWIG[slot];
        float grow = .5f + .5f * wave(now * (.23f + .06f * seed) + .4f + seed);
        twig.set(branch.x(FORK), branch.y(FORK), length * (.34f + .16f * grow), 1.02f + .22f * seed, .16f * bend, side);
        twig.extension = Math.max(0, twig.extension - branch.reach(twig.tipY));
    }

    /** An arc rooted in the moving wing. Its crest and return deform the same textured surface. */
    static final class Branch {
        float rootX, rootY, length, tipY;
        private float angle, bend, endY, extension;

        private void set(float x, float y, float length, float angle, float bend, int side) {
            rootX = x;
            rootY = y;
            this.length = length;
            this.angle = angle;
            this.bend = bend;
            tipY = y(1);
            endY = tipY + .28f + .30f * length;
            extension = Math.max(0, x(1) - bodyEdge(tipY, side));
        }

        float x(float t) {
            return rootX + chord(t) * (float)Math.sin(angle + .5f * bend * t);
        }

        float y(float t) {
            return rootY + chord(t) * (float)Math.cos(angle + .5f * bend * t);
        }

        private float chord(float t) {
            float halfTurn = .5f * bend * t;
            return length * t * (halfTurn == 0 ? 1 : (float)Math.sin(halfTurn) / halfTurn);
        }

        float reach(float y) {
            if (y <= rootY || y >= endY) return 0;
            return extension * smooth(rootY, tipY, y) * (1 - smooth(tipY, endY, y));
        }
    }

    private static void render(PoseStack.Pose pose, VertexConsumer out, boolean light) {
        draw(pose, out, light, SolarBladeLayer.time() / 20, gain());
    }

    /** Emits the flame for one pass. Positions depend only on the sword's space and the time, never on the eye. */
    static void draw(PoseStack.Pose pose, VertexConsumer out, boolean light, double now, float aura) {
        time = now;
        gain = aura;
        driftX = .014f * wave(time * .073f);
        driftY = .020f * wave(time * .052f + .21f);
        shape(now);
        for (int side = -1; side <= 1; side += 2) {
            for (int row = 0; row < ROWS; row++) {
                for (int k = 0; k < SPAN; k++) {
                    // Upper and lower faces of the wing, each wound to face outward.
                    for (int face = -1; face <= 1; face += 2) {
                        boolean flip = (side < 0) != (face < 0);
                        for (int i = 0; i < 4; i++) {
                            int c = flip ? 3 - i : i;
                            int at = point(row + (c >= 2 ? 1 : 0), side, k + (c == 1 || c == 2 ? 1 : 0));
                            float z = face * (GRID_Z[at] + (light ? LIFT * pointTaper(GRID_Y[at]) : 0));
                            skyVertex(pose, out, GRID_X[at], GRID_Y[at], z, GRID_ALPHA[at], light);
                        }
                    }
                }
            }
        }
        if (light) halo(pose, out);
    }

    private static void skyVertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z,
                                  float alpha, boolean light) {
        float h = (y - BASE) / (WAVE_TOP - BASE);
        // Waves rising through the sky make the whole mass flow, down to the arms, without moving its outline.
        float u = .5f + x / 17.8f + driftX + .016f * wave(2.3f * h - .41f * time + .07f * x);
        float v = .96f - .90f * h + driftY + .012f * wave(1.7f * h - .33f * time - .05f * x + .3f);
        int color = light ? tint(0xf8eaff, gain * alpha * (.81f + .13f * wave(time * .31f + y * .13f)))
            : SgardianCosmos.opacity(gain * alpha);
        vertex(pose, out, x, y, z, u, v, color);
    }

    private static void halo(PoseStack.Pose pose, VertexConsumer out) {
        for (int side = -1; side <= 1; side += 2) {
            for (int row = 0; row < ROWS; row++) {
                // Flat rim glow in the blade's plane, wound both ways so it shows from the front and the back.
                for (int face = -1; face <= 1; face += 2) {
                    for (int i = 0; i < 4; i++) {
                        int c = face > 0 ? i : 3 - i;
                        int at = point(row + (c >= 2 ? 1 : 0), side, SPAN);
                        float rim = Math.abs(GRID_X[at]), y = GRID_Y[at];
                        boolean outer = (c == 1 || c == 2) == (side > 0);
                        int color = tint(0x8962d5, outer ? 0 : .18f * fade(rim, y) * gain);
                        // Near the point the wing is thin: the inner rim never steps back over the blade.
                        clear(side, rim + (outer ? .83f : -.13f) * pointTaper(y), y);
                        solidLight(pose, out, clearX, clearY, color);
                    }
                }
            }
        }
    }

    private static void solidLight(PoseStack.Pose pose, VertexConsumer out, float x, float y, int color) {
        vertex(pose, out, x, y, 0, 2.5f / 512, 2.5f / 512, color);
    }

    /** One pass: the wing's two faces on both sides. */
    static int bodyVertices() {
        return 2 * 2 * ROWS * SPAN * 4;
    }

    /** Both passes, plus the two-sided rim glow of the light pass. */
    static int vertices() {
        return 2 * bodyVertices() + 2 * ROWS * 4 * 2;
    }
}
