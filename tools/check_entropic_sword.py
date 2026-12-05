"""Validate the Entropic Sword hybrid assets (OBJ mesh, 512x512 textures, skeleton and idle animation).

Usage (system Python, needs Pillow):  python tools/check_entropic_sword.py
Same mesh/texture checks as tools/check_proto_zio_sword.py, with the 18 000 triangle budget of
docs/prompts/entropic_sword_blender.md and boxes read from the template cubes of the .geo.json. Also checks that
the animation loops without a jump and only moves eye and shard bones, that the spine is a small pointed blade
ending below shard_tip, that every piece (shard, plate, chip) has its own rune island with a glowing official
Entropic rune of at least RUNE_MIN_HALF, that no two pieces nor a piece and the spine overlap in any pose of the
idle cycle, and that the .geo.json bones and the OBJ objects are the same set (ajuste 05).
Exits 1 with one line per problem.
"""
import json
import os
import sys

import check_proto_zio_sword as base
import entropic_sword_layout as L
from PIL import Image

NAME = "entropic_sword"
T = (0.1,) * 3
GEO = os.path.join(base.ASSETS, "geckolib", "models", "item", NAME + ".geo.json")
ANIM = os.path.join(base.ASSETS, "geckolib", "animations", "item", NAME + ".animation.json")
MESH_BONES = ("hilt_group", "pommel_plasma", "eye_iris", "eye_lid_top", "eye_lid_bottom", "blade_core") + L.PIECE_ORDER
RUNE_MIN_HALF = 0.30         # ajuste 05 (was 0.20): minimum free half width of rune_frame(), clear in first person
STATIC = ("hilt_group", "pommel_plasma", "blade_core")   # guard, grip, pommel and spine never move
LENGTH = 4.4


def geo_bones():
    with open(GEO, encoding="utf-8") as f:
        return {b["name"]: b for b in json.load(f)["minecraft:geometry"][0]["bones"]}


def boxes(bones):
    out = {}
    for name in MESH_BONES:
        cubes = bones.get(name, {}).get("cubes", [])
        if cubes:
            lo = tuple(min(c["origin"][a] for c in cubes) for a in range(3))
            hi = tuple(max(c["origin"][a] + c["size"][a] for c in cubes) for a in range(3))
            out[name] = (lo, hi, T, T)
    return out


def vec(v):
    return v["vector"] if isinstance(v, dict) else v


def check_skeleton(errors, bones):
    for name in MESH_BONES:
        if name not in bones:
            errors.append(f"{os.path.basename(GEO)}: bone '{name}' missing")
        elif not bones[name].get("cubes"):
            errors.append(f"{os.path.basename(GEO)}: bone '{name}' has no template cube")
    tip = bones.get("tip_vfx")
    if not tip or tip.get("cubes") or tip.get("parent") != "blade_core" or tip.get("pivot") != [0, 26.0, 0]:
        errors.append("tip_vfx must be an empty bone under blade_core at pivot [0, 26, 0]")


def check_animation(errors, bones):
    if not os.path.isfile(ANIM):
        errors.append(f"missing animation: {ANIM}")
        return
    with open(ANIM, encoding="utf-8") as f:
        anim = json.load(f)["animations"].get(f"animation.{NAME}.idle")
    if anim is None:
        errors.append(f"animation.{NAME}.idle missing")
        return
    if not anim.get("loop") or abs(anim.get("animation_length", 0) - LENGTH) > 1e-6:
        errors.append(f"idle must loop with animation_length {LENGTH}")
    for bone, tracks in anim["bones"].items():
        if bone not in bones:
            errors.append(f"animated bone '{bone}' is not in the skeleton")
        if bone in STATIC:
            errors.append(f"'{bone}' must not move")
        for ch, keys in tracks.items():
            times = sorted(keys, key=float)
            if float(times[0]) != 0.0 or abs(float(times[-1]) - LENGTH) > 1e-6:
                errors.append(f"{bone}.{ch}: keys must span 0..{LENGTH}")
            elif any(abs(a - b) > 1e-4 for a, b in zip(vec(keys[times[0]]), vec(keys[times[-1]]))):
                errors.append(f"{bone}.{ch}: first and last keys differ (loop would jump)")
    for name in MESH_BONES:
        if name in L.PIECE_ORDER and name not in anim["bones"]:
            errors.append(f"{name} is not animated")


