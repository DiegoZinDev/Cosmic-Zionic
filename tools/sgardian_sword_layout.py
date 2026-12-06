"""Sgardian Sword layout shared by the sculpt, paint, animation and check scripts (pure Python, no bpy).

Units are .geo.json units (1 u = 1/16 block), +Y toward the tip, origin on the grip axis.
Design: docs/specs/sgardian_sword_design.md. Task: docs/prompts/sgardian_sword_blender.md.
Contours come from docs/specs/sgardian_concept/gerar_preview_v7.py (OUTER, INNER, OUT_UP, WIN_UP, WIN_LO, OUT_LO,
shard_polys, pommel claws) converted with the design scale: x = px / 23.3, y = (612 - py) / 23.3 + 2.5.
"""
import math

import zionic_runes

NAME = "sgardian_sword"
PX = 23.3                     # concept pixels per unit
GUARD_PY = 612                # concept guard centre (black hole)


def from_px(x, py):
    """Concept offset from the axis (px) and concept row (py) -> model units."""
    return x / PX, (GUARD_PY - py) / PX + 2.5


def bezier(p0, p1, p2, p3, n):
    out = []
    for i in range(n + 1):
        u = i / n
        a, b, c, e = (1 - u) ** 3, 3 * u * (1 - u) ** 2, 3 * u * u * (1 - u), u ** 3
        out.append((a * p0[0] + b * p1[0] + c * p2[0] + e * p3[0], a * p0[1] + b * p1[1] + c * p2[1] + e * p3[1]))
    return out


def catmull(points, n_per):
    """Centripetal-free uniform Catmull-Rom through points (end points repeated), n_per samples per span."""
    p = [points[0]] + list(points) + [points[-1]]
    out = []
    for i in range(1, len(p) - 2):
        p0, p1, p2, p3 = p[i - 1], p[i], p[i + 1], p[i + 2]
        for k in range(n_per):
            t = k / n_per
            t2, t3 = t * t, t * t * t
            out.append(tuple(0.5 * (2 * p1[j] + (-p0[j] + p2[j]) * t + (2 * p0[j] - 5 * p1[j] + 4 * p2[j] - p3[j]) * t2
                                    + (-p0[j] + 3 * p1[j] - 3 * p2[j] + p3[j]) * t3) for j in range(2)))
    out.append(points[-1])
    return out


def resample(poly, n):
    """n + 1 points evenly spaced by arc length along an open polyline."""
    seg = [math.dist(a, b) for a, b in zip(poly, poly[1:])]
    total = sum(seg)
    out, i, acc = [], 0, 0.0
    for k in range(n + 1):
        s = total * k / n
        while i < len(seg) - 1 and acc + seg[i] < s:
            acc += seg[i]
            i += 1
        f = 0.0 if seg[i] == 0 else min(1.0, (s - acc) / seg[i])
        a, b = poly[i], poly[i + 1]
        out.append((a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f))
    return out


def _units(seq):
    return [from_px(x, y) for x, y in seq]


# ------------------------------------------------------------------ blade window frame (blade_core)
# Right half of the silhouette, offsets from the axis in concept pixels. The blade edge flows into the arm in one
# continuous curve (no corner): the straight part is a Catmull-Rom spline that ends on the tangent of OUT_UP / WIN_UP.
TIP_Y = from_px(0, 18)[1]                         # 28.0: blade tip
_BLADE_OUT_PX = [(0, 18), (31, 80), (49, 150), (54, 300), (53.2, 380), (51.6, 415)]
_BLADE_WIN_PX = [(0, 70), (18, 118), (27, 190), (31, 320), (29.9, 390), (29.4, 418)]
_OUT_UP_PX = ((51.6, 415), (54, 500), (82, 566), (198, 512))
_WIN_UP_PX = ((29.4, 418), (30, 520), (82, 580), (174, 529))
_WIN_LO_PX = ((2, 508), (40, 540), (108, 616), (174, 529))
_OUT_LO_PX = ((10, 546), (50, 580), (146, 638), (198, 512))
WIN_BOTTOM = (0.0, 6.0)        # centre of the window's lower V (concept INNER bottom (0, 530) -> y 6.02)
OUT_BOTTOM = (0.0, 5.12)       # centre of the frame's lower V, above the black hole

