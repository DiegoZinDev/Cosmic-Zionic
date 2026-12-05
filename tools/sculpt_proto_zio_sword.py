"""Recreate the Proto-Zio Sword hybrid mesh in Blender (bpy).

Run inside Blender (Blender MCP or `blender -b --python tools/sculpt_proto_zio_sword.py`).
Builds the five bone objects of docs/prompts/proto_zio_sword_blender.md, unwraps them into one
512x512 atlas and leaves them in the collection "proto_zio_sword". Geometry is authored in
.geo.json units (u): +Y up to the blade tip, -Z front, X across the blade. Blender coordinates are
(x/16, -z/16, y/16). Each face carries an int attribute "zmat" read by paint_proto_zio_sword_hd.py.
"""
import math

import bmesh
import bpy
from mathutils import Vector

U = 1.0 / 16.0
COLLECTION = "proto_zio_sword"
BONES = ("hilt_group", "guard_gem", "pommel_crystal", "blade_core", "blade_runes")

# zmat tags
GRIP, RING, GUARD, BEZEL, CLAW, CLAW_VEIN = 1, 2, 3, 4, 5, 6
ORB, COLLAR = 1, 2

# Atlas rectangles in pixels (x0, y0, x1, y1), origin top-left, 512x512.
ATLAS = 512
RECT_BLADE = (4, 4, 64, 464)
RECT_RUNES = (72, 4, 88, 323)
RECT_HILT = (96, 4, 504, 412)
RECT_GEM = (96, 420, 184, 508)
RECT_POMMEL = (192, 420, 280, 508)

BLADE_TIP = 24.5
BLADE_HALF = 1.35          # ajuste 01: was 1.80
BLADE_RATIO = BLADE_HALF / 1.8
RUNE_HALF = 0.36           # ajuste 01: was 0.45; the blade channel has the same half width
RUNE_Y0, RUNE_Y1 = 4.5, 19.0
GROOVE_RAMP = 0.02         # channel ends in a near-vertical wall right at the runes' square ends (a long ramp shows as a dark pocket)
GUARD_CENTER = 3.1
GUARD_SCALE = 0.75         # ajuste 01: guard plate -25% around [0, 3.1]
GEM_SCALE = 0.85           # ajuste 01: gem and bezel -15% around [0, 3.1]
CLAW_SCALE = 1.35          # ajuste 01: claws +35%
BLADE_SHOULDER = BLADE_TIP - BLADE_HALF / math.tan(math.pi / 8)  # tip edges at 22.5 deg

# guard shield outline at v1 size (scaled by GUARD_SCALE around GUARD_CENTER when built)
GUARD_OUTLINE = [(-1.95, 4.1), (1.95, 4.1), (2.08, 3.5), (1.72, 2.5), (0.92, 1.7), (0.0, 1.22),
                 (-0.92, 1.7), (-1.72, 2.5), (-2.08, 3.5)]
# claw centre lines (+x side): v1 curves scaled by CLAW_SCALE from a root on the smaller guard
_UPPER_V1 = [(1.75, 3.85), (2.92, 4.25), (3.24, 5.55), (2.45, 6.85)]
_LOWER_V1 = [(1.50, 2.35), (2.30, 2.05), (2.52, 1.10), (1.95, 0.35)]


def _scaled_claw(pts, root, flare):
    x0, y0 = pts[0]
    return [(root[0] + (x - x0) * CLAW_SCALE * flare, root[1] + (y - y0) * CLAW_SCALE) for x, y in pts]


UPPER_CLAW = _scaled_claw(_UPPER_V1, (1.50, 3.62), 1.40)  # opens outward, away from the blade
# root moved up into the guard plate (its lower edge passes y~2.6 at x~1.25): the base overlaps the plate, no gap
LOWER_CLAW = _scaled_claw(_LOWER_V1, (1.12, 2.74), 1.0)


def to_blender(p):
    x, y, z = p
    return Vector((x * U, -z * U, y * U))