def check_spine(errors, bones):
    cubes = bones.get("blade_core", {}).get("cubes", [])
    if not cubes:
        return
    c = cubes[0]
    half, top = c["size"][0] / 2, c["origin"][1] + c["size"][1]
    tip_lo = min(y for _, y in L.SHARDS["shard_tip"])
    if not 0.5 <= half <= 0.56:
        errors.append(f"blade_core half width {half:.3f} must be ~0.55")
    if not tip_lo - 0.4 <= top <= tip_lo:
        errors.append(f"blade_core point ends at y {top:.2f}; must end just below shard_tip (y {tip_lo})")
    if L.spine_half(L.SPINE_Y1 - 3.5) < 0.3 or L.spine_half(L.SPINE_Y1 - 0.5) > 0.1:
        errors.append("spine must end in a long sharp point over its last ~3.5 u")
    x0, y0, x1, y1 = L.SPINE_RECT
    if L.SPINE_UV_HALF < L.SPINE_HALF or L.SPINE_UV_Y != (L.SPINE_Y0, L.SPINE_Y1):
        errors.append("SPINE_RECT does not cover the spine outline")
    if abs((x1 - x0) / (2 * L.SPINE_UV_HALF) - (y1 - y0) / (L.SPINE_UV_Y[1] - L.SPINE_UV_Y[0])) > 1e-6:
        errors.append("SPINE_RECT texels are not square")


RUNE_MIN_PX = 24             # minimum rune width on the atlas (decal island)


def check_runes(errors):
    islands = []                 # (label, rect, allowed rectangles)
    for rects, allowed, kind in ((L.SHARD_UV_RECTS, L.SHARD_RECTS, "piece"), (L.RUNE_UV_RECTS, L.RUNE_RECTS, "rune")):
        if set(rects) != set(L.PIECE_ORDER):
            errors.append(f"every piece needs one {kind} UV island")
            return
        # the plates share one plain black face island on purpose (no neon, nothing painted per plate)
        own = [n for n in L.PIECE_ORDER if not (kind == "piece" and n in L.PLATES)]
        islands += [(f"{n} ({kind})", rects[n], allowed) for n in own]
    for i, (a, (ax0, ay0, ax1, ay1), allowed) in enumerate(islands):
        if not any(ax0 >= x0 and ay0 >= y0 and ax1 <= x1 and ay1 <= y1 for x0, y0, x1, y1 in allowed):
            errors.append(f"{a}: UV island outside its rectangles")
        for b, (bx0, by0, bx1, by1), _ in islands[i + 1:]:
            if ax0 < bx1 and bx0 < ax1 and ay0 < by1 and by0 < ay1:
                errors.append(f"UV islands of {a} and {b} overlap")
    for n in L.PIECE_ORDER:
        width = 2 * L.rune_frame(n)[2] * L.RUNE_UV_K
        if width < RUNE_MIN_PX:
            errors.append(f"{n}: rune only {width:.0f} px wide on the atlas (< {RUNE_MIN_PX})")
    glow = Image.open(os.path.join(base.ASSETS, "textures", "item", NAME + "_glowmask.png")).convert("RGBA")
    for n in L.PIECE_ORDER:
        cx, cy, ex, ey = L.rune_frame(n)
        if ex < RUNE_MIN_HALF:
            errors.append(f"{n}: rune too small to read (half width {ex})")
        lit = 0
        for i in range(-12, 13):
            for j in range(-12, 13):
                x, y = cx + ex * i / 12, cy + ey * j / 12
                if (i * i + j * j) > 144:
                    continue
                px, py = L.rune_uv_px(n, x, y)
                r, g, b, a = glow.getpixel((int(px), int(py)))
                lit += a > 128 and b > g and r > g
        if lit < 100:
            errors.append(f"{n}: no glowing violet rune found in the glowmask ({lit} samples)")


