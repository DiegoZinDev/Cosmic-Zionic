"""Paint the Sgardian Sword 512x512 base texture and glowmask from the Blender mesh.

Run inside Blender after tools/sculpt_sgardian_sword.py (needs bpy + numpy). Same UV-space rasteriser idea as
tools/paint_proto_zio_sword_hd.py (each texel gets its model-space position, normal and face tag), extended with the
frame's "band_f" vertex attribute (0 at the window lip, 1 at the cutting edge).

Colours (docs/specs/sgardian_sword_design.md): stellar white #F8FAFC metal with violet shadows, magenta #D500F9
emissive window lip, 14 amber #FFB300 runes engraved in the metal (no dark backing), dark violet void with a fixed
nebula and stars so the window reads without effects. Glowmask: alpha = 0 outside emissive areas.
"""
import math
import os
import sys

import bpy
import numpy as np

_TOOLS = os.path.dirname(os.path.abspath(__file__)) if "__file__" in globals() else None
if _TOOLS and _TOOLS not in sys.path:
    sys.path.insert(0, _TOOLS)
import paint_proto_zio_sword_hd as pz  # noqa: E402
from paint_proto_zio_sword_hd import hexc, smooth, ramp  # noqa: E402
import sgardian_sword_layout as L  # noqa: E402
import sculpt_sgardian_sword as S  # noqa: E402
import zionic_runes  # noqa: E402

ROOT = os.path.dirname(_TOOLS) if _TOOLS else None
SIZE, SS = pz.SIZE, pz.SS

WHITE, VIOLET_SHADOW, VIOLET_DEEP = hexc("#F8FAFC"), hexc("#8C7BB8"), hexc("#3A2466")
MAGENTA, PURPLE, AMBER, CYAN = hexc("#D500F9"), hexc("#7B2CBF"), hexc("#FFB300"), hexc("#00E5FF")
AMBER_CORE, VOID_DARK = hexc("#FFE7A3"), hexc("#0B0616")
SEAM_DARK, OUTLINE, LIP_LINE = hexc("#2A1F45"), hexc("#2E2448"), hexc("#F4EAFF")
LIGHT = np.array([0.30, 0.62, 0.72])
LIGHT = LIGHT / np.linalg.norm(LIGHT)


# ------------------------------------------------------------------ rasteriser (with the band_f attribute)
def gather(names):
    tris = []
    for oi, name in enumerate(names):
        me = bpy.data.objects[name].data
        me.calc_loop_triangles()
        uv = me.uv_layers.active.data
        tag = me.attributes.get("zmat")
        band = me.attributes.get("band_f")
        cn = me.corner_normals
        for t in me.loop_triangles:
            tris.append((oi, tag.data[t.polygon_index].value if tag else 0,
                         [(uv[l].uv[0] * SIZE * SS, (1 - uv[l].uv[1]) * SIZE * SS) for l in t.loops],
                         [(me.vertices[v].co.x * 16, me.vertices[v].co.z * 16, -me.vertices[v].co.y * 16)
                          for v in t.vertices],
                         [(cn[l].vector.x, cn[l].vector.z, -cn[l].vector.y) for l in t.loops],
                         [band.data[v].value if band else 0.0 for v in t.vertices]))
    return tris