class Builder:
    def __init__(self, name):
        self.name = name
        self.bm = bmesh.new()
        self.tag = self.bm.faces.layers.int.new("zmat")

    def vert(self, p):
        return self.bm.verts.new(to_blender(p))

    def face(self, verts, tag=0, smooth=False):
        f = self.bm.faces.new(verts)
        f[self.tag] = tag
        f.smooth = smooth
        return f

    def loft(self, rings, tag_fn=lambda i, j: 0, smooth=False, cap_start=True, tip=None, tip_tag=None):
        """Connect closed rings of equal length; optional start cap ngon and end tip vertex."""
        vr = [[self.vert(p) for p in ring] for ring in rings]
        n = len(rings[0])
        for i in range(len(vr) - 1):
            a, b = vr[i], vr[i + 1]
            for j in range(n):
                k = (j + 1) % n
                self.face([a[j], a[k], b[k], b[j]], tag_fn(i, j), smooth)
        if cap_start:
            self.face(list(reversed(vr[0])), tag_fn(0, 0), False)
        if tip is not None:
            t = self.vert(tip)
            last = vr[-1]
            for j in range(n):
                k = (j + 1) % n
                self.face([last[j], last[k], t], tip_tag(j) if tip_tag else tag_fn(len(vr) - 1, j), smooth)
        return vr

    def lathe(self, profile, segments, tag_fn, center=(0.0, 0.0), closed=False, sharp_deg=35.0):
        """Revolve (r, y) profile around the Y axis. closed=True treats the profile as a loop."""
        cx, cz = center
        rings = []
        for i in range(segments):
            a = 2 * math.pi * i / segments
            rings.append([self.vert((cx + r * math.cos(a), y, cz + r * math.sin(a))) for r, y in profile])
        m = len(profile)
        last = m if closed else m - 1
        for i in range(segments):
            a, b = rings[i], rings[(i + 1) % segments]
            for j in range(last):
                k = (j + 1) % m
                if profile[j][0] == 0 and profile[k][0] == 0:
                    continue
                vs = [a[j], b[j], b[k], a[k]]
                if profile[j][0] == 0:
                    vs = [a[j], b[k], a[k]]
                elif profile[k][0] == 0:
                    vs = [a[j], b[j], b[k]]
                self.face(vs, tag_fn(j), True)
        bmesh.ops.remove_doubles(self.bm, verts=self.bm.verts, dist=1e-6)
        self._mark_sharp(sharp_deg)

    def _mark_sharp(self, deg):
        lim = math.radians(deg)
        for e in self.bm.edges:
            if len(e.link_faces) == 2 and e.calc_face_angle(0.0) > lim:
                e.smooth = False

    def finish(self, collection):
        bm = self.bm
        bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-6)
        bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        me = bpy.data.meshes.new(self.name)
        bm.to_mesh(me)
        bm.free()
        ob = bpy.data.objects.new(self.name, me)
        collection.objects.link(ob)
        return ob


# ---------------------------------------------------------------- blade_core
def blade_half_width(y):
    if y <= BLADE_SHOULDER:
        return BLADE_HALF
    return BLADE_HALF * (BLADE_TIP - y) / (BLADE_TIP - BLADE_SHOULDER)


def groove_factor(y):
    # full depth over the whole length of blade_runes (which has square ends); the floor comes back up to the
    # blade surface in a near-vertical wall just past each end, so no bare channel floor is visible
    ramp = GROOVE_RAMP
    lo, hi = RUNE_Y0, RUNE_Y1
    if y < lo - ramp or y > hi + ramp:
        return 0.0
    if y < lo:
        return (y - (lo - ramp)) / ramp
    if y > hi:
        return ((hi + ramp) - y) / ramp
    return 1.0


def blade_ring(y):
    s = blade_half_width(y) / BLADE_HALF
    zs = s ** 0.55
    zg = 0.31 - 0.11 * groove_factor(y)
    k = BLADE_RATIO
    half = [(1.80 * k, 0.0), (1.55 * k, 0.09), (1.30 * k, 0.17), (1.15 * k, 0.25), (1.00 * k, 0.31),
            (0.55 * k, 0.31), (RUNE_HALF, zg)]
    top = [(x * s, y, z * zs) for x, z in half]
    top += [(0.0, y, zg * zs)]
    top += [(-x * s, y, z * zs) for x, z in reversed(half)]
    bottom = [(x, yy, -z) for x, yy, z in reversed(top[1:-1])]
    return top + bottom


def build_blade(col):
    b = Builder("blade_core")
    ys = [3.6]
    while ys[-1] < BLADE_SHOULDER - 1e-6:
        ys.append(min(BLADE_SHOULDER, ys[-1] + 0.55))
    for extra in (RUNE_Y0 - GROOVE_RAMP, RUNE_Y0, RUNE_Y1, RUNE_Y1 + GROOVE_RAMP):
        ys.append(extra)
    ys = sorted(set(round(v, 4) for v in ys))
    steps = 12
    for i in range(1, steps):
        ys.append(BLADE_SHOULDER + (BLADE_TIP - BLADE_SHOULDER) * i / steps)
    b.loft([blade_ring(y) for y in ys], tip=(0.0, BLADE_TIP, 0.0))
    return b.finish(col)


