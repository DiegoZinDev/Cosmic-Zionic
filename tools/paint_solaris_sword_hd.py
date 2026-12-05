"""Paint the Solaris Sword 512x512 base texture and glowmask from the Blender mesh.

Run inside Blender after tools/sculpt_solaris_sword.py (needs bpy + numpy). Reuses the UV-space
rasteriser of tools/paint_proto_zio_sword_hd.py: each texel gets its model-space position (.geo.json
units), normal and "zmat" tag, and its colour is computed analytically from those.
Palette (docs/specs/solaris_sword_spec.md): graphite #18181B, amber gold #FFB300, ocre #925D18 in the
folds, #FFD77B on exposed bevels, cyan energy #00E5FF. Emissive: orb, the two guard channels, the Y fork.
"""
import os
import sys

import numpy as np

_TOOLS = os.path.dirname(os.path.abspath(__file__)) if "__file__" in globals() else None
if _TOOLS and _TOOLS not in sys.path:
    sys.path.insert(0, _TOOLS)
import paint_proto_zio_sword_hd as pz  # noqa: E402
import zionic_runes  # noqa: E402
from paint_proto_zio_sword_hd import hexc, lit, smooth, ramp  # noqa: E402

ROOT = os.path.dirname(_TOOLS) if _TOOLS else None
OBJECTS = ("blade_core", "blade_runes", "hilt_group", "guard_gem")

# zmat tags: keep in sync with tools/sculpt_solaris_sword.py
GOLD, BEVEL, RIB, FOLD, BLADE_BASE = 1, 2, 3, 4, 5
GRIP, GRIP_RING, POMMEL, POMMEL_CAP, FOOT, CLAW, CLAW_EDGE, ARM, ARM_EDGE, CHANNEL = range(1, 11)
CONDUIT, CONDUIT_CORE, COLLAR, COLLAR_LIP = range(11, 15)
SUN_CORE, SUN_DISK, SUN_RAY, SUN_RAY_BEVEL, SUN_COLLAR = range(15, 20)
SUN_CENTER = -6.05
FORK_TOP_FACE, FORK_WALL = 1, 2
GEM_CENTER = 3.2
FORK_DY = 2.05             # ajuste 03: the Y moved up with the floating blade (sculpt_solaris_sword.FORK_DY)
# ajuste 04: the stem starts at the blade base (sculpt_solaris_sword.FORK_TIP_Y = BLADE_Y0 + 0.02)
FORK_SKELETON = (((0.0, 5.62), (0.0, 5.1 + FORK_DY)),
                 ((0.0, 5.1 + FORK_DY), (1.25, 6.95 + FORK_DY)), ((0.0, 5.1 + FORK_DY), (-1.25, 6.95 + FORK_DY)))
FORK_HALF = 0.16           # keep in sync with tools/sculpt_solaris_sword.py
EDGE_BAND = 0.30
DARK_FLAT_HALF = 0.30      # ajuste 05: half width of the black band where the plate is flat (Y stem to BLADE_Y0)

GRAPHITE = hexc("#18181B")
AMBER, OCRE, GOLD_HI = hexc("#FFB300"), hexc("#925D18"), hexc("#FFD77B")
CYAN, CYAN_CORE, CYAN_DEEP = hexc("#00E5FF"), hexc("#E0FFFF"), hexc("#005577")
GOLD_DARK = OCRE * 0.75
EDGE_CORE = hexc("#FFF3C4")
AMBER_SHADOW = hexc("#C97F00")          # ajuste 02: warm shadow, no olive / khaki


def graphite(n, gain=1.0):
    return lit(n, GRAPHITE * 0.8, np.clip(GRAPHITE * 2.6 * gain, 0, 1))


def satin_gold(p, n):
    """Wide faces: satin amber, brushed along the blade length."""
    col = lit(n, OCRE, AMBER)
    streak = 0.94 + 0.06 * np.sin(p[:, 0] * 37.0 + np.sin(p[:, 1] * 1.3) * 2.0)
    return col * streak[:, None]