# Rib counts per span of each half; outer and window contours are sampled with the same counts so ribs pair up.
N_BLADE, N_ARM_UP, N_ARM_LO = 30, 30, 26


def _blade_span(px_points):
    pts = _units(px_points)
    return resample(catmull(pts, 10), N_BLADE)


def _span(ctrl, n, reverse=False):
    pts = _units(bezier(*ctrl, 80))
    if reverse:
        pts = pts[::-1]
    return resample(pts, n)


def _lower_curve(ctrl, bottom, x_min):
    """Arm tip -> lower V at the axis: the concept curve reversed (points with x < x_min dropped), closed onto the
    axis bottom point. x decreases monotonically along it."""
    return [p for p in _units(bezier(*ctrl, 80))[::-1] if p[0] >= x_min] + [bottom]


def _at_x(poly, x):
    """Point of a polyline whose x decreases monotonically, at abscissa x."""
    for a, b in zip(poly, poly[1:]):
        if b[0] <= x <= a[0]:
            f = 0.0 if a[0] == b[0] else (a[0] - x) / (a[0] - b[0])
            return (a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f)
    return poly[-1] if x < poly[-1][0] else poly[0]


# Lower arm: the window's lower curve meets the blade window in a V at the axis (union of INNER and WING_WINDOW in
# the concept), so the concept WIN_LO is cut where it crosses INNER (x ~ 0.5) and closed onto WIN_BOTTOM.
_OUT_LO = _lower_curve(_OUT_LO_PX, OUT_BOTTOM, 0.0)
_WIN_LO = _lower_curve(_WIN_LO_PX, WIN_BOTTOM, 0.5)


def right_outer():
    """Right half of the outer silhouette: tip -> blade edge -> upper arm -> arm tip -> lower arm -> axis bottom."""
    blade = _blade_span(_BLADE_OUT_PX)
    up = _span(_OUT_UP_PX, N_ARM_UP)
    lo = resample(_OUT_LO, N_ARM_LO)
    return blade + up[1:] + lo[1:]


def right_window():
    """Right half of the open window, sampled like right_outer so rib i joins window[i] to outer[i].

    Lower arm ribs pair by the same fraction of the distance to the axis (x / arm tip x), so they cross the band."""
    blade = _blade_span(_BLADE_WIN_PX)
    up = _span(_WIN_UP_PX, N_ARM_UP)
    k = _WIN_LO[0][0] / _OUT_LO[0][0]
    lo = [_at_x(_WIN_LO, x * k) for x, _ in resample(_OUT_LO, N_ARM_LO)]
    return blade + up[1:] + lo[1:]


def full_loop(right):
    """Closed loop (CCW seen from +z... i.e. from the front) from the right half: right half + mirrored left half."""
    left = [(-x, y) for x, y in reversed(right[1:-1])]
    return list(right) + left


# Cross-section of the frame along each rib, from the window lip (f = 0) to the cutting edge (f = 1):
# (f, half thickness z). The lip wall and the edge wall are vertical; facets between them are flat (real chamfers).
# Ajuste 07 ("lâmina planificada"): the crest went from |z| 0.50 to 0.84 and every chamfer is steeper (inner slope 30
# degrees, outer bevel 45, edge bevel 58), so each facet catches light at its own angle. Same five keys, so the
# triangle count is unchanged; the lip (f = 0, |z| 0.30) keeps the window's free depth for the universe layers.
FRAME_PROFILE = ((0.0, 0.30), (0.10, 0.54), (0.40, 0.84), (0.78, 0.46), (1.0, 0.12))
VOID_Z = 0.0                  # blade_void plane: middle of the thickness, double faced
VOID_GAP = 0.004              # its two faces sit at +-VOID_GAP
VOID_INSET = 0.02             # the void plane slides this far under the lip wall (no light leak at the border)
FREE_DEPTH = (0.02, 0.28)     # free |z| range between blade_void and each face for the universe layers (VFX)

