"""Official ZioNic runes by material (pure Python, no bpy): glyph shapes, chain order and sword slots.

Source of the shapes: `Refs Design, Narrativo e Animações/design/runas/guia_runas_por_material.jpg` and the table in
that folder's README. The glyphs are redrawn here as strokes (no pixels from the guide) and simplified so that they
read in first person: fine texture and cracks are left out, the silhouette of each rune is kept.

Rule (README): every item of a material wears only that material's chain, in the order 1, 2, 3, 4 from the guard to
the tip, repeating the chain when there are more slots.

Glyph space: strokes inside the unit circle, x across the blade, +y toward the tip. A frame (cx, cy, sx, sy) maps a
glyph onto an ellipse of half axes sx, sy in model units. Used by tools/paint_proto_zio_sword_hd.py,
tools/paint_solaris_sword_hd.py, tools/paint_entropic_sword_hd.py and their check_*.py validators.
"""
import math


def _arc(cx, cy, r, a0, a1, n=12):
    return [(cx + r * math.cos(math.radians(a0 + (a1 - a0) * i / n)),
             cy + r * math.sin(math.radians(a0 + (a1 - a0) * i / n))) for i in range(n + 1)]


def _closed(*pts):
    return list(pts) + [pts[0]]


def _rot(x, y, deg):
    a = math.radians(deg)
    return x * math.cos(a) - y * math.sin(a), x * math.sin(a) + y * math.cos(a)


def _kaos_arms():
    lines = []
    for k in range(4):
        a = 45 + 90 * k
        base, mid, tip = _rot(0.18, 0, a + 70), _rot(0.52, 0, a + 22), _rot(0.88, 0, a)
        dx, dy = tip[0] - mid[0], tip[1] - mid[1]
        ln = math.hypot(dx, dy)
        back = (-dx / ln * 0.3, -dy / ln * 0.3)
        lines.append([base, mid, tip])
        for s in (35, -35):
            hx, hy = _rot(*back, s)
            lines.append([tip, (tip[0] + hx, tip[1] + hy)])
    return lines


def _eye_arc(sign):
    # almond lid: circle through (+-0.9, 0) with its apex at y = +-0.45
    c, r = 0.675, 1.125
    a0 = math.degrees(math.atan2(c, 0.9))
    if sign > 0:
        return _arc(0, -c, r, a0, 180 - a0)
    return _arc(0, c, r, -a0, -180 + a0)


def _octagon(r):
    return _closed(*[(r * math.cos(math.radians(22.5 + 45 * k)), r * math.sin(math.radians(22.5 + 45 * k)))
                     for k in range(8)])


def _sgar_om():
    lines = [_octagon(0.56), _octagon(0.36)]
    for k in range(4):
        a = 45 + 90 * k
        base, tip = _rot(0.56, 0, a), _rot(0.95, 0, a)
        lines.append([base, tip])
        for s in (28, -28):
            hx, hy = _rot(-0.24, 0, a + s)
            lines.append([tip, (tip[0] + hx, tip[1] + hy)])
    return lines


def _aet_vorr():
    lines = []
    for sign in (1, -1):                       # left gear opens to the right, right gear to the left
        c0 = 180 if sign > 0 else 0
        lines.append(_arc(0, 0, 0.62, c0 - 55, c0 + 55, 10))
        teeth = []
        for k in range(5):
            a = c0 - 48 + 24 * k
            teeth += [_rot(0.62, 0, a - 6), _rot(0.88, 0, a - 6), _rot(0.88, 0, a + 6), _rot(0.62, 0, a + 6)]
        lines.append(teeth)
    lines.append(_closed((0, 0.4), (0.09, 0.09), (0.4, 0), (0.09, -0.09), (0, -0.4), (-0.09, -0.09), (-0.4, 0),
                         (-0.09, 0.09)))
    return lines