def _seg_dist(p, a, b):
    vx, vy = b[0] - a[0], b[1] - a[1]
    t = max(0.0, min(1.0, ((p[0] - a[0]) * vx + (p[1] - a[1]) * vy) / max(vx * vx + vy * vy, 1e-12)))
    return ((p[0] - a[0] - t * vx) ** 2 + (p[1] - a[1] - t * vy) ** 2) ** 0.5


def _poly_gap(pa, pb):
    edges = lambda q: list(zip(q, q[1:] + q[:1]))  # noqa: E731
    return min(min(_seg_dist(p, a, b) for p in pa for a, b in edges(pb)),
               min(_seg_dist(p, a, b) for p in pb for a, b in edges(pa)))


# Rest-pose gaps below PIECE_GAP placed by hand by the user (manual edit 2026-12-04, artifacts/blender/entropic_sword.blend).
# The pieces are not moved; the idle cycle (check_cycle) must still keep them apart at every pose.
USER_REST_GAP = {("chip_l6", "shard_tip"): 0.16, ("chip_r5", "shard_r4"): 0.28}


def check_pieces(errors):
    """Ajuste 05: more and larger pieces, inner plates; PIECE_GAP between every two pieces and to the spine, guard
    wings and eye at rest; official rune chain from the guard to the tip."""
    if len(L.CHIP_ORDER) < 1 or any(not n.startswith("chip_") for n in L.CHIP_ORDER):
        errors.append("chips missing or not named chip_*")      # manual edit 2026-12-04: the user kept 4 chips
    if len(L.PLATE_ORDER) < 6 or any(not n.startswith("plate_") for n in L.PLATE_ORDER):
        errors.append("inner plates missing or not named plate_*")
    spine = list(L.SPINE_OUTLINE) + [(-x, y) for x, y in reversed(L.SPINE_OUTLINE)]
    wings = [list(L.WING), [(-x, y) for x, y in L.WING]]
    eye = [(x, y + L.EYE_C) for x, y in L.offset_out(L.EYE_HEX, L.RIM_D)]
    names = list(L.PIECE_ORDER)
    for i, a in enumerate(names):
        pa = list(L.SHARDS[a])
        for b in names[i + 1:]:
            gap = _poly_gap(pa, list(L.SHARDS[b]))
            need = USER_REST_GAP.get((a, b), USER_REST_GAP.get((b, a), L.PIECE_GAP))
            if gap < need - 1e-3 or L.inside(list(L.SHARDS[b]), *pa[0]) or L.inside(pa, *L.SHARDS[b][0]):
                errors.append(f"{a} and {b} are {gap:.3f} apart (< {need})")
        if a != "shard_tip" and _poly_gap(pa, spine) < 0.2:
            errors.append(f"{a} covers the spine")
        for other, label in ((wings[0], "guard wing"), (wings[1], "guard wing"), (eye, "eye")):
            if _poly_gap(pa, other) < 0.1 or L.inside(other, *pa[0]):
                errors.append(f"{a} covers the {label}")
    # manual edit 2026-12-04: each piece keeps the rune it had (L.RUNE_OF); only the Entropic chain is allowed
    chain = ("VEX-MOR", "KAOS-RYN", "NUL-VRAK", "ERO-SYK")
    if set(L.RUNE_OF) != set(names):
        errors.append(f"RUNE_OF does not match the pieces: {sorted(set(L.RUNE_OF) ^ set(names))}")
    for n in names:
        if L.rune_name(n) not in chain:
            errors.append(f"{n}: rune {L.rune_name(n)} is not an official Entropic rune")