def front_facing(n):
    """Front and back share the planar UV island: light both as the front (-z) side."""
    n = n.copy()
    n[:, 2] = -np.abs(n[:, 2])
    return n


def blade_width(y):
    """Same outline as the mesh (tools/sculpt_solaris_sword.py), so the edge band follows it exactly."""
    from sculpt_solaris_sword import blade_half_width
    return np.array([blade_half_width(v) for v in y])


def shade_blade(p, n, t):
    n = front_facing(n)
    x, y = np.abs(p[:, 0]), p[:, 1]
    w = np.maximum(blade_width(y), 1e-3)
    # ajuste 04: the dark rib runs to the point (no fade); it narrows with the plate below
    rib = np.ones(len(y))
    # one continuous ramp across the half width (u from the centre line): graphite only in the narrow
    # centre, dark amber, amber shadow, then saturated gold with a #FFD77B highlight -- no hard line
    # wider dark core and a longer ramp (user, after ajuste 02: the dark rib looked washed out)
    # ajuste 03: in the waist the ramp shrinks with the plate so the edge keeps its gold
    xs = [0.0, 0.16, 0.34, 0.55, 0.80, 1.10]
    # ajuste 04: toward the point the whole ramp (dark core to gold) narrows with the plate inside the neon edge
    plate = w - np.minimum(EDGE_BAND, 0.45 * w)
    fit = np.minimum(np.clip((w - EDGE_BAND) / 1.15, 0.6, 1.0), np.maximum(plate, 1e-3) / 1.0)
    x_r = x / fit
    dark = GRAPHITE * 1.6
    rib_part = ramp(x_r, xs, [dark, dark, dark * 0.55 + OCRE * 0.45, OCRE, AMBER_SHADOW, AMBER])
    u = np.clip(x / w, 0, 1)
    face = ramp(u, [0.0, 0.40, 0.55, 0.64, 0.80, 1.0], [AMBER, AMBER, GOLD_HI * 0.7 + AMBER * 0.3, AMBER,
                                                        AMBER, AMBER_SHADOW])
    blend = smooth(0.80, 1.15, x_r)[:, None]
    near = rib_part * (1 - blend) + face * blend
    col = near * rib[:, None] + face * (1 - rib[:, None])
    # ajuste 05: where the plate is flat (under the Y, rib_amount < 1) the narrow graphite core hid under the Y stem
    # (half width FORK_HALF) and the bottom of the U fell back to gold. There the black band runs straight down to
    # BLADE_Y0 at DARK_FLAT_HALF (the visible width of the raised rib above), clipped inside the neon edge.
    from sculpt_solaris_sword import rib_amount
    flat = 1.0 - np.array([rib_amount(v) for v in y])
    k = 1.0 - smooth(0.0, 0.04, x - np.minimum(DARK_FLAT_HALF, plate))
    a = (flat * k)[:, None]
    col = col * (1 - a) + dark * a
    # gentle light so the gold reads metallic (multiplicative: keeps the hue warm)
    lam = np.clip((n @ pz.LIGHT) * 0.5 + 0.5, 0, 1)
    col = col * (0.85 + 0.25 * lam)[:, None]
    # neon gold edge: near-white core on the edge, FFD77B then FFB300 inwards over EDGE_BAND
    e = w - x
    band = np.minimum(EDGE_BAND, 0.45 * w)
    k = e / np.maximum(band, 1e-3)
    edge_col = ramp(k, [0.0, 0.18, 0.55, 1.0], [EDGE_CORE, EDGE_CORE * 0.6 + GOLD_HI * 0.4, GOLD_HI, AMBER])
    # the band follows the mesh's own bevel facet (no staircase where the analytic outline and the
    # piecewise-linear facets disagree): bevel faces are edge, every other face is plate
    inside = np.where(t == BEVEL, 0.0, 1.0)
    col = edge_col * (1 - inside[:, None]) + col * inside[:, None]
    glow = 1.0 - inside                               # ajuste 02: only the edge emits
    # solar runes on the dark rib (same texel on both faces: planar UV island)
    ink, halo = solar_runes(p[:, 0], y)
    on_rib = (t != BEVEL) * rib
    halo, ink = halo * on_rib, ink * on_rib
    col = col * (1 - halo[:, None]) + GRAPHITE * 1.4 * halo[:, None]
    rune_col = ramp(ink, [0.0, 0.5, 1.0], [AMBER_SHADOW, AMBER, GOLD_HI * 0.6 + EDGE_CORE * 0.4])
    a = smooth(0.0, 0.35, ink)[:, None]
    col = col * (1 - a) + rune_col * a
    glow = np.maximum(glow, RUNE_GLOW * smooth(0.0, 0.35, ink))
    return np.clip(col, 0, 1), np.clip(glow, 0, 1)