# ------------------------------------------------------------------ flame margin (ajuste 07, zionic-fx SgardianFlame)
# The flame touches the blade from outside and never covers the cutting edge: every flame vertex stays outside the
# outer contour pushed FLAME_GAP outward (SgardianVfxRegression requires at least 0.02 at every instant).
FLAME_GAP = 0.05


def flame_edge():
    """Blade edge and upper edge of the large arm (tip -> arm tip) pushed FLAME_GAP outward, right half."""
    n = N_BLADE + N_ARM_UP + 1
    edge = inset(full_loop(right_outer()), FLAME_GAP)[:n]     # the loop runs clockwise: +d moves outward
    return [(0.0, edge[0][1])] + edge[1:]

# ------------------------------------------------------------------ runes: 14 = 7 per side along the edge
RUNE_ROWS_PX = (492, 434, 376, 318, 260, 202, 142)          # guard to tip (concept rune_contour)
RUNE_HALF = (0.36, 0.44)      # (sx, sy) of each rune frame on the band
RUNE_STROKE = 0.045           # half width of the amber stroke core (model units, >= 1.8 texels)
RUNE_GROOVE = 0.030           # groove bevel width around the stroke (shadow / light, no dark backing)
RUNE_CHAIN = zionic_runes.chain("sgardian", len(RUNE_ROWS_PX))


def _band_mid_at(y, outer, window):
    """x of the frame band centre at height y (right side, blade part)."""
    def x_at(poly):
        best = None
        for (x0, y0), (x1, y1) in zip(poly, poly[1:]):
            if min(y0, y1) <= y <= max(y0, y1) and y0 != y1:
                x = x0 + (x1 - x0) * (y - y0) / (y1 - y0)
                best = x if best is None else min(best, x)
        return best
    return 0.5 * (x_at(outer) + x_at(window))


def rune_frames():
    """[(name, (cx, cy, sx, sy))] for both sides, guard to tip, right side first at each row."""
    outer = right_outer()[:N_BLADE + N_ARM_UP + 1]
    window = right_window()[:N_BLADE + N_ARM_UP + 1]
    out = []
    for name, py in zip(RUNE_CHAIN, RUNE_ROWS_PX):
        y = from_px(0, py)[1]
        x = _band_mid_at(y, outer, window)
        for side in (1, -1):
            out.append((name, (round(side * x, 4), round(y, 4), RUNE_HALF[0], RUNE_HALF[1])))
    return out


# ------------------------------------------------------------------ plates and seams (ajuste 06)
# Reference: Refs Design, Narrativo e Animações/design/sgardian/lamina_divisorias_2026-12-05.png. The frame band is
# made of plates split by thin dark seams (ajuste 07 removed the gold rivets). Silhouette, window and FRAME_PROFILE at
# the lip (f = 0) and the cutting edge (f = 1) do not change: only interior facet vertices move in |z|.
# Seams of the right half (the left half is the mirror): (y on the outer contour, y on the window lip, reach).
# reach 1 crosses the whole band; reach < 1 is a short notch from the outer contour that dies before the lip.
# The first full seam closes the tip cap, the second separates the next plate; it runs at 45 degrees so it clears
# the top rune (AET-VORR, y 22.67). Notches sit 0.63 above runes 2 to 6.
SEAM_FULL = ((25.7, 24.2), (22.35, 21.45))
SEAM_NOTCH_Y = (10.77, 13.26, 15.75, 18.24, 20.73)        # rune y + 0.63 (runes 2 to 6)
SEAM_NOTCH_RISE = 0.15        # outer end of a notch sits this much higher than its inner end
SEAM_NOTCH_REACH = 0.36       # painted fraction of the band (outer third); notches are texture only (see TRI_CEILING)
SEAM_HALF = 0.025             # half width of the V groove (u)
SEAM_DEPTH = 0.05             # groove depth below the facets (u)
PLATE_STEP = 0.03             # plate between the two full seams stands this much higher (|z|) than its neighbours
# Tip cap (ajuste 08, "essa ponta da espada está muito grossa"): a small ridge on the axis that tapers from the body
# crest at the cap seam down to the cutting-edge thickness at the vertex. Only |z| changes: outline untouched.
TIP_CREST = 0.84              # ridge |z| where the cap starts (lip end of the cap seam): same as the body crest
TIP_POINT = 0.14              # ridge |z| at the vertex: order of the cutting edge (FRAME_PROFILE[-1], 0.12)
TIP_TAPER = 1.3               # exponent of the taper along y (> 1 drops faster right after the seam: slim, sharp point)
TIP_SLOPE = 0.8               # fraction of (ridge - edge) lost from the axis to the outer contour (inclined halves)


