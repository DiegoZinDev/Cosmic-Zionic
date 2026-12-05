"""Recreate the Entropic Sword hybrid mesh in Blender (bpy), export the OBJ and the .geo.json template.

Run inside Blender (Blender MCP or `blender -b --python tools/sculpt_entropic_sword.py -- export`).
Builds one object per mesh bone of docs/prompts/entropic_sword_blender.md in the collection
"entropic_sword", unwraps them into one 512x512 atlas (the energy spine gets its own undistorted
rectangle, entropic_sword_layout.SPINE_RECT) and tags every face with the int attribute "zmat" read by
tools/paint_entropic_sword_hd.py. Units, axes and the Builder come from tools/sculpt_proto_zio_sword.py.
Layout numbers live in tools/entropic_sword_layout.py.
"""
import json
import math
import os
import sys

import bpy
from mathutils import Vector
from mathutils.geometry import tessellate_polygon

_TOOLS = os.path.dirname(os.path.abspath(__file__))
if _TOOLS not in sys.path:
    sys.path.insert(0, _TOOLS)
from sculpt_proto_zio_sword import ATLAS, U, Builder, uv_planar  # noqa: E402
import entropic_sword_layout as L  # noqa: E402

ROOT = os.path.dirname(_TOOLS)
ASSETS = os.path.join(ROOT, "cosmic-zionic", "src", "main", "resources", "assets", "cosmiczionic")
COLLECTION = "entropic_sword"
BONES = ("hilt_group", "pommel_plasma", "eye_iris", "eye_lid_top", "eye_lid_bottom", "blade_core") + L.PIECE_ORDER

# zmat tags (keep in sync with tools/paint_entropic_sword_hd.py)
# hilt_group
GRIP, COLLAR, CHAIN, WING, WING_EDGE, _WING_WALL, RIM, SCLERA, CLAW, CLAW_EDGE = range(1, 11)   # 6: free (no wall)
# shards
SHARD_FACE, SHARD_EDGE, SHARD_RUNE = 1, 2, 3     # SHARD_RUNE: rune decal over both faces
# eye
IRIS, IRIS_WALL = 1, 2
LID, LID_INNER, LID_LIP = 1, 2, 3
# blade_core / pommel_plasma
SPINE, ORB = 1, 1

RECT_REST = (40, 4, 360, 324)        # ajuste 05: every bone except the spine, the pieces and the chain (was 354 px)
RECT_CHAIN = (50, 480, 146, 508)     # one torus island shared by every chain link (identical islands overlap)
CHAIN_MAJOR, CHAIN_MINOR = 12, 6


# ---------------------------------------------------------------- helpers
def hex_point(k, s):
    """Point on the eye hexagon scaled by k; s in [0, 6) walks the six edges counter-clockwise."""
    i = int(s) % 6
    f = s - int(s)
    (x0, y0), (x1, y1) = L.EYE_HEX[i], L.EYE_HEX[(i + 1) % 6]
    return (k * (x0 + (x1 - x0) * f), L.EYE_C + k * (y0 + (y1 - y0) * f))


def hex_loop(k, per_edge):
    return [hex_point(k, i / per_edge) for i in range(6 * per_edge)]


def plate(b, outline, face_z, inset_d, face_tag, edge_tag, z0=0.0):
    """Knife-edged plate: flat inset faces at +-face_z, front and back chamfers meet on the outline at z = 0.

    The outline ring is shared by both chamfers, so there is no side wall: seen from any angle the edge is one
    continuous chamfer band (the neon edge).
    """
    outline = L.ccw(outline)
    inner = L.inset(outline, inset_d)
    n = len(outline)
    edge = [b.vert((x, y, z0)) for x, y in outline]
    tris = tessellate_polygon([[Vector((x, y, 0.0)) for x, y in inner]])
    for sz in (-1, 1):
        fi = [b.vert((x, y, z0 + sz * face_z)) for x, y in inner]
        for tri in tris:
            b.face([fi[i] for i in tri], face_tag)
        for j in range(n):
            k = (j + 1) % n
            b.face([fi[j], edge[j], edge[k], fi[k]], edge_tag)


