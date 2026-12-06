package com.zionic.fx.client.render;

final class SgardianMotion {
    static final int PERIOD = 88;
    static final int RIVER_STEPS = 16;
    static final float[] DEPTHS = {.052f, .148f, .254f};
    static final int LATITUDES = 10, LONGITUDES = 24;
    static final int DISK_STEPS = 48;
    static final int GRIP_ROWS = 8;

    private SgardianMotion() {}

    static float phase(double ticks) {
        return (float)((ticks - PERIOD * Math.floor(ticks / PERIOD)) / PERIOD);
    }

    static float wave(float turns) {
        return (float)Math.sin(2 * Math.PI * turns);
    }

    static float rune(float phase, float y) {
        float[] rows = SgardianLayout.RUNE_Y;
        // Run up the blade, then leave a beat in the cycle before the next pulse starts.
        float head = rows[0] - 2 + phase * (rows[rows.length - 1] - rows[0] + 7);
        float f = Math.max(0, 1 - Math.abs(head - y) / 1.30f);
        return f * f * (3 - 2 * f);
    }

    static float supernova(float phase) {
        phase -= (float)Math.floor(phase);
        float envelope = wave(phase * .5f);
        return envelope * envelope * envelope * envelope;
    }

    static float riverArc(float t, float phase, int index, float dx, boolean horizontal) {
        float first = 3 * t * (1 - t) * (1 - t);
        float second = 3 * t * t * (1 - t);
        if (horizontal) {
            if (index == 0) return first * (.50f + .07f * wave(phase)) - second * .36f;
            return Math.signum(dx) * (first * (index < 3 ? .58f : .10f) + second * .64f);
        }
        if (index == 0) return 0;
        float drift = .12f * wave(phase + index * .23f);
        return first * ((index < 3 ? -.79f : -.55f) + drift)
            + second * ((index < 3 ? -1.55f : -.69f) + drift);
    }

    static float riverWidth(float t, int index) {
        float body = .18f + .41f * t + .20f * (float)Math.sin(Math.PI * t);
        float seat = Math.clamp((t - .72f) / .28f, 0, 1);
        return body * (index == 0 ? .78f : index < 3 ? 1 : .84f - .27f * seat * seat);
    }

    static float riverV(float t, float phase, int track) {
        return t * (track == 3 ? 1.67f : 1.24f) - (track == 2 ? 5 : track == 3 ? 2 : 3) * phase;
    }

    private static int skyVertices(float[] quads, float[] bodies) {
        int count = DEPTHS.length * quads.length / 8 + bodies.length / 6;
        for (int i = 5; i < bodies.length; i += 6) {
            if (bodies[i] == SgardianCosmos.BLACK_HOLE) count++;
        }
        return count * 8;
    }

    static int extraVertices(int runeVertices, boolean gui) {
        int world = runeVertices + DISK_STEPS * 8 + GRIP_ROWS * LONGITUDES * 4
            + SgardianRivers.vertices() + SgardianFlame.vertices();
        return skyVertices(SgardianLayout.WINDOW, SgardianLayout.BODIES)
            + 2 * skyVertices(SgardianLayout.SHARD, SgardianLayout.SHARD_BODIES)
            + SgardianOrb.vertices() + (gui ? 0 : world);
    }
}
