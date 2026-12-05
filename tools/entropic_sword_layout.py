"""Entropic Sword layout shared by the sculpt, paint, animation and check scripts (pure Python, no bpy).

All values are in .geo.json units (u): +Y toward the tip, -Z front, X across the blade, origin at the grip.
Design: docs/specs/entropic_sword_design.md. Task: docs/prompts/entropic_sword_blender.md.
"""
import math

import zionic_runes

NAME = "entropic_sword"

# ------------------------------------------------------------------ eye (guard centre)
EYE_C = 3.2                  # eye centre (y); eye_iris pivot
EYE_H = 1.4                  # hexagon half height: lids pivot at EYE_C +- EYE_H (4.6 and 1.8)
EYE_W = 2.3                  # hexagon half width (pointed side corners)
EYE_T = 1.25                 # half width of the flat top and bottom edges
EYE_K = (EYE_W - EYE_T) / EYE_H
SCLERA_Z0, SCLERA_ZB = 0.12, 0.62      # sclera |z| = Z0 at the rim, Z0 + ZB at the centre
RIM_D = 0.32                 # orbit rim width (outward offset of the eye hexagon)
RIM_Z = 0.66
IRIS_R = 0.68
IRIS_LOOK = 0.45             # sideways iris travel in the idle animation
LID_GAP_IN, LID_GAP_OUT = 0.13, 0.22   # lid inner / outer surface above the sclera
LID_TOP_PIVOT, LID_BOTTOM_PIVOT = EYE_C + EYE_H, EYE_C - EYE_H
LID_OPEN_SCALE = 0.08        # lids are squashed into a fold at the rim when open


def eye_rho(x, y):
    """Hexagon gauge of the eye: 0 at the centre, 1 on the eye outline."""
    dy = abs(y - EYE_C)
    return max(dy / EYE_H, (abs(x) + EYE_K * dy) / EYE_W)


def sclera_z(x, y):
    """|z| of the sclera surface (flat plateau in the middle so the iris can slide over it)."""
    r = min(1.0, eye_rho(x, y))
    return SCLERA_Z0 + SCLERA_ZB * math.sqrt(max(0.0, 1.0 - r ** 6))


# counter-clockwise hexagon, relative to (0, EYE_C)
EYE_HEX = ((EYE_W, 0.0), (EYE_T, EYE_H), (-EYE_T, EYE_H), (-EYE_W, 0.0), (-EYE_T, -EYE_H), (EYE_T, -EYE_H))

# ------------------------------------------------------------------ guard wings (x > 0, mirrored)
# Concave outline; the three last points run under the orbit rim so the root is buried in it.
WING = ((1.50, 4.62), (2.30, 5.05), (4.75, 7.45), (3.10, 4.50), (5.35, 3.00), (3.00, 2.40),
        (1.55, 1.78), (2.45, 3.20))
WING_FACE_Z, WING_INSET = 0.36, 0.16        # knife edge (z = 0) on the outline, like the shards

# ------------------------------------------------------------------ grip, chains, pommel
GRIP_R = 0.46
GRIP_Y0, GRIP_Y1 = -5.45, 1.5
COLLAR_TOP = (1.0, 1.75, 0.62)          # y0, y1, radius
COLLAR_BOTTOM = (-5.85, -5.15, 0.64)
CHAIN_Y0, CHAIN_Y1, CHAIN_TURNS = -4.85, 0.85, 4
CHAIN_LINK_HALF_LEN, CHAIN_LINK_HALF_W, CHAIN_WIRE = 0.31, 0.17, 0.055
CHAIN_PITCH = 0.36
POMMEL_C, POMMEL_R = -7.0, 1.3          # pommel_plasma pivot (0, -7, 0); empty plasma space framed by the claws
POMMEL_CORE_R = 0.3                     # only mesh of pommel_plasma: small white core (the plasma is VFX)
CLAW_A0, CLAW_A1 = 80.0, -50.0          # claw arc around the orb, degrees from +x