def tip_crest(ax, y, xo):
    """Target |z| of a tip-cap facet at (|x|, y); xo is the outer contour half width at y."""
    y0 = SEAM_FULL[0][1]
    s = min(1.0, max(0.0, (y - y0) / (TIP_Y - y0)))
    ridge = TIP_POINT + (TIP_CREST - TIP_POINT) * (1.0 - s) ** TIP_TAPER
    edge = FRAME_PROFILE[-1][1]
    return edge + (ridge - edge) * (1.0 - TIP_SLOPE * min(1.0, ax / max(xo, 1e-3)))

# Triangle ceiling of this mesh: zionic-fx SgardianVfxRegression requires 2 x base vertices + effects < 138 232 with
# 4 OBJ vertices per triangle. Effects were 29 780 vertices after ajuste 06 (the rune quads are read from this mesh,
# so they move with it): (138 231 - 29 780) / 8 = 13 556, kept at 13 550 for a small margin.
# Measured costs: each full seam side (3 cuts) ~78 triangles, each notch side ~26, each rivet dome 24 per face.
TRI_CEILING = 13550


def _x_at(poly, y):
    best = None
    for (x0, y0), (x1, y1) in zip(poly, poly[1:]):
        if min(y0, y1) <= y <= max(y0, y1) and y0 != y1:
            x = x0 + (x1 - x0) * (y - y0) / (y1 - y0)
            best = x if best is None else min(best, x)
    return best


def _blade_contours():
    return right_outer()[:N_BLADE + N_ARM_UP + 1], right_window()[:N_BLADE + N_ARM_UP + 1]


def seams():
    """Right-half seams: [(outer point, lip point, reach)] in model units. A notch's lip point is where its line would
    reach the lip; only `reach` of it is painted (and only the cutting-edge strip is grooved in the mesh)."""
    outer, window = _blade_contours()
    out = [((_x_at(outer, yo), yo), (_x_at(window, yl), yl), 1.0) for yo, yl in SEAM_FULL]
    for y in SEAM_NOTCH_Y:
        yo, yl = y + SEAM_NOTCH_RISE * 0.5, y - SEAM_NOTCH_RISE * 0.5 / SEAM_NOTCH_REACH
        out.append(((_x_at(outer, yo), yo), (_x_at(window, yl), yl), SEAM_NOTCH_REACH))
    return out


def seam_side(seam, ax, y):
    """Signed distance of (|x|, y) to the seam's full line, positive on the tip side."""
    (xo, yo), (xl, yl), _ = seam
    dx, dy = xl - xo, yl - yo
    # the outer point lies right of the lip point (dx < 0), so the left normal (-dy, dx) points down; flip it
    return (dy * (ax - xo) - dx * (y - yo)) / math.hypot(dx, dy)


