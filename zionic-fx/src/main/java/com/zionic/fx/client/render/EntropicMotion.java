package com.zionic.fx.client.render;

/** Pure timing and bone-local positions for the Entropic Sword effects. */
final class EntropicMotion {
    static final float SHARD_CONTOUR_Z = .274f;
    static final float RUNE_GLOW_Z = (EntropicGeometryData.RUNE_FACE_Z + SHARD_CONTOUR_Z) / 2;

    private EntropicMotion() {}

    static double vortexFrame(double ticks) {
        double cycle = ticks / 88;
        return (cycle - Math.floor(cycle)) * EntropicGeometryData.VORTEX_FRAMES;
    }

    static float vortexBaseOpacity(float opacity, float nextOpacity) {
        return nextOpacity == 1 ? 0 : (opacity - nextOpacity) / (1 - nextOpacity);
    }

    static int quadIndex(int index, boolean reverse) {
        return reverse ? 3 - index : index;
    }

    static float arcBend(int seed, int step, int phase, float amount) {
        float from = arcMagnitude(seed, step, phase);
        float magnitude = from + (arcMagnitude(seed, step, phase + 1) - from) * amount;
        return step % 2 == 0 ? magnitude : -magnitude;
    }

    private static float arcMagnitude(int seed, int step, int phase) {
        return (float)(.53 + .47 * Math.sin(phase * 4.17 + seed * 1.93 + step * 5.3));
    }

    static int shardIndex(String name) {
        for (int i = 0; i < EntropicGeometryData.PIECES.length; i++) {
            if (EntropicGeometryData.PIECES[i].equals(name)) return i;
        }
        return -1;
    }

    static float wingScroll(double ticks) {
        double cycles = ticks / 88;
        return (float)(cycles - Math.floor(cycles));
    }

    static boolean hasContour(String piece) { return !piece.startsWith("plate_"); }
    static boolean chip(String piece) { return piece.startsWith("chip_"); }

    static void join(float[] outline, int i, float[] result) {
        int previous = (i + outline.length - 2) % outline.length, next = (i + 2) % outline.length;
        float ax = outline[i] - outline[previous], ay = outline[i + 1] - outline[previous + 1];
        float bx = outline[next] - outline[i], by = outline[next + 1] - outline[i + 1];
        float al = (float)Math.hypot(ax, ay), bl = (float)Math.hypot(bx, by);
        ax /= al;
        ay /= al;
        bx /= bl;
        by /= bl;
        float divisor = Math.max(.6f, 1 + ax * bx + ay * by);
        result[i] = -(ay + by) / divisor;
        result[i + 1] = (ax + bx) / divisor;
    }

    static float echoLife(int phase) {
        return Math.max(0, 1 - phase / 16f);
    }

    static boolean collapse(float irisScale) { return irisScale < .95f; }
    static boolean returnWave(float shardScale) { return shardScale > 1.025f; }
}