# ---------------------------------------------------------------- blade_core: energy spine
def build_spine(col):
    """Small blade: flat faces, knife edges (z = 0) on the outline, long sharp point (entropic_sword_layout)."""
    b = Builder("blade_core")
    ys = [L.SPINE_Y0 + i * 0.5 for i in range(int((L.SPINE_TAPER - L.SPINE_Y0) / 0.5) + 1)]
    ys[-1] = L.SPINE_TAPER
    ys += [19.2, 19.6, 20.0, 20.4, 20.8, 21.1, 21.4, 21.7, 21.95]
    rings = []
    for y in ys:
        w = L.spine_half(y)
        f = max(w - L.SPINE_EDGE, w * 0.3)                     # flat face half width
        t = L.SPINE_T * min(1.0, w / L.SPINE_HALF_TOP) ** 0.6
        rings.append([(-w, y, 0.0), (-f, y, -t), (f, y, -t), (w, y, 0.0), (f, y, t), (-f, y, t)])
    b.loft(rings, tag_fn=lambda i, j: SPINE, smooth=False, cap_start=True, tip=(0.0, L.SPINE_Y1, 0.0))
    return b.finish(col)


# ---------------------------------------------------------------- shards
RUNE_LIFT = 0.012            # decal height over the face (u)


def build_shard(col, name):
    b = Builder(name)
    z0 = L.piece_z(name)
    plate(b, L.SHARDS[name], L.SHARD_FACE_Z, L.SHARD_INSET, SHARD_FACE, SHARD_EDGE, z0)
    decal = L.rune_decal(name)
    tris = tessellate_polygon([[Vector((x, y, 0.0)) for x, y in decal]])
    for sz in (-1, 1):                   # just above each face, same normal: invisible border, sharp rune
        vs = [b.vert((x, y, z0 + sz * (L.SHARD_FACE_Z + RUNE_LIFT))) for x, y in decal]
        for tri in tris:
            b.face([vs[i] for i in tri], SHARD_RUNE)
    return b.finish(col)


# ---------------------------------------------------------------- eye: sclera (hilt_group), iris, lids
SCLERA_RINGS = (0.10, 0.22, 0.36, 0.50, 0.63, 0.74, 0.83, 0.90, 0.95, 0.985, 1.0)
EYE_PER_EDGE = 6


def build_sclera(b):
    n = 6 * EYE_PER_EDGE
    loops = {}
    for sz in (-1, 1):
        c = b.vert((0.0, L.EYE_C, sz * (L.SCLERA_Z0 + L.SCLERA_ZB)))
        prev = None
        for k in SCLERA_RINGS:
            ring = [b.vert((x, y, sz * L.sclera_z(x, y) if k < 1.0 else sz * L.SCLERA_Z0)) for x, y in hex_loop(k, EYE_PER_EDGE)]
            for j in range(n):
                jn = (j + 1) % n
                if prev is None:
                    b.face([c, ring[j], ring[jn]], SCLERA, True)
                else:
                    b.face([prev[j], ring[j], ring[jn], prev[jn]], SCLERA, True)
            prev = ring
        loops[sz] = prev
    for j in range(n):       # hidden band under the rim closes the eyeball
        jn = (j + 1) % n
        b.face([loops[-1][j], loops[1][j], loops[1][jn], loops[-1][jn]], SCLERA)


