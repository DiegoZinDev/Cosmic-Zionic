"""Export Entropic VFX geometry and UVs from the authored sword layout."""
from math import atan2, hypot
from pathlib import Path

import entropic_sword_layout as layout
import make_entropic_vortex as atlas

OUT = Path(__file__).resolve().parents[1] / "zionic-fx/src/main/java/com/zionic/fx/client/render/EntropicGeometryData.java"
NAMES = layout.PIECE_ORDER


def floats(values):
    return ", ".join(f"{v:.7g}f" for v in values)


def coords(points):
    # Match the X reflection of GeckoLib and ObjMeshParser.
    return floats(v for x, y in points for v in (-x, y))


def nearest_pair(first, second):
    return min(((a, b) for a in first for b in second), key=lambda p: hypot(p[0][0] - p[1][0], p[0][1] - p[1][1]))


def arcs(name):
    if name in layout.PLATES:
        return []
    poly = layout.SHARDS[name]
    if name in layout.CHIPS:
        target = min(layout.SHARD_ORDER, key=lambda shard: hypot(*(a - b for a, b in zip(layout.centroid(poly), layout.centroid(layout.SHARDS[shard])))))
        start, end = nearest_pair(poly, layout.SHARDS[target])
        return [(NAMES.index(target), start, end)]
    if name == "shard_tip":
        near = [(poly[3], (0, layout.SPINE_Y1)), (poly[4], (0, layout.SPINE_Y1))]
        return [(-1, start, end) for start, end in near] + [(-2, poly[0], (.54, layout.TIP_Y + .62))]
    left, rank = name[6] == "l", int(name[7])
    side = -1 if left else 1
    # Link by height, not by name: after the manual edit plate_l3 / plate_l4 traded heights. Fio shard of rank k goes
    # to the k-th plate of its side counted from the guard (one arc per plate, as before).
    plates = sorted((p for p in layout.PLATE_ORDER if p[6] == name[6]), key=lambda p: layout.centroid(layout.PLATES[p])[1])
    plate_name = plates[rank - 1]
    start, end = nearest_pair(poly, layout.PLATES[plate_name])
    result = [(NAMES.index(plate_name), start, end)]
    other = f"shard_{name[6]}{rank + 1}" if rank < 4 else "shard_tip"
    start, end = nearest_pair(poly, layout.SHARDS[other])
    result.append((NAMES.index(other), start, end))
    outer = max(poly, key=lambda p: abs(p[0]))
    result.append((-2, outer, (outer[0] + side * .72, outer[1] + .40)))
    return result


def spine_data():
    outline = layout.SPINE_OUTLINE
    return outline + tuple((-x, y) for x, y in reversed(outline[:-1]))


def vortex_data():
    for half, y in layout.SPINE_OUTLINE:
        # Leave a small tolerance inside the bevel's tessellated profile.
        x = max(0, min(half, layout.spine_half(y)) - .008)
        u = .5 - .5 * x / layout.SPINE_UV_HALF
        v = (layout.SPINE_Y1 - y) / (layout.SPINE_Y1 - layout.SPINE_Y0)
        assert 0 <= x <= half and 0 <= u <= .5 and 0 <= v <= 1
        yield x, y, u, v


# ------------------------------------------------------------------ wing vortex
# The black flat face of each guard wing shows the spine vortex atlas, flowing from the wing tips into the eye.
# Region = wing face (outline inset by WING_INSET, inside the knife edge) minus the eye hexagon grown by the orbit rim
# and EYE_MARGIN. UV is polar around the eye: angle -> u, distance -> v, with the eye at WING_V_EYE (the atlas
# spiral converges on the middle of the strip, so its bands and stars run toward the eye).
EYE_MARGIN = .08
WING_V_EYE = .5
WING_EDGE = .45            # fade-in length from the eye boundary (absorption)
WING_MAX_EDGE = .35        # subdivision: longest triangle edge (u)


def _clip(poly, a, b, keep_left):
    """Sutherland-Hodgman clip of a convex polygon against the line a->b (left side or right side)."""
    def side(p):
        return (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0])
    out = []
    for i, p in enumerate(poly):
        q = poly[(i + 1) % len(poly)]
        sp, sq = side(p), side(q)
        inp, inq = (sp >= 0) == keep_left, (sq >= 0) == keep_left
        if inp:
            out.append(p)
        if inp != inq:
            t = sp / (sp - sq)
            out.append((p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t))
    return out


