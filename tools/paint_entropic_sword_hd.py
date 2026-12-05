"""Paint the Entropic Sword 512x512 base texture and glowmask from the Blender mesh.

Run inside Blender after tools/sculpt_entropic_sword.py (needs bpy + numpy). Reuses the UV-space
rasteriser of tools/paint_proto_zio_sword_hd.py: each texel gets its model-space position (.geo.json
units), normal, object and "zmat" tag, and is shaded procedurally. Palette and looks follow
docs/specs/entropic_sword_design.md: black-violet shards with an emissive crimson edge, neon violet
chains, a living eye and a white pommel core (spine glow and pommel plasma are VFX).
"""
import os
import sys

import numpy as np

_TOOLS = os.path.dirname(os.path.abspath(__file__)) if "__file__" in globals() else None
if _TOOLS and _TOOLS not in sys.path:
    sys.path.insert(0, _TOOLS)
import paint_proto_zio_sword_hd as pz  # noqa: E402
from paint_proto_zio_sword_hd import hexc, lit, smooth, ramp  # noqa: E402
import entropic_sword_layout as L  # noqa: E402
import zionic_runes  # noqa: E402
import sculpt_entropic_sword as S  # noqa: E402

ROOT = os.path.dirname(_TOOLS) if _TOOLS else None

# design palette
CRIMSON, VIOLET_DARK, VIOLET_NEON = hexc("#FF1744"), hexc("#240046"), hexc("#C83CFF")
PINK, WHITE = hexc("#FF8A9B"), hexc("#FFFFFF")
CRIMSON_DEEP, CRIMSON_HOT = hexc("#7A0020"), hexc("#FF5C7A")
BLACK_VIOLET = hexc("#0E0418")
SCLERA_C, SCLERA_EDGE = hexc("#FBE3EC"), hexc("#E7A9C4")


def seg_dist(px, py, segs):
    """Distance from points to the nearest of the 2D segments [(ax, ay, bx, by)]."""
    d = np.full(len(px), 9.0)
    for ax, ay, bx, by in segs:
        vx, vy = bx - ax, by - ay
        t = np.clip(((px - ax) * vx + (py - ay) * vy) / max(vx * vx + vy * vy, 1e-12), 0, 1)
        d = np.minimum(d, np.hypot(px - ax - t * vx, py - ay - t * vy))
    return d


def neon(d, half, soft):
    """Anti-aliased neon line profile: 1 inside half, fading to 0 at half + soft."""
    return 1.0 - smooth(half, half + soft, d)


# ------------------------------------------------------------------ shaders (p: (n,3) geo units, n: normals)
def shade_spine(p, n, t):
    """Dark violet base, almost not emissive: the glow and the vortex are VFX (Codex) on SPINE_RECT."""
    col = lit(n, VIOLET_DARK * 0.75, VIOLET_DARK * 1.35)
    return np.clip(col, 0, 1), np.full(len(p), 0.06)


# ------------------------------------------------------------------ runes
# Official Entropic chain (VEX-MOR, KAOS-RYN, NUL-VRAK, ERO-SYK; tools/zionic_runes.py), one rune per piece in the
# order 1 2 3 4 from the guard to the tip (entropic_sword_layout.rune_name). Same format as before for the Codex
# generators: name -> (polylines, dots (x, y, r)) in unit space, mapped onto rune_frame(name).
RUNES = {name: zionic_runes.GLYPHS[L.rune_name(name)] for name in L.PIECE_ORDER}
RUNE_HALF, RUNE_SOFT = 0.040, 0.030     # neon stroke half width and fade (geo units) of the largest runes
RUNE_HALF_REL, RUNE_HALF_MIN = 0.085, 0.020   # smaller runes: stroke scales with the frame (rx), >= 2 px on the decal


def rune_stroke(name):
    """(half width, fade) of the rune stroke: thinner on small pieces so the glyph stays readable."""
    rx = L.rune_frame(name)[2]
    half = min(RUNE_HALF, max(RUNE_HALF_MIN, RUNE_HALF_REL * rx))
    return half, RUNE_SOFT * half / RUNE_HALF