def build_rim(b):
    """Neon orbit rim: closed profile swept along the miter offsets of the eye hexagon."""
    prof = [(-0.03, 0.08), (0.0, 0.56), (0.06, L.RIM_Z), (0.24, L.RIM_Z), (L.RIM_D, 0.52),
            (L.RIM_D, -0.52), (0.24, -L.RIM_Z), (0.06, -L.RIM_Z), (0.0, -0.56), (-0.03, -0.08)]
    base = [(x, y + L.EYE_C) for x, y in L.EYE_HEX]
    per = 4
    path = []        # (point, outward offset direction scaled for a unit offset)
    for i in range(6):
        p0, p1 = base[i], base[(i + 1) % 6]
        for s in range(per):
            f = s / per
            path.append((p0[0] + (p1[0] - p0[0]) * f, p0[1] + (p1[1] - p0[1]) * f, i, s == 0))
    unit = {}
    for i in range(6):
        off = L.offset_out(base, 1.0)
        unit[i] = (off[i][0] - base[i][0], off[i][1] - base[i][1])
    rings = []
    for x, y, i, corner in path:
        if corner:
            ox, oy = unit[i]
        else:
            p0, p1 = base[i], base[(i + 1) % 6]
            ex, ey = p1[0] - p0[0], p1[1] - p0[1]
            ln = math.hypot(ex, ey)
            ox, oy = ey / ln, -ex / ln          # outward normal of a CCW edge
        rings.append([b.vert((x + ox * d, y + oy * d, z)) for d, z in prof])
    m, n = len(prof), len(rings)
    for i in range(n):
        a, c = rings[i], rings[(i + 1) % n]
        for j in range(m):
            k = (j + 1) % m
            b.face([a[j], c[j], c[k], a[k]], RIM)


def build_iris(col):
    b = Builder("eye_iris")
    seg, rings = 28, (0.0, 0.25, 0.45, 0.6, 0.68)
    for sz in (-1, 1):
        top = L.SCLERA_Z0 + L.SCLERA_ZB + 0.03
        ctr = b.vert((0.0, L.EYE_C, sz * (top + 0.07)))
        prev = None
        for r in rings[1:]:
            z = top + 0.07 * (1 - (r / L.IRIS_R) ** 2)
            ring = [b.vert((r * math.cos(2 * math.pi * i / seg), L.EYE_C + r * math.sin(2 * math.pi * i / seg), sz * z))
                    for i in range(seg)]
            for i in range(seg):
                k = (i + 1) % seg
                if prev is None:
                    b.face([ctr, ring[i], ring[k]] if sz > 0 else [ctr, ring[k], ring[i]], IRIS, True)
                else:
                    vs = [prev[i], ring[i], ring[k], prev[k]]
                    b.face(vs if sz > 0 else list(reversed(vs)), IRIS, True)
            prev = ring
        low = [b.vert((L.IRIS_R * math.cos(2 * math.pi * i / seg), L.EYE_C + L.IRIS_R * math.sin(2 * math.pi * i / seg),
                       sz * (L.SCLERA_Z0 + L.SCLERA_ZB - 0.05))) for i in range(seg)]
        for i in range(seg):
            k = (i + 1) % seg
            vs = [prev[i], low[i], low[k], prev[k]]
            b.face(vs if sz > 0 else list(reversed(vs)), IRIS_WALL)
    ob = b.finish(col)
    return ob


LIP_DY = 0.04