# ------------------------------------------------------------------ solar runes
# Official Solaris chain (SOL-KYR, AURE-VASH, HELI-DRAK, LUX-THAR, repeated) on the rib slots of tools/zionic_runes.py.
RUNE_STROKE = 0.05                                     # half stroke (u): ~2 px wide at 21 px/u
RUNE_GLOW = 0.6


def solar_runes(x, y):
    """(ink, halo) in 0..1: ink = rune stroke, halo = dark backing around the rune."""
    d = np.full(len(x), 9.0)
    slots = zionic_runes.SOLARIS_SLOTS
    for name, frame in zip(zionic_runes.chain("solaris", len(slots)), slots):
        m = np.abs(y - frame[1]) < frame[3] + 0.2
        if not m.any():
            continue
        segs, dots = zionic_runes.strokes(name, frame)
        px, py = x[m], y[m]
        dm = np.full(len(px), 9.0)
        for ax, ay, bx, by in segs:
            vx, vy = bx - ax, by - ay
            t = np.clip(((px - ax) * vx + (py - ay) * vy) / max(vx * vx + vy * vy, 1e-12), 0, 1)
            dm = np.minimum(dm, np.hypot(px - ax - t * vx, py - ay - t * vy))
        for cx, cy, r in dots:
            dm = np.minimum(dm, np.maximum(np.hypot(px - cx, py - cy) - r, 0.0))
        d[m] = np.minimum(d[m], dm)
    ink = 1.0 - smooth(RUNE_STROKE - 0.015, RUNE_STROKE + 0.015, d)
    halo = 1.0 - smooth(RUNE_STROKE + 0.02, RUNE_STROKE + 0.09, d)
    return ink, halo


def fork_distance(x, y):
    d = np.full(len(x), 9.0)
    for (ax, ay), (bx, by) in FORK_SKELETON:
        vx, vy = bx - ax, by - ay
        tt = np.clip(((x - ax) * vx + (y - ay) * vy) / (vx * vx + vy * vy), 0, 1)
        d = np.minimum(d, np.hypot(x - ax - tt * vx, y - ay - tt * vy))
    return d


def shade_runes(p, n, t):
    """Flat inlay: light line in the centre, cyan body, defined deep-cyan border."""
    d = fork_distance(p[:, 0], p[:, 1]) / FORK_HALF
    col = ramp(d, [0.0, 0.18, 0.4, 0.62, 0.78, 1.0], [CYAN_CORE, CYAN_CORE, CYAN, CYAN, CYAN_DEEP, CYAN_DEEP])
    glow = 1.0 - 0.45 * smooth(0.62, 0.8, d)
    wall = t == FORK_WALL
    col[wall] = CYAN_DEEP
    glow[wall] = 0.5
    return col, glow


