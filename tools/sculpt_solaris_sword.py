"""Recreate the Solaris Sword hybrid mesh in Blender (bpy).

Run inside Blender (Blender MCP or `blender -b --python tools/sculpt_solaris_sword.py`).
Builds the four bone objects of docs/prompts/solaris_sword_blender.md (hilt_group, guard_gem,
blade_core, blade_runes), unwraps them into one 512x512 atlas and leaves them in the collection
"solaris_sword". Units, axes and the "zmat" face tag follow tools/sculpt_proto_zio_sword.py, whose
Builder and UV helpers are reused. Painted by tools/paint_solaris_sword_hd.py.
"""
import math
import os
import sys

import bpy
from mathutils import Vector
from mathutils.bvhtree import BVHTree
from mathutils.geometry import tessellate_polygon

_TOOLS = os.path.dirname(os.path.abspath(__file__))
if _TOOLS not in sys.path:
    sys.path.insert(0, _TOOLS)
from sculpt_proto_zio_sword import U, Builder, bezier, uv_planar, uv_smart  # noqa: E402

COLLECTION = "solaris_sword"
BONES = ("hilt_group", "guard_gem", "blade_core", "blade_runes")

# zmat tags (keep in sync with tools/paint_solaris_sword_hd.py)
# blade_core
GOLD, BEVEL, RIB, FOLD, BLADE_BASE = 1, 2, 3, 4, 5
# hilt_group
GRIP, GRIP_RING, POMMEL, POMMEL_CAP, FOOT, CLAW, CLAW_EDGE, ARM, ARM_EDGE, CHANNEL = 1, 2, 3, 4, 5, 6, 7, 8, 9, 10
CONDUIT, CONDUIT_CORE, COLLAR, COLLAR_LIP = 11, 12, 13, 14
SUN_CORE, SUN_DISK, SUN_RAY, SUN_RAY_BEVEL, SUN_COLLAR = 15, 16, 17, 18, 19
# blade_runes
FORK_TOP_FACE, FORK_WALL = 1, 2
# guard_gem
ORB = 1

# Atlas rectangles in pixels (x0, y0, x1, y1), origin top-left, 512x512.
RECT_BLADE = (4, 4, 129, 504)
RECT_RUNES = (136, 4, 216, 106)     # ajuste 04: Y inlay now spans y 5.6..9.15 (stem reaches the blade base)
RECT_GEM = (224, 4, 324, 104)
RECT_HILT = (136, 112, 508, 484)

# Blade (spec section 3): outer contour of each half through |X|,Y = (2.35,5) (1.9,17) (1.25,20) (0,23).
# BLADE_SCALE_X narrows the gold plates only (preview alternative); 1.0 = spec width.
BLADE_SCALE_X = 1.0
BLADE_Y0, BLADE_TIP = 5.6, 23.0     # ajuste 03: floating blade, lowest point 1.4 u above the orb top (y = 4.2)
CONTOUR = ((4.1, 2.35), (5.0, 2.35), (17.0, 1.9), (20.0, 1.25), (23.0, 0.0))
PLATE_Z = 0.325          # gold plate half thickness
RIB_HALF, RIB_Z = 0.36, 0.50
# ajuste 04: the dark rib runs to the point (RIB_END removed); it narrows with the outline and the thickness envelope
EDGE_BAND = 0.30         # ajuste 01: own bevel facet for the neon gold edge (painted to the same width)
GEM_CENTER, GEM_R = 3.2, 1.0


def _contour_slopes():
    """Fritsch-Carlson (PCHIP) slopes: smooth, monotone, symmetric outline through the spec points."""
    pts = CONTOUR[1:]
    d = [(w1 - w0) / (y1 - y0) for (y0, w0), (y1, w1) in zip(pts, pts[1:])]
    h = [y1 - y0 for (y0, _), (y1, _) in zip(pts, pts[1:])]
    m = [0.0]                                    # flat shoulder -> no kink at y = 5
    for k in range(1, len(pts) - 1):
        w1, w2 = 2 * h[k] + h[k - 1], h[k] + 2 * h[k - 1]
        m.append((w1 + w2) / (w1 / d[k - 1] + w2 / d[k]) if d[k - 1] * d[k] > 0 else 0.0)
    m.append(d[-1])                              # straight clean line into the point
    return m


_SLOPES = _contour_slopes()