def build_lid(col, name, top):
    """Lid shell over one half of the eye, both faces. Closed at scale 1; squashed to a fold when open."""
    b = Builder(name)
    sgn = 1.0 if top else -1.0
    rows, cols = 9, 18
    for sz in (-1, 1):
        grid_o, grid_i = [], []
        for r in range(rows + 1):
            dy = LIP_DY + (L.EYE_H - LIP_DY) * (r / rows) ** 1.15
            xm = L.EYE_W - L.EYE_K * dy
            y = L.EYE_C + sgn * dy
            ro, ri = [], []
            for c in range(cols + 1):
                x = -xm + 2 * xm * c / cols
                s = L.sclera_z(x, y)
                ro.append(b.vert((x, y, sz * (s + L.LID_GAP_OUT))))
                ri.append(b.vert((x, y, sz * (s + L.LID_GAP_IN))))
            grid_o.append(ro)
            grid_i.append(ri)
        for r in range(rows):
            for c in range(cols):
                b.face([grid_o[r][c], grid_o[r][c + 1], grid_o[r + 1][c + 1], grid_o[r + 1][c]], LID, True)
                b.face([grid_i[r][c], grid_i[r + 1][c], grid_i[r + 1][c + 1], grid_i[r][c + 1]], LID_INNER, True)
        # rounded lip along the seam (row 0), plain walls on the sides and the rim edge (hidden under the rim)
        y0 = L.EYE_C
        lip = []
        for c in range(cols + 1):
            o, i = grid_o[0][c].co, grid_i[0][c].co
            x = o.x / U
            zm = (abs(o.y) + abs(i.y)) / 2 / U
            lip.append(b.vert((x, y0, sz * zm)))   # both lips meet on the seam
        for c in range(cols):
            b.face([grid_o[0][c], lip[c], lip[c + 1], grid_o[0][c + 1]], LID_LIP, True)
            b.face([lip[c], grid_i[0][c], grid_i[0][c + 1], lip[c + 1]], LID_LIP, True)
        for r in range(rows):
            for c in (0, cols):
                b.face([grid_o[r][c], grid_i[r][c], grid_i[r + 1][c], grid_o[r + 1][c]], LID_INNER)
        for c in range(cols):
            b.face([grid_o[rows][c], grid_i[rows][c], grid_i[rows][c + 1], grid_o[rows][c + 1]], LID_INNER)
        for c in (0, cols):
            b.face([grid_o[0][c], grid_i[0][c], lip[c]], LID_LIP)
    return b.finish(col)


# ---------------------------------------------------------------- hilt_group
def build_wings(b):
    for side in (1, -1):
        outline = [(side * x, y) for x, y in L.WING]
        plate(b, outline, L.WING_FACE_Z, L.WING_INSET, WING, WING_EDGE)


def build_grip(b):
    prof = [(0.0, L.GRIP_Y0), (L.GRIP_R, L.GRIP_Y0), (L.GRIP_R, L.GRIP_Y1), (0.0, L.GRIP_Y1)]
    b.lathe(prof, 16, lambda j: GRIP, sharp_deg=60.0)
    for y0, y1, r in (L.COLLAR_TOP, L.COLLAR_BOTTOM):
        h = y1 - y0
        cprof = [(0.0, y0), (r * 0.82, y0), (r, y0 + h * 0.2), (r, y1 - h * 0.2), (r * 0.82, y1), (0.0, y1)]
        b.lathe(cprof, 16, lambda j: COLLAR, sharp_deg=40.0)


def chain_frame(s, R, pitch_y, theta_per_len):
    """Helix around the grip (geo units): position, tangent, outward normal and binormal at arc length s."""
    th = s * theta_per_len
    p = Vector((R * math.cos(th), L.CHAIN_Y0 + th / (2 * math.pi) * pitch_y, R * math.sin(th)))
    t = Vector((-R * math.sin(th) * theta_per_len, pitch_y / (2 * math.pi) * theta_per_len, R * math.cos(th) * theta_per_len))
    t.normalize()
    n = Vector((math.cos(th), 0.0, math.sin(th)))
    bn = n.cross(t).normalized()
    return p, t, n, bn