def rune_distance(name, px, py):
    """Distance (geo units) from points to the rune strokes of a shard."""
    cx, cy, rx, ry = L.rune_frame(name)
    lines, dots = RUNES[name]
    segs = []
    for line in lines:
        pts = [(cx + rx * x, cy + ry * y) for x, y in line]
        segs += [(a[0], a[1], b[0], b[1]) for a, b in zip(pts, pts[1:])]
    d = seg_dist(px, py, segs)
    for x, y, r in dots:
        d = np.minimum(d, np.maximum(np.hypot(px - cx - rx * x, py - cy - ry * y) - r * rx, 0.0))
    return d


PLATE_BLACK = hexc("#08020E")


def make_shard_shader(name):
    plate = name in L.PLATES       # ajuste 05: inner plates are plain black (no neon edge), rune only

    def shade(p, n, t):
        x, y, z = p[:, 0], p[:, 1], p[:, 2]
        col = np.zeros((len(p), 3))
        glow = np.zeros(len(p))
        m = (t == S.SHARD_FACE) | (t == S.SHARD_RUNE)   # dark glass
        col[m] = lit(n[m], BLACK_VIOLET, VIOLET_DARK * 1.6)
        m = t == S.SHARD_RUNE           # one neon violet rune, only on the high-density decal (no halo on the face)
        v = neon(rune_distance(name, x[m], y[m]), *rune_stroke(name))
        col[m] = col[m] * (1 - v[:, None]) + VIOLET_NEON * v[:, None]
        glow[m] = v
        if plate:                       # flat black face and chamfer (shared tiny face island), violet rune
            m = t != S.SHARD_RUNE
            col[m] = PLATE_BLACK
            m = t == S.SHARD_RUNE
            col[m] = PLATE_BLACK * (1 - glow[m, None]) + VIOLET_NEON * glow[m, None]
            return np.clip(col, 0, 1), glow
        m = t == S.SHARD_EDGE           # both chamfers = one crimson neon band, hottest on the knife edge
        col[m] = ramp(np.abs(z[m] - L.piece_z(name)) / L.SHARD_FACE_Z, [0.0, 0.45, 1.0], [CRIMSON_HOT, CRIMSON, CRIMSON])
        glow[m] = 1.0
        return np.clip(col, 0, 1), glow
    return shade


def shade_hilt(p, n, t):
    x, y, z = p[:, 0], p[:, 1], p[:, 2]
    col = np.zeros((len(p), 3))
    glow = np.zeros(len(p))
    m = t == S.GRIP
    col[m] = lit(n[m], hexc("#07020C"), hexc("#2A0E3A"))
    m = t == S.COLLAR
    col[m] = lit(n[m], hexc("#12051E"), hexc("#5A2A7A"))
    m = t == S.CHAIN
    lam = np.clip(n[m] @ pz.LIGHT * 0.5 + 0.5, 0, 1)
    col[m] = ramp(lam, [0.0, 0.6, 1.0], [hexc("#7A1FB0"), VIOLET_NEON, hexc("#EBB8FF")])
    glow[m] = 1.0
    m = t == S.WING
    col[m] = lit(n[m], hexc("#12030E"), hexc("#3A0A22"))
    # crimson inner line following the wing outline (like the concept's double contour)
    for side in (1, -1):
        ms = m & (np.sign(x) == side)
        if ms.any():
            poly = [(side * a, b) for a, b in L.WING[:6]]
            segs = [(a[0], a[1], b[0], b[1]) for a, b in zip(poly, poly[1:])]
            d = seg_dist(x[ms], y[ms], segs)
            v = neon(d, 0.05, 0.06) * smooth(0.55, 0.8, np.abs(x[ms]))   # fade before the eye rim
            col[ms] = col[ms] * (1 - v[:, None]) + CRIMSON * v[:, None]
            glow[ms] = v
    m = t == S.WING_EDGE
    col[m] = CRIMSON
    glow[m] = 1.0
    m = t == S.RIM
    lam = np.clip(n[m] @ pz.LIGHT * 0.5 + 0.5, 0, 1)
    col[m] = ramp(lam, [0.0, 0.7, 1.0], [hexc("#8A26C4"), VIOLET_NEON, hexc("#E9B5FF")])
    glow[m] = 1.0
    m = t == S.SCLERA
    rho = np.array([L.eye_rho(a, b) for a, b in zip(x[m], y[m])])
    col[m] = ramp(rho, [0.0, 0.7, 1.0], [SCLERA_C, SCLERA_C, SCLERA_EDGE])
    # thin crimson veins toward the rim
    ang = np.arctan2(y[m] - L.EYE_C, x[m])
    vein = (np.abs(np.sin(ang * 7 + rho * 5)) < 0.06) & (rho > 0.72)
    col[m] = np.where(vein[:, None], PINK, col[m])
    glow[m] = 0.55
    m = t == S.CLAW
    col[m] = lit(n[m], hexc("#1A0410"), hexc("#4A0C24"))
    m = t == S.CLAW_EDGE
    col[m] = CRIMSON
    glow[m] = 1.0
    return np.clip(col, 0, 1), glow


