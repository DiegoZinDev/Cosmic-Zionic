package com.zionic.fx.mesh;

/**
 * Pre-computed unit-radius procedural quad meshes stored in contiguous primitive float[] arrays.
 * Zero heap allocations per frame when rendering spheres, accretion disks, and shockwaves.
 *
 * Each quad consists of 4 vertices * 3 floats (x, y, z) = 12 floats.
 */
public final class ProceduralMeshCache {
    private static float[] SPHERE_LOW;   // 12x8 UV sphere (96 quads)
    private static float[] SPHERE_MED;   // 24x16 UV sphere (384 quads)
    private static float[] ACCRETION_RING; // 32-segment flat annulus ring

    private ProceduralMeshCache() {}

    public static synchronized void warmUp() {
        if (SPHERE_LOW == null) {
            SPHERE_LOW = buildUvSphereQuads(12, 8);
            SPHERE_MED = buildUvSphereQuads(24, 16);
            ACCRETION_RING = buildRingQuads(32, 1.15f, 2.35f);
        }
    }

    public static float[] sphereLow() {
        if (SPHERE_LOW == null) warmUp();
        return SPHERE_LOW;
    }

    public static float[] sphereMed() {
        if (SPHERE_MED == null) warmUp();
        return SPHERE_MED;
    }

    public static float[] accretionRing() {
        if (ACCRETION_RING == null) warmUp();
        return ACCRETION_RING;
    }

    private static float[] buildUvSphereQuads(int slices, int stacks) {
        float[] data = new float[slices * stacks * 12];
        int idx = 0;
        for (int i = 0; i < stacks; i++) {
            double phi0 = Math.PI * ((double) i / stacks - 0.5);
            double phi1 = Math.PI * ((double) (i + 1) / stacks - 0.5);
            float y0 = (float) Math.sin(phi0);
            float r0 = (float) Math.cos(phi0);
            float y1 = (float) Math.sin(phi1);
            float r1 = (float) Math.cos(phi1);

            for (int j = 0; j < slices; j++) {
                double th0 = 2.0 * Math.PI * j / slices;
                double th1 = 2.0 * Math.PI * (j + 1) / slices;
                float c0 = (float) Math.cos(th0), s0 = (float) Math.sin(th0);
                float c1 = (float) Math.cos(th1), s1 = (float) Math.sin(th1);

                // v00, v10, v11, v01 (counter-clockwise outward quad)
                data[idx++] = r0 * c0; data[idx++] = y0; data[idx++] = r0 * s0;
                data[idx++] = r0 * c1; data[idx++] = y0; data[idx++] = r0 * s1;
                data[idx++] = r1 * c1; data[idx++] = y1; data[idx++] = r1 * s1;
                data[idx++] = r1 * c0; data[idx++] = y1; data[idx++] = r1 * s0;
            }
        }
        return data;
    }

    public static float[] buildRingQuads(int segments, float innerRadius, float outerRadius) {
        float[] data = new float[segments * 12];
        int idx = 0;
        for (int i = 0; i < segments; i++) {
            double a0 = 2.0 * Math.PI * i / segments;
            double a1 = 2.0 * Math.PI * (i + 1) / segments;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            data[idx++] = innerRadius * c0; data[idx++] = 0.0f; data[idx++] = innerRadius * s0;
            data[idx++] = outerRadius * c0; data[idx++] = 0.0f; data[idx++] = outerRadius * s0;
            data[idx++] = outerRadius * c1; data[idx++] = 0.0f; data[idx++] = outerRadius * s1;
            data[idx++] = innerRadius * c1; data[idx++] = 0.0f; data[idx++] = innerRadius * s1;
        }
        return data;
    }
}