# ------------------------------------------------------------------ blade
# Spine = a small blade: half width SPINE_HALF by the guard, slight taper to SPINE_HALF_TOP at SPINE_TAPER, then a
# long sharp point ending at SPINE_Y1, just below shard_tip (y 22.30). Flat, knife edges; the vortex VFX glows on it.
SPINE_Y0, SPINE_Y1, SPINE_HALF, SPINE_T = 4.85, 22.2, 0.55, 0.11
SPINE_HALF_TOP, SPINE_TAPER = 0.46, 18.7
SPINE_EDGE = 0.22            # chamfer width of the knife edges (flat face |x| <= half - SPINE_EDGE)
BLADE_PIVOT_Y = 5.0
TIP_Y = 26.0
# spine UV rectangle (pixels, x0, y0, x1, y1, origin top-left): square texels, y 4.85..22.2 over the full height
SPINE_RECT = (4, 4, 36, 508)
SPINE_UV_Y = (SPINE_Y0, SPINE_Y1)
SPINE_UV_HALF = (SPINE_RECT[2] - SPINE_RECT[0]) / 2 * (SPINE_UV_Y[1] - SPINE_UV_Y[0]) / (SPINE_RECT[3] - SPINE_RECT[1])

# Shard section: flat faces at +-FACE_Z, chamfers meeting in a knife edge (z = 0) on the outline, no side wall.
SHARD_FACE_Z, SHARD_INSET = 0.24, 0.15
# ajuste 05: the fio shards moved out (inner edge |x| = SHARD_INNER_X) and grew 1.4x in width; their outer side
# rises with SHEAR (clears the guard wing spike, barbs lean toward the tip). The gap to the spine is now the inner
# plates (PLATES). shard_tip keeps its size: its apex is tip_vfx (y 26).
SHARD_INNER_X = 2.30
SHARD_SCALE_X, SHARD_SHEAR = 1.40, 0.45

# Outlines (x, y), any winding: broken, cutting blades. Each has an inner edge by the spine, a notch on the
# outer side and a barb pointing up and out (toward the tip). Asymmetric left/right as in the approved concept.
SHARDS = {
    "shard_l1": ((-2.30, 5.65), (-3.35, 6.42), (-4.05, 7.99), (-3.56, 8.12), (-4.40, 10.79), (-3.28, 9.69),
                 (-2.37, 9.68)),
    "shard_l2": ((-2.30, 10.20), (-3.56, 11.02), (-4.47, 13.08), (-3.84, 13.09), (-4.33, 15.46), (-3.14, 14.13),
                 (-2.37, 14.23)),
    "shard_l3": ((-2.30, 14.75), (-3.28, 15.39), (-4.19, 17.15), (-3.70, 17.33), (-4.12, 19.77), (-3.07, 18.55),
                 (-2.37, 18.58)),
    "shard_l4": ((-2.30, 19.20), (-3.28, 19.94), (-3.70, 21.33), (-3.14, 21.28), (-3.00, 22.77), (-2.30, 21.80)),
    "shard_r1": ((2.30, 5.60), (3.14, 6.08), (3.91, 7.42), (3.49, 7.49), (4.12, 9.02), (3.07, 8.10), (2.30, 7.95)),
    "shard_r2": ((2.30, 8.50), (3.63, 9.35), (4.47, 11.58), (3.84, 11.59), (4.40, 14.14), (3.21, 12.86),
                 (2.37, 12.88)),
    "shard_r3": ((2.37, 13.38), (3.84, 14.39), (4.33, 16.21), (3.77, 16.21), (4.05, 18.59), (3.00, 17.42),
                 (2.30, 17.45)),
    "shard_r4": ((2.30, 18.10), (3.49, 18.89), (3.84, 20.29), (3.28, 20.29), (3.35, 22.22), (2.72, 21.39),
                 (2.30, 21.55)),
    "shard_tip": ((0.00, TIP_Y), (-0.85, 23.50), (-0.40, 22.95), (-0.25, 22.30), (0.30, 22.55), (0.45, 23.05),
                  (0.90, 23.40)),
}
SHARD_ORDER = ("shard_tip", "shard_l1", "shard_l2", "shard_l3", "shard_l4",
               "shard_r1", "shard_r2", "shard_r3", "shard_r4")
