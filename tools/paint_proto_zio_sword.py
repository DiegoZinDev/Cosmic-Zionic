"""Generate the 512x512 proto_zio_sword.png and proto_zio_sword_glowmask.png from the
Blockbench UV layout dumped by the modelling script
(artifacts/blockbench/proto_zio_sword_layout.json).

Usage: python tools/paint_proto_zio_sword.py <layout.json> <out_dir>

Each layout rect lists the faces that sample it and the face orientation `k` it is
painted in. Shared rects (south+north, east+west, up+down) carry mirrored UVs in the
model, so both faces read the same local coordinates. Colours are computed per pixel
from the world-space point the texel lands on, which keeps the blade gradients smooth
and perfectly symmetric. Thin features (runes, veins) are anti-aliased analytically or
rendered 4x supersampled.
"""
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw

WHITE_CYAN = (0xE0, 0xFF, 0xFF)
CYAN = (0x00, 0xE5, 0xFF)
CYAN_DEEP = (0x00, 0x55, 0x77)
OBSIDIAN = (0x0B, 0x06, 0x12)
OBSIDIAN_SHEEN = (0x1E, 0x0B, 0x2E)
TITANIUM = (0xA0, 0xA6, 0xB8)
SHADOW = (0x2B, 0x2D, 0x38)
RING = (0x66, 0x67, 0x73)
GRIP = (0x18, 0x18, 0x1B)

S22, C22 = math.sin(math.pi / 8), math.cos(math.pi / 8)
EDGE_HALF, BEVEL_HALF, CORE_HALF = 1.8, 1.4, 1.0
TIP_EDGE_W, TIP_BEVEL_W = 0.37, 0.369


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def smoothstep(e0, e1, x):
    t = max(0.0, min(1.0, (x - e0) / (e1 - e0)))
    return t * t * (3 - 2 * t)


def noise(a, b):
    h = math.sin(a * 127.1 + b * 311.7) * 43758.5453
    return h - math.floor(h)


def rotate(p, rot):
    x, y, z = p
    rx, ry, rz = (math.radians(a) for a in rot)
    if rz:
        x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
    if rx:
        y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
    if ry:
        x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
    return x, y, z


def local_point(s, face, fu, fv):
    hx, hy, hz = s[0] / 2, s[1] / 2, s[2] / 2
    return {
        "north": (hx - fu * s[0], hy - fv * s[1], -hz),
        "south": (-hx + fu * s[0], hy - fv * s[1], hz),
        "east": (hx, hy - fv * s[1], hz - fu * s[2]),
        "west": (-hx, hy - fv * s[1], -hz + fu * s[2]),
        "up": (-hx + fu * s[0], hy, -hz + fv * s[2]),
        "down": (-hx + fu * s[0], -hy, hz - fv * s[2]),
    }[face]


def line_cov(dist, half_width, px):
    """Anti-aliased coverage of a line of half_width at distance dist (both in units)."""
    return max(0.0, min(1.0, (half_width - dist) / px + 0.5))


# ---------------------------------------------------------------- blade colour
def blade_colour(delta, edge_w, bevel_w):
    """Colour by perpendicular distance from the outer cutting edge."""
    if delta < edge_w:
        return mix(WHITE_CYAN, CYAN, (delta / edge_w) ** 0.85), 1.0
    if delta < edge_w + bevel_w:
        f = (delta - edge_w) / bevel_w
        col = mix(CYAN, CYAN_DEEP, f)
        return mix(col, OBSIDIAN, smoothstep(0.82, 1.0, f) * 0.6), 1.0 - 0.6 * smoothstep(0.7, 1.0, f)
    return None, 0.0


def core_colour(x_norm, y, n):
    """Obsidian core with a faint vertical sheen near both sides."""
    sheen = math.exp(-((abs(x_norm) - 0.78) ** 2) / 0.01) * 0.55
    col = mix(OBSIDIAN, OBSIDIAN_SHEEN, sheen + (n - 0.5) * 0.12)
    return col