# ajuste 03: U-shaped base (circular arc convex toward the guard) and a symmetric waist
BASE_R = CONTOUR[1][1]                      # arc radius = full half width: tangent-continuous U
BASE_TOP = BLADE_Y0 + BASE_R                # where the arc meets the straight sides
WAIST_Y0, WAIST_Y1, WAIST_DEPTH = 8.0, 16.0, 0.40   # narrowest at y = 12: 60 % of the outline


def waist_factor(y):
    if y <= WAIST_Y0 or y >= WAIST_Y1:
        return 1.0
    t = (y - WAIST_Y0) / (WAIST_Y1 - WAIST_Y0)
    return 1.0 - WAIST_DEPTH * 0.5 * (1.0 - math.cos(2.0 * math.pi * t))


def blade_half_width(y):
    """Half width at height y: U arc from BLADE_Y0, waist 8..16, then the old outline to the point."""
    if y <= BLADE_Y0:
        return 0.0
    if y < BASE_TOP:
        d = BASE_TOP - y
        return min(math.sqrt(max(0.0, BASE_R ** 2 - d * d)), _outline_half_width(y))
    return _outline_half_width(y) * waist_factor(y)


def _outline_half_width(y):
    """Spec outline: flat to y=5, then one C1 curve through (17,1.9) (20,1.25) to (23,0)."""
    pts = CONTOUR[1:]
    if y <= pts[0][0]:
        return pts[0][1]
    for k, ((y0, w0), (y1, w1)) in enumerate(zip(pts, pts[1:])):
        if y <= y1:
            hh = y1 - y0
            t = (y - y0) / hh
            h00, h10 = 2 * t ** 3 - 3 * t ** 2 + 1, t ** 3 - 2 * t ** 2 + t
            h01, h11 = -2 * t ** 3 + 3 * t ** 2, t ** 3 - t ** 2
            return max(0.0, h00 * w0 + h10 * hh * _SLOPES[k] + h01 * w1 + h11 * hh * _SLOPES[k + 1])
    return 0.0


def smoothstep(e0, e1, x):
    t = min(1.0, max(0.0, (x - e0) / (e1 - e0)))
    return t * t * (3 - 2 * t)


FORK_DY = 2.05           # ajuste 03: the Y inlay moved up with the blade base


def rib_amount(y):
    """0 = flat plate, 1 = full rib. Flat under the Y inlay; up to the point (the envelope closes it there)."""
    return smoothstep(6.3 + FORK_DY, 7.4 + FORK_DY, y)


TAPER_Y0 = 18.0          # profile: thickness tapers in one smooth line from here to the point


def thickness_envelope(y):
    """Max half thickness (u): RIB_Z up to TAPER_Y0, then one clean curve to the point."""
    if y < BASE_TOP:                         # the U base also rounds off in profile
        return RIB_Z * min(1.0, blade_half_width(y) / 1.2) ** 0.6
    if y <= TAPER_Y0:
        return RIB_Z
    return RIB_Z * max(0.0, (BLADE_TIP - y) / (BLADE_TIP - TAPER_Y0)) ** 0.9


def blade_ring(y):
    """Closed cross-section at height y (18 points, see BLADE_RING_TAGS)."""
    w = blade_half_width(y) * BLADE_SCALE_X
    s = min(1.0, w / 1.25)                   # near the tip everything converges into the point
    a = rib_amount(y)
    env = max(0.02, thickness_envelope(y))
    face_z = min(PLATE_Z, env)
    # ajuste 02: soft rounded rib (every facet break < 30 deg, smooth normals) instead of a hard ridge
    rib_h = max(0.06, RIB_HALF * min(s, 1.0))
    rib_z = min(face_z + (RIB_Z - PLATE_Z) * a, env)
    shoulder_z = min(face_z + (RIB_Z - PLATE_Z) * a * 0.62, env)
    fold_x = rib_h + 0.22 * max(s, 0.3)
    bevel_x = max(fold_x + 0.02, w - min(EDGE_BAND, 0.45 * w))
    # very narrow sections (bottom of the U, the point): keep the profile ordered inside the edge
    rib_h, fold_x, bevel_x = min(rib_h, 0.35 * w), min(fold_x, 0.55 * w), min(bevel_x, 0.8 * w)
    # half profile from the left edge to the right edge on the front (-z) side
    half = [(-bevel_x, face_z * 0.45), (-fold_x, face_z), (-rib_h, shoulder_z), (-rib_h * 0.35, rib_z),
            (rib_h * 0.35, rib_z), (rib_h, shoulder_z), (fold_x, face_z), (bevel_x, face_z * 0.45)]
    front = [(x, y, -z) for x, z in half]
    back = [(x, y, z) for x, z in reversed(half)]
    return [(-w, y, 0.0)] + front + [(w, y, 0.0)] + back