def rasterise(tris):
    R = SIZE * SS
    P, N = np.zeros((R, R, 3)), np.zeros((R, R, 3))
    F = np.zeros((R, R))
    O = np.full((R, R), -1, dtype=np.int32)
    T = np.zeros((R, R), dtype=np.int32)
    for oi, tg, uv, pos, nrm, fv in tris:
        (x0, y0), (x1, y1), (x2, y2) = uv
        minx, maxx = int(max(0, math.floor(min(x0, x1, x2)))), int(min(R - 1, math.ceil(max(x0, x1, x2))))
        miny, maxy = int(max(0, math.floor(min(y0, y1, y2)))), int(min(R - 1, math.ceil(max(y0, y1, y2))))
        den = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
        if abs(den) < 1e-12:
            continue
        xs, ys = np.meshgrid(np.arange(minx, maxx + 1) + 0.5, np.arange(miny, maxy + 1) + 0.5)
        a = ((y1 - y2) * (xs - x2) + (x2 - x1) * (ys - y2)) / den
        b = ((y2 - y0) * (xs - x2) + (x0 - x2) * (ys - y2)) / den
        c = 1 - a - b
        m = (a >= -1e-4) & (b >= -1e-4) & (c >= -1e-4)
        if not m.any():
            continue
        w = np.stack([a[m], b[m], c[m]], axis=-1)
        yy, xx = ys[m].astype(int), xs[m].astype(int)
        P[yy, xx] = w @ np.array(pos)
        nn = w @ np.array(nrm)
        N[yy, xx] = nn / np.maximum(np.linalg.norm(nn, axis=-1, keepdims=True), 1e-9)
        F[yy, xx] = w @ np.array(fv)
        O[yy, xx] = oi
        T[yy, xx] = tg
    return P, N, F, O, T


# ------------------------------------------------------------------ helpers
def lam(n):
    return np.clip(n @ LIGHT * 0.5 + 0.5, 0.0, 1.0)


def metal(n, bright=1.0):
    """Stellar white metal with violet shadows (facets read by their normal)."""
    k = lam(n) ** 1.4
    return ramp(k, [0.0, 0.45, 0.8, 1.0], [VIOLET_DEEP, VIOLET_SHADOW, WHITE * 0.93, WHITE]) * bright


def crystal(n):
    k = lam(n)
    return ramp(k, [0.0, 0.5, 1.0], [hexc("#6E5AA8"), hexc("#D9D0F2"), WHITE])


def _hash(ix, iy, iz, seed):
    h = np.sin(ix * 127.1 + iy * 311.7 + iz * 74.7 + seed * 19.19) * 43758.5453
    return h - np.floor(h)


def stars(p, cell, density, size, seed=1):
    """Soft round stars on a jittered 3D grid (model units): value 0..1 per point."""
    q = p / cell
    i = np.floor(q)
    out = np.zeros(len(p))
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                c = i + np.array([dx, dy, dz]) - 0.5
                on = _hash(c[:, 0], c[:, 1], c[:, 2], seed) < density
                j = np.stack([_hash(c[:, 0], c[:, 1], c[:, 2], seed + k) for k in (2, 3, 4)], axis=-1)
                ctr = (c + 0.15 + 0.7 * j) * cell
                d = np.linalg.norm(p - ctr, axis=-1)
                r = size * (0.45 + 0.9 * _hash(c[:, 0], c[:, 1], c[:, 2], seed + 5))
                out = np.maximum(out, np.where(on, np.exp(-(d / r) ** 2), 0.0))
    return out


_WAVES = np.random.default_rng(42).normal(size=(10, 3))
_PHASE = np.random.default_rng(43).uniform(0, 2 * np.pi, 10)


def nebula(p, scale=1.0):
    """Smooth 0..1 cloud field (sum of random sine waves)."""
    v = np.zeros(len(p))
    for k in range(10):
        f = 0.25 * (1.6 ** (k % 5)) / scale
        v += np.sin(p @ _WAVES[k] * f + _PHASE[k]) / (1 + k % 5)
    return np.clip(v * 0.35 + 0.5, 0.0, 1.0)


def cosmos(p, scale=1.0, star_cell=0.45, star_size=0.07):
    """Universe colour + glow for any cosmic surface (void, grip core, orb, shard faces)."""
    a, b = nebula(p, scale), nebula(p[:, [1, 2, 0]] * 1.3 + 7.0, scale)
    col = VOID_DARK + np.outer(smooth(0.45, 0.95, a), PURPLE * 0.85) + np.outer(smooth(0.55, 1.0, b), MAGENTA * 0.6)
    col += np.outer(smooth(0.78, 1.0, a * b * 1.6), CYAN * 0.25)
    s = stars(p, star_cell, 0.55, star_size) + 0.6 * stars(p * 1.7, star_cell, 0.5, star_size * 0.7, seed=9)
    col = col * (1 - np.clip(s, 0, 1))[:, None] + np.outer(np.clip(s, 0, 1), WHITE)
    glow = np.clip(0.22 + 0.4 * smooth(0.5, 1.0, a) + 0.9 * s, 0.0, 1.0)
    return col, glow