# --------------------------------------------------------------- blade_runes
def build_runes(col):
    b = Builder("blade_runes")

    def ring(y, w, z):
        return [(w, y, z), (-w, y, z), (-w, y, -z), (w, y, -z)]

    # square ends at full width and height: the runes fill the channel end to end
    rings = [ring(RUNE_Y0, RUNE_HALF, 0.26), ring(RUNE_Y1 - 0.3, RUNE_HALF, 0.26)]
    b.loft(rings, cap_start=True)
    top = [b.vert(p) for p in ring(RUNE_Y1, RUNE_HALF, 0.26)]
    last = [v for v in b.bm.verts][-8:-4]
    for j in range(4):
        k = (j + 1) % 4
        b.face([last[j], last[k], top[k], top[j]])
    b.face(top)
    return b.finish(col)


# ---------------------------------------------------------------- hilt_group
def bezier(p0, p1, p2, p3, t):
    u = 1 - t
    return tuple(u ** 3 * a + 3 * u * u * t * b + 3 * u * t * t * c + t ** 3 * d for a, b, c, d in zip(p0, p1, p2, p3))


def claw(b, side, pts, w0, th0, steps=16):
    pts = [(side * x, y) for x, y in pts]
    rings = []
    for i in range(steps):
        t = i / steps
        c = bezier(*pts, t)
        c2 = bezier(*pts, min(1.0, t + 1e-3))
        c1 = bezier(*pts, max(0.0, t - 1e-3))
        tx, ty = c2[0] - c1[0], c2[1] - c1[1]
        ln = math.hypot(tx, ty)
        nx, ny = -ty / ln, tx / ln
        if nx * side > 0:  # +N points toward the blade / grip (inner curve)
            nx, ny = -nx, -ny
        w = w0 * (1 - t) ** 0.8 + 0.02
        th = th0 * (1 - t) ** 0.65 + 0.02
        sec = [(w / 2, 0.0), (w / 4, th / 2), (-w / 4, th / 2), (-w / 2, 0.0), (-w / 4, -th / 2), (w / 4, -th / 2)]
        rings.append([(c[0] + nx * a, c[1] + ny * a, z) for a, z in sec])
    tip = bezier(*pts, 1.0)
    # facets touching the +N edge (index 0) carry the cyan vein
    vein = lambda i, j: CLAW_VEIN if j in (0, 5) else CLAW
    b.loft(rings, tag_fn=vein, tip=(tip[0], tip[1], 0.0), tip_tag=lambda j: vein(0, j))


def build_hilt(col):
    b = Builder("hilt_group")
    # grip: graphite shaft r 0.34 with six thin titanium rings r 0.44
    prof = [(0.0, -3.4), (0.30, -3.4), (0.34, -3.34)]
    for c in (-2.9, -2.2, -1.5, -0.8, -0.1, 0.6):
        prof += [(0.34, c - 0.16), (0.40, c - 0.12), (0.44, c - 0.06), (0.44, c + 0.06), (0.40, c + 0.12), (0.34, c + 0.16)]
    prof += [(0.34, 2.2), (0.0, 2.2)]
    ring_tag = lambda j: RING if (prof[j][0] > 0.35 or prof[min(j + 1, len(prof) - 1)][0] > 0.35) else GRIP
    b.lathe(prof, 16, ring_tag)

    # guard body: chamfered shield
    outline = [(x * GUARD_SCALE, GUARD_CENTER + (y - GUARD_CENTER) * GUARD_SCALE) for x, y in GUARD_OUTLINE]
    cy = GUARD_CENTER - 0.1 * GUARD_SCALE
    inner = [(x * 0.9, cy + (y - cy) * 0.88) for x, y in outline]
    fi = [b.vert((x, y, -0.55)) for x, y in inner]
    fo = [b.vert((x, y, -0.40)) for x, y in outline]
    bo = [b.vert((x, y, 0.40)) for x, y in outline]
    bi = [b.vert((x, y, 0.55)) for x, y in inner]
    n = len(outline)
    b.face(fi, GUARD)
    b.face(list(reversed(bi)), GUARD)
    for j in range(n):
        k = (j + 1) % n
        b.face([fi[j], fo[j], fo[k], fi[k]], GUARD)
        b.face([fo[j], bo[j], bo[k], fo[k]], GUARD)
        b.face([bo[j], bi[j], bi[k], bo[k]], GUARD)

    # octagonal bezel around guard_gem (reaches z = +-0.67)
    bez = [(r * GEM_SCALE, z) for r, z in
           [(0.86, -0.62), (1.03, -0.67), (1.20, -0.58), (1.20, 0.58), (1.03, 0.67), (0.86, 0.62)]]
    rings = []
    for k in range(8):
        a = math.pi / 4 * k
        rings.append([(r * math.cos(a), 3.1 + r * math.sin(a), z) for r, z in bez])
    vr = [[b.vert(p) for p in ring] for ring in rings]
    for k in range(8):
        a, c = vr[k], vr[(k + 1) % 8]
        for j in range(6):
            m = (j + 1) % 6
            b.face([a[j], a[m], c[m], c[j]], BEZEL)

    # four claws (upper pair hugs the blade, lower pair hooks toward the grip)
    for side in (1, -1):
        claw(b, side, UPPER_CLAW, 0.85 * 1.25, 0.75 * 1.2)
        claw(b, side, LOWER_CLAW, 0.60 * 1.25, 0.55 * 1.2)
    return b.finish(col)