# tag of the face from ring point j to j + 1
_HALF_TAGS = [GOLD, FOLD, RIB, RIB, RIB, FOLD, GOLD]
BLADE_RING_TAGS = [BEVEL] + _HALF_TAGS + [BEVEL, BEVEL] + _HALF_TAGS + [BEVEL]


def build_blade(col):
    b = Builder("blade_core")
    # U base: rings evenly spaced in arc angle (dense near the bottom), then the body
    ys = [BASE_TOP - BASE_R * math.cos(math.radians(a)) for a in range(6, 90, 7)]
    y = BASE_TOP + 0.05
    while y < 19.5:
        ys.append(y)
        y += 0.6
    ys += [19.6, 20.0, 20.5, 21.0, 21.5, 22.0, 22.4, 22.7]
    rings = [blade_ring(y) for y in ys]

    def tag(i, j):
        return BLADE_RING_TAGS[j]          # ajuste 04: RIB / FOLD facets run to the point

    first = b.loft(rings, tag_fn=tag, smooth=True, cap_start=False, tip=(0.0, BLADE_TIP, 0.0),
                   tip_tag=lambda j: tag(len(ys) - 1, j))[0]
    # close the bottom of the U with a fan to its lowest point (no flat cap)
    bottom = b.vert((0.0, BLADE_Y0, 0.0))
    m = len(first)
    for j in range(m):
        b.face([bottom, first[(j + 1) % m], first[j]], BLADE_RING_TAGS[j])
    for f in b.bm.faces:
        if len(f.verts) > 4:
            f[b.tag] = BLADE_BASE
            f.smooth = False
    # smooth shading across the faces and the rib; hard only on the cutting edge, its own bevel facet
    # (so the neon edge stays crisp) and the base cap
    b._mark_sharp(40.0)
    for e in b.bm.edges:
        tags = {f[b.tag] for f in e.link_faces}
        if BEVEL in tags and len(tags) > 1:
            e.smooth = False
    return b.finish(col)


# ---------------------------------------------------------------- blade_runes
# ajuste 01: flat inlay, stroke 40 % thinner (half width 0.16 instead of 0.26), arms (0,5.1)-(+-1.25,6.95).
# ajuste 04: the stem runs down to the blade base: straight sides down to FORK_STEM_Y, then a short point ending at
# FORK_TIP_Y, 0.02 u above BLADE_Y0, inside the flat part of the U (|x| <= 0.55 * half width, see blade_ring).
# Vertices sit on the blade ring heights so the inlay follows the plate, which thins inside the U.
FORK_HALF = 0.16
FORK_STEM_Y, FORK_TIP_Y = BLADE_Y0 + 0.05, BLADE_Y0 + 0.02
_FORK_TOP = [(0.16, 5.051 + FORK_DY), (1.383, 6.860 + FORK_DY), (1.117, 7.040 + FORK_DY), (0.0, 5.386 + FORK_DY),
             (-1.117, 7.040 + FORK_DY), (-1.383, 6.860 + FORK_DY), (-0.16, 5.051 + FORK_DY)]


def _fork_stem_ys():
    ring = [BASE_TOP - BASE_R * math.cos(math.radians(a)) for a in range(6, 90, 7)]
    return sorted(y for y in ring if FORK_STEM_Y < y < 5.051 + FORK_DY)


FORK_OUTLINE = ([(0.0, FORK_TIP_Y), (0.16, FORK_STEM_Y)] + [(0.16, y) for y in _fork_stem_ys()] + _FORK_TOP
                + [(-0.16, y) for y in reversed(_fork_stem_ys())] + [(-0.16, FORK_STEM_Y)])
FORK_LIFT, FORK_SINK = 0.05, 0.025       # 0.05 u proud of the plate, floor sunk 0.025 u


def plate_z(y):
    """Half thickness of the flat plate under the Y inlay (blade_ring face_z; the rib is flat there)."""
    return min(PLATE_Z, max(0.02, thickness_envelope(y)))


