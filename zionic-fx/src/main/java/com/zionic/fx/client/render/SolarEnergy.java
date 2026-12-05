package com.zionic.fx.client.render;

final class SolarEnergy {
    static final float GEM_Y = 3.2f;
    static final float FORK_Y = 5.62f;
    static final int STRANDS = 12, SEGMENTS = 12;
    static final double PERIOD = 54;
    private static final double TAU = 2 * Math.PI;

    private SolarEnergy() {}

    static double guardDistance(double x, double y) {
        double dy = y - GEM_Y;
        double inward = -Math.hypot(x, Math.min(dy, 0));
        double rise = Math.max(0, 1 - Math.abs(x) / .9) * Math.max(dy, 0);
        return inward + rise;
    }

    static double wave(double path, double ticks) {
        return .5 + .5 * Math.cos(TAU * (path / 2.8 - ticks / PERIOD));
    }

    static int cyan(double path, double cross, double ticks, float gain) {
        double wave = wave(path + .10 * Math.sin(cross * 7), ticks);
        double ripple = .5 + .5 * Math.cos(TAU * (path * 1.95 + cross * 4.2 - ticks / (PERIOD / 2)));
        double value = .20 + .66 * wave + .14 * ripple;
        double sparkle = Math.pow(wave * ripple, 8);
        int r = (int)(3 + 13 * value + 80 * sparkle);
        int g = (int)(82 + 75 * value + 73 * sparkle);
        int b = (int)(134 + 67 * value + 43 * sparkle);
        int a = Math.min(255, Math.round(gain * 255));
        return a << 24 | r << 16 | g << 8 | b;
    }

    static float orbJoin(float scale) { return GEM_Y + .81f * scale; }
    static float bridgeStart(float scale, float bladeBob) { return orbJoin(scale) - bladeBob; }
    static float bridgeSpan(float start) { return FORK_Y - start; }

    static float x(double angle, float t, double ticks) {
        double spread = .48 * (1 - t) + .106 * t;
        return (float)(spread * Math.cos(angle) + .15 * reach(t, ticks, angle));
    }

    static float z(double angle, float t, double ticks) {
        double spread = .47 * (1 - t) + .29 * t;
        return (float)(spread * Math.sin(angle) + .10 * reach(t, ticks, angle + Math.PI / 2));
    }

    private static double reach(float t, double ticks, double angle) {
        return 4 * t * (1 - t) * Math.sin(TAU * (t - ticks / PERIOD) + angle);
    }
}
