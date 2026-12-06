"""Recreate the Sgardian Sword hybrid mesh in Blender (bpy), export the OBJ and the .geo.json template.

Run inside Blender (Blender MCP or `blender -b --python tools/sculpt_sgardian_sword.py -- export`).
Builds one object per mesh bone of docs/prompts/sgardian_sword_blender.md in the collection "sgardian_sword" and
tags every face with the int attribute "zmat" read by tools/paint_sgardian_sword_hd.py. The frame also carries the
float vertex attribute "band_f" (0 at the window lip, 1 at the cutting edge) for the painter.
Units, axes and the Builder come from tools/sculpt_proto_zio_sword.py. Layout numbers live in
tools/sgardian_sword_layout.py.
"""
import json
import math
import os
import sys

import bmesh
import bpy
from mathutils import Vector
from mathutils.geometry import tessellate_polygon

_TOOLS = os.path.dirname(os.path.abspath(__file__))
if _TOOLS not in sys.path:
    sys.path.insert(0, _TOOLS)
from sculpt_proto_zio_sword import ATLAS, U, Builder  # noqa: E402
import sgardian_sword_layout as L  # noqa: E402

ROOT = os.path.dirname(_TOOLS)
ASSETS = os.path.join(ROOT, "cosmic-zionic", "src", "main", "resources", "assets", "cosmiczionic")
COLLECTION = "sgardian_sword"
BONES = L.MESH_BONES

# zmat tags (per object)
FRAME_FACE, FRAME_LIP, FRAME_EDGE = 1, 2, 3            # blade_core: facets, lip wall, cutting edge wall
VOID = 1                                             # blade_void
GRIP, COLLAR, STEM, CAP = 1, 2, 3, 4                 # hilt_group
SPHERE, DISK = 1, 2                                  # black_hole
RING, PLANET = 1, 2                                  # ring_amber, ring_rose
CRYSTAL_FACE, CRYSTAL_EDGE = 1, 2                    # guard shards and pommel claws
HELIX_TAG = 1
ORB = 1


def done(b, col, deg):
    """Merge, orient, then mark sharp every edge whose faces meet above deg (needs fresh face normals)."""
    bmesh.ops.remove_doubles(b.bm, verts=b.bm.verts, dist=1e-6)
    bmesh.ops.recalc_face_normals(b.bm, faces=b.bm.faces)
    b.bm.normal_update()
    b._mark_sharp(deg)
    return b.finish(col)


def tri_fill(b, ring, tag, flip=False):
    """Triangulate a planar (possibly concave) vertex ring with tessellate_polygon."""
    co = [v.co.copy() for v in ring]
    for t in tessellate_polygon([co]):
        vs = [ring[i] for i in t]
        b.face(vs[::-1] if flip else vs, tag)


# ------------------------------------------------------------------ blade_core: open window frame
def build_frame(col):
    """Band between the window loop and the outer loop. Each rib is a closed cross-section:
    lip top -> facets -> edge top -> edge bottom -> facets -> lip bottom (FRAME_PROFILE, mirrored in z)."""
    b = Builder("blade_core")
    band = b.bm.verts.layers.float.new("band_f")
    outer = L.full_loop(L.right_outer())
    window = L.full_loop(L.right_window())
    prof = L.FRAME_PROFILE
    m = len(prof)
    ribs = []
    for (ox, oy), (wx, wy) in zip(outer, window):
        top = [(wx + f * (ox - wx), wy + f * (oy - wy), z, f) for f, z in prof]
        bottom = [(x, y, -z, f) for x, y, z, f in reversed(top)]
        ring = []
        for x, y, z, f in top + bottom:
            v = b.vert((x, y, z))
            v[band] = f
            ring.append(v)
        ribs.append(ring)
    n = len(ribs)
    k = len(ribs[0])                                 # 2 m
    for i in range(n):
        a, c = ribs[i], ribs[(i + 1) % n]
        for j in range(k):
            jj = (j + 1) % k
            if j == m - 1:
                tag = FRAME_EDGE                     # edge top -> edge bottom
            elif j == k - 1:
                tag = FRAME_LIP                      # lip bottom -> lip top
            else:
                tag = FRAME_FACE
            b.face([a[j], c[j], c[jj], a[jj]], tag, True)
    plates(b, band)
    return done(b, col, 14.0)