def build_runes(col):
    """Y-shaped energy inlay 0.05 u proud of the flat plate on both faces (open shells, no hidden caps)."""
    b = Builder("blade_runes")
    n = len(FORK_OUTLINE)
    for sz in (-1, 1):
        top = [b.vert((x, y, sz * (plate_z(y) + FORK_LIFT))) for x, y in FORK_OUTLINE]
        low = [b.vert((x, y, sz * (plate_z(y) - FORK_SINK))) for x, y in FORK_OUTLINE]
        # the Y outline is concave: fan it with Blender's polygon tessellator, not one ngon
        for tri in tessellate_polygon([[Vector((x, y, 0.0)) for x, y in FORK_OUTLINE]]):
            vs = [top[i] for i in tri]
            b.face(vs, FORK_TOP_FACE)
        for j in range(n):
            k = (j + 1) % n
            vs = [top[j], low[j], low[k], top[k]]
            b.face(vs if sz < 0 else list(reversed(vs)), FORK_WALL)

    return b.finish(col)


# ---------------------------------------------------------------- hilt_group
def sweep(b, pts, width_fn, thick_fn, tags, steps=16, tip_z=0.0, channel=False):
    """Loft a tapered limb along a 2D cubic bezier (x, y). Section in the (normal, z) plane."""
    rings = []
    for i in range(steps):
        t = i / steps
        c = bezier(*pts, t)
        c2 = bezier(*pts, min(1.0, t + 1e-3))
        c1 = bezier(*pts, max(0.0, t - 1e-3))
        tx, ty = c2[0] - c1[0], c2[1] - c1[1]
        ln = math.hypot(tx, ty)
        nx, ny = -ty / ln, tx / ln
        w, th = width_fn(t), thick_fn(t)
        if channel:
            rec = 0.82
            sec = [(w / 2, 0.0), (w * 0.3, th / 2), (w * 0.12, th / 2 * rec), (-w * 0.12, th / 2 * rec),
                   (-w * 0.3, th / 2), (-w / 2, 0.0), (-w * 0.3, -th / 2), (-w * 0.12, -th / 2 * rec),
                   (w * 0.12, -th / 2 * rec), (w * 0.3, -th / 2)]
        else:
            sec = [(w / 2, 0.0), (w / 4, th / 2), (-w / 4, th / 2), (-w / 2, 0.0), (-w / 4, -th / 2), (w / 4, -th / 2)]
        rings.append([(c[0] + nx * a, c[1] + ny * a, z) for a, z in sec])
    tip = bezier(*pts, 1.0)
    b.loft(rings, tag_fn=lambda i, j: tags[j], tip=(tip[0], tip[1], tip_z), tip_tag=lambda j: tags[j])


# claw: rises from the guard foot, bulges out around the orb side and hooks back over its top
CLAW_PATH = ((1.05, 2.05), (1.95, 2.45), (1.95, 3.75), (0.95, 4.20))
# golden arm: leaves the claw and opens upward / outward at ~22.5 deg
ARM_PATH = ((1.30, 3.05), (2.40, 3.35), (3.60, 3.95), (4.62, 4.80))