def build_chain(b):
    """Interlocked links (alternately tilted +-45 deg) bent along a 4-turn helix around the grip."""
    hl, hw, wr = L.CHAIN_LINK_HALF_LEN, L.CHAIN_LINK_HALF_W, L.CHAIN_WIRE
    cw, cs = hw - wr, hl - hw              # centre-line half width, half straight length
    tilt = math.radians(45.0)
    reach = cw * math.sin(tilt) + wr
    R = L.GRIP_R + reach - 0.01            # lowest wire just touches the grip
    pitch_y = (L.CHAIN_Y1 - L.CHAIN_Y0) / L.CHAIN_TURNS
    per_turn = math.hypot(2 * math.pi * R, pitch_y)
    total = per_turn * L.CHAIN_TURNS
    theta_per_len = 2 * math.pi / per_turn
    count = int((total - 2 * hl) / L.CHAIN_PITCH) + 1
    major, minor = CHAIN_MAJOR, CHAIN_MINOR
    ij = b.bm.verts.layers.int.new("chain_ij")
    # stadium centre line in (s, w)
    path = []
    for i in range(major):
        a = 2 * math.pi * i / major
        ca, sa = math.cos(a), math.sin(a)
        path.append((cs * (1 if ca >= 0 else -1) + cw * ca, cw * sa, ca, sa))
    tris = 0
    for li in range(count):
        sc = hl + li * L.CHAIN_PITCH
        al = tilt if li % 2 == 0 else -tilt
        rings = []
        for s0, w0, nx, nw in path:
            ring = []
            for m in range(minor):
                bm_ = 2 * math.pi * m / minor
                # minor circle: in-plane (along the stadium normal) and out-of-plane (h)
                ds, dw, dh = wr * math.cos(bm_) * nx, wr * math.cos(bm_) * nw, wr * math.sin(bm_)
                s, w, h = s0 + ds, w0 + dw, dh
                bcomp = w * math.cos(al) - h * math.sin(al)
                ncomp = w * math.sin(al) + h * math.cos(al)
                p, _t, n, bn = chain_frame(sc + s, R, pitch_y, theta_per_len)
                q = p + bn * bcomp + n * ncomp
                v = b.vert((q.x, q.y, q.z))
                v[ij] = len(rings) * CHAIN_MINOR + m + 1      # torus coordinates for the shared UV island
                ring.append(v)
            rings.append(ring)
        for i in range(major):
            a, c = rings[i], rings[(i + 1) % major]
            for m in range(minor):
                k = (m + 1) % minor
                b.face([a[m], c[m], c[k], a[k]], CHAIN, True)
                tris += 2
    return count, tris


def build_claws(b):
    steps = 18
    for side in (1, -1):
        rings = []
        for i in range(steps):
            t = i / steps
            a = math.radians(L.CLAW_A0 + (L.CLAW_A1 - L.CLAW_A0) * t)
            w = 0.40 * (1 - t) ** 0.6 + 0.05
            th = 0.55 * (1 - t) ** 0.5 + 0.06
            rc = L.POMMEL_R + w / 2 - 0.01             # inner edge frames the empty plasma space (radius POMMEL_R)
            ux, uy = side * math.cos(a), math.sin(a)          # outward radial direction
            cx, cy = rc * ux, L.POMMEL_C + rc * uy
            sec = [(w / 2, 0.0), (w / 4, th / 2), (-w / 4, th / 2), (-w / 2, 0.0), (-w / 4, -th / 2), (w / 4, -th / 2)]
            rings.append([(cx + ux * r, cy + uy * r, z) for r, z in sec])
        a = math.radians(L.CLAW_A1 - 8.0)
        tip = (side * (L.POMMEL_R + 0.02) * math.cos(a), L.POMMEL_C + (L.POMMEL_R + 0.02) * math.sin(a), 0.0)
        tags = [CLAW_EDGE, CLAW, CLAW, CLAW, CLAW, CLAW_EDGE]
        b.loft(rings, tag_fn=lambda i, j: tags[j], cap_start=True, tip=tip, tip_tag=lambda j: tags[j])


def build_hilt(col):
    b = Builder("hilt_group")
    build_grip(b)
    build_claws(b)
    build_wings(b)
    build_rim(b)
    build_sclera(b)
    links, chain_tris = build_chain(b)
    ob = b.finish(col)
    ob["chain_links"] = links
    ob["chain_tris"] = chain_tris
    return ob


def build_pommel(col):
    """Only the small white core: the plasma around it (radius POMMEL_R, framed by the claws) is VFX."""
    b = Builder("pommel_plasma")
    r = L.POMMEL_CORE_R
    prof = [(0.0, L.POMMEL_C - r)]
    rings = 10
    for i in range(1, rings):
        a = -math.pi / 2 + math.pi * i / rings
        prof.append((r * math.cos(a), L.POMMEL_C + r * math.sin(a)))
    prof.append((0.0, L.POMMEL_C + r))
    b.lathe(prof, 16, lambda j: ORB, sharp_deg=80.0)
    return b.finish(col)