def _model(v):
    return v.co.x / U, v.co.z / U, -v.co.y / U


def _interior(f):
    """0 on the lip wall (f = 0) and on the cutting edge (f = 1), 1 on the facets between: those keep FRAME_PROFILE."""
    return min(1.0, max(0.0, f / 0.10)) * min(1.0, max(0.0, (1.0 - f) / 0.20))


def plates(b, band):
    """Split the band into plates (sgardian_sword_layout.seams): three bisections per full seam make a shallow V groove
    (the short notches are painted only, to stay under L.TRI_CEILING),
    the tip cap becomes a gem point with a ridge on the axis and the plate between the two full seams stands a step
    higher. Only interior facet vertices move (|z|), so outline, window and the lip and edge walls stay identical."""
    bm = b.bm
    centre = set()
    for seam in L.seams()[:len(L.SEAM_FULL)]:
        (xo, yo), (xl, yl), reach = seam
        dx, dy = xl - xo, yl - yo
        ln = math.hypot(dx, dy)
        nx, ny = dy / ln, -dx / ln                        # normal toward the tip side
        for side in (1, -1):
            def near(f):
                for v in f.verts:
                    x, y, _ = _model(v)
                    t = ((side * x - xo) * dx + (y - yo) * dy) / (ln * ln)
                    d = abs((side * x - xo) * nx + (y - yo) * ny)
                    if side * x < -1e-6 or d > 0.9 or not -0.6 < t < 1.6:
                        return False
                return True
            for off in (-L.SEAM_HALF, 0.0, L.SEAM_HALF):
                faces = [f for f in bm.faces if near(f)]
                edges = {e for f in faces for e in f.edges}
                verts = {v for f in faces for v in f.verts}
                co = Vector((side * (xo + nx * off) * U, 0.0, (yo + ny * off) * U))
                no = Vector((side * nx, 0.0, ny))
                res = bmesh.ops.bisect_plane(bm, geom=faces + list(edges) + list(verts), dist=1e-6,
                                             plane_co=co, plane_no=no)
                if off == 0.0:
                    centre.update(v for v in res["geom_cut"] if isinstance(v, bmesh.types.BMVert))
    cap, upper = L.seams()[0], L.seams()[1]
    outer = L.right_outer()[:L.N_BLADE + 1]
    for v in bm.verts:
        x, y, z = _model(v)
        ax, f = abs(x), v[band]
        w = _interior(f)
        if w == 0.0 or z == 0.0:
            continue
        az = abs(z)
        if v in centre:
            az -= L.SEAM_DEPTH * w
        elif L.seam_side(cap, ax, y) > 0:
            xo = L._x_at(outer, min(y, L.TIP_Y - 1e-4)) or 1e-3
            az += (L.tip_crest(ax, y, xo) - az) * w
        elif L.seam_side(upper, ax, y) > 0:
            az += L.PLATE_STEP * w
        v.co.y = -math.copysign(az, z) * U


# ------------------------------------------------------------------ blade_void: dark plate in the middle
def build_void(col):
    b = Builder("blade_void")
    loop = L.full_loop(L.right_window())
    # push the plate under the lip wall: offset away from the window centre line along the rib direction
    outer = L.full_loop(L.right_outer())
    pts = []
    for (wx, wy), (ox, oy) in zip(loop, outer):
        dx, dy = ox - wx, oy - wy
        d = math.hypot(dx, dy) or 1.0
        pts.append((wx + dx / d * L.VOID_INSET, wy + dy / d * L.VOID_INSET))
    top = [b.vert((x, y, L.VOID_Z + L.VOID_GAP)) for x, y in pts]
    bot = [b.vert((x, y, L.VOID_Z - L.VOID_GAP)) for x, y in pts]
    tri_fill(b, top, VOID)
    tri_fill(b, bot, VOID, flip=True)
    n = len(pts)
    for i in range(n):
        j = (i + 1) % n
        b.face([top[i], bot[i], bot[j], top[j]], VOID)
    return done(b, col, 10.0)


