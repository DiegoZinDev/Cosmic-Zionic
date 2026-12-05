package com.zionic.core.model;

/**
 * Geometry of one OBJ group, ready for a QUADS vertex consumer.
 * Layout per vertex: x, y, z, u, v, nx, ny, nz. Positions are in blocks, GeckoLib model space.
 */
public record ObjSubMesh(String name, float[] data) {
    public static final int STRIDE = 8;

    public int vertexCount() {
        return data.length / STRIDE;
    }
}