def shade_orb(p, n, t):
    """Small white-hot core; the plasma around it is VFX."""
    r = np.abs(n[:, 2])                              # 1 facing the viewer, 0 at the silhouette
    col = ramp(r, [0.0, 0.5, 1.0], [hexc("#FFC2D6"), WHITE, WHITE])
    return np.clip(col, 0, 1), np.ones(len(p))


def shade_iris(p, n, t):
    x, y = p[:, 0], p[:, 1] - L.EYE_C
    col = np.zeros((len(p), 3))
    m = t == S.IRIS
    r = np.hypot(x[m], y[m]) / L.IRIS_R
    col[m] = ramp(r, [0.0, 0.5, 0.85, 1.0], [CRIMSON_HOT, CRIMSON, CRIMSON, CRIMSON_DEEP])
    slit = np.hypot(x[m] / 0.13, y[m] / 0.55)       # vertical slit pupil
    pupil = 1.0 - smooth(0.85, 1.0, slit)
    col[m] = col[m] * (1 - pupil[:, None]) + hexc("#3A0010") * pupil[:, None]
    m = t == S.IRIS_WALL
    col[m] = CRIMSON_DEEP
    return np.clip(col, 0, 1), np.where(t == S.IRIS, 1.0, 0.4)


def shade_lid(p, n, t):
    col = np.zeros((len(p), 3))
    glow = np.zeros(len(p))
    m = t == S.LID
    col[m] = lit(n[m], hexc("#14051F"), hexc("#4A1A66"))
    m = t == S.LID_INNER
    col[m] = hexc("#0A0210")
    m = t == S.LID_LIP                 # the closed eye keeps a crimson seam
    col[m] = CRIMSON
    glow[m] = 1.0
    return np.clip(col, 0, 1), glow


SHADERS = {"blade_core": shade_spine, "hilt_group": shade_hilt, "pommel_plasma": shade_orb,
           "eye_iris": shade_iris, "eye_lid_top": shade_lid, "eye_lid_bottom": shade_lid,
           **{name: make_shard_shader(name) for name in L.PIECE_ORDER}}


def paint(root=ROOT):
    names = list(S.BONES)
    P, N, O, T = pz.rasterise(pz.gather(names))
    R = pz.SIZE * pz.SS
    col = np.zeros((R, R, 3))
    glow = np.zeros((R, R))
    for oi, name in enumerate(names):
        m = O == oi
        if m.any():
            c, g = SHADERS[name](P[m], N[m], T[m])
            col[m] = np.clip(c, 0, 1)
            glow[m] = np.clip(g, 0, 1)
    cover = (O >= 0).astype(np.float64)
    base = np.concatenate([col * cover[..., None], cover[..., None]], axis=-1)
    gl = np.concatenate([col * (glow * cover)[..., None], (glow * cover)[..., None]], axis=-1)
    base, gl = pz.downsample(base), pz.downsample(gl)
    for img in (base, gl):
        a = img[..., 3:4]
        img[..., :3] = np.where(a > 0, img[..., :3] / np.maximum(a, 1e-9), 0)
    island = base[..., 3] > 0
    base[..., 3] = np.where(island, 1.0, 0.0)
    gl[..., 3] = np.where(gl[..., 3] < 1 / 255, 0.0, gl[..., 3])
    base = pz.dilate(base, 8)    # ajuste 05: also covers zero-area lid slivers that sit between islands
    gl = pz.dilate(gl, 2)
    gl[gl[..., 3] == 0] = 0.0
    out = os.path.join(root, pz.OUT_DIR)
    pz.save_png(base, os.path.join(out, L.NAME + ".png"))
    pz.save_png(gl, os.path.join(out, L.NAME + "_glowmask.png"))
    return island.mean(), (gl[..., 3] > 0).mean()


if __name__ == "__main__":
    print(paint(sys.argv[sys.argv.index("--") + 1] if "--" in sys.argv else ROOT))