# ------------------------------------------------------------------ hilt_group
def octa_bicone(b, y, r, h, seg, tag):
    b.lathe([(0.0, y - h), (r * 0.72, y - h), (r, y), (r * 0.72, y + h), (0.0, y + h)], seg, lambda j: tag,
            sharp_deg=5.0)


def build_hilt(col):
    b = Builder("hilt_group")
    gt, gb = L.GRIP_TOP, L.GRIP_BOTTOM
    mid = 0.5 * (gt + gb)
    grip = [(0.0, gb - 0.02)]
    for i in range(9):
        y = gb + (gt - gb) * i / 8
        w = abs(y - mid) / (0.5 * (gt - gb))
        grip.append((L.GRIP_R_MID + (L.GRIP_R - L.GRIP_R_MID) * w * w, y))
    grip.append((0.0, gt + 0.02))
    b.lathe(grip, 20, lambda j: GRIP, sharp_deg=60.0)
    for y, r in L.COLLARS:
        octa_bicone(b, y, r, L.COLLAR_H, 8, COLLAR)
    # seat stem: from the top collar into the black hole, ending hidden at its centre. Nothing solid reaches the
    # blade: the universe rivers (VFX) are what connect it to the guard.
    b.lathe([(0.0, gt - 0.1), (L.STEM_R, gt - 0.1), (L.STEM_R, L.BH_C[1]), (0.0, L.BH_C[1])], 8, lambda j: STEM,
            sharp_deg=30.0)
    # pommel cap: downward crystal under the last collar, then a thin neck into the orb core
    ct, tip = L.CAP_TOP, L.CAP_TIP
    b.lathe([(0.0, ct + 0.08), (0.46, ct), (0.30, tip + 0.28), (0.0, tip)], 8, lambda j: CAP, sharp_deg=5.0)
    core_top = L.POMMEL_C[1] + L.ORB_CORE_R
    b.lathe([(0.0, tip + 0.05), (L.NECK_R, tip + 0.05), (L.NECK_R, core_top - 0.08), (0.0, core_top - 0.08)], 6,
            lambda j: CAP, sharp_deg=30.0)
    return done(b, col, 30.0)


# ------------------------------------------------------------------ black hole + accretion disk
def sphere(b, c, r, seg, rings, tag):
    prof = [(r * math.sin(math.pi * i / rings), -r * math.cos(math.pi * i / rings)) for i in range(rings + 1)]
    prof[0] = (0.0, prof[0][1])
    prof[-1] = (0.0, prof[-1][1])
    start = len(b.bm.verts)
    b.lathe(prof, seg, lambda j: tag, sharp_deg=80.0)
    b.bm.verts.ensure_lookup_table()
    for v in b.bm.verts[start:]:
        v.co.x += c[0] * U
        v.co.y += -c[2] * U
        v.co.z += c[1] * U


