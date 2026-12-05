package com.zionic.fx.client.render;

import com.zionic.core.color.ZioPalette;

/** Geometry in model units relative to the blade_core pivot. */
public record BladeAura(float start, float shoulder, float end, float halfWidth, float shoulderWidth, int halo, int bolt,
                        int density, int lifetime, float intensity, boolean flares) {
    public static final BladeAura PROTO = new BladeAura(.8f, 17.74f, 21, 1.35f, 1.35f, ZioPalette.PROTO_ZIO_PRIMARY,
        ZioPalette.PROTO_ZIO_CORE, 2, 5, .85f, false);

    // A whole number of each preset's spark lifetimes and halo periods.
    static final int PERIOD = 240;

    interface Ribbon {
        void line(float x, float y, float z, float toX, float toY, float toZ, float radius, int rgb, int alpha);
    }

    private float edge(float y) {
        if (y > shoulder) return shoulderWidth * (end - y) / (end - shoulder);
        return halfWidth + (shoulderWidth - halfWidth) * (y - start) / (shoulder - start);
    }

    private static int mix(int n) {
        n ^= n >>> 16;
        n *= 0x7feb352d;
        n ^= n >>> 15;
        return n * 0x846ca68b;
    }

    void generate(int tick, Ribbon out) {
        tick = Math.floorMod(tick, PERIOD);
        int pulse = (int)(22 + 7 * Math.sin(tick * Math.PI / 20));
        for (int side = -1; side <= 1; side += 2) {
            float x = side * halfWidth;
            for (int layer = 1; layer <= 2; layer++) {
                float radius = layer * .13f;
                out.line(x, start, 0, side * shoulderWidth, shoulder, 0, radius, halo, pulse / layer);
                out.line(side * shoulderWidth, shoulder, 0, 0, end, 0, radius, halo, pulse / layer);
            }
        }
        for (int i = 0; i < density; i++) {
            int phase = (tick + i * 7) % PERIOD;
            int random = mix(97 * (phase / lifetime) + i + bolt);
            int side = (random & 1) == 0 ? 1 : -1;
            float y = start + (end - start) * (.06f + .86f * ((random >>> 8) & 255) / 255f);
            float x = side * edge(y);
            float z = ((random >>> 16 & 15) - 7) * .055f;
            float reach = side * (.9f + (random >>> 21 & 7) * .12f);
            int age = phase % lifetime;
            int alpha = 195 - 120 * age / lifetime;
            float mid = x + reach * .55f;
            out.line(x, y, 0, mid, y + .42f, z, .065f, bolt, alpha);
            out.line(mid, y + .42f, z, mid + reach * .12f, y + .13f, z, .055f, bolt, alpha);
            out.line(mid + reach * .12f, y + .13f, z, x + reach, y + .65f, z * 1.3f, .045f, bolt, alpha);
            if ((random & 6) == 0)
                out.line(mid, y + .42f, z, mid + reach * .44f, y + .91f, -z, .04f, bolt, alpha);
            if (flares)
                out.line(x, y, 0, x + reach * .48f, y + 1.35f, z, .16f, halo, alpha / 2);
        }
    }
}