def plate_index(ax, y):
    """Plate of a band point: 0 = tip cap, then one more for every seam line (extended) above it."""
    return sum(1 for s in seams() if seam_side(s, ax, y) < 0)



# ------------------------------------------------------------------ hilt_group (grip, collars, junction, pommel cap)
GRIP_TOP, GRIP_BOTTOM = from_px(0, 642)[1], from_px(0, 774)[1]       # 1.21 .. -4.45
GRIP_R, GRIP_R_MID = 0.32, 0.25                                       # cosmic glass core radius (ends, middle)
COLLARS = ((GRIP_TOP - 0.08, 0.60), ((GRIP_TOP + GRIP_BOTTOM) / 2, 0.45), (GRIP_BOTTOM + 0.08, 0.60))  # (y, radius)
COLLAR_H = 0.24               # half height of each crystal collar
STEM_R = 0.17                 # seat stem: from the grip up to the black hole centre (nothing reaches the blade)
CAP_TOP, CAP_TIP = GRIP_BOTTOM - 0.1, from_px(0, 820 - 31.8)[1]       # downward crystal under the last collar
NECK_R = 0.09                 # thin neck from the cap tip into the pommel core

# ------------------------------------------------------------------ black hole and rings
BH_C = (0.0, 2.5, 0.0)        # black_hole pivot and centre of both rings
BH_R = 1.0                    # opaque black sphere
DISK_R0, DISK_R1 = 1.12, 1.55  # accretion disk (thin, almost horizontal)
DISK_TILT = 14.0              # disk tilt toward the viewer (degrees about X)
DISK_HALF = 0.035

# Orbits chosen by a clearance search (scratch script, 2026-12-04): along both whole orbits the ring tube and its
# planet keep >= 0.14 u from the frame, the shards, the black hole, the disk, the stem, the top collar and the other
# ring (tools/check_sgardian_sword.py checks MIN_GAP over the idle cycle). The concept's 3.5 u rings would cut the
# frame and the shards in 3D, so the orbits are smaller and steeper than the 2D sketch.
RING_TUBE = 0.075
RING_TILT = 74.0              # ring plane leaves the blade plane by this angle (concept ellipse ratio ~0.28)
RINGS = {                     # bone: (lean in the blade plane (deg), orbit radius, planet radius, planet phase (deg))
    "ring_amber": (-35.0, 1.95, 0.17, 30.0),
    "ring_rose": (35.0, 2.4, 0.17, 210.0),
}
RING_COLORS = {"ring_amber": "#FFB300", "ring_rose": "#FFBEFF"}


def ring_axes(name):
    """(u, v, n): orthonormal ring basis in model space. The ring is c + R (u cos a + v sin a); n is its normal.

    u lies in the blade plane along the lean direction (line of nodes), v leaves the plane by RING_TILT."""
    lean = math.radians(RINGS[name][0])
    tilt = math.radians(RING_TILT)
    u = (math.cos(lean), math.sin(lean), 0.0)
    w = (-math.sin(lean), math.cos(lean), 0.0)              # in-plane perpendicular
    v = (w[0] * math.cos(tilt), w[1] * math.cos(tilt), math.sin(tilt))
    n = (u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0])
    return u, v, n


def ring_point(name, a_deg, radius=None):
    u, v, _ = ring_axes(name)
    a = math.radians(a_deg)
    radius = RINGS[name][1] if radius is None else radius
    return tuple(BH_C[i] + radius * (u[i] * math.cos(a) + v[i] * math.sin(a)) for i in range(3))


# ------------------------------------------------------------------ guard shards (floating, below the arms)
_SHARD_PX = [(54, 12), (110, 10), (152, 56), (92, 38), (56, 34)]     # concept lower shard (offset from the guard)
SHARD_HALF = 0.26             # half thickness at the centre ridge
SHARD_EDGE = 0.06             # half thickness at the rim
SHARD_INSET = 0.16            # facet border width (the galaxy window is painted inside it)