# ---------------------------------------------------------------- runes
def render_runes(w, h, part, k):
    """Supersampled thin arcane glyphs centred on the channel, returned as an L mask."""
    ss = 4
    W, H = w * ss, h * ss
    img = Image.new("L", (W, H), 0)
    d = ImageDraw.Draw(img)
    units_h = part["s"][1]
    px_per_u = H / units_h
    rng = random.Random(1307)
    glyph_h, gap = 0.62, 0.30
    gw = min(0.62, part["s"][0] * 0.72)
    stroke = max(2, round(0.055 * px_per_u))
    y = 0.35
    while y + glyph_h < units_h - 0.3:
        cx = W / 2
        top = y * px_per_u
        gh = glyph_h * px_per_u
        hw = gw / 2 * px_per_u
        nodes = [(cx + hw * a, top + gh * b) for b in (0, 0.5, 1) for a in (-1, 0, 1)]
        strokes = rng.sample(
            [(0, 2), (3, 5), (6, 8), (0, 6), (2, 8), (1, 7), (0, 4), (2, 4), (4, 6), (4, 8), (1, 3), (1, 5), (3, 7), (5, 7)],
            rng.randint(3, 5),
        )
        for a, b in strokes:
            d.line([nodes[a], nodes[b]], fill=255, width=stroke, joint="curve")
        if rng.random() < 0.45:
            r = hw * 0.45
            c = nodes[4]
            d.ellipse([c[0] - r, c[1] - r, c[0] + r, c[1] + r], outline=255, width=stroke)
        if rng.random() < 0.5:  # small dot accent between glyphs
            dy = top + gh + gap * px_per_u / 2
            r = stroke * 0.9
            d.ellipse([cx - r, dy - r, cx + r, dy + r], fill=255)
        y += glyph_h + gap
    return img.resize((w, h), Image.LANCZOS)