# ------------------------------------------------------------------------ UV
def uv_pack_together(obs, rect):
    """Smart-project and pack several objects into one shared square rectangle of the atlas.

    Chain faces are left out (see uv_chain)."""
    bpy.ops.object.select_all(action="DESELECT")
    for ob in obs:
        ob.select_set(True)
        ob.data.uv_layers.new(name="UVMap")
        tag = ob.data.attributes["zmat"].data
        chain = ob.data.attributes.get("chain_ij") is not None
        for poly in ob.data.polygons:
            poly.select = not (chain and tag[poly.index].value == CHAIN)
        # chain links have their own vertices (chain_ij > 0): keep vertex/edge flags consistent with the faces
        ij = ob.data.attributes["chain_ij"].data if chain else None
        for v in ob.data.vertices:
            v.select = not (chain and ij[v.index].value > 0)
        for e in ob.data.edges:
            e.select = all(ob.data.vertices[i].select for i in e.vertices)
    bpy.context.view_layer.objects.active = obs[0]
    with bpy.context.temp_override(active_object=obs[0], object=obs[0], selected_objects=obs,
                                   selected_editable_objects=obs, objects_in_mode=obs):
        bpy.ops.object.mode_set(mode="EDIT")
        bpy.ops.uv.smart_project(angle_limit=math.radians(55), island_margin=0.012, scale_to_bounds=False)
        bpy.ops.uv.pack_islands(margin=0.012, rotate=True)
        bpy.ops.object.mode_set(mode="OBJECT")
    x0, y0, x1, y1 = rect
    side = min(x1 - x0, y1 - y0)
    for ob in obs:
        me = ob.data
        skip = set()
        if me.attributes.get("chain_ij") is not None:
            tag = me.attributes["zmat"].data
            skip = {l for p in me.polygons if tag[p.index].value == CHAIN for l in p.loop_indices}
        for i, d in enumerate(me.uv_layers.active.data):
            if i in skip:
                continue
            u, v = d.uv
            d.uv = ((x0 + u * side) / ATLAS, 1.0 - (y0 + (1.0 - v) * side) / ATLAS)


def uv_chain(ob, rect):
    """Torus unwrap of every chain link onto the same island of rect (major angle -> u, wire angle -> v)."""
    me = ob.data
    ij = me.attributes["chain_ij"].data
    tag = me.attributes["zmat"].data
    uv = me.uv_layers.active.data
    x0, y0, x1, y1 = rect
    for p in me.polygons:
        if tag[p.index].value != CHAIN:
            continue
        cells = [divmod(ij[me.loops[l].vertex_index].value - 1, CHAIN_MINOR) for l in p.loop_indices]
        imax = max(c[0] for c in cells)
        mmax = max(c[1] for c in cells)
        for l, (i, m) in zip(p.loop_indices, cells):
            if imax == CHAIN_MAJOR - 1 and i == 0:
                i = CHAIN_MAJOR
            if mmax == CHAIN_MINOR - 1 and m == 0:
                m = CHAIN_MINOR
            px = x0 + 2 + (x1 - x0 - 4) * i / CHAIN_MAJOR
            py = y0 + 2 + (y1 - y0 - 4) * m / CHAIN_MINOR
            uv[l].uv = (px / ATLAS, 1.0 - py / ATLAS)