def build_hilt(col):
    b = Builder("hilt_group")
    # grip: graphite shaft with four ocre rings, collar into the pommel
    prof = [(0.0, -4.95), (0.52, -4.95), (0.55, -4.88)]
    for c in (-4.1, -2.6, -1.1, 0.4):
        prof += [(0.55, c - 0.2), (0.64, c - 0.14), (0.68, c - 0.06), (0.68, c + 0.06), (0.64, c + 0.14), (0.55, c + 0.2)]
    prof += [(0.55, 1.4), (0.66, 1.55), (0.66, 1.75), (0.0, 1.75)]
    ring_tag = lambda j: GRIP_RING if (prof[j][0] > 0.56 or prof[min(j + 1, len(prof) - 1)][0] > 0.56) else GRIP
    b.lathe(prof, 16, ring_tag)

    build_sun_pommel(b)

    # guard foot: chamfered trapezoid cradle between grip and orb
    outline = [(-0.62, 1.62), (0.62, 1.62), (1.40, 2.15), (1.40, 2.47), (-1.40, 2.47), (-1.40, 2.15)]
    cx, cy = 0.0, 2.05
    inner = [(cx + (x - cx) * 0.88, cy + (y - cy) * 0.84) for x, y in outline]
    fi = [b.vert((x, y, -0.65)) for x, y in inner]
    fo = [b.vert((x, y, -0.50)) for x, y in outline]
    bo = [b.vert((x, y, 0.50)) for x, y in outline]
    bi = [b.vert((x, y, 0.65)) for x, y in inner]
    m = len(outline)
    b.face(fi, FOOT)
    b.face(list(reversed(bi)), FOOT)
    for j in range(m):
        k = (j + 1) % m
        b.face([fi[j], fo[j], fo[k], fi[k]], FOOT)
        b.face([fo[j], bo[j], bo[k], fo[k]], FOOT)
        b.face([bo[j], bi[j], bi[k], bo[k]], FOOT)

    for side in (1, -1):
        claw = [(side * x, y) for x, y in CLAW_PATH]
        # index 0 is the +N edge; for side=+1 the normal of an upward path points to -x (toward the orb)
        edge_in = 0 if side > 0 else 3
        ctags = [CLAW] * 6
        ctags[edge_in] = CLAW_EDGE
        ctags[(edge_in - 1) % 6] = CLAW_EDGE
        sweep(b, claw, lambda t: 0.60 * (1 - t) ** 0.7 + 0.06, lambda t: 1.55 * (1 - t) ** 0.55 + 0.05, ctags)

        arm = [(side * x, y) for x, y in ARM_PATH]
        atags = [ARM_EDGE, ARM, CHANNEL, ARM, ARM_EDGE, ARM_EDGE, ARM, CHANNEL, ARM, ARM_EDGE]
        sweep(b, arm, lambda t: 1.0 * (1 - t ** 2.6) + 0.06, lambda t: 1.24 * (1 - 0.5 * t ** 1.8), atags,
              steps=18, channel=True)

    build_conduits(b)
    # ajuste 03: no collar -- the blade floats; the orb top is left clean
    return b.finish(col)


# ajuste 02: solar disc pommel (front/back facing), 8 rays alternating long (diagonals) and short.
SUN_CENTER = -6.05
SUN_LONG, SUN_SHORT, SUN_VALLEY = 2.30, 1.55, 1.02
SUN_PLATE_Z, SUN_PLATE_EDGE, SUN_INSET = 0.24, 0.10, 0.12


def sun_outline():
    pts = []
    for k in range(8):
        a = math.pi / 2 + k * math.pi / 4               # k = 0 points up (hidden in the collar)
        r = SUN_SHORT if k % 2 == 0 else SUN_LONG
        pts.append((r * math.cos(a), SUN_CENTER + r * math.sin(a)))
        a2 = a + math.pi / 8
        pts.append((SUN_VALLEY * math.cos(a2), SUN_CENTER + SUN_VALLEY * math.sin(a2)))
    return pts