def build_black_hole(col):
    b = Builder("black_hole")
    sphere(b, L.BH_C, L.BH_R, 28, 16, SPHERE)
    t = math.radians(L.DISK_TILT)
    cx, cy, cz = L.BH_C
    seg = 56

    def p(r, a, z):
        x, y0, z0 = r * math.cos(a), z, r * math.sin(a)      # flat disk in the xz plane, then tilt about x
        return (cx + x, cy + y0 * math.cos(t) - z0 * math.sin(t), cz + y0 * math.sin(t) + z0 * math.cos(t))
    rings = []
    for i in range(seg):
        a = 2 * math.pi * i / seg
        rings.append([b.vert(p(L.DISK_R0, a, L.DISK_HALF)), b.vert(p(L.DISK_R1, a, L.DISK_HALF)),
                      b.vert(p(L.DISK_R1, a, -L.DISK_HALF)), b.vert(p(L.DISK_R0, a, -L.DISK_HALF))])
    for i in range(seg):
        r0, r1 = rings[i], rings[(i + 1) % seg]
        for j in range(4):
            jj = (j + 1) % 4
            b.face([r0[j], r0[jj], r1[jj], r1[j]], DISK, j in (0, 2))
    return done(b, col, 30.0)


# ------------------------------------------------------------------ rings with their planets
def build_ring(col, name):
    b = Builder(name)
    u, v, n = L.ring_axes(name)
    _, radius, pr, phase = L.RINGS[name]
    c = L.BH_C
    seg, sides, t = 72, 8, L.RING_TUBE
    rings = []
    for i in range(seg):
        a = 2 * math.pi * i / seg
        d = [u[k] * math.cos(a) + v[k] * math.sin(a) for k in range(3)]
        ctr = [c[k] + radius * d[k] for k in range(3)]
        rings.append([b.vert(tuple(ctr[k] + t * (d[k] * math.cos(2 * math.pi * j / sides)
                                                   + n[k] * math.sin(2 * math.pi * j / sides)) for k in range(3)))
                      for j in range(sides)])
    for i in range(seg):
        r0, r1 = rings[i], rings[(i + 1) % seg]
        for j in range(sides):
            jj = (j + 1) % sides
            b.face([r0[j], r1[j], r1[jj], r0[jj]], RING, True)
    sphere(b, L.ring_point(name, phase), pr, 16, 10, PLANET)
    return done(b, col, 50.0)


# ------------------------------------------------------------------ faceted crystal slabs (shards, claws)
def crystal_slab(b, poly, half, edge, inset):
    """Polygon (CCW, model xy) as a crystal: flat face inset at +-half, bevel down to the rim at +-edge."""
    poly = L.ccw(poly)
    inner = L.inset(poly, inset)
    n = len(poly)
    ft = [b.vert((x, y, half)) for x, y in inner]
    fb = [b.vert((x, y, -half)) for x, y in inner]
    et = [b.vert((x, y, edge)) for x, y in poly]
    eb = [b.vert((x, y, -edge)) for x, y in poly]
    tri_fill(b, ft, CRYSTAL_FACE)
    tri_fill(b, fb, CRYSTAL_FACE, flip=True)
    for i in range(n):
        j = (i + 1) % n
        b.face([ft[i], et[i], et[j], ft[j]], CRYSTAL_EDGE)
        b.face([et[i], eb[i], eb[j], et[j]], CRYSTAL_EDGE)
        b.face([eb[i], fb[i], fb[j], eb[j]], CRYSTAL_EDGE)


def build_shard(col, name):
    b = Builder(name)
    crystal_slab(b, L.shard_poly(L.SHARDS[name]), L.SHARD_HALF, L.SHARD_EDGE, L.SHARD_INSET)
    return done(b, col, 10.0)


def build_claws(col, name):
    b = Builder(name)
    for poly in L.claw_polys(L.CLAWS[name]):
        crystal_slab(b, poly, L.CLAW_HALF, L.CLAW_EDGE, 0.12)
    return done(b, col, 10.0)


