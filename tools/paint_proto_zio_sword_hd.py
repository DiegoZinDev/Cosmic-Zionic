"""Paint the Proto-Zio Sword 512x512 base texture and glowmask from the Blender mesh.

Run inside Blender after tools/sculpt_proto_zio_sword.py (needs bpy + numpy). Every triangle is
rasterised in UV space at 2x supersampling; each texel gets its model-space position (.geo.json
units), normal and "zmat" tag, and the colour is computed analytically from those, so gradients and
glyphs are anti-aliased and independent of the UV layout. Islands are dilated 6 px so filtering
never samples empty texels.
"""
import math
import os
import sys

import bpy
import numpy as np

if "__file__" in globals() and os.path.dirname(os.path.abspath(__file__)) not in sys.path:
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import zionic_runes  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))) if "__file__" in globals() else None
OUT_DIR = "cosmic-zionic/src/main/resources/assets/cosmiczionic/textures/item"
SIZE = 512
SS = 2
OBJECTS = ("blade_core", "blade_runes", "hilt_group", "guard_gem", "pommel_crystal")

BLADE_TIP, BLADE_HALF = 24.5, 1.35   # keep in sync with tools/sculpt_proto_zio_sword.py
BLADE_RATIO = BLADE_HALF / 1.8
RUNE_HALF = 0.36
GLYPH_SCALE = RUNE_HALF / 0.45       # glyphs shrink uniformly with the channel (no stretching)
GUARD_CENTER, GUARD_SCALE, GEM_SCALE = 3.1, 0.75, 0.85
BLADE_SHOULDER = BLADE_TIP - BLADE_HALF / math.tan(math.pi / 8)
GRIP, RING, GUARD, BEZEL, CLAW, CLAW_VEIN = 1, 2, 3, 4, 5, 6
ORB, COLLAR = 1, 2


def hexc(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], dtype=np.float64) / 255.0


# blade body: dark slate #1E293B (user choice); DEEP is the shadowed side of the same hue
OBSIDIAN_DEEP, OBSIDIAN = hexc("#151D2A"), hexc("#1E293B")
TITANIUM, TITANIUM_HI, TITANIUM_LO = hexc("#8E92A4"), hexc("#C9CDDA"), hexc("#2B2D38")
GRAPHITE = hexc("#1E293B")   # grip wrap in the same slate as the blade
CYAN, CYAN_CORE, CYAN_DEEP = hexc("#00E5FF"), hexc("#E0FFFF"), hexc("#005577")
LIGHT = np.array([0.35, 0.55, -0.75])
LIGHT = LIGHT / np.linalg.norm(LIGHT)


def ramp(t, stops, colors):
    t = np.clip(t, stops[0], stops[-1])
    return np.stack([np.interp(t, stops, [c[i] for c in colors]) for i in range(3)], axis=-1)