# Extra pieces of the shattered blade (art task "runas oficiais e fragmentos"): loose chips around the nine approved
# shards, which keep their shape and position. Each chip is its own bone (parent blade_core) and breathes, collapses
# and bursts like the shards. ajuste 05: twelve chips, larger (rune half width >= 0.3). Three sharp outline families (barb toward the tip, small outer notch), sized so that the
# rune frame keeps a half width >= 0.2; placed outside the shards with a gap >= PIECE_GAP.
# CHIP_Z: depth of the chip centre plane (shards sit at z = 0).
# Manual edit (user, artifacts/blender/entropic_sword.blend, 2026-12-04): only chip_l5, chip_l6, chip_r4, chip_r5 remain,
# moved and turned by hand (chip_l5 -34.5 deg beside the left wing, chip_r4 ~176 deg beside the right wing). The
# outlines below are the user's object transforms baked into 2D; do not re-fit them.
CHIPS = {
    "chip_l5": ((-3.832, 4.727), (-4.644, 4.303), (-6.211, 5.277), (-5.979, 5.521), (-6.738, 6.273), (-4.954, 6.201)),
    "chip_l6": ((-1.261, 20.744), (-1.981, 22.084), (-1.531, 22.404), (-1.691, 23.414), (-0.381, 22.194),
                (-0.511, 21.194)),
    "chip_r4": ((5.031, 6.654), (4.358, 5.273), (4.866, 4.888), (4.773, 3.809), (6.080, 5.015), (5.862, 6.102)),
    "chip_r5": ((1.184, 20.760), (2.514, 22.210), (2.144, 22.340), (2.514, 23.820), (1.604, 22.980), (0.864, 22.880)),
}
CHIP_ORDER = tuple(CHIPS)
CHIP_Z = {"chip_l5": -0.117, "chip_l6": 0.060, "chip_r4": -0.100, "chip_r5": 0.080}

# ajuste 05: inner plates between the spine (half width 0.55) and the fio shards. Black, no neon edge, one official
# rune each; same knife-edged section as the shards. Inner edge |x| = PLATE_INNER_X keeps clear of the spine even at
# the suction scale S_MIN 0.75 (0.85 * 0.75 = 0.64 > 0.55). Prefix plate_ so the VFX can treat them apart.
PLATE_INNER_X = 0.85
PLATES = {
    "plate_l1": ((-0.850, 5.853), (-1.430, 6.063), (-1.950, 6.483), (-1.950, 8.583), (-1.630, 9.353),
                 (-1.280, 8.863), (-0.850, 9.143)),
    "plate_l2": ((-0.850, 9.750), (-1.430, 9.970), (-1.950, 10.420), (-1.950, 12.640), (-1.630, 13.450),
                 (-1.280, 12.930), (-0.850, 13.230)),
    "plate_l3": ((-0.850, 17.080), (-1.430, 17.290), (-1.950, 17.710), (-1.950, 19.810), (-1.630, 20.580),
                 (-1.280, 20.090), (-0.850, 20.370)),
    "plate_l4": ((-0.850, 13.794), (-1.430, 13.964), (-1.950, 14.294), (-1.950, 15.974), (-1.630, 16.594),
                 (-1.280, 16.204), (-0.850, 16.424)),
    "plate_r1": ((0.850, 5.342), (1.430, 5.532), (1.950, 5.902), (1.950, 7.762), (1.630, 8.442), (1.280, 8.012),
                 (0.850, 8.252)),
    "plate_r2": ((0.850, 8.993), (1.430, 9.213), (1.950, 9.663), (1.950, 11.883), (1.630, 12.693), (1.280, 12.173),
                 (0.850, 12.473)),
    "plate_r3": ((0.850, 13.450), (1.430, 13.670), (1.950, 14.120), (1.950, 16.340), (1.630, 17.150),
                 (1.280, 16.630), (0.850, 16.930)),
    "plate_r4": ((0.850, 17.855), (1.430, 18.025), (1.950, 18.355), (1.950, 20.035), (1.630, 20.655),
                 (1.280, 20.265), (0.850, 20.485)),
}
PLATE_ORDER = tuple(PLATES)
# Manual edit (2026-12-04): plates shifted in y by the user; plate_l3 and plate_l4 traded heights (names kept).
SHARDS.update(CHIPS)
SHARDS.update(PLATES)
PIECE_ORDER = SHARD_ORDER + PLATE_ORDER + CHIP_ORDER   # every bone with a mesh piece, a rune and the shard animation
PIECE_GAP = 0.30             # min xy gap between pieces at rest (breathing moves each one up to 0.16 outward)