def build_sun_pommel(b):
    cy = SUN_CENTER
    # star plate with real chamfers: inset face at +-SUN_PLATE_Z, outline edge at +-SUN_PLATE_EDGE
    outline = sun_outline()
    inner = []
    for x, y in outline:
        d = math.hypot(x, y - cy)
        k = max(0.0, d - SUN_INSET) / d
        inner.append((x * k, cy + (y - cy) * k))
    n = len(outline)
    fi = [b.vert((x, y, -SUN_PLATE_Z)) for x, y in inner]
    fo = [b.vert((x, y, -SUN_PLATE_EDGE)) for x, y in outline]
    bo = [b.vert((x, y, SUN_PLATE_EDGE)) for x, y in outline]
    bi = [b.vert((x, y, SUN_PLATE_Z)) for x, y in inner]
    # the plate face has a hole under the central disc (no hidden internal faces)
    hole = [(0.9 * math.cos(2 * math.pi * i / 24), cy + 0.9 * math.sin(2 * math.pi * i / 24)) for i in range(24)]
    fh = [b.vert((x, y, -SUN_PLATE_Z)) for x, y in hole]
    bh = [b.vert((x, y, SUN_PLATE_Z)) for x, y in hole]
    fall, ball = fi + fh, bi + bh
    for tri in tessellate_polygon([[Vector((x, y, 0.0)) for x, y in inner], [Vector((x, y, 0.0)) for x, y in hole]]):
        b.face([fall[i] for i in tri], SUN_RAY)
        b.face([ball[i] for i in reversed(tri)], SUN_RAY)
    for j in range(n):
        k = (j + 1) % n
        b.face([fi[j], fo[j], fo[k], fi[k]], SUN_RAY_BEVEL)
        b.face([fo[j], bo[j], bo[k], fo[k]], SUN_RAY_BEVEL)
        b.face([bo[j], bi[j], bi[k], bo[k]], SUN_RAY_BEVEL)

    # central disc revolved around the z axis: domed amber core, groove, chamfered gold rim
    prof = [(0.0, -0.48), (0.28, -0.46), (0.48, -0.40), (0.55, -0.34), (0.62, -0.40), (0.86, -0.39),
            (0.98, -0.27), (0.98, 0.27), (0.86, 0.39), (0.62, 0.40), (0.55, 0.34), (0.48, 0.40),
            (0.28, 0.46), (0.0, 0.48)]
    seg = 32
    rings = [[b.vert((r * math.cos(2 * math.pi * i / seg), cy + r * math.sin(2 * math.pi * i / seg), z))
              for r, z in prof] for i in range(seg)]
    tag = lambda j: SUN_CORE if max(prof[j][0], prof[j + 1][0]) <= 0.48 else SUN_DISK
    for i in range(seg):
        a, c = rings[i], rings[(i + 1) % seg]
        for j in range(len(prof) - 1):
            if prof[j][0] == 0:
                b.face([a[j], c[j + 1], a[j + 1]], tag(j), True)
            elif prof[j + 1][0] == 0:
                b.face([a[j], c[j], a[j + 1]], tag(j), True)
            else:
                b.face([a[j], c[j], c[j + 1], a[j + 1]], tag(j), True)

    # collar joining the grip end to the disc (overlaps both: no gap)
    col = [(0.0, -4.86), (0.58, -4.86), (0.70, -4.96), (0.70, -5.08), (0.58, -5.20), (0.44, -5.36), (0.0, -5.36)]
    b.lathe(col, 16, lambda j: SUN_COLLAR, sharp_deg=40.0)


def build_collar(b):
    """Gold socket around the top of the orb: the Y stem leaves the orb through it."""
    def rs(y):
        return math.sqrt(max(0.0, GEM_R ** 2 - (y - GEM_CENTER) ** 2))
    # closed loop (r, y): inner wall on the sphere, outer cup rising over the blade's base as a crown
    prof = [(rs(3.82) * 0.97, 3.82), (rs(3.82) + 0.12, 3.79), (rs(4.0) + 0.16, 4.0), (0.62, 4.30),
            (0.47, 4.38), (0.40, 4.24), (rs(4.02) * 0.97, 4.02)]
    lip = (3, 4)
    b.lathe(prof, 20, lambda j: COLLAR_LIP if j in lip else COLLAR, closed=True, sharp_deg=40.0)


# ajuste 01: cyan conduits from the orb into each arm's channel, on the front and back faces.
CONDUIT_HALF, CONDUIT_RISE, CONDUIT_SINK = 0.10, 0.05, 0.05
CONDUIT_ARM_T = 0.36       # where on ARM_PATH the conduit merges into the arm channel


def surface_z(bvh, x, y, front):
    """Outermost |z| of hilt or orb at (x, y) on the front (-z) or back (+z) side, None if empty."""
    zs = []
    if (x * x + (y - GEM_CENTER) ** 2) < GEM_R ** 2:
        zs.append(math.sqrt(GEM_R ** 2 - x * x - (y - GEM_CENTER) ** 2))
    d = -1.0 if front else 1.0             # blender y = -z
    hit = bvh.ray_cast(Vector((x * U, -d * 4.0, y * U)), Vector((0.0, d, 0.0)))
    if hit[0] is not None:
        zs.append(abs(hit[0].y) / U)
    return max(zs) if zs else None