def smooth(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def lit(n, lo, hi, amount=1.0):
    lam = np.clip((n @ LIGHT) * 0.5 + 0.5, 0.0, 1.0)
    return lo + (hi - lo) * (lam[:, None] ** 1.2) * amount + (1 - amount) * (hi - lo) * 0.5


# ------------------------------------------------------------------ rasteriser
def gather(objects=OBJECTS):
    tris = []
    for oi, name in enumerate(objects):
        ob = bpy.data.objects[name]
        me = ob.data
        me.calc_loop_triangles()
        uv = me.uv_layers.active.data
        tag = me.attributes.get("zmat")
        corner_n = me.corner_normals
        for t in me.loop_triangles:
            uvs = [uv[l].uv for l in t.loops]
            pos = [me.vertices[v].co for v in t.vertices]
            nrm = [corner_n[l].vector for l in t.loops]
            tg = tag.data[t.polygon_index].value if tag else 0
            tris.append((oi, tg,
                         [(u * SIZE * SS, (1 - v) * SIZE * SS) for u, v in uvs],
                         [(p.x * 16, p.z * 16, -p.y * 16) for p in pos],
                         [(n.x, n.z, -n.y) for n in nrm]))
    return tris


def rasterise(tris):
    R = SIZE * SS
    P = np.zeros((R, R, 3))
    N = np.zeros((R, R, 3))
    O = np.full((R, R), -1, dtype=np.int32)
    T = np.zeros((R, R), dtype=np.int32)
    for oi, tg, uv, pos, nrm in tris:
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
        e = -1e-4
        m = (a >= e) & (b >= e) & (c >= e)
        if not m.any():
            continue
        w = np.stack([a[m], b[m], c[m]], axis=-1)
        yy, xx = ys[m].astype(int), xs[m].astype(int)
        P[yy, xx] = w @ np.array(pos)
        nn = w @ np.array(nrm)
        N[yy, xx] = nn / np.maximum(np.linalg.norm(nn, axis=-1, keepdims=True), 1e-9)
        O[yy, xx] = oi
        T[yy, xx] = tg
    return P, N, O, T


# ------------------------------------------------------------------- shading
def shade_blade(p, n):
    x, y, z = p[:, 0], p[:, 1], p[:, 2]
    w = np.where(y <= BLADE_SHOULDER, BLADE_HALF, BLADE_HALF * (BLADE_TIP - y) / (BLADE_TIP - BLADE_SHOULDER))
    s = np.maximum(w / BLADE_HALF, 0.04)
    d = (w - np.abs(x)) / s / BLADE_RATIO   # edge ramps stay proportional to the blade width
    edge = ramp(d, [0.0, 0.05, 0.28, 0.46, 0.62], [CYAN_CORE, CYAN, hexc("#00C4E0"), CYAN_DEEP, OBSIDIAN_DEEP])
    sheen = 0.5 + 0.5 * np.sin((x * 1.6 + y * 0.42) * 1.3)
    flats = OBSIDIAN_DEEP + (OBSIDIAN - OBSIDIAN_DEEP) * (0.55 + 0.45 * sheen)[:, None] * smooth(0.6, 1.0, d)[:, None]
    groove = (np.abs(x) < RUNE_HALF + 0.05) & (np.abs(z) < 0.29)
    flats[groove] = OBSIDIAN_DEEP   # channel floor/ramps: same obsidian as the blade, never darker
    k = smooth(0.55, 0.66, d)[:, None]
    col = edge * (1 - k) + flats * k
    glow = 1.0 - smooth(0.40, 0.56, d)
    return col, glow


def rune_segments():
    """Official Proto-Zio chain (KHAR-VEK, ZIN-TAL, ORU-MIN) on the channel slots of tools/zionic_runes.py."""
    segs, dots = [], []
    for name, frame in zip(zionic_runes.chain("proto_zio", len(zionic_runes.PROTO_ZIO_SLOTS)),
                           zionic_runes.PROTO_ZIO_SLOTS):
        sg, dt = zionic_runes.strokes(name, frame)
        segs += [((ax, ay), (bx, by)) for ax, ay, bx, by in sg]
        dots += [((x, y), r) for x, y, r in dt]
    return segs, dots


def shade_runes(p):
    x, y = p[:, 0], p[:, 1]
    dist = np.full(len(x), 9.0)
    segs, rings = rune_segments()
    for (ax, ay), (bx, by) in segs:
        vx, vy = bx - ax, by - ay
        t = np.clip(((x - ax) * vx + (y - ay) * vy) / max(vx * vx + vy * vy, 1e-9), 0, 1)
        dist = np.minimum(dist, np.hypot(x - ax - t * vx, y - ay - t * vy))
    for (cx, cy), r in rings:          # filled dots
        dist = np.minimum(dist, np.maximum(np.hypot(x - cx, y - cy) - r, 0.0))
    stroke = 0.06 * GLYPH_SCALE
    body = 1.0 - smooth(stroke * 0.6, stroke * 1.25, dist)
    core = 1.0 - smooth(0.0, stroke * 0.55, dist)
    halo = np.exp(-dist / (0.09 * GLYPH_SCALE)) * 0.35
    base = OBSIDIAN_DEEP + (hexc("#243047") - OBSIDIAN_DEEP) * (0.5 + 0.5 * np.cos(y * 0.9))[:, None]
    base = base + (CYAN_DEEP - base) * halo[:, None]
    col = base * (1 - body[:, None]) + CYAN * body[:, None]
    col = col + (CYAN_CORE - col) * core[:, None]
    return col, np.clip(body + halo * 0.5, 0, 1)


def shade_hilt(p, n, t):
    x, y, z = p[:, 0], p[:, 1], p[:, 2]
    col = np.zeros((len(x), 3))
    glow = np.zeros(len(x))
    metal = lit(n, TITANIUM_LO, TITANIUM_HI)
    m = t == GRIP
    wrap = 0.5 + 0.5 * np.sin(y[m] * 14.0 + np.arctan2(z[m], x[m]) * 2.0)
    col[m] = GRAPHITE * (0.75 + 0.5 * wrap)[:, None] + lit(n[m], GRAPHITE * 0.6, GRAPHITE * 1.9) * 0.4
    m = t == RING
    col[m] = metal[m]
    m = t == BEZEL
    col[m] = lit(n[m], TITANIUM_LO, hexc("#E3E6EF"))
    m = t == CLAW
    tipfade = np.clip((np.abs(x[m]) - 1.4) / 2.4, 0, 1)[:, None]
    col[m] = metal[m] * (1 - 0.25 * tipfade)
    m = t == CLAW_VEIN
    col[m] = ramp(np.abs(z[m]) / 0.35, [0.0, 0.5, 1.0], [CYAN_CORE, CYAN, CYAN_DEEP])
    glow[m] = 1.0
    m = t == GUARD
    col[m] = lit(n[m], TITANIUM_LO, TITANIUM_HI)
    front = m & (np.abs(n[:, 2]) > 0.7)
    # cyan veins: inset copy of the shield outline plus a spine under the gem
    gx, gy = np.abs(x[front]), y[front]
    outline = np.array([(0.0, 4.1), (1.95, 4.1), (2.08, 3.5), (1.72, 2.5), (0.92, 1.7), (0.0, 1.22)])
    outline = np.column_stack([outline[:, 0] * GUARD_SCALE, GUARD_CENTER + (outline[:, 1] - GUARD_CENTER) * GUARD_SCALE])
    cy = GUARD_CENTER - 0.1 * GUARD_SCALE
    inset = np.column_stack([outline[:, 0] * 0.72, cy + (outline[:, 1] - cy) * 0.66])
    dist = np.full(len(gx), 9.0)
    for (ax, ay), (bx, by) in zip(inset[:-1], inset[1:]):
        vx, vy = bx - ax, by - ay
        tt = np.clip(((gx - ax) * vx + (gy - ay) * vy) / (vx * vx + vy * vy), 0, 1)
        dist = np.minimum(dist, np.hypot(gx - ax - tt * vx, gy - ay - tt * vy))
    dist = np.where(np.hypot(gx, gy - GUARD_CENTER) < 1.3 * GEM_SCALE, 9.0, dist)
    vein = 1.0 - smooth(0.065, 0.11, dist)
    fc = col[front]
    col[front] = fc * (1 - vein[:, None]) + CYAN * vein[:, None]
    glow[front] = vein
    return col, glow


def shade_gem(p, n):
    r = np.hypot(p[:, 0], p[:, 1] - GUARD_CENTER) / (1.06 * GEM_SCALE)
    col = ramp(r, [0.0, 0.3, 0.55, 1.0], [CYAN_CORE, hexc("#7FF4FF"), CYAN, hexc("#007A99")])
    facet = np.clip(0.8 + 0.35 * (n @ LIGHT), 0.6, 1.2)[:, None]
    return np.clip(col * facet, 0, 1), np.ones(len(r))


def shade_pommel(p, n, t):
    col = np.zeros((len(p), 3))
    glow = np.zeros(len(p))
    m = t == ORB
    lam = np.clip(n[m] @ LIGHT, 0, 1)
    col[m] = ramp(lam, [0.0, 0.55, 0.85, 1.0], [hexc("#006B85"), CYAN, hexc("#8FF7FF"), CYAN_CORE])
    glow[m] = 1.0
    m = t == COLLAR
    col[m] = lit(n[m], TITANIUM_LO, TITANIUM_HI)
    return col, glow


# ------------------------------------------------------------------- compose
def downsample(a):
    R = a.shape[0] // SS
    return a.reshape(R, SS, R, SS, -1).mean(axis=(1, 3))


def dilate(rgba, px):
    out = rgba.copy()
    for _ in range(px):
        filled = out[..., 3] > 0
        acc = np.zeros_like(out)
        cnt = np.zeros(out.shape[:2])
        for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)):
            sh = np.roll(np.roll(out, dy, 0), dx, 1)
            f = np.roll(np.roll(filled, dy, 0), dx, 1)
            acc[f] += sh[f]
            cnt[f] += 1
        grow = (~filled) & (cnt > 0)
        out[grow] = acc[grow] / cnt[grow][:, None]
    return out