def piece_z(name):
    return CHIP_Z.get(name, 0.0)


# one neon rune per piece (official Entropic chain, tools/zionic_runes.py), framed by rune_frame()
RUNE_MARGIN = 0.05           # clearance between the rune and the chamfer (inset face border)
RUNE_ASPECT = 1.5            # rune ellipse: half height = RUNE_ASPECT * half width


def ccw(poly):
    a = sum(x0 * y1 - x1 * y0 for (x0, y0), (x1, y1) in zip(poly, poly[1:] + poly[:1]))
    return list(poly) if a > 0 else list(reversed(poly))


def centroid(poly):
    poly = ccw(poly)
    a = cx = cy = 0.0
    for (x0, y0), (x1, y1) in zip(poly, poly[1:] + poly[:1]):
        c = x0 * y1 - x1 * y0
        a += c
        cx += (x0 + x1) * c
        cy += (y0 + y1) * c
    return cx / (3 * a), cy / (3 * a)


def shard_pivot(name):
    x, y = centroid(SHARDS[name])
    return (round(x, 3), round(y, 3), piece_z(name))


# Rune of each piece, frozen at the manual edit (2026-12-04): every remaining piece keeps the rune it had in ajuste 05
# (official Entropic chain). The chain is NOT redistributed by position, so after the user's moves the guard-to-tip
# order no longer follows 1 2 3 4 exactly.
RUNE_OF = {
    "shard_tip": "NUL-VRAK",
    "shard_l1": "ERO-SYK",
    "shard_l2": "KAOS-RYN",
    "shard_l3": "VEX-MOR",
    "shard_l4": "NUL-VRAK",
    "shard_r1": "KAOS-RYN",
    "shard_r2": "ERO-SYK",
    "shard_r3": "NUL-VRAK",
    "shard_r4": "VEX-MOR",
    "plate_l1": "NUL-VRAK",
    "plate_l2": "VEX-MOR",
    "plate_l3": "KAOS-RYN",
    "plate_l4": "ERO-SYK",
    "plate_r1": "VEX-MOR",
    "plate_r2": "NUL-VRAK",
    "plate_r3": "VEX-MOR",
    "plate_r4": "NUL-VRAK",
    "chip_l5": "VEX-MOR",
    "chip_l6": "ERO-SYK",
    "chip_r4": "ERO-SYK",
    "chip_r5": "KAOS-RYN",
}


def rune_name(name):
    """Official Entropic rune of a piece (frozen assignment, RUNE_OF)."""
    return RUNE_OF[name]


def inset(poly, d, max_miter=3.0):
    """Miter offset of a CCW polygon by d toward its inside (works for the mildly concave wing too)."""
    n = len(poly)
    out = []
    for i in range(n):
        p0, p1, p2 = poly[i - 1], poly[i], poly[(i + 1) % n]
        e0 = (p1[0] - p0[0], p1[1] - p0[1])
        e1 = (p2[0] - p1[0], p2[1] - p1[1])
        l0, l1 = math.hypot(*e0), math.hypot(*e1)
        n0 = (-e0[1] / l0, e0[0] / l0)        # inward normal of a CCW edge
        n1 = (-e1[1] / l1, e1[0] / l1)
        m = (n0[0] + n1[0], n0[1] + n1[1])
        dot = n0[0] * n1[0] + n0[1] * n1[1]
        k = d / max(1.0 + dot, 2.0 / max_miter ** 2)
        out.append((p1[0] + m[0] * k, p1[1] + m[1] * k))
    return out