def build_conduits(b):
    b.bm.verts.ensure_lookup_table()
    bvh = BVHTree.FromBMesh(b.bm)
    end = bezier(*ARM_PATH, CONDUIT_ARM_T)
    e2 = bezier(*ARM_PATH, CONDUIT_ARM_T + 0.08)
    # starts on the orb near its equator, where the orb face is level with claw and arm (|z| ~ 0.6)
    path = ((0.72, 3.30), (1.20, 3.33), (end[0] - (e2[0] - end[0]) * 4, end[1] - (e2[1] - end[1]) * 4), e2)
    steps = 22
    for side in (1, -1):
        pts = [(side * x, y) for x, y in path]
        for front in (True, False):
            sz = -1.0 if front else 1.0
            raw = []
            for i in range(steps + 1):
                t = i / steps
                c = bezier(*pts, t)
                c1 = bezier(*pts, max(0.0, t - 1e-3))
                c2 = bezier(*pts, min(1.0, t + 1e-3))
                tx, ty = c2[0] - c1[0], c2[1] - c1[1]
                ln = math.hypot(tx, ty)
                nx, ny = -ty / ln, tx / ln
                offs = (-CONDUIT_HALF, -CONDUIT_HALF * 0.55, CONDUIT_HALF * 0.55, CONDUIT_HALF)
                zs = [surface_z(bvh, c[0] + nx * a, c[1] + ny * a, front) for a in offs]
                raw.append((c, nx, ny, offs, zs))
            # hugging height: bridge empty gaps linearly, keep clear of bumps, then smooth along the path
            hits = [max([z for z in zs if z is not None], default=None) for *_, zs in raw]
            known = [i for i, z in enumerate(hits) if z is not None]
            base = []
            for i, z in enumerate(hits):
                if z is None:
                    lo = max([k for k in known if k < i], default=known[0])
                    hi = min([k for k in known if k > i], default=known[-1])
                    z = hits[lo] + (hits[hi] - hits[lo]) * ((i - lo) / (hi - lo) if hi != lo else 0.0)
                base.append(z)
            base = [max(base[max(0, i - 1):i + 2]) for i in range(len(base))]
            base = [sum(base[max(0, i - 2):i + 3]) / len(base[max(0, i - 2):i + 3]) for i in range(len(base))]
            rings = []
            for (c, nx, ny, offs, _), z0 in zip(raw, base):
                prof = [(offs[0], z0 - CONDUIT_SINK), (offs[1], z0 + CONDUIT_RISE),
                        (offs[2], z0 + CONDUIT_RISE), (offs[3], z0 - CONDUIT_SINK)]
                rings.append([(c[0] + nx * a, c[1] + ny * a, sz * z) for a, z in prof])
            tags = [CONDUIT, CONDUIT_CORE, CONDUIT, CONDUIT]
            vr = b.loft(rings, tag_fn=lambda i, j: tags[j], cap_start=True)
            b.face(vr[-1], CONDUIT)



# ----------------------------------------------------------------- guard_gem
def build_gem(col):
    b = Builder("guard_gem")
    prof = [(0.0, GEM_CENTER - GEM_R)]
    rings = 12
    for i in range(1, rings):
        a = -math.pi / 2 + math.pi * i / rings
        prof.append((GEM_R * math.cos(a), GEM_CENTER + GEM_R * math.sin(a)))
    prof.append((0.0, GEM_CENTER + GEM_R))
    b.lathe(prof, 24, lambda j: ORB, sharp_deg=80.0)
    return b.finish(col)


# ------------------------------------------------------------------------ UV
def build():
    active = getattr(bpy.context, "object", None)
    if active and active.mode != "OBJECT":
        bpy.ops.object.mode_set(mode="OBJECT")
    col = bpy.data.collections.get(COLLECTION)
    if col is None:
        col = bpy.data.collections.new(COLLECTION)
        bpy.context.scene.collection.children.link(col)
    for ob in list(col.objects):
        bpy.data.objects.remove(ob, do_unlink=True)
    for name in BONES:
        old = bpy.data.objects.get(name)
        if old:
            bpy.data.objects.remove(old, do_unlink=True)
    obs = {
        "blade_core": build_blade(col),
        "blade_runes": build_runes(col),
        "hilt_group": build_hilt(col),
        "guard_gem": build_gem(col),
    }
    half = CONTOUR[0][1] * BLADE_SCALE_X
    uv_planar(obs["blade_core"], RECT_BLADE, (-half, half), (BLADE_Y0, BLADE_TIP))
    uv_planar(obs["blade_runes"], RECT_RUNES, (-1.40, 1.40), (BLADE_Y0, 7.1 + FORK_DY))
    uv_smart(obs["hilt_group"], RECT_HILT)
    uv_smart(obs["guard_gem"], RECT_GEM)
    return obs


if __name__ == "__main__":
    build()