# ----------------------------------------------------------------- guard_gem
def build_gem(col):
    b = Builder("guard_gem")
    prof = [(r * GEM_SCALE, z) for r, z in
            [(0.40, 0.75), (0.78, 0.62), (1.06, 0.35), (1.06, -0.35), (0.78, -0.62), (0.40, -0.75)]]
    rings = []
    for k in range(8):
        a = math.pi / 4 * k
        rings.append([(r * math.cos(a), 3.1 + r * math.sin(a), -z) for r, z in prof])
    vr = [[b.vert(p) for p in ring] for ring in rings]
    for k in range(8):
        a, c = vr[k], vr[(k + 1) % 8]
        for j in range(5):
            b.face([a[j], a[j + 1], c[j + 1], c[j]])
    b.face([vr[k][0] for k in range(8)])
    b.face([vr[k][5] for k in reversed(range(8))])
    return b.finish(col)


# ------------------------------------------------------------ pommel_crystal
def build_pommel(col):
    b = Builder("pommel_crystal")
    cy, r = -4.33, 0.78
    prof = [(0.0, cy - r)]
    for i in range(1, 14):
        a = -math.pi / 2 + math.pi * i / 14
        prof.append((r * math.cos(a), cy + r * math.sin(a)))
    prof.append((0.0, cy + r))
    b.lathe(prof, 24, lambda j: ORB, sharp_deg=80.0)
    collar = [(0.36, -3.66), (0.48, -3.66), (0.70, -3.56), (0.81, -3.46), (0.78, -3.38),
              (0.60, -3.35), (0.36, -3.35)]
    sub = Builder("tmp")
    sub.lathe(collar, 24, lambda j: COLLAR, closed=True, sharp_deg=30.0)
    # merge collar into pommel bmesh
    me = bpy.data.meshes.new("tmp")
    sub.bm.to_mesh(me)
    sub.bm.free()
    b.bm.from_mesh(me)
    bpy.data.meshes.remove(me)
    b.tag = b.bm.faces.layers.int.get("zmat")
    return b.finish(col)


# ------------------------------------------------------------------------ UV
def uv_planar(ob, rect, xr, yr):
    """Front projection: x -> u, y -> v inside rect. Front and back share the island."""
    x0, y0, x1, y1 = rect
    me = ob.data
    uv = me.uv_layers.new(name="UVMap")
    for loop in me.loops:
        co = me.vertices[loop.vertex_index].co
        x, y = co.x / U, co.z / U
        px = x0 + (x - xr[0]) / (xr[1] - xr[0]) * (x1 - x0)
        py = y0 + (yr[1] - y) / (yr[1] - yr[0]) * (y1 - y0)
        uv.data[loop.index].uv = (px / ATLAS, 1.0 - py / ATLAS)


def uv_smart(ob, rect):
    bpy.ops.object.select_all(action="DESELECT")
    ob.select_set(True)
    bpy.context.view_layer.objects.active = ob
    ob.data.uv_layers.new(name="UVMap")
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.uv.smart_project(angle_limit=math.radians(60), island_margin=0.03, scale_to_bounds=False)
    bpy.ops.uv.pack_islands(margin=0.03, rotate=True)
    bpy.ops.object.mode_set(mode="OBJECT")
    x0, y0, x1, y1 = rect
    side = min(x1 - x0, y1 - y0)
    uv = ob.data.uv_layers.active
    for d in uv.data:
        u, v = d.uv
        px = x0 + u * side
        py = y0 + (1.0 - v) * side
        d.uv = (px / ATLAS, 1.0 - py / ATLAS)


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
        "pommel_crystal": build_pommel(col),
    }
    uv_planar(obs["blade_core"], RECT_BLADE, (-BLADE_HALF, BLADE_HALF), (3.6, BLADE_TIP))
    uv_planar(obs["blade_runes"], RECT_RUNES, (-RUNE_HALF, RUNE_HALF), (RUNE_Y0, RUNE_Y1))
    uv_smart(obs["hilt_group"], RECT_HILT)
    uv_smart(obs["guard_gem"], RECT_GEM)
    uv_smart(obs["pommel_crystal"], RECT_POMMEL)
    return obs


if __name__ == "__main__":
    build()