# ---------------------------------------------------------------- per-material painters
def paint(part, face, i, j, w, h, K):
    fu, fv = (i + 0.5) / w, (j + 0.5) / h
    lx, ly, lz = local_point(part["s"], face, fu, fv)
    x, y, z = rotate((lx, ly, lz), part["r"])
    x, y, z = x + part["c"][0], y + part["c"][1], z + part["c"][2]
    px = 1.0 / K
    m = part["m"]
    n = noise(i * 0.37 + len(part["n"]), j // 5)
    flat = face in ("north", "south")
    # distance (units) to the face border, used for bevel shading
    du = min(fu, 1 - fu) * (part["s"][0] if face in ("north", "south", "up", "down") else part["s"][2])
    dv = min(fv, 1 - fv) * (part["s"][1] if face in ("north", "south", "east", "west") else part["s"][2])
    border = min(du, dv)

    if m in ("blade_edge", "blade_bevel", "blade_core"):
        ax = abs(x)
        if not flat:
            side_col = {"blade_edge": WHITE_CYAN, "blade_bevel": CYAN, "blade_core": CYAN_DEEP}[m]
            return side_col, 1.0
        delta = EDGE_HALF - ax
        col, g = blade_colour(delta, EDGE_HALF - BEVEL_HALF, BEVEL_HALF - CORE_HALF)
        if col is None:
            return core_colour(ax / CORE_HALF, y, n), 0.0
        return col, g

    if m.startswith("tip_"):
        side = part["band"]["side"]
        if side * x < -0.5 * px:  # past the centre seam: the mirrored band owns it
            return None, 0.0
        # perpendicular distance from this side's outer edge line through (side*1.8, YB) and (0, 24.5)
        nx, ny = -side * C22, -S22
        delta = (x - side * EDGE_HALF) * nx + (y - YB) * ny
        if delta < -0.5 * px:
            return None, 0.0
        if not flat:
            side_col = {"tip_edge": WHITE_CYAN, "tip_bevel": CYAN, "tip_core": CYAN_DEEP}[m]
            return side_col, 1.0
        col, g = blade_colour(delta, TIP_EDGE_W, TIP_BEVEL_W)
        if col is None:
            return core_colour(min(1.0, abs(x) / CORE_HALF), y, n), 0.0
        return col, g

    if m == "runes":
        if not flat:
            return OBSIDIAN, 0.0
        return mix(OBSIDIAN, OBSIDIAN_SHEEN, 0.25 * smoothstep(0.0, 0.08, border)), 0.0  # runes composited later

    if m == "gem":
        d = math.hypot(fu - 0.5, fv - 0.5) / 0.5
        col = mix(WHITE_CYAN, CYAN, smoothstep(0.0, 0.55, d))
        col = mix(col, CYAN_DEEP, smoothstep(0.6, 1.05, d))
        return col, 1.0

    if m == "grip":
        return mix(GRIP, (60, 60, 68), (n - 0.5) * 0.25 + 0.1), 0.0

    if m == "ring":
        if face in ("up", "down"):
            return RING, 0.0
        t = fv
        col = mix(TITANIUM, RING, smoothstep(0.0, 0.4, t))
        return mix(col, SHADOW, smoothstep(0.6, 1.0, t)), 0.0

    if m in ("metal", "frame", "wing"):
        # brushed titanium: lit top, darker bottom, bevelled rim
        col = mix(TITANIUM, mix(TITANIUM, SHADOW, 0.55), fv)
        col = mix(col, (255, 255, 255), (n - 0.5) * 0.06)
        col = mix(SHADOW, col, smoothstep(0.0, 0.09, border))
        if border < 0.14 and fv < 0.5 and border > 0.05:
            col = mix(col, (225, 230, 240), 0.35)
        glow = 0.0
        if flat and m == "frame":
            # cyan vein hugging the gem silhouette (diamond |x|+|y-3.1| = 1.13)
            dist = abs(abs(x) + abs(y - 3.1) - 1.16) / math.sqrt(2)
            c = line_cov(dist, 0.045, px)
            col, glow = mix(col, CYAN, c), c
        if flat and m == "metal" and part["n"] == "guarda_relevo":
            # circuit rails from the gem frame toward the wings
            c = 0.0
            if 1.2 < abs(x) < 1.42:
                c = max(c, line_cov(abs(y - 3.1), 0.04, px))
            c = max(c, line_cov(abs(abs(x) - 1.42), 0.04, px) * (1.0 if abs(y - 3.1) < 0.45 else 0.0))
            col, glow = mix(col, CYAN, c), c
        if flat and m == "wing":
            # vein along the plate's long axis (local x = 0)
            if 0.12 < fv < 0.88:
                c = line_cov(abs(lx), 0.05, px)
                col, glow = mix(col, CYAN, c), c
        return col, glow

    raise ValueError(m)


def main():
    global YB
    layout = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
    out_dir = Path(sys.argv[2])
    K, TW, YB = layout["K"], layout["TW"], layout["YB"]
    base = Image.new("RGBA", (TW, TW), (0, 0, 0, 0))
    glow = Image.new("RGBA", (TW, TW), (0, 0, 0, 0))
    bp, gp = base.load(), glow.load()
    for r in layout["rects"]:
        part = layout["parts"][r["pi"]]
        w, h, face = r["w"], r["h"], r["k"]
        runes = render_runes(w, h, part, face).load() if part["m"] == "runes" and face == "south" else None
        for j in range(h):
            for i in range(w):
                col, g = paint(part, face, i, j, w, h, K)
                if col is None:
                    continue
                if runes is not None:
                    a = runes[i, j] / 255
                    if a > 0:
                        col = mix(col, mix(CYAN, WHITE_CYAN, a * 0.5), a)
                        g = max(g, a)
                rgb = tuple(round(v) for v in col)
                bp[r["x"] + i, r["y"] + j] = (*rgb, 255)
                if g > 0.02:
                    gp[r["x"] + i, r["y"] + j] = (*rgb, round(255 * min(1.0, g)))
    out_dir.mkdir(parents=True, exist_ok=True)
    base.save(out_dir / "proto_zio_sword.png")
    glow.save(out_dir / "proto_zio_sword_glowmask.png")
    print("wrote", TW, "x", TW, "->", out_dir)


if __name__ == "__main__":
    main()
