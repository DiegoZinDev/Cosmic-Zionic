"""Validate the Sgardian Sword hybrid assets (OBJ mesh, 512x512 textures, skeleton and idle animation).

Usage (system Python, needs Pillow):  python tools/check_sgardian_sword.py
Same mesh/texture checks as tools/check_proto_zio_sword.py, with the 20 000 triangle budget of
docs/prompts/sgardian_sword_blender.md and boxes read from the template cubes of the .geo.json. Also checks:
the .geo.json bones, parents and pivots against tools/sgardian_sword_layout.py; that the OBJ groups are exactly the
mesh bones; that the window is open (no blade_core geometry inside the window outline, blade_void at mid depth with
free depth to both faces); that the idle loops without a jump, has no scale channel and never moves the blade, the
grip or the black hole; that the 14 official Sgardios runes glow on the glowmask (7 per side); that no amber, rose
or other part comes too close to another one at any time of the cycle (ring orbits, drifting shards and claws).
Exits 1 with one line per problem.
"""
import json
import math
import os
import sys


import check_proto_zio_sword as base
import sgardian_sword_layout as L
import zionic_runes

NAME = L.NAME
T = (0.1,) * 3
GEO = os.path.join(base.ASSETS, "geckolib", "models", "item", NAME + ".geo.json")
ANIM = os.path.join(base.ASSETS, "geckolib", "animations", "item", NAME + ".animation.json")
OBJ = os.path.join(base.ASSETS, "zionic_mesh", "item", NAME + ".obj")
GLOW = os.path.join(base.ASSETS, "textures", "item", NAME + "_glowmask.png")
STATIC = ("hilt_group", "blade_core", "blade_void", "black_hole")
MIN_GAP = 0.12                # smallest gap (u) between moving parts and anything else over the cycle (no contact)


def geo_bones():
    with open(GEO, encoding="utf-8") as f:
        return {b["name"]: b for b in json.load(f)["minecraft:geometry"][0]["bones"]}


def boxes(bones):
    out = {}
    for name in L.MESH_BONES:
        cubes = bones.get(name, {}).get("cubes", [])
        if cubes:
            lo = tuple(min(c["origin"][a] for c in cubes) for a in range(3))
            hi = tuple(max(c["origin"][a] + c["size"][a] for c in cubes) for a in range(3))
            out[name] = (lo, hi, T, T)
    return out


def check_skeleton(errors, bones):
    for name in L.MESH_BONES + ("tip_vfx",):
        b = bones.get(name)
        if b is None:
            errors.append(f"bone '{name}' missing from the .geo.json")
            continue
        if b.get("parent") != L.PARENT.get(name, "hilt_group" if name != "hilt_group" else None):
            errors.append(f"bone '{name}' parent {b.get('parent')} != {L.PARENT.get(name, 'hilt_group')}")
        if any(abs(a - c) > 1e-3 for a, c in zip(b.get("pivot", []), L.pivot(name))):
            errors.append(f"bone '{name}' pivot {b.get('pivot')} != layout {L.pivot(name)}")
        if name != "tip_vfx" and not b.get("cubes"):
            errors.append(f"bone '{name}' has no template cube")
    tip = bones.get("tip_vfx", {})
    if tip.get("cubes"):
        errors.append("tip_vfx must be empty")
    extra = set(bones) - set(L.MESH_BONES) - {"tip_vfx"}
    if extra:
        errors.append(f"unexpected bones {sorted(extra)}")


def obj_groups():
    verts, _, _, groups, order, _ = base.read_obj(OBJ)
    return {g: [tuple(c * 16 for c in verts[i]) for i in groups[g]["verts"]] for g in order if groups[g]["tris"]}


def inside(poly, x, y):
    c = False
    for (x0, y0), (x1, y1) in zip(poly, poly[1:] + poly[:1]):
        if (y0 > y) != (y1 > y) and x < x0 + (y - y0) * (x1 - x0) / (y1 - y0):
            c = not c
    return c