def uv_rune_decal(ob, name):
    """Move the rune decal faces to their own high-density island (front projection, RUNE_UV_K px per unit)."""
    me = ob.data
    tag = me.attributes["zmat"].data
    uv = me.uv_layers.active.data
    for p in me.polygons:
        if tag[p.index].value != SHARD_RUNE:
            continue
        for li in p.loop_indices:
            co = me.vertices[me.loops[li].vertex_index].co
            px, py = L.rune_uv_px(name, co.x / U, co.z / U)
            uv[li].uv = (px / ATLAS, 1.0 - py / ATLAS)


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
    obs = {"blade_core": build_spine(col), "hilt_group": build_hilt(col), "pommel_plasma": build_pommel(col),
           "eye_iris": build_iris(col), "eye_lid_top": build_lid(col, "eye_lid_top", True),
           "eye_lid_bottom": build_lid(col, "eye_lid_bottom", False)}
    for name in L.PIECE_ORDER:
        obs[name] = build_shard(col, name)
    uv_planar(obs["blade_core"], L.SPINE_RECT, (-L.SPINE_UV_HALF, L.SPINE_UV_HALF), L.SPINE_UV_Y)
    uv_pack_together([obs[n] for n in BONES if n != "blade_core" and n not in L.PIECE_ORDER], RECT_REST)
    for name in L.PIECE_ORDER:           # front projection: both faces and chamfers share one island
        bx0, by0, bx1, by1 = L.shard_bbox(name)
        uv_planar(obs[name], L.SHARD_UV_RECTS[name], (bx0, bx1), (by0, by1))
        uv_rune_decal(obs[name], name)
    uv_chain(obs["hilt_group"], RECT_CHAIN)
    return obs


# ------------------------------------------------------------------- export
def pivots():
    p = {"hilt_group": (0.0, 0.0, 0.0), "pommel_plasma": (0.0, L.POMMEL_C, 0.0), "eye_iris": (0.0, L.EYE_C, 0.0),
         "eye_lid_top": (0.0, L.LID_TOP_PIVOT, 0.0), "eye_lid_bottom": (0.0, L.LID_BOTTOM_PIVOT, 0.0),
         "blade_core": (0.0, L.BLADE_PIVOT_Y, 0.0)}
    for name in L.PIECE_ORDER:
        p[name] = L.shard_pivot(name)
    return p


PARENTS = {"hilt_group": None, "pommel_plasma": "hilt_group", "eye_iris": "hilt_group", "eye_lid_top": "hilt_group",
           "eye_lid_bottom": "hilt_group", "blade_core": "hilt_group", **{n: "blade_core" for n in L.PIECE_ORDER}}


def geo_box(ob, mask=None):
    """Model-space bounding box (u) of an object, optionally only the faces whose zmat is in mask."""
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
    piv = pivots()
    bones = []
    for name in ("hilt_group", "pommel_plasma", "eye_iris", "eye_lid_top", "eye_lid_bottom", "blade_core") + L.PIECE_ORDER:
        ob = bpy.data.objects[name]
        if name == "hilt_group":
            groups = ({GRIP, COLLAR, CHAIN}, {WING, WING_EDGE}, {RIM, SCLERA}, {CLAW, CLAW_EDGE})
            cubes = [cube(*geo_box(ob, g)) for g in groups]
        else:
            cubes = [cube(*geo_box(ob))]
        bone = {"name": name, "pivot": [round(v, 3) for v in piv[name]], "cubes": cubes}
        if PARENTS[name]:
            bone["parent"] = PARENTS[name]
        bones.append(bone)
    bones.append({"name": "tip_vfx", "parent": "blade_core", "pivot": [0, L.TIP_Y, 0]})
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + L.NAME, "texture_width": 512, "texture_height": 512,
                        "visible_bounds_width": 2.5, "visible_bounds_height": 3.5, "visible_bounds_offset": [0, 1.0, 0]},
        "bones": bones}]}
    with open(path, "w", encoding="utf-8") as f:
        json.dump(geo, f, indent=1)


def export_obj(path):
    names = list(BONES)
    bpy.ops.object.select_all(action="DESELECT")
    for n in names:
        bpy.data.objects[n].select_set(True)
    bpy.context.view_layer.objects.active = bpy.data.objects[names[0]]
    bpy.ops.wm.obj_export(filepath=path, forward_axis="NEGATIVE_Z", up_axis="Y", export_selected_objects=True,
                          export_uv=True, export_normals=True, export_triangulated_mesh=True,
                          export_materials=False, apply_modifiers=True)


def export_all():
    export_obj(os.path.join(ASSETS, "zionic_mesh", "item", L.NAME + ".obj"))
    write_geo(os.path.join(ASSETS, "geckolib", "models", "item", L.NAME + ".geo.json"))


if __name__ == "__main__":
    build()
    if "export" in sys.argv:
        export_all()