def _area(poly):
    return sum(x0 * y1 - x1 * y0 for (x0, y0), (x1, y1) in zip(poly, poly[1:] + poly[:1])) / 2


def _ear_clip(poly):
    pts = layout.ccw(poly)
    idx, tris = list(range(len(pts))), []
    while len(idx) > 3:
        for k in range(len(idx)):
            a, b, c = pts[idx[k - 1]], pts[idx[k]], pts[idx[(k + 1) % len(idx)]]
            if _area([a, b, c]) <= 1e-9:
                continue
            if any(layout.inside([a, b, c], *pts[j]) for j in idx if pts[j] not in (a, b, c)):
                continue
            tris.append((a, b, c))
            del idx[k]
            break
        else:
            raise ValueError("ear clipping failed")
    tris.append(tuple(pts[j] for j in idx))
    return tris


def _split(tri):
    a, b, c = tri
    edges = sorted(((a, b, c), (b, c, a), (c, a, b)), key=lambda e: -((e[0][0] - e[1][0]) ** 2 + (e[0][1] - e[1][1]) ** 2))
    p, q, r = edges[0]
    if ((p[0] - q[0]) ** 2 + (p[1] - q[1]) ** 2) ** .5 <= WING_MAX_EDGE:
        return [tri]
    m = ((p[0] + q[0]) / 2, (p[1] + q[1]) / 2)
    return _split((p, m, r)) + _split((m, q, r))


def eye_guard():
    """Eye hexagon grown by the orbit rim and EYE_MARGIN (CCW, layout coordinates)."""
    hexagon = [(x, y + layout.EYE_C) for x, y in layout.EYE_HEX]
    return layout.offset_out(layout.ccw(hexagon), layout.RIM_D + EYE_MARGIN)


def wing_vortex_data():
    """Triangles (x, y, u, v, fade) per vertex, layout coordinates of the right wing (x > 0)."""
    face = layout.inset(layout.ccw(layout.WING), layout.WING_INSET)
    guard = eye_guard()
    pieces = []
    for tri in _ear_clip(face):
        inside = list(tri)
        for i, a in enumerate(guard):     # tri minus the convex guard = disjoint convex pieces
            b = guard[(i + 1) % len(guard)]
            piece = _clip(inside, a, b, keep_left=False)
            if len(piece) >= 3 and _area(piece) > 1e-6:
                pieces.append(piece)
            inside = _clip(inside, a, b, keep_left=True)
            if len(inside) < 3:
                break
    tris = []
    for piece in pieces:
        for k in range(1, len(piece) - 1):
            tri = (piece[0], piece[k], piece[k + 1])
            if _area(tri) > 1e-6:
                tris += _split(tri)

    def polar(p):
        return hypot(p[0], p[1] - layout.EYE_C), atan2(p[1] - layout.EYE_C, p[0])
    pts = [p for t in tris for p in t]
    r0 = min(polar(p)[0] for p in pts)
    r1 = max(polar(p)[0] for p in pts)
    a0 = min(polar(p)[1] for p in pts)
    a1 = max(polar(p)[1] for p in pts)

    def guard_distance(p):
        d = min(_seg_dist(p, guard[i], guard[(i + 1) % len(guard)]) for i in range(len(guard)))
        return d

    out = []
    for tri in tris:
        for p in tri:
            r, a = polar(p)
            u = (a - a0) / (a1 - a0)
            v = WING_V_EYE * (r1 - r) / (r1 - r0)
            fade = min(1.0, guard_distance(p) / WING_EDGE)
            out.append((p[0], p[1], u, v, fade))
    return out


def _seg_dist(p, a, b):
    vx, vy = b[0] - a[0], b[1] - a[1]
    t = max(0.0, min(1.0, ((p[0] - a[0]) * vx + (p[1] - a[1]) * vy) / (vx * vx + vy * vy)))
    return hypot(p[0] - a[0] - t * vx, p[1] - a[1] - t * vy)


def wing_floats():
    # Match the X reflection of GeckoLib and ObjMeshParser; reflection flips the winding, so swap two vertices.
    data = wing_vortex_data()
    out = []
    for k in range(0, len(data), 3):
        a, b, c = data[k], data[k + 1], data[k + 2]
        for x, y, u, v, f in (a, c, b):
            out += [-x, y, u, v, f]
    return floats(out)