def seg_distance(px, py, segs):
    d = np.full(len(px), 1e9)
    for ax, ay, bx, by in segs:
        dx, dy = bx - ax, by - ay
        ll = dx * dx + dy * dy
        t = np.clip(((px - ax) * dx + (py - ay) * dy) / ll, 0, 1) if ll > 0 else np.zeros(len(px))
        d = np.minimum(d, np.hypot(px - ax - t * dx, py - ay - t * dy))
    return d


def poly_segments(poly):
    return [(a[0], a[1], b[0], b[1]) for a, b in zip(poly, poly[1:] + poly[:1])]


def rune_distance(ax, y):
    """Distance to the nearest official Sgardios stroke (right-side frames; the frame is mirrored)."""
    d = np.full(len(ax), 1e9)
    for name, (cx, cy, sx, sy) in L.rune_frames():
        if cx < 0:
            continue
        m = (np.abs(ax - cx) < sx + 0.2) & (np.abs(y - cy) < sy + 0.2)
        if not m.any():
            continue
        segs, dots = zionic_runes.strokes(name, (cx, cy, sx, sy))
        dd = seg_distance(ax[m], y[m], segs)
        for x0, y0, r in dots:
            dd = np.minimum(dd, np.maximum(np.hypot(ax[m] - x0, y[m] - y0) - r + L.RUNE_STROKE, 0.0))
        d[m] = np.minimum(d[m], dd)
    return d


def plates_and_seams(ax, y):
    """(odd plate 0..1, seam line 0..1) on the band. The tone flips across every seam line; past a notch's painted
    reach the flip fades out over the rest of the band, so only the notch reads as a cut."""
    k = np.zeros(len(ax))
    line = np.zeros(len(ax))
    for seam in L.seams():
        (xo, yo), (xl, yl), reach = seam
        dx, dy = xl - xo, yl - yo
        ln2 = dx * dx + dy * dy
        tt = ((ax - xo) * dx + (y - yo) * dy) / ln2
        side = (dy * (ax - xo) - dx * (y - yo)) / math.sqrt(ln2)
        w = 0.012 + 0.8 * np.maximum(0.0, tt - reach)
        k += smooth(-w, w, -side)
        d = seg_distance(ax, y, [(xo, yo, xo + reach * dx, yo + reach * dy)])
        line = np.maximum(line, 1.0 - smooth(0.014, 0.03, d))
    return 0.5 - 0.5 * np.cos(np.pi * k), line


