package com.zionic.core.model;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Wavefront OBJ reader for hybrid models. Splits geometry by {@code o}/{@code g} group, mirrors X the way
 * GeckoLib does when baking {@code .geo.json}, flips V and pads triangles to quads.
 */
public final class ObjMeshParser {
    private ObjMeshParser() {}

    public static Map<String, ObjSubMesh> parse(Reader source) throws IOException {
        List<float[]> positions = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        List<float[]> normals = new ArrayList<>();
        Map<String, List<float[]>> groups = new LinkedHashMap<>();
        String group = "default";
        BufferedReader reader = new BufferedReader(source);
        String line;
        int number = 0;
        while ((line = reader.readLine()) != null) {
            number++;
            String[] t = line.trim().split("\\s+");
            try {
                switch (t[0]) {
                    case "v" -> positions.add(floats(t, 3));
                    case "vt" -> uvs.add(floats(t, 2));
                    case "vn" -> normals.add(floats(t, 3));
                    case "o", "g" -> group = t.length > 1 ? t[1] : "default";
                    case "f" -> face(t, positions, uvs, normals, groups.computeIfAbsent(group, k -> new ArrayList<>()));
                    default -> { }
                }
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Invalid OBJ at line " + number + ": " + e.getMessage(), e);
            }
        }
        Map<String, ObjSubMesh> meshes = new LinkedHashMap<>();
        groups.forEach((name, vertices) -> {
            float[] data = new float[vertices.size() * ObjSubMesh.STRIDE];
            for (int i = 0; i < vertices.size(); i++) {
                System.arraycopy(vertices.get(i), 0, data, i * ObjSubMesh.STRIDE, ObjSubMesh.STRIDE);
            }
            meshes.put(name, new ObjSubMesh(name, data));
        });
        return Collections.unmodifiableMap(meshes);
    }

    private static float[] floats(String[] t, int count) {
        float[] out = new float[count];
        for (int i = 0; i < count; i++) {
            out[i] = Float.parseFloat(t[i + 1]);
            if (!Float.isFinite(out[i])) throw new IllegalArgumentException("non-finite number");
        }
        return out;
    }

    private static void face(String[] t, List<float[]> positions, List<float[]> uvs, List<float[]> normals,
                             List<float[]> out) {
        int corners = t.length - 1;
        if (corners < 3) throw new IllegalArgumentException("face with fewer than 3 corners");
        float[][] vertices = new float[corners][];
        boolean needsNormal = false;
        for (int i = 0; i < corners; i++) {
            // Reversed order: mirroring X flips the winding.
            String[] ref = t[corners - i].split("/", -1);
            float[] p = lookup(positions, ref[0]);
            float[] uv = ref.length > 1 && !ref[1].isEmpty() ? lookup(uvs, ref[1]) : null;
            float[] n = ref.length > 2 && !ref[2].isEmpty() ? lookup(normals, ref[2]) : null;
            needsNormal |= n == null;
            vertices[i] = new float[] {
                -p[0], p[1], p[2],
                uv == null ? 0f : uv[0], uv == null ? 0f : 1f - uv[1],
                n == null ? 0f : -n[0], n == null ? 0f : n[1], n == null ? 0f : n[2]
            };
        }
        if (needsNormal) applyFaceNormal(vertices);
        if (corners == 4) {
            Collections.addAll(out, vertices);
            return;
        }
        for (int i = 1; i < corners - 1; i++) {
            Collections.addAll(out, vertices[0], vertices[i], vertices[i + 1], vertices[i + 1]);
        }
    }

    private static float[] lookup(List<float[]> values, String token) {
        int index = Integer.parseInt(token);
        return values.get(index < 0 ? values.size() + index : index - 1);
    }

    private static void applyFaceNormal(float[][] v) {
        float ax = v[1][0] - v[0][0], ay = v[1][1] - v[0][1], az = v[1][2] - v[0][2];
        float bx = v[2][0] - v[0][0], by = v[2][1] - v[0][1], bz = v[2][2] - v[0][2];
        float x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx;
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        if (length == 0f) {
            y = length = 1f;
        }
        for (float[] vertex : v) {
            vertex[5] = x / length;
            vertex[6] = y / length;
            vertex[7] = z / length;
        }
    }
}