# ------------------------------------------------------------------ grip helix and pommel orb
def build_helix(col, name):
    b = Builder(name)
    ph = math.radians(L.HELIX[name])
    y0, y1 = L.GRIP_BOTTOM + 0.35, L.GRIP_TOP - 0.35
    seg, sides, t = 120, 6, L.HELIX_TUBE
    pts = []
    for i in range(seg + 1):
        f = i / seg
        a = 2 * math.pi * L.HELIX_TURNS * f + ph
        pts.append((L.HELIX_R * math.sin(a), y0 + (y1 - y0) * f, L.HELIX_R * math.cos(a)))
    rings = []
    for i, p in enumerate(pts):
        q0, q1 = pts[max(0, i - 1)], pts[min(seg, i + 1)]
        tg = [q1[k] - q0[k] for k in range(3)]
        ln = math.sqrt(sum(c * c for c in tg))
        tg = [c / ln for c in tg]
        rad = [p[0], 0.0, p[2]]
        rl = math.hypot(rad[0], rad[2])
        rad = [rad[0] / rl, 0.0, rad[2] / rl]
        bn = [tg[1] * rad[2] - tg[2] * rad[1], tg[2] * rad[0] - tg[0] * rad[2], tg[0] * rad[1] - tg[1] * rad[0]]
        rings.append([b.vert(tuple(p[k] + t * (rad[k] * math.cos(2 * math.pi * j / sides)
                                               + bn[k] * math.sin(2 * math.pi * j / sides)) for k in range(3)))
                      for j in range(sides)])
    for i in range(seg):
        r0, r1 = rings[i], rings[i + 1]
        for j in range(sides):
            jj = (j + 1) % sides
            b.face([r0[j], r1[j], r1[jj], r0[jj]], HELIX_TAG, True)
    b.face(list(reversed(rings[0])), HELIX_TAG)
    b.face(list(rings[-1]), HELIX_TAG)
    return done(b, col, 65.0)


def build_orb(col):
    b = Builder("pommel_orb")
    sphere(b, (0.0, L.POMMEL_C[1], 0.0), L.ORB_CORE_R, 24, 14, ORB)
    return done(b, col, 30.0)


# ------------------------------------------------------------------ UV
def _to_atlas(px, py):
    return px / ATLAS, 1.0 - py / ATLAS


def uv_frame(ob):
    """Planar and mirrored (sgardian_sword_layout.frame_uv_px): front/back and left/right share texels (runes and
    metal are symmetric). The walls collapse onto the outlines and take the colour of the adjacent facet."""
    me = ob.data
    uv = me.uv_layers.new(name="UVMap")
    for loop in me.loops:
        co = me.vertices[loop.vertex_index].co
        uv.data[loop.index].uv = _to_atlas(*L.frame_uv_px(co.x / U, co.z / U))


def uv_void(ob):
    loop = L.full_loop(L.right_window())
    ymin, ymax = min(y for _, y in loop) - 0.1, max(y for _, y in loop) + 0.1
    xm = max(abs(x) for x, _ in loop) + 0.1
    x0, y0, x1, y1 = L.RECT_VOID
    me = ob.data
    uv = me.uv_layers.new(name="UVMap")
    for loop_ in me.loops:
        co = me.vertices[loop_.vertex_index].co
        x, y = co.x / U, co.z / U
        uv.data[loop_.index].uv = _to_atlas(x0 + (x + xm) / (2 * xm) * (x1 - x0), y0 + (ymax - y) / (ymax - ymin) * (y1 - y0))


def uv_pack_together(obs, rect):
    """Smart-project and pack several objects into one shared rectangle of the atlas."""
    bpy.ops.object.select_all(action="DESELECT")
    for ob in obs:
        ob.select_set(True)
        ob.data.uv_layers.new(name="UVMap")
        for p in ob.data.polygons:
            p.select = True
    bpy.context.view_layer.objects.active = obs[0]
    with bpy.context.temp_override(active_object=obs[0], object=obs[0], selected_objects=obs,
                                   selected_editable_objects=obs, objects_in_mode=obs):
        bpy.ops.object.mode_set(mode="EDIT")
        bpy.ops.mesh.select_all(action="SELECT")
        bpy.ops.uv.smart_project(angle_limit=math.radians(55), island_margin=0.01, scale_to_bounds=False)
        bpy.ops.uv.pack_islands(margin=0.01, rotate=True)
        bpy.ops.object.mode_set(mode="OBJECT")
    x0, y0, x1, y1 = rect
    for ob in obs:
        for d in ob.data.uv_layers.active.data:
            u, v = d.uv
            d.uv = _to_atlas(x0 + u * (x1 - x0), y0 + (1.0 - v) * (y1 - y0))