def shard_poly(side):
    pts = [(side * x / PX, 2.5 - y / PX) for x, y in _SHARD_PX]
    return pts if side > 0 else pts[::-1]


def ccw(poly):
    a = sum(x0 * y1 - x1 * y0 for (x0, y0), (x1, y1) in zip(poly, poly[1:] + poly[:1]))
    return list(poly) if a > 0 else list(reversed(poly))


def inset(poly, d, max_miter=3.0):
    """Miter offset of a CCW polygon by d toward its inside (same as tools/entropic_sword_layout.py)."""
    n = len(poly)
    out = []
    for i in range(n):
        p0, p1, p2 = poly[i - 1], poly[i], poly[(i + 1) % n]
        e0 = (p1[0] - p0[0], p1[1] - p0[1])
        e1 = (p2[0] - p1[0], p2[1] - p1[1])
        l0, l1 = math.hypot(*e0), math.hypot(*e1)
        n0 = (-e0[1] / l0, e0[0] / l0)
        n1 = (-e1[1] / l1, e1[0] / l1)
        m = (n0[0] + n1[0], n0[1] + n1[1])
        dot = n0[0] * n1[0] + n0[1] * n1[1]
        k = d / max(1.0 + dot, 2.0 / max_miter ** 2)
        out.append((p1[0] + m[0] * k, p1[1] + m[1] * k))
    return out


def centroid(poly):
    a = cx = cy = 0.0
    for (x0, y0), (x1, y1) in zip(poly, poly[1:] + poly[:1]):
        c = x0 * y1 - x1 * y0
        a += c
        cx += (x0 + x1) * c
        cy += (y0 + y1) * c
    return cx / (3 * a), cy / (3 * a)


SHARDS = {"guard_shard_l": -1, "guard_shard_r": 1}

# ------------------------------------------------------------------ pommel (orb core + floating claws)
POMMEL_C = from_px(0, 820)                                           # (0, -6.43): pommel_orb pivot
POMMEL_R = 34 / PX            # 1.46: glass radius (Codex VFX shell)
ORB_CORE_R = 1.02             # solid universe core; free shell between ORB_CORE_R and POMMEL_R for the glass layers
_CLAW_Q = POMMEL_R * PX / 46  # concept claw scale (q = r / 46)
# upper claw: inner point moved from the concept (12, -58) to (24, -54) so it keeps >= 0.28 u from the pommel cap
_CLAWS_PX = (((24, -54), (42, -44), (55, -14), (37, -29)), ((55, 12), (43, 42), (19, 57), (36, 32)))
CLAW_HALF, CLAW_EDGE = 0.20, 0.05


def claw_polys(side):
    """Two crystal claws of one side (model units), hugging the glass from outside."""
    cx, cy = POMMEL_C
    out = []
    for seq in _CLAWS_PX:
        pts = [(cx + side * x * _CLAW_Q / PX, cy - y * _CLAW_Q / PX) for x, y in seq]
        out.append(pts if side > 0 else pts[::-1])
    return out


CLAWS = {"pommel_claws_l": -1, "pommel_claws_r": 1}

# ------------------------------------------------------------------ grip helix
HELIX_R = 0.72                # outside the collars (max collar radius 0.60)
HELIX_TUBE = 0.065
HELIX_TURNS = 2.5
HELIX = {"grip_helix_a": 0.0, "grip_helix_b": 180.0}                 # phase (deg); a = rose, b = amber
HELIX_COLORS = {"grip_helix_a": "#FF5AFF", "grip_helix_b": "#FFC35A"}

# ------------------------------------------------------------------ bones
MESH_BONES = ("hilt_group", "blade_core", "blade_void", "black_hole", "ring_amber", "ring_rose",
              "guard_shard_l", "guard_shard_r", "grip_helix_a", "grip_helix_b", "pommel_orb",
              "pommel_claws_l", "pommel_claws_r")
