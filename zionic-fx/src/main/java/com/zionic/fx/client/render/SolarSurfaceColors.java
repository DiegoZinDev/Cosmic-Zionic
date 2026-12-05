package com.zionic.fx.client.render;

import com.zionic.core.model.ObjSubMesh;

import java.util.HashMap;
import java.util.Map;

final class SolarSurfaceColors {
    private record Position(float x, float y, float z) {}

    private final int[] indices;
    private final Position[] points;
    private final int[] colors;
    private final boolean cyan;
    private double lastTime = Double.NaN;
    private float lastGain;

    SolarSurfaceColors(float[] data, boolean cyan) {
        this.cyan = cyan;
        indices = new int[data.length / ObjSubMesh.STRIDE];
        Map<Position, Integer> unique = new HashMap<>();
        for (int vertex = 0; vertex < indices.length; vertex++) {
            int i = vertex * ObjSubMesh.STRIDE;
            Position position = new Position(data[i] * 16, data[i + 1] * 16, data[i + 2] * 16);
            indices[vertex] = unique.computeIfAbsent(position, ignored -> unique.size());
        }
        points = new Position[unique.size()];
        unique.forEach((position, index) -> points[index] = position);
        colors = new int[points.length];
    }

    void update(double time, float gain) {
        if (time == lastTime && gain == lastGain) return;
        for (int i = 0; i < points.length; i++) {
            Position p = points[i];
            colors[i] = cyan ? SolarEnergy.cyan(SolarEnergy.guardDistance(p.x, p.y), p.z + p.x * .13, time, gain)
                : SolarBlade.current(p.x, p.y, time, gain);
        }
        lastTime = time;
        lastGain = gain;
    }

    int color(int vertex) {
        return colors[indices[vertex]];
    }
}
