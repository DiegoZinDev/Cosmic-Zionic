package com.zionic.core.model;

import java.io.IOException;
import java.io.StringReader;

public final class ObjMeshRegression {
    public static void main(String[] args) throws IOException {
        var meshes = ObjMeshParser.parse(new StringReader("""
            # triangle with uv + normal, then a second group using negative indices and no vt/vn
            o blade_core
            v 1 0 0
            v 2 0 0
            v 1 1 0
            vt 0.25 0.25
            vn 1 0 0
            f 1/1/1 2/1/1 3/1/1
            o guard_gem
            v 0 0 0
            v 1 0 0
            v 0 1 0
            f -3 -2 -1
            """));
        check(meshes.size() == 2, "two groups");
        ObjSubMesh blade = meshes.get("blade_core");
        check(blade.vertexCount() == 4, "triangle padded to quad");
        float[] d = blade.data();
        // X mirrored, winding reversed: first emitted vertex is the last OBJ corner
        check(d[0] == -1f && d[1] == 1f && d[2] == 0f, "mirrored reversed position");
        check(d[3] == 0.25f && d[4] == 0.75f, "v flipped");
        check(d[5] == -1f && d[6] == 0f && d[7] == 0f, "normal mirrored");
        int last = 3 * ObjSubMesh.STRIDE;
        check(d[last] == d[last - ObjSubMesh.STRIDE] && d[last + 1] == d[last - ObjSubMesh.STRIDE + 1], "repeated vertex");
        float[] g = meshes.get("guard_gem").data();
        check(Math.abs(g[7] - 1f) < 1e-6, "computed face normal stays +Z after mirror");
        check(g[3] == 0f && g[4] == 0f, "missing uv");
        rejects("o a\nv 0 0 0\nf 1 2 3\n", "line 3");
        rejects("o a\nv 0 NaN 0\n", "line 2");
        System.out.println("ObjMeshRegression OK");
    }

    private static void rejects(String obj, String where) throws IOException {
        try {
            ObjMeshParser.parse(new StringReader(obj));
        } catch (IllegalArgumentException e) {
            check(e.getMessage().contains(where), e.getMessage());
            return;
        }
        throw new AssertionError("accepted: " + obj);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