PARENT = {"blade_core": "hilt_group", "blade_void": "blade_core", "tip_vfx": "blade_core"}
PARENT.update({b: "hilt_group" for b in MESH_BONES if b not in PARENT and b != "hilt_group"})


def pivot(bone):
    if bone == "hilt_group":
        return (0.0, 0.0, 0.0)
    if bone in ("blade_core", "blade_void"):
        return (0.0, OUT_BOTTOM[1], 0.0)
    if bone in ("black_hole", "ring_amber", "ring_rose"):
        return BH_C
    if bone in SHARDS:
        x, y = centroid(shard_poly(SHARDS[bone]))
        return (round(x, 4), round(y, 4), 0.0)
    if bone in HELIX:
        return (0.0, round((GRIP_TOP + GRIP_BOTTOM) / 2, 4), 0.0)
    if bone in ("pommel_orb",) + tuple(CLAWS):
        return (0.0, round(POMMEL_C[1], 4), 0.0)
    if bone == "tip_vfx":
        return (0.0, round(TIP_Y, 4), 0.0)
    raise KeyError(bone)


# ------------------------------------------------------------------ atlas (512 x 512, pixels, origin top-left)
# Front and back of every z-symmetric piece share one island (the back is the mirrored copy), so the frame gets
# the biggest texel density. Runes are left-right symmetric, so the shared island also reads right on the back.
RECT_FRAME = (4, 4, 508, 300)        # blade_core
RECT_VOID = (4, 304, 204, 508)       # blade_void (planar)
RECT_REST = (208, 304, 508, 508)     # every other bone, packed together
TRI_BUDGET = 20000
# blade_core island: model y -> atlas x (linear); |x| -> atlas y, piecewise so the blade band (|x| <= FRAME_SPLIT,
# where the runes are) gets ~3.5x the density of the arms.
FRAME_SPLIT, FRAME_SPLIT_FRAC = 2.6, 0.70
_FRAME_Y0 = min(y for _, y in right_outer())
_FRAME_Y1 = max(y for _, y in right_outer())
_FRAME_XM = max(x for x, _ in right_outer())


def frame_uv_px(x, y):
    """Atlas pixel (origin top-left) of a blade_core point (model units). Mirrored in x and shared by both faces."""
    x0, y0, x1, y1 = RECT_FRAME
    ax = abs(x)
    if ax <= FRAME_SPLIT:
        g = FRAME_SPLIT_FRAC * ax / FRAME_SPLIT
    else:
        g = FRAME_SPLIT_FRAC + (1 - FRAME_SPLIT_FRAC) * (ax - FRAME_SPLIT) / (_FRAME_XM - FRAME_SPLIT)
    return x0 + (y - _FRAME_Y0) / (_FRAME_Y1 - _FRAME_Y0) * (x1 - x0), y0 + g * (y1 - y0)

# ------------------------------------------------------------------ animation (88 ticks = 4.4 s)
LENGTH = 4.4


# ------------------------------------------------------------------ universe rivers (anchors for the Codex VFX)
def rivers():
    """{name: (start, end)} of the five universe rivers, model units (z = 0). They leave the black hole and arrive
    inside the window (blade base and both arms) or on the inner end of each lower shard (concept `rivers()`)."""
    start = (BH_C[0], BH_C[1])
    win = right_window()
    lower = win[N_BLADE + N_ARM_UP:]
    ax, ay = from_px(108, 576)                       # concept arm river end, then snapped into the window
    ex, ey = min(lower, key=lambda p: math.hypot(p[0] - ax, p[1] - ay))
    arm = (round(ex, 3), round(ey + 0.25, 3))
    out = {"blade": (start, (0.0, round(WIN_BOTTOM[1] + 0.3, 3))),
           "arm_r": (start, arm), "arm_l": (start, (-arm[0], arm[1]))}
    for name, side in SHARDS.items():
        cx, cy = centroid(shard_poly(side))
        out["shard_" + name[-1]] = (start, (round(cx - side * 26 / PX, 3), round(cy, 3)))
    return out