# ------------------------------------------------------------------ .geo.json template and OBJ
def geo_box(ob, mask=None):
    me = ob.data
    tag = me.attributes.get("zmat")
    vs = set()
    for poly in me.polygons:
        if mask is None or tag.data[poly.index].value in mask:
            vs.update(poly.vertices)
    pts = [me.vertices[i].co for i in vs]
    lo = [min(p.x for p in pts) / U, min(p.z for p in pts) / U, min(-p.y for p in pts) / U]
    hi = [max(p.x for p in pts) / U, max(p.z for p in pts) / U, max(-p.y for p in pts) / U]
    return lo, hi


def cube(lo, hi):
    return {"origin": [round(v, 3) for v in lo], "size": [round(h - l, 3) for l, h in zip(lo, hi)], "uv": [0, 0]}


def write_geo(path):
    """Template .geo.json: skeleton, pivots and bounding-box cubes (hidden in game by the OBJ layer)."""
    bones = []
    for name in BONES:
        ob = bpy.data.objects[name]
        if name == "hilt_group":
            cubes = [cube(*geo_box(ob, g)) for g in ({GRIP, COLLAR}, {STEM}, {CAP})]
        else:
            cubes = [cube(*geo_box(ob))]
        bone = {"name": name, "pivot": [round(v, 4) for v in L.pivot(name)], "cubes": cubes}
        if name in L.PARENT:
            bone["parent"] = L.PARENT[name]
        bones.append(bone)
    bones.append({"name": "tip_vfx", "parent": "blade_core", "pivot": [round(v, 4) for v in L.pivot("tip_vfx")]})
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + L.NAME, "texture_width": 512, "texture_height": 512,
                        "visible_bounds_width": 3, "visible_bounds_height": 3.5, "visible_bounds_offset": [0, 1.0, 0]},
        "bones": bones}]}
    with open(path, "w", encoding="utf-8") as f:
        json.dump(geo, f, indent=1)


def export_obj(path):
    bpy.ops.object.select_all(action="DESELECT")
    for n in BONES:
        bpy.data.objects[n].select_set(True)
    bpy.context.view_layer.objects.active = bpy.data.objects[BONES[0]]
    bpy.ops.wm.obj_export(filepath=path, forward_axis="NEGATIVE_Z", up_axis="Y", export_selected_objects=True,
                          export_uv=True, export_normals=True, export_triangulated_mesh=True,
                          export_materials=False, apply_modifiers=True)


def export_all():
    export_obj(os.path.join(ASSETS, "zionic_mesh", "item", L.NAME + ".obj"))
    write_geo(os.path.join(ASSETS, "geckolib", "models", "item", L.NAME + ".geo.json"))


# ------------------------------------------------------------------ build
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
        "hilt_group": build_hilt(col),
        "blade_core": build_frame(col),
        "blade_void": build_void(col),
        "black_hole": build_black_hole(col),
        "pommel_orb": build_orb(col),
    }
    for name in L.RINGS:
        obs[name] = build_ring(col, name)
    for name in L.SHARDS:
        obs[name] = build_shard(col, name)
    for name in L.HELIX:
        obs[name] = build_helix(col, name)
    for name in L.CLAWS:
        obs[name] = build_claws(col, name)
    uv_frame(obs["blade_core"])
    uv_void(obs["blade_void"])
    uv_pack_together([obs[n] for n in BONES if n not in ("blade_core", "blade_void")], L.RECT_REST)
    return obs


if __name__ == "__main__":
    build()
    if "export" in sys.argv:
        export_all()