# name -> (polylines, dots (x, y, r)); r is scaled by the frame's sx
GLYPHS = {
    # ---- Proto-Zio (A Centelha Contida)
    # O Grão Primordial: vertical diamond, central grain, a stroke above and below it
    "KHAR-VEK": ([_closed((0, 1.0), (0.8, 0), (0, -1.0), (-0.8, 0)), [(0, 0.3), (0, 0.56)], [(0, -0.3), (0, -0.56)]],
                 [(0, 0, 0.13)]),
    # O Canal de Contenção: Z whose diagonal is cut by the containment channel
    "ZIN-TAL": ([[(-0.7, 0.7), (0.7, 0.7), (0.16, 0.16)], [(-0.16, -0.16), (-0.7, -0.7), (0.7, -0.7)]], []),
    # O Vazio Latente: bar with three stems ending in circles, the middle one longest
    "ORU-MIN": ([[(-0.85, 0.5), (0.85, 0.5)], [(-0.55, 0.5), (-0.55, -0.22)], [(0, 0.5), (0, -0.6)],
                 [(0.55, 0.5), (0.55, -0.22)]], [(-0.55, -0.38, 0.16), (0, -0.78, 0.16), (0.55, -0.38, 0.16)]),
    # ---- Solaris (A Coroa Estelar)
    # A Ignição do Núcleo: lance through a triangle, a diamond on each side
    "SOL-KYR": ([[(0, -0.95), (0, 0.95)], [(-0.22, 0.7), (0, 0.95), (0.22, 0.7)],
                 _closed((-0.55, -0.45), (0.55, -0.45), (0, 0.45))], [(-0.75, 0.2, 0.13), (0.75, 0.2, 0.13)]),
    # A Órbita Dourada: hexagon open at the top and bottom, six-pointed star inside
    "AURE-VASH": ([[(-0.3, 0.85), (-0.8, 0.45), (-0.8, -0.45), (-0.3, -0.85)],
                   [(0.3, 0.85), (0.8, 0.45), (0.8, -0.45), (0.3, -0.85)],
                   [(0, 0.38), (0, -0.38)], [_rot(0, 0.38, 60), _rot(0, -0.38, 60)],
                   [_rot(0, 0.38, -60), _rot(0, -0.38, -60)]], []),
    # A Erupção: crown of three peaks, the middle one highest, on a base
    "HELI-DRAK": ([[(-0.8, -0.3), (-0.55, 0.35), (-0.28, -0.1), (0, 0.85), (0.28, -0.1), (0.55, 0.35), (0.8, -0.3),
                    (-0.8, -0.3)], [(-0.75, -0.6), (0.75, -0.6)]], []),
    # O Zênite: upward crescent over a long diamond with an inner diamond
    "LUX-THAR": ([_arc(0, 0.72, 0.24, 200, 340), _closed((0, 0.36), (0.4, -0.25), (0, -0.98), (-0.4, -0.25))],
                 [(0, -0.28, 0.13)]),
    # ---- Entropic (A Fratura Caótica)
    # O Colapso do Eixo: broken vertical axis, two opposite triangles on a diagonal, splinters
    "VEX-MOR": ([[(-0.06, 0.95), (0.06, 0.22)], [(0.1, -0.12), (-0.04, -0.95)],
                 _closed((0.28, 0.85), (0.72, 0.5), (0.3, 0.22)), _closed((-0.28, -0.85), (-0.72, -0.5), (-0.3, -0.22))],
                [(-0.5, 0.42, 0.09), (0.5, -0.42, 0.09)]),
    # O Estilhaço da Supernova: four broken arrows turning outward
    "KAOS-RYN": (_kaos_arms(), []),
    # A Rasgadura: two interlocked X crossed by an arc with curved blades
    "NUL-VRAK": ([[(-0.62, 0.72), (0.18, -0.72)], [(0.18, 0.72), (-0.62, -0.72)],
                  [(-0.18, 0.72), (0.62, -0.72)], [(0.62, 0.72), (-0.18, -0.72)],
                  _arc(0, 0, 0.92, 15, 85), _arc(0, 0, 0.92, 195, 265)], []),
    # O Eco Térmico: eye slashed by a diagonal blade, ring in the centre
    "ERO-SYK": ([_eye_arc(1), _eye_arc(-1), _arc(0, 0, 0.2, 0, 360, 16), [(-0.72, -0.66), (0.72, 0.66)]], []),
    # ---- Sgardios Zionic (O Universo Selado), design/runas/sgardios/
    # O Horizonte de Eventos: double octagon, four diagonal arrows leaving it, four points on the axes
    "SGAR-OM": (_sgar_om(), [(0.0, 0.8, 0.1), (0.8, 0.0, 0.1), (0.0, -0.8, 0.1), (-0.8, 0.0, 0.1)]),
    # A Teia Cósmica: axis threaded through three stacked diamonds, nodes on the axis and at the sides
    "ZIO-NETH": ([[(0, 0.86), (0, -0.86)], _closed((0, 0.78), (0.36, 0.38), (0, -0.02), (-0.36, 0.38)),
                  _closed((0, 0.42), (0.5, -0.04), (0, -0.5), (-0.5, -0.04)),
                  _closed((0, 0.06), (0.36, -0.36), (0, -0.78), (-0.36, -0.36))],
                 [(0, 0.86, 0.11), (-0.5, -0.04, 0.1), (0.5, -0.04, 0.1), (0, -0.86, 0.11)]),
    # O Berço e o Túmulo: two half gears facing each other, four-pointed star between them
    "AET-VORR": (_aet_vorr(), []),
    # O Selo Absoluto: capped axis with a diamond seal and a forked foot, between two brackets
    "KAEL-ZIONIC": ([[(-0.2, 0.86), (0.2, 0.86)], [(0, 0.86), (0, 0.3)], _closed((0, 0.3), (0.3, 0), (0, -0.3), (-0.3, 0)),
                     [(0, -0.3), (0, -0.56)], [(-0.24, -0.86), (0, -0.56), (0.24, -0.86)],
                     [(-0.48, 0.56), (-0.7, 0.56), (-0.7, -0.56), (-0.48, -0.56)],
                     [(0.48, 0.56), (0.7, 0.56), (0.7, -0.56), (0.48, -0.56)]], []),
}

