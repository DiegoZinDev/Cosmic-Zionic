package com.zionic.fx.client.render;

import java.util.ArrayList;
import java.util.List;

public final class BladeAuraRegression {
    static List<List<Number>> sample(BladeAura aura, int tick) {
        List<List<Number>> lines = new ArrayList<>();
        aura.generate(tick, (x, y, z, tx, ty, tz, radius, rgb, alpha) -> {
            for (float coordinate : new float[]{x, y, z, tx, ty, tz}) assert Float.isFinite(coordinate);
            assert Math.max(Math.abs(x), Math.abs(tx)) <= aura.halfWidth() + 2;
            assert Math.min(y, ty) >= aura.start() && Math.max(y, ty) <= aura.end() + 1.35f;
            assert Math.max(Math.abs(z), Math.abs(tz)) < 1;
            assert radius > 0 && radius < .3f && alpha > 0 && alpha <= 255;
            lines.add(List.of(x,y,z,tx,ty,tz,radius,rgb,alpha));
        });
        return lines;
    }

    public static void main(String[] args) {
        assert SolarEnergy.STRANDS >= 12;
        for (int side : new int[]{-1, 1}) {
            double tip = SolarEnergy.guardDistance(side * 4.62, 4.80);
            double conduit = SolarEnergy.guardDistance(side * 1.5, 3.4);
            double arm = SolarEnergy.guardDistance(side * 3.60, 3.95);
            double orb = SolarEnergy.guardDistance(0, SolarEnergy.GEM_Y);
            double fork = SolarEnergy.guardDistance(0, SolarEnergy.FORK_Y);
            assert tip < arm && arm < conduit && conduit < orb && orb < fork;
        }
        for (int i = 0; i < SolarEnergy.STRANDS; i++) {
            double angle = i * Math.TAU / SolarEnergy.STRANDS;
            for (int part = 0; part <= SolarEnergy.SEGMENTS; part++) {
                float t = (float)part / SolarEnergy.SEGMENTS;
                for (int tick = 0; tick < SolarEnergy.PERIOD; tick++) {
                    double period = SolarEnergy.PERIOD;
                    assert Math.abs(SolarEnergy.x(angle, t, tick) - SolarEnergy.x(angle, t, tick + period)) < 1e-6;
                    assert Math.abs(SolarEnergy.z(angle, t, tick) - SolarEnergy.z(angle, t, tick + period)) < 1e-6;
                    assert Math.abs(SolarEnergy.wave(t, tick) - SolarEnergy.wave(t + 2.8 / period, tick + 1)) < 1e-6;
                }
            }
            assert Math.abs(SolarEnergy.x(angle, 1, 0)) < .16f;
            assert Math.abs(SolarEnergy.z(angle, 1, 0)) < .375f;
        }
        for (float bob : new float[]{-.15f, 0, .15f}) {
            float start = SolarEnergy.bridgeStart(1.02f, bob);
            assert Math.abs(start + bob - SolarEnergy.orbJoin(1.02f)) < 1e-6;
            assert Math.abs(start + SolarEnergy.bridgeSpan(start) - SolarEnergy.FORK_Y) < 1e-6;
        }
        assert SolarEnergy.cyan(0, 0, 0, 0) >>> 24 == 0;
        assert SolarEnergy.cyan(0, 0, 0, 1) != SolarEnergy.cyan(0, 0, 27, 1);
        float[] vertices = { .25f, .2f, 0, 0, 0, 0, 0, 1,
                             .25f, .2f, 0, 1, 1, 0, 0, -1,
                             .04f, .35f, .02f, 0, 0, 0, 0, 1 };
        SolarSurfaceColors colors = new SolarSurfaceColors(vertices, true);
        colors.update(27, 1);
        assert colors.color(0) == colors.color(1) && colors.color(0) != colors.color(2);
        colors.update(27, .5f);
        assert colors.color(0) >>> 24 == 128;
        for (int i = 0; i < SolarBlade.count(); i++) {
            if (i > 0) assert SolarBlade.y(i) > SolarBlade.y(i-1);
            for (int t = 0; t < 144; t++) {
                float r = SolarBlade.radius(i, t);
                assert r > .18f && r < 1;
                assert Math.abs(r - SolarBlade.radius(i, t+72)) < .00001;
                assert Math.abs(r - SolarBlade.radius(i, t+1)) < .05;
                assert SolarBlade.edge(t) >= .55 && SolarBlade.edge(t) <= 1;
                double y = SolarBlade.y(i), x = SolarBlade.x(i);
                double phase = SolarBlade.goldFraction(x, y, t);
                double dt = .375;
                assert Math.abs(phase - SolarBlade.goldFraction(x, y + 17.4 * dt / 81, t + dt)) < 1e-12;
                assert Math.abs(phase - SolarBlade.goldFraction(x, y, t + 54)) < 1e-12;
                assert Math.abs(1 - phase - SolarBlade.goldFraction(x, y, t + 27)) < 1e-12;
                assert Math.abs(phase - SolarBlade.goldFraction(x, y, t + dt)) < .023;
            }
        }
        assert SolarBlade.goldFraction(0, 11.6, 0) > .999;
        assert SolarBlade.goldFraction(0, 5.8, 0) < .001;
        assert SolarBlade.edge(48) < .56 && SolarBlade.edge(16) > .99;
        for (BladeAura aura : List.of(BladeAura.PROTO)) {
            assert !sample(aura, 0).equals(sample(aura, 13));
            for (int t = 0; t < BladeAura.PERIOD; t++) {
                var lines = sample(aura, t);
                int minimum = 8 + aura.density() * (aura.flares() ? 4 : 3);
                assert lines.size() >= minimum && lines.size() <= minimum + aura.density();
                assert lines.equals(sample(aura, t)) && lines.equals(sample(aura, t - BladeAura.PERIOD));
            }
        }
    }
}