def offset_out(poly, d):
    return inset(poly, -d)


def spine_half(y):
    """Half width of the spine blade at height y."""
    if y <= SPINE_TAPER:
        return SPINE_HALF + (SPINE_HALF_TOP - SPINE_HALF) * (y - SPINE_Y0) / (SPINE_TAPER - SPINE_Y0)
    t = min(1.0, (y - SPINE_TAPER) / (SPINE_Y1 - SPINE_TAPER))
    return SPINE_HALF_TOP * (1.0 - t) ** 1.15


SPINE_OUTLINE = tuple((round(spine_half(y), 3), y) for y in
                      (SPINE_Y0, SPINE_TAPER, 19.6, 20.4, 21.1, 21.7, SPINE_Y1))   # right half; mirror for the left


def inside(poly, x, y):
    c = False
    for (x0, y0), (x1, y1) in zip(poly, poly[1:] + poly[:1]):
        if (y0 > y) != (y1 > y) and x < x0 + (y - y0) * (x1 - x0) / (y1 - y0):
            c = not c
    return c


_RUNE_CACHE = {}


def rune_frame(name):
    """(cx, cy, rx, ry): largest ellipse of aspect RUNE_ASPECT inside the shard face, RUNE_MARGIN from the edge."""
    if name in _RUNE_CACHE:
        return _RUNE_CACHE[name]
    poly = inset(ccw(SHARDS[name]), SHARD_INSET + RUNE_MARGIN)
    ring = [(math.cos(2 * math.pi * i / 32), math.sin(2 * math.pi * i / 32)) for i in range(32)]

    def fits(cx, cy, r):
        return all(inside(poly, cx + r * a, cy + RUNE_ASPECT * r * b) for a, b in ring)

    xs, ys = [p[0] for p in poly], [p[1] for p in poly]
    gx, gy = centroid(poly)
    cands = []
    step = max(0.04, min(max(xs) - min(xs), max(ys) - min(ys)) / 24)   # ajuste 05: coarser on the big pieces
    for i in range(int((max(xs) - min(xs)) / step) + 1):
        for j in range(int((max(ys) - min(ys)) / step) + 1):
            cx, cy = min(xs) + i * step, min(ys) + j * step
            if not fits(cx, cy, 0.05):
                continue
            lo, hi = 0.05, 1.5
            while hi - lo > 0.004:
                mid = (lo + hi) / 2
                lo, hi = (mid, hi) if fits(cx, cy, mid) else (lo, mid)
            cands.append((cx, cy, lo))
    rmax = max(c[2] for c in cands)
    # centred: among the near-largest frames (>= 85 % of the maximum), the one closest to the face centroid
    best = min((c for c in cands if c[2] >= 0.85 * rmax), key=lambda c: math.hypot(c[0] - gx, c[1] - gy))
    cx, cy, r = best
    _RUNE_CACHE[name] = (round(cx, 3), round(cy, 3), round(r, 3), round(RUNE_ASPECT * r, 3))
    return _RUNE_CACHE[name]


# Piece UV (shards and chips): front projection (x -> u, y -> v); front, back and both chamfers of a piece share one
# island, all at one scale SHARD_UV_K (px per unit), shelf-packed into SHARD_RECTS.
# Rune decals: each piece also carries a thin polygon over both faces (same colour and normal as the face) around its
# rune frame, with its own island at the higher scale RUNE_UV_K in RUNE_RECTS: the rune stays readable on small chips.
# The rune is painted only on the decal island (rune_uv_px); the face island (shard_uv_px) stays plain dark glass.
# ajuste 05: 29 larger pieces. RECT_REST (sculpt) shrank to 320 px; the runes get the tall right column, the shard
# and chip faces the strip under RECT_REST; the plates (uniform black, no neon edge) share one tiny island.
SHARD_RECTS = ((40, 328, 360, 476), (150, 480, 360, 508))
RUNE_RECTS = ((364, 4, 508, 508),)
PLATE_FACE_RECT = (40, 480, 46, 508)
SHARD_UV_PAD = 3
RUNE_DECAL_SCALE = 1.06      # decal polygon = rune ellipse scaled by this (covers the stroke halo)
RUNE_DECAL_SIDES = 16