def check_bones_mesh(errors, bones):
    """The .geo.json bones with a mesh and the OBJ objects are the same set (every piece is drawn in game)."""
    with open(os.path.join(base.ASSETS, "zionic_mesh", "item", NAME + ".obj"), encoding="utf-8") as f:
        objects = {line.split()[1] for line in f if line.startswith(("o ", "g "))}
    meshed = {n for n, b in bones.items() if b.get("cubes")}
    if objects != meshed:
        errors.append(f"bones/mesh mismatch: only in OBJ {sorted(objects - meshed)}, "
                      f"only in .geo.json {sorted(meshed - objects)}")
    if objects != set(MESH_BONES):
        errors.append(f"OBJ objects differ from MESH_BONES: {sorted(objects ^ set(MESH_BONES))}")
    for n in L.PIECE_ORDER:
        if bones.get(n, {}).get("parent") != "blade_core":
            errors.append(f"{n} must be a child of blade_core")


def _track(channel, t):
    """Linear sample of a GeckoLib channel {time: {"vector": [...]}} at t (catmull-rom overshoot is tiny)."""
    keys = sorted((float(k), v["vector"] if isinstance(v, dict) else v) for k, v in channel.items())
    for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
        if t0 <= t <= t1:
            f = (t - t0) / (t1 - t0) if t1 > t0 else 0.0
            return [a + (b - a) * f for a, b in zip(v0, v1)]
    return keys[-1][1]


def check_cycle(errors):
    """No two pieces (and no piece and the spine) overlap at any pose of the idle cycle (sampled every 0.02 s)."""
    with open(ANIM, encoding="utf-8") as f:
        bones = json.load(f)["animations"][f"animation.{NAME}.idle"]["bones"]
    spine = list(L.SPINE_OUTLINE) + [(-x, y) for x, y in reversed(L.SPINE_OUTLINE)]
    worst = (9.0, "", "", 0.0)
    steps = int(LENGTH / 0.02)
    for i in range(steps + 1):
        t = LENGTH * i / steps
        polys = {}
        for n in L.PIECE_ORDER:
            dx, dy, _ = _track(bones[n]["position"], t)
            if "scale" in bones[n]:
                errors.append(f"{n}: shards must not scale (suction removed by the user on 2026-12-04)")
                return worst
            polys[n] = [(x + dx, y + dy) for x, y in L.SHARDS[n]]
        names = list(polys)
        for a_i, a in enumerate(names):
            for b in names[a_i + 1:] + ["spine"]:
                pb = spine if b == "spine" else polys[b]
                gap = _poly_gap(polys[a], pb)
                inside = L.inside(pb, *polys[a][0]) or L.inside(polys[a], *pb[0])
                if inside:
                    gap = -1.0
                if gap < worst[0]:
                    worst = (gap, a, b, t)
    if worst[0] <= 0.0:
        errors.append(f"{worst[1]} and {worst[2]} overlap at t = {worst[3]:.2f} s")
    return worst


def main():
    base.TRI_BUDGET = 18000
    errors = []
    bones = geo_bones() if os.path.isfile(GEO) else {}
    if not bones:
        errors.append(f"missing skeleton: {GEO}")
    check_skeleton(errors, bones)
    check_animation(errors, bones)
    check_spine(errors, bones)
    check_runes(errors)
    check_pieces(errors)
    check_bones_mesh(errors, bones)
    worst = check_cycle(errors)
    print(f"cycle: smallest gap {worst[0]:.3f} u ({worst[1]} / {worst[2]} at t = {worst[3]:.2f} s)")
    if errors:
        for e in errors:
            print("FAIL", e)
    code = base.main(NAME, boxes(bones))
    return 1 if errors else code


if __name__ == "__main__":
    sys.exit(main())