def shade_hilt(p, n, t):
    col = graphite(n)
    glow = np.zeros(len(t))
    y = p[:, 1]
    m = t == GRIP
    wrap = 0.5 + 0.5 * np.sin(y[m] * 11.0 + np.arctan2(p[m, 2], p[m, 0]) * 2.0)
    col[m] = graphite(n[m]) * (0.8 + 0.4 * wrap)[:, None]
    m = t == GRIP_RING
    col[m] = lit(n[m], GOLD_DARK, AMBER)
    m = t == POMMEL_CAP
    col[m] = lit(n[m], OCRE, GOLD_HI)
    m = (t == CLAW) | (t == ARM)
    col[m] = satin_gold(p[m], n[m])
    m = t == CLAW_EDGE                       # polished only on the edge facing the orb
    col[m] = lit(n[m], AMBER, GOLD_HI) * 1.05
    m = t == ARM_EDGE
    col[m] = lit(n[m], GOLD_DARK, AMBER)
    m = t == CHANNEL
    col[m] = CYAN * 0.8 + CYAN_CORE * 0.2
    glow[m] = 1.0
    m = t == CONDUIT
    col[m] = CYAN * 0.75 + CYAN_DEEP * 0.25
    glow[m] = 0.85
    m = t == CONDUIT_CORE
    col[m] = CYAN * 0.45 + CYAN_CORE * 0.55
    glow[m] = 1.0
    m = t == COLLAR
    col[m] = lit(n[m], GOLD_DARK, AMBER)
    m = t == COLLAR_LIP                      # polished rim around the energy outlet
    col[m] = lit(n[m], AMBER, GOLD_HI)
    # solar disc pommel
    r = np.hypot(p[:, 0], p[:, 1] - SUN_CENTER)
    m = t == SUN_RAY
    col[m] = ramp(r[m], [0.9, 1.4, 2.3], [AMBER_SHADOW, AMBER, GOLD_HI * 0.5 + AMBER * 0.5]) * (0.85 + 0.25 * np.clip(
        (n[m] @ pz.LIGHT) * 0.5 + 0.5, 0, 1))[:, None]
    m = t == SUN_RAY_BEVEL
    col[m] = lit(n[m], OCRE, GOLD_HI * 0.6 + AMBER * 0.4)
    m = t == SUN_DISK
    col[m] = lit(n[m], OCRE, AMBER)
    m = t == SUN_COLLAR
    col[m] = lit(n[m], OCRE, AMBER)
    m = t == SUN_CORE                        # luminous amber core, fixed discreet glow
    col[m] = ramp(r[m], [0.0, 0.3, 0.5], [GOLD_HI * 0.5 + EDGE_CORE * 0.5, AMBER, AMBER_SHADOW])
    glow[m] = 0.45 * (1 - smooth(0.3, 0.5, r[m]))
    return np.clip(col, 0, 1), glow


def shade_gem(p, n, t):
    c = p - np.array([0.0, GEM_CENTER, 0.0])
    r = np.linalg.norm(c, axis=1)
    d = c / np.maximum(r, 1e-6)[:, None]
    hot = np.array([0.0, 0.45, -0.89])          # brightest point: front, above the equator
    k = np.clip(d @ hot, -1, 1) * 0.5 + 0.5
    col = ramp(k, [0.0, 0.45, 0.8, 0.93, 1.0], [CYAN_DEEP, CYAN * 0.75, CYAN, CYAN_CORE, CYAN_CORE])
    return col, 0.75 + 0.25 * k


def paint(root):
    P, N, O, T = pz.rasterise(pz.gather(OBJECTS))
    R = pz.SIZE * pz.SS
    col = np.zeros((R, R, 3))
    glow = np.zeros((R, R))
    for oi, fn in enumerate((shade_blade, shade_runes, shade_hilt, shade_gem)):
        m = O == oi
        if m.any():
            c, g = fn(P[m], N[m], T[m])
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
    base = pz.dilate(base, 6)
    gl = pz.dilate(gl, 2)
    gl[gl[..., 3] == 0] = 0.0
    out = os.path.join(root, pz.OUT_DIR)
    pz.save_png(base, os.path.join(out, "solaris_sword.png"))
    pz.save_png(gl, os.path.join(out, "solaris_sword_glowmask.png"))
    return island.mean(), (gl[..., 3] > 0).mean()


if __name__ == "__main__":
    root = sys.argv[sys.argv.index("--") + 1] if "--" in sys.argv else ROOT
    print(paint(root))