# ------------------------------------------------------------------ shaders: (p, n, t, f) -> (rgb, glow)
def shade_frame(p, n, t, f):
    sx = np.where(p[:, 0] < 0, -1.0, 1.0)
    sz = np.where(p[:, 2] < 0, -1.0, 1.0)
    nc = np.stack([n[:, 0] * sx, n[:, 1], n[:, 2] * sz], axis=-1)       # canonical: right half, front face
    # facet bands of FRAME_PROFILE: inner slope bright, outer slope lavender, crest and edge highlights (no dark lines)
    f_crest, f_bevel = L.FRAME_PROFILE[2][0], L.FRAME_PROFILE[3][0]
    band = np.where(f < f_crest, 1.0, np.where(f < f_bevel, 0.84, 0.93))
    col = metal(nc) * band[:, None] + np.outer(1 - band, VIOLET_SHADOW * 0.35)
    crest = 1.0 - smooth(0.0, 0.025, np.abs(f - f_crest))
    col = col * (1 - 0.6 * crest)[:, None] + np.outer(0.6 * crest, WHITE)
    glow = np.zeros(len(p))
    lip = np.where(t == S.FRAME_LIP, 1.0, 1.0 - smooth(0.08, 0.15, f))
    halo = (1.0 - smooth(0.15, 0.4, f)) * (1 - lip)
    col = col * (1 - lip)[:, None] + np.outer(lip, MAGENTA * 0.85 + WHITE * 0.15)
    col += np.outer(halo, MAGENTA * 0.22)
    glow = np.maximum(glow, 0.95 * lip + 0.25 * halo)
    # thin bright line on the facet right next to the magenta lip wall
    lipline = (smooth(0.07, 0.09, f) * (1.0 - smooth(0.115, 0.14, f))) * (t == S.FRAME_FACE)
    col = col * (1 - 0.8 * lipline)[:, None] + np.outer(0.8 * lipline, LIP_LINE)
    ax = np.abs(p[:, 0])
    face = t == S.FRAME_FACE
    # plates: alternate tone (a flat facet at another angle), dark seams and notches
    odd, seam = plates_and_seams(ax, p[:, 1])
    plate = odd * face * (1.0 - lip)
    col = col * (1 - 0.12 * plate)[:, None] + np.outer(0.06 * plate, VIOLET_SHADOW)
    # cutting-edge strip a little lighter, then a thin dark outline against the background
    strip = smooth(f_bevel, f_bevel + 0.02, f) * (1.0 - smooth(0.955, 0.975, f)) * face
    col = col * (1 - 0.25 * strip)[:, None] + np.outer(0.25 * strip, WHITE)
    rim = np.maximum(np.where(t == S.FRAME_EDGE, 1.0, 0.0), smooth(0.965, 0.985, f))
    col = col * (1 - 0.8 * rim)[:, None] + np.outer(0.8 * rim, OUTLINE)
    seam = seam * (t != S.FRAME_LIP)
    col = col * (1 - 0.85 * seam)[:, None] + np.outer(0.85 * seam, SEAM_DARK)
    d = rune_distance(np.abs(p[:, 0]), p[:, 1])
    core = (1.0 - smooth(L.RUNE_STROKE * 0.75, L.RUNE_STROKE, d)) * face
    groove = (smooth(L.RUNE_STROKE * 0.75, L.RUNE_STROKE, d) - smooth(L.RUNE_STROKE + L.RUNE_GROOVE * 0.4,
                                                                      L.RUNE_STROKE + L.RUNE_GROOVE, d)) * face
    hot = 1.0 - smooth(0.0, L.RUNE_STROKE * 0.6, d)
    col = col * (1 - 0.3 * groove)[:, None]
    amber = AMBER[None, :] * (1 - hot[:, None] * 0.3) + AMBER_CORE[None, :] * hot[:, None] * 0.3
    col = col * (1 - core)[:, None] + amber * core[:, None]
    glow = np.maximum(glow, core)
    return col, glow


def shade_void(p, n, t, f):
    q = p.copy()
    q[:, 2] = 0.0
    return cosmos(q, scale=1.3, star_cell=0.4, star_size=0.055)


def shade_hilt(p, n, t, f):
    col, glow = crystal(n), np.zeros(len(p))
    g = t == S.GRIP
    if g.any():
        c, gl = cosmos(p[g] * 1.4, star_cell=0.4, star_size=0.06)
        rim = 1 - np.abs(n[g] @ np.array([0.0, 0.0, 1.0]))
        col[g] = c + np.outer(rim ** 3 * 0.5, hexc("#E6D8FF"))
        glow[g] = np.clip(gl * 0.8 + rim ** 3 * 0.3, 0, 1)
    return col, glow