def rune_face_z():
    mesh = Path(__file__).resolve().parents[1] / "cosmic-zionic/src/main/resources/assets/cosmiczionic/zionic_mesh/item/entropic_sword.obj"
    depths = {}
    name = None
    for line in mesh.read_text(encoding="utf-8").splitlines():
        fields = line.split()
        if not fields:
            continue
        if fields[0] == "o":
            name = fields[1]
        elif fields[0] == "v" and name in NAMES:
            depths[name] = max(depths.get(name, 0), abs(16 * float(fields[3]) - layout.piece_z(name)))
    assert depths.keys() == set(NAMES)
    return max(depths.values())


def main():
    def uv(rect):
        return floats(v / atlas.SIZE for v in rect)

    lines = [
        "package com.zionic.fx.client.render;", "",
        "/** Generated by tools/make_entropic_vfx_geometry.py from entropic_sword_layout.py. */",
        "final class EntropicGeometryData {", "    private EntropicGeometryData() {}",
        "    record Arc(int target, float x0, float y0, float x1, float y1) {}",
        "    static final int SPINE_TARGET = -1, FREE_TARGET = -2;",
        f"    static final int VORTEX_FRAMES = {atlas.FRAMES}, VORTEX_COLUMNS = {atlas.COLUMNS};",
        f"    static final float TILE_WIDTH = {atlas.TILE_W}f / {atlas.SIZE}, TILE_HEIGHT = {atlas.TILE_H}f / {atlas.SIZE};",
        f"    static final float VORTEX_WIDTH = {atlas.WIDTH}f / {atlas.SIZE}, VORTEX_HEIGHT = {atlas.HEIGHT}f / {atlas.SIZE};",
        f"    static final float GUTTER = 1f / {atlas.SIZE};",
        f"    static final float[] PLASMA_UV = {{{uv(atlas.PLASMA)}}};",
        f"    static final float[] GRADIENT_UV = {{{uv((atlas.GRADIENT[0] + .5, atlas.GRADIENT[2] - .5, atlas.GRADIENT[1] + .5))}}};",
        f"    static final float[] SPINE = {{{coords(spine_data())}}};",
        f"    static final float[] WING = {{{coords(layout.WING)}}};",
        f"    static final float[] WING_FACE = {{{coords(layout.inset(layout.ccw(layout.WING), layout.WING_INSET))}}};",
        f"    static final float[] EYE_GUARD = {{{coords(eye_guard())}}};",
        f"    static final float RUNE_FACE_Z = {rune_face_z():.7g}f;",
        "    static final String[] PIECES = {" + ", ".join(f'"{name}"' for name in NAMES) + "};",
        f"    static final float WING_FACE_Z = {layout.WING_FACE_Z}f, WING_V_EYE = {WING_V_EYE}f;",
        "    // Wing vortex triangles (right wing, reflected X like WING): x, y, slice-local u, v, fade per vertex.",
        f"    static final float[] WING_VORTEX = {{{wing_floats()}}};",
        "    // Rows: model half-width and height, slice-local U from the left edge, V from the top.",
        "    static final float[][] VORTEX = {",
        *[f"        {{{floats(row)}}}," for row in vortex_data()], "    };",
        "    static final float[][] OUTLINES = {",
        *[f"        {{{coords(layout.SHARDS[name])}}}, // {name}" for name in NAMES], "    };",
        "    static final float[] PIECE_Z = {" + floats(layout.piece_z(name) for name in NAMES) + "};",
        "    // Reflected XY bounds and UV bounds of the generated rune texture.",
        "    static final float[][] RUNES = {",
        *[f"        {{{floats((-x1, y0, -x0, y1))}, {uv(rect)}}}, // {name}"
          for name in NAMES for (x0, y0, x1, y1), rect in [atlas.rune_bounds(name)]], "    };",
        "    static final Arc[][] ARCS = {",
        *["        {" + ", ".join(f"new Arc({target}, {coords((a, b))})" for target, a, b in arcs(name))
          + f"}}, // {name}" for name in NAMES], "    };", "}", ""
    ]
    OUT.write_text("\n".join(lines), encoding="utf-8")
    print(OUT)


if __name__ == "__main__":
    main()