def save_png(rgba, path):
    img = bpy.data.images.new("tmp_paint", SIZE, SIZE, alpha=True)
    img.colorspace_settings.name = "sRGB"
    img.pixels.foreach_set(np.flipud(rgba).astype(np.float32).ravel())
    img.filepath_raw = path
    img.file_format = "PNG"
    img.save()
    bpy.data.images.remove(img)


def paint(root):
    P, N, O, T = rasterise(gather())
    R = SIZE * SS
    col = np.zeros((R, R, 3))
    glow = np.zeros((R, R))
    shaders = {
        0: lambda p, n, t: shade_blade(p, n),
        1: lambda p, n, t: shade_runes(p),
        2: shade_hilt,
        3: lambda p, n, t: shade_gem(p, n),
        4: shade_pommel,
    }
    for oi, fn in shaders.items():
        m = O == oi
        if m.any():
            c, g = fn(P[m], N[m], T[m])
            col[m] = np.clip(c, 0, 1)
            glow[m] = np.clip(g, 0, 1)
    cover = (O >= 0).astype(np.float64)
    base = np.concatenate([col * cover[..., None], cover[..., None]], axis=-1)
    gl = np.concatenate([col * (glow * cover)[..., None], (glow * cover)[..., None]], axis=-1)
    base, gl = downsample(base), downsample(gl)
    for img in (base, gl):
        a = img[..., 3:4]
        img[..., :3] = np.where(a > 0, img[..., :3] / np.maximum(a, 1e-9), 0)
    island = base[..., 3] > 0
    base[..., 3] = np.where(island, 1.0, 0.0)
    gl[..., 3] = np.where(gl[..., 3] < 1 / 255, 0.0, gl[..., 3])
    base = dilate(base, 6)
    gl = dilate(gl, 2)
    gl[gl[..., 3] == 0] = 0.0
    out = os.path.join(root, OUT_DIR)
    save_png(base, os.path.join(out, "proto_zio_sword.png"))
    save_png(gl, os.path.join(out, "proto_zio_sword_glowmask.png"))
    return island.mean(), (gl[..., 3] > 0).mean()


if __name__ == "__main__":
    import sys
    root = sys.argv[sys.argv.index("--") + 1] if "--" in sys.argv else ROOT
    print(paint(root))