def shade_black_hole(p, n, t, f):
    col = np.tile(hexc("#020104"), (len(p), 1))
    glow = np.zeros(len(p))
    dk = t == S.DISK
    if dk.any():
        q = p[dk] - np.array(L.BH_C)
        r = np.linalg.norm(q, axis=-1)
        u = np.clip((r - L.DISK_R0) / (L.DISK_R1 - L.DISK_R0), 0, 1)
        ang = np.arctan2(q[:, 2], q[:, 0])
        swirl = 0.5 + 0.5 * np.sin(5 * ang + 9 * u)
        c = ramp(u, [0.0, 0.2, 0.55, 1.0], [hexc("#FFF3D6"), AMBER, MAGENTA, PURPLE])
        col[dk] = c * (0.75 + 0.25 * swirl)[:, None]
        glow[dk] = 0.35 + 0.65 * (1 - u) ** 0.8
    return col, glow


def make_ring_shader(name):
    tint = hexc(L.RING_COLORS[name])
    planet = hexc("#FF9A3C") if name == "ring_amber" else hexc("#FF9BE0")

    def shade(p, n, t, f):
        k = lam(n)
        col = np.where((t == S.PLANET)[:, None],
                       ramp(k, [0.0, 0.6, 1.0], [planet * 0.3, planet, planet * 0.4 + WHITE * 0.6]),
                       tint * 0.75 + np.outer(k, WHITE * 0.25))
        glow = np.where(t == S.PLANET, 0.35, 0.9)
        return col, glow
    return shade


def make_crystal_shader(polys, inset):
    rim = []
    for poly in polys:
        rim += poly_segments(L.inset(L.ccw(poly), inset))

    def shade(p, n, t, f):
        col, glow = crystal(n), np.full(len(p), 0.05)
        fc = t == S.CRYSTAL_FACE
        if fc.any():
            c, g = cosmos(p[fc] * 1.5, star_cell=0.35, star_size=0.06)
            line = 1.0 - smooth(0.02, 0.05, seg_distance(p[fc, 0], p[fc, 1], rim))
            col[fc] = c * (1 - line)[:, None] + np.outer(line, hexc("#EBAAFF"))
            glow[fc] = np.maximum(g, line * 0.85)
        return col, glow
    return shade


def make_helix_shader(name):
    tint = hexc(L.HELIX_COLORS[name])

    def shade(p, n, t, f):
        k = lam(n)
        return tint * 0.8 + np.outer(k, WHITE * 0.3), np.full(len(p), 0.95)
    return shade


def shade_orb(p, n, t, f):
    c, g = cosmos(p * 1.2, star_cell=0.35, star_size=0.07)
    return c, np.clip(g * 0.9, 0, 1)


SHADERS = {"blade_core": shade_frame, "blade_void": shade_void, "hilt_group": shade_hilt,
           "black_hole": shade_black_hole, "pommel_orb": shade_orb}
SHADERS.update({n: make_ring_shader(n) for n in L.RINGS})
SHADERS.update({n: make_crystal_shader([L.shard_poly(s)], L.SHARD_INSET) for n, s in L.SHARDS.items()})
SHADERS.update({n: make_crystal_shader(L.claw_polys(s), 0.12) for n, s in L.CLAWS.items()})
SHADERS.update({n: make_helix_shader(n) for n in L.HELIX})


def paint(root):
    names = list(S.BONES)
    P, N, F, O, T = rasterise(gather(names))
    R = SIZE * SS
    col = np.zeros((R, R, 3))
    glow = np.zeros((R, R))
    for oi, name in enumerate(names):
        m = O == oi
        if m.any():
            c, g = SHADERS[name](P[m], N[m], T[m], F[m])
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
    base = pz.dilate(base, 8)
    gl = pz.dilate(gl, 1)
    gl[gl[..., 3] == 0] = 0.0
    out = os.path.join(root, pz.OUT_DIR)
    pz.save_png(base, os.path.join(out, L.NAME + ".png"))
    pz.save_png(gl, os.path.join(out, L.NAME + "_glowmask.png"))
    return island.mean(), (gl[..., 3] > 0).mean()


if __name__ == "__main__":
    print(paint(sys.argv[sys.argv.index("--") + 1] if "--" in sys.argv else ROOT))