def check_window(errors, g):
    window = L.full_loop(L.right_window())
    segs = list(zip(window, window[1:] + window[:1]))

    def edge_dist(x, y):
        best = 9e9
        for (ax, ay), (bx, by) in segs:
            dx, dy = bx - ax, by - ay
            t = max(0.0, min(1.0, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy or 1.0)))
            best = min(best, math.hypot(x - ax - t * dx, y - ay - t * dy))
        return best
    bad = sum(inside(window, x, y) and edge_dist(x, y) > 0.02 for x, y, _ in g.get("blade_core", []))
    if bad:
        errors.append(f"blade_core has {bad} vertices inside the window: the window must be open")
    void = g.get("blade_void", [])
    if void:
        zs = [abs(z) for _, _, z in void]
        if max(zs) > L.FREE_DEPTH[0] + 1e-3:
            errors.append(f"blade_void reaches |z| {max(zs):.3f}; must stay within {L.FREE_DEPTH[0]} of mid depth")
    face = min(z for f, z in L.FRAME_PROFILE[:1])
    if face < L.FREE_DEPTH[1]:
        errors.append(f"window lip at |z| {face} leaves less free depth than {L.FREE_DEPTH[1]}")


def check_animation(errors, bones):
    if not os.path.isfile(ANIM):
        errors.append(f"missing animation: {ANIM}")
        return None
    with open(ANIM, encoding="utf-8") as f:
        anim = json.load(f)["animations"].get(f"animation.{NAME}.idle")
    if anim is None:
        errors.append(f"animation.{NAME}.idle missing")
        return None
    if not anim.get("loop") or abs(anim.get("animation_length", 0) - L.LENGTH) > 1e-6:
        errors.append(f"idle must loop with animation_length {L.LENGTH}")
    for bone, tracks in anim["bones"].items():
        if bone not in bones:
            errors.append(f"animated bone '{bone}' is not in the skeleton")
        if bone in STATIC:
            errors.append(f"'{bone}' must not move")
        if "scale" in tracks:
            errors.append(f"'{bone}' has a scale channel (no piece may change size)")
        for ch, keys in tracks.items():
            times = sorted(keys, key=float)
            first, last = keys[times[0]]["vector"], keys[times[-1]]["vector"]
            if float(times[0]) != 0.0 or abs(float(times[-1]) - L.LENGTH) > 1e-6:
                errors.append(f"{bone}.{ch}: keys must span 0..{L.LENGTH}")
            elif ch == "rotation":
                if any(abs((a - b) % 360.0) > 1e-3 and abs((a - b) % 360.0 - 360.0) > 1e-3 for a, b in zip(first, last)):
                    errors.append(f"{bone}.rotation: first and last keys differ (loop would jump)")
            elif any(abs(a - b) > 1e-4 for a, b in zip(first, last)):
                errors.append(f"{bone}.{ch}: first and last keys differ (loop would jump)")
    for name in tuple(L.RINGS) + tuple(L.SHARDS) + tuple(L.HELIX) + tuple(L.CLAWS):
        if name not in anim["bones"]:
            errors.append(f"{name} is not animated")
    return anim["bones"]


# ------------------------------------------------------------------ cycle clearance (GeckoLib transform)
def _rot(rx, ry, rz):
    """Model-space matrix of a GeckoLib rotation keyframe (see tools/animate_sgardian_sword.py)."""
    a, b, c = -math.radians(rz), math.radians(ry), -math.radians(rx)
    ca, sa, cb, sb, cc, sc = math.cos(a), math.sin(a), math.cos(b), math.sin(b), math.cos(c), math.sin(c)
    rz_ = [[ca, -sa, 0], [sa, ca, 0], [0, 0, 1]]
    ry_ = [[cb, 0, sb], [0, 1, 0], [-sb, 0, cb]]
    rx_ = [[1, 0, 0], [0, cc, -sc], [0, sc, cc]]
    mm = lambda p, q: [[sum(p[i][k] * q[k][j] for k in range(3)) for j in range(3)] for i in range(3)]  # noqa: E731
    return mm(mm(rz_, ry_), rx_)


