package com.zionic.fx.client.render;

final class SolarBlade {
    // Model-space centers follow alternating shoulders of the blade from guard to tip.
    private static final float[] X = {-.82f, .93f, -.53f, .76f, -.52f, .16f};
    private static final float[] Y = {7.45f, 9.15f, 12.1f, 15.3f, 18.85f, 21.25f};
    private static final float[] RADIUS = {.77f, .67f, .52f, .76f, .62f, .24f};
    static int count() { return X.length; }
    static float x(int i) { return X[i]; }
    static float y(int i) { return Y[i]; }

    static float radius(int i, double ticks) {
        return RADIUS[i] * (float)(1 + .22 * Math.sin(2 * Math.PI * (ticks / 72 + i * .31)));
    }

    static double edge(double ticks) {
        return .775 + .225 * Math.sin(2 * Math.PI * ticks / 64);
    }

    static int current(double x, double y, double ticks, float gain) {
        double gold = goldFraction(x, y, ticks);
        double ripple = .5 + .5 * Math.sin(Math.TAU * (y / 2.9 - ticks / 27 + .043 * x * x));
        int r = (int)(191 + 56 * gold + 8 * ripple);
        int g = (int)(47 + 156 * gold + 26 * ripple);
        int b = (int)(4 + 63 * gold * gold + 10 * ripple);
        return Math.min(255, Math.round(253 * gain)) << 24 | r << 16 | g << 8 | b;
    }

    static double goldFraction(double x, double y, double ticks) {
        // 1.5 crests over the floating blade's 17.4 units.
        double phase = y / 11.6 - ticks / 54 + .012 * x * x;
        return .5 + .5 * Math.cos(2 * Math.PI * phase);
    }
}