def shard_bbox(name):
    xs, ys = [p[0] for p in SHARDS[name]], [p[1] for p in SHARDS[name]]
    return min(xs), min(ys), max(xs), max(ys)


def _shelf(sizes, rects, pad):
    """Shelf-pack {name: (w, h)} px into rects (tallest first). Returns {name: (x0, y0, x1, y1)} or None."""
    order = sorted(sizes, key=lambda n: (-sizes[n][1], n))
    out, ri = {}, 0
    x0, y0, x1, y1 = rects[0]
    px, py, row_h = x0 + pad, y0 + pad, 0.0
    for n in order:
        w, h = sizes[n]
        if px + w > x1 - pad:
            px, py, row_h = x0 + pad, py + row_h + pad, 0.0
        while py + h > y1 - pad or px + w > x1 - pad:
            ri += 1
            if ri == len(rects):
                return None
            x0, y0, x1, y1 = rects[ri]
            px, py, row_h = x0 + pad, y0 + pad, 0.0
        out[n] = (px, py, px + w, py + h)
        px += w + pad
        row_h = max(row_h, h)
    return out


def _best_pack(dims, rects, pad):
    """Largest scale (0.5 px/u steps) at which the unit-size boxes dims fit rects."""
    k = 120.0
    while k > 1:
        packed = _shelf({n: (w * k, h * k) for n, (w, h) in dims.items()}, rects, pad)
        if packed:
            return k, packed
        k -= 0.5
    raise ValueError("pieces do not fit")


def rune_decal_box(name):
    cx, cy, rx, ry = rune_frame(name)
    s = RUNE_DECAL_SCALE / math.cos(math.pi / RUNE_DECAL_SIDES)
    return cx - s * rx, cy - s * ry, cx + s * rx, cy + s * ry


def rune_decal(name):
    """Decal polygon (CCW) circumscribing the rune ellipse scaled by RUNE_DECAL_SCALE."""
    cx, cy, rx, ry = rune_frame(name)
    s = RUNE_DECAL_SCALE / math.cos(math.pi / RUNE_DECAL_SIDES)
    return [(cx + s * rx * math.cos(2 * math.pi * (i + 0.5) / RUNE_DECAL_SIDES),
             cy + s * ry * math.sin(2 * math.pi * (i + 0.5) / RUNE_DECAL_SIDES)) for i in range(RUNE_DECAL_SIDES)]


SHARD_UV_K, SHARD_UV_RECTS = _best_pack(
    {n: (shard_bbox(n)[2] - shard_bbox(n)[0], shard_bbox(n)[3] - shard_bbox(n)[1]) for n in PIECE_ORDER
     if n not in PLATES}, SHARD_RECTS, SHARD_UV_PAD)
SHARD_UV_RECTS.update({n: PLATE_FACE_RECT for n in PLATE_ORDER})   # overlapping on purpose: plain black
RUNE_UV_K, RUNE_UV_RECTS = _best_pack(
    {n: (rune_decal_box(n)[2] - rune_decal_box(n)[0], rune_decal_box(n)[3] - rune_decal_box(n)[1]) for n in PIECE_ORDER},
    RUNE_RECTS, SHARD_UV_PAD)


def shard_uv_px(name, x, y):
    """Atlas pixel (origin top-left) of the model point (x, y) on a shard face."""
    bx0, by0, bx1, by1 = shard_bbox(name)
    rx0, ry0 = SHARD_UV_RECTS[name][:2]
    return rx0 + (x - bx0) * SHARD_UV_K, ry0 + (by1 - y) * SHARD_UV_K



def rune_uv_px(name, x, y):
    """Atlas pixel (origin top-left) of the model point (x, y) on the rune decal of a piece."""
    bx0, by0, bx1, by1 = rune_decal_box(name)
    rx0, ry0 = RUNE_UV_RECTS[name][:2]
    return rx0 + (x - bx0) * RUNE_UV_K, ry0 + (by1 - y) * RUNE_UV_K