CHAINS = {
    "proto_zio": ("KHAR-VEK", "ZIN-TAL", "ORU-MIN"),
    "solaris": ("SOL-KYR", "AURE-VASH", "HELI-DRAK", "LUX-THAR"),
    "entropic": ("VEX-MOR", "KAOS-RYN", "NUL-VRAK", "ERO-SYK"),
    "sgardian": ("SGAR-OM", "ZIO-NETH", "AET-VORR", "KAEL-ZIONIC"),
}


def chain(material, count):
    """Rune names for count slots ordered from the guard to the tip (the chain repeats)."""
    c = CHAINS[material]
    return [c[i % len(c)] for i in range(count)]


# Sword slots (cx, cy, sx, sy) in .geo.json units, ordered from the guard to the tip.
# Proto-Zio: inlaid in the blade_runes channel (half width 0.36, y 4.5..19.0), nine slots = the chain three times.
PROTO_ZIO_SLOTS = tuple((0.0, 5.75 + 1.5 * i, 0.30, 0.55) for i in range(9))
# Solaris: on the dark central rib; centres and size of the approved runes (ajuste 03), chain 1 2 3 4 1 2.
SOLARIS_SLOTS = tuple((0.0, y, 0.30, 0.525) for y in (9.8, 11.5, 13.2, 14.9, 16.6, 18.3))


def strokes(name, frame):
    """Glyph mapped onto frame: (segments [(ax, ay, bx, by)], dots [(x, y, r)]) in model units."""
    cx, cy, sx, sy = frame
    lines, dots = GLYPHS[name]
    segs = []
    for line in lines:
        pts = [(cx + sx * x, cy + sy * y) for x, y in line]
        segs += [(a[0], a[1], b[0], b[1]) for a, b in zip(pts, pts[1:])]
    return segs, [(cx + sx * x, cy + sy * y, sx * r) for x, y, r in dots]


def stroke_samples(name, frame, step=0.04):
    """Points on the centre line of every stroke (and dot centres), for validators."""
    segs, dots = strokes(name, frame)
    pts = [(x, y) for x, y, _ in dots]
    for ax, ay, bx, by in segs:
        n = max(1, int(math.hypot(bx - ax, by - ay) / step))
        pts += [(ax + (bx - ax) * i / n, ay + (by - ay) * i / n) for i in range(n + 1)]
    return pts


def check():
    """Problems in the glyph table (empty list when every glyph is valid)."""
    errors = []
    for material, names in CHAINS.items():
        for n in names:
            if n not in GLYPHS:
                errors.append(f"{material}: glyph {n} missing")
    for n, (lines, dots) in GLYPHS.items():
        r = max([math.hypot(x, y) for line in lines for x, y in line] + [math.hypot(x, y) + d for x, y, d in dots])
        if r > 1.001:
            errors.append(f"glyph {n} leaves the unit circle ({r:.3f})")
    return errors


def check_glowmask(path, material, slots, to_px, min_on_stroke=0.8):
    """Problems if the glowmask does not glow along the official glyph strokes of every slot.

    slots: (cx, cy, rx, ry) frames from the guard to the tip; to_px(x, y) -> atlas pixel (origin top-left).
    Samples points along each stroke: at least min_on_stroke of them must glow (alpha > 96). Needs Pillow.
    """
    from PIL import Image
    glow = Image.open(path).convert("RGBA")
    errors = []
    for name, frame in zip(chain(material, len(slots)), slots):
        segs, dots = strokes(name, frame)
        pts = [(ax + (bx - ax) * f, ay + (by - ay) * f) for ax, ay, bx, by in segs for f in (0.25, 0.5, 0.75)]
        pts += [(x, y) for x, y, _ in dots]
        on = sum(glow.getpixel(tuple(int(v) for v in to_px(x, y)))[3] > 96 for x, y in pts)
        if on < min_on_stroke * len(pts):
            errors.append(f"{material} rune {name} at y {frame[1]:.2f}: only {on}/{len(pts)} stroke samples glow")
    return errors