def _sample(keys, t):
    times = sorted(keys, key=float)
    ts = [float(x) for x in times]
    vs = [keys[x]["vector"] for x in times]
    for i in range(len(ts) - 1):
        if ts[i] <= t <= ts[i + 1]:
            f = (t - ts[i]) / (ts[i + 1] - ts[i])
            return [a + (b - a) * f for a, b in zip(vs[i], vs[i + 1])]
    return vs[-1]


def posed(points, bone, tracks, t):
    piv = L.pivot(bone)
    tr = tracks.get(bone, {})
    rot = _rot(*_sample(tr["rotation"], t)) if "rotation" in tr else None
    off = _sample(tr["position"], t) if "position" in tr else [0, 0, 0]
    out = []
    for p in points:
        q = [p[i] - piv[i] for i in range(3)]
        if rot:
            q = [sum(rot[i][k] * q[k] for k in range(3)) for i in range(3)]
        out.append(tuple(q[i] + piv[i] + off[i] for i in range(3)))
    return out


def _thin(points, n):
    step = max(1, len(points) // n)
    return points[::step]


def check_cycle(errors, g, tracks):
    moving = [b for b in (tuple(L.RINGS) + tuple(L.SHARDS) + tuple(L.CLAWS)) if b in g]
    others = {b: _thin(g[b], 900) for b in g if b not in L.HELIX}
    worst = (9e9, "", "", 0.0)
    for k in range(22):
        t = L.LENGTH * k / 22
        pose = {b: _thin(posed(g[b], b, tracks, t), 260) if b in moving else others[b] for b in others}
        for i, a in enumerate(moving):
            for b in pose:
                if b == a or (b in moving and moving.index(b) < i):
                    continue
                d = min(math.dist(p, q) for p in pose[a] for q in pose[b])
                if d < worst[0]:
                    worst = (d, a, b, t)
    if worst[0] < MIN_GAP:
        errors.append(f"{worst[1]} comes within {worst[0]:.3f} u of {worst[2]} at t = {worst[3]:.2f} s "
                      f"(min {MIN_GAP})")
    return worst


def check_plates(errors, g):
    """Ajuste 06/07: plates and seams (rivets removed in 07) without touching the window or the outline."""
    core = g.get("blade_core", [])
    if not core:
        return
    grid = {}
    for x, y, z in core:
        grid.setdefault((round(x, 2), round(y, 2)), []).append(abs(z))

    def thick(x, y):
        out = []
        for dx in (-0.01, 0.0, 0.01):
            for dy in (-0.01, 0.0, 0.01):
                out += grid.get((round(x + dx, 2), round(y + dy, 2)), [])
        return out
    # outline and window: every contour point still carries the cutting edge / lip wall of FRAME_PROFILE
    for loop, z in ((L.full_loop(L.right_outer()), L.FRAME_PROFILE[-1][1]),
                    (L.full_loop(L.right_window()), L.FRAME_PROFILE[0][1])):
        for x, y in loop:
            if not any(abs(t - z) < 2e-3 for t in thick(x, y)):
                errors.append(f"contour point ({x:.2f}, {y:.2f}) lost its |z| {z} (outline or window changed)")
                break
    # mirror symmetry in x (seams on both sides) and in z (both faces)
    keys = {(round(x, 3), round(y, 3), round(z, 3)) for x, y, z in core}
    for x, y, z in core:
        for m in ((-x, y, z), (x, y, -z)):
            if not any((round(m[0] + a, 3), round(m[1], 3), round(m[2] + c, 3)) in keys
                       for a in (-0.001, 0.0, 0.001) for c in (-0.001, 0.0, 0.001)):
                errors.append(f"blade_core not symmetric at ({x:.3f}, {y:.3f}, {z:.3f})")
                return
    # seams cross the band from the outer contour to the lip (or a third of it for notches), mirrored by construction
    if len(L.seams()) != len(L.SEAM_FULL) + len(L.SEAM_NOTCH_Y):
        errors.append("seam list does not match SEAM_FULL + SEAM_NOTCH_Y")
    # ajuste 07: no rivets (no dome above the profile) and the thicker profile really reached the mesh
    top = max(abs(z) for _, _, z in core)
    ceiling = max(L.TIP_CREST + L.PLATE_STEP, max(z for _, z in L.FRAME_PROFILE) + L.PLATE_STEP) + 1e-3
    if top > ceiling:
        errors.append(f"blade_core reaches |z| {top:.3f} > {ceiling:.3f}: something stands above the facets (rivets?)")
    crest = max(z for _, z in L.FRAME_PROFILE)
    if crest < 0.8:
        errors.append(f"FRAME_PROFILE crest {crest} under 0.8: the blade reads flat again (ajuste 07)")
    # body only (the tip cap above the cap seam is thin on purpose since ajuste 08): the thickest vertex of every
    # 0.5 u band of the blade, from the window bottom to the cap seam, still reaches the thick profile
    body = [(y, abs(z)) for x, y, z in core
            if L.WIN_BOTTOM[1] <= y and L.seam_side(L.seams()[0], abs(x), y) < -0.3]
    y = L.WIN_BOTTOM[1]
    while y < L.SEAM_FULL[0][1] - 0.5:
        band_top = max((az for yy, az in body if y <= yy < y + 0.5), default=0.0)
        if band_top < 0.45:
            errors.append(f"blade_core thinner than 0.45 between y {y:.1f} and {y + 0.5:.1f} (ajuste 07 volume)")
            break
        y += 0.5
    # ajuste 08: the tip cap tapers. No cap vertex above its ridge (or the lip wall), and near the vertex the
    # thickness stays on the order of the cutting edge, well under the body crest.
    cap = L.seams()[0]
    lip = L.FRAME_PROFILE[0][1]
    for x, y, z in core:
        if L.seam_side(cap, abs(x), y) > 0.05:
            limit = max(lip, L.tip_crest(0.0, y, 1.0)) + 2e-3
            if abs(z) > limit:
                errors.append(f"tip cap |z| {abs(z):.3f} > {limit:.3f} at ({x:.2f}, {y:.2f}): the point is thick again")
                break
    near = [abs(z) for x, y, z in core if y > L.TIP_Y - 0.6]
    if not near or max(near) > 0.35 * crest:
        errors.append(f"tip |z| {max(near, default=0):.3f} within 0.6 u of the vertex > {0.35 * crest:.3f} (ajuste 08)")
    tris = base.read_obj(OBJ)[3]
    total = sum(gr["tris"] for gr in tris.values())
    if total > L.TRI_CEILING:
        errors.append(f"{total} triangles > TRI_CEILING {L.TRI_CEILING} (zionic-fx vertex budget)")


def check_runes(errors):
    frames = L.rune_frames()
    if len(frames) != 14 or sum(1 for _, f in frames if f[0] > 0) != 7:
        errors.append(f"expected 14 runes (7 per side), found {len(frames)}")
    names = [n for n, f in frames if f[0] > 0]
    if names != zionic_runes.chain("sgardian", 7):
        errors.append(f"rune order guard->tip {names} is not the official Sgardios chain")
    slots = tuple(f for _, f in frames)
    errors += zionic_runes.check()
    for side in (0, 1):                    # right side then left side (mirrored UV, checked separately)
        errors += zionic_runes.check_glowmask(GLOW, "sgardian", slots[side::2], lambda x, y: L.frame_uv_px(x, y))


def main():
    base.TRI_BUDGET = L.TRI_BUDGET
    errors = []
    bones = geo_bones() if os.path.isfile(GEO) else {}
    if not bones:
        errors.append(f"missing skeleton: {GEO}")
    check_skeleton(errors, bones)
    g = obj_groups() if os.path.isfile(OBJ) else {}
    if set(g) != set(L.MESH_BONES):
        errors.append(f"OBJ groups {sorted(g)} != mesh bones {sorted(L.MESH_BONES)}")
    check_window(errors, g)
    tracks = check_animation(errors, bones)
    check_runes(errors)
    check_plates(errors, g)
    if tracks and g:
        worst = check_cycle(errors, g, tracks)
        print(f"cycle: smallest gap {worst[0]:.3f} u ({worst[1]} / {worst[2]} at t = {worst[3]:.2f} s)")
    for e in errors:
        print("FAIL", e)
    code = base.main(NAME, boxes(bones))
    return 1 if errors else code


if __name__ == "__main__":
    sys.exit(main())
