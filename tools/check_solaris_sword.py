"""Validate the Solaris Sword hybrid assets (OBJ mesh + 512x512 textures).

Usage (system Python, needs Pillow):  python tools/check_solaris_sword.py
Same checks as tools/check_proto_zio_sword.py; exits 1 with one line per problem.
"""
import sys

import os

from check_proto_zio_sword import ASSETS, main

T = (0.3,) * 3  # docs/prompts/solaris_sword_blender.md: 0.3 u tolerance
# group: bounding box (u) of the cubes of geckolib/models/item/solaris_sword.geo.json, rotations included.
BOXES = {
    "hilt_group": ((-4.70, -7.68, -0.95), (4.70, 4.93, 0.95), T, T),
    "guard_gem": ((-1.00, 2.20, -1.00), (1.00, 4.20, 1.00), T, T),
    "blade_core": ((-2.35, 5.60, -0.50), (2.35, 23.00, 0.50), T, T),
    "blade_runes": ((-1.40, 5.60, -0.525), (1.40, 9.10, 0.525), T, T),   # ajuste 04: stem reaches the base
}

def check_official_runes():
    """Official solaris rune chain (Refs Design, Narrativo e Animações/README.md) glowing on its slots."""
    import zionic_runes
    glow = os.path.join(ASSETS, "textures", "item", "solaris_sword_glowmask.png")
    # blade_core UV: sculpt RECT_BLADE (4, 4, 129, 504), x +-2.35, y BLADE_Y0..BLADE_TIP 5.6..23
    errors = zionic_runes.check() + zionic_runes.check_glowmask(
        glow, "solaris", zionic_runes.SOLARIS_SLOTS, lambda x, y: (4 + (x + 2.35) / 4.70 * 125, 4 + (23.0 - y) / 17.4 * 500))
    for e in errors:
        print("FAIL " + e)
    return 1 if errors else 0


BLADE_Y0, BLADE_TIP = 5.6, 23.0


def _obj_groups(path):
    groups, verts, group = {}, [], None
    with open(path, encoding="utf-8") as f:
        for line in f:
            t = line.split()
            if not t:
                continue
            if t[0] in ("o", "g"):
                group = t[1]
            elif t[0] == "v":
                verts.append(tuple(float(v) * 16 for v in t[1:4]))
            elif t[0] == "f" and group:
                groups.setdefault(group, set()).update(int(i.split("/")[0]) - 1 for i in t[1:])
    return {g: [verts[i] for i in idx] for g, idx in groups.items()}


def check_ajuste_04():
    """Y stem reaches the blade base inside the U; the dark rib reaches the point between two neon edges."""
    from PIL import Image
    errors = []
    groups = _obj_groups(os.path.join(ASSETS, "zionic_mesh", "item", "solaris_sword.obj"))
    fork, blade = groups.get("blade_runes", []), groups.get("blade_core", [])
    low = min(y for _, y, _ in fork)
    if low > BLADE_Y0 + 0.05:
        errors.append(f"Y stem ends at y {low:.2f}; it must reach the blade base (y {BLADE_Y0})")
    if low < BLADE_Y0:
        errors.append(f"Y stem goes below the blade base (y {low:.2f})")
    # blade rings: height -> (half width, half thickness), linearly interpolated between rings
    rings = {}
    for x, y, z in blade:
        k = round(y, 3)
        w0, z0 = rings.get(k, (0.0, 0.0))
        rings[k] = (max(w0, abs(x)), max(z0, abs(z)))
    hs = sorted(rings)

    def ring(y):
        for a, b in zip(hs, hs[1:]):
            if a <= y <= b:
                f = (y - a) / (b - a) if b > a else 0.0
                return tuple(p + (q - p) * f for p, q in zip(rings[a], rings[b]))
        return 0.0, 0.0
    # every inlay vertex stays over the plate: inside the outline, at most 0.07 u above the blade surface
    for x, y, z in fork:
        w, t = ring(y)
        if abs(x) > w:
            errors.append(f"Y inlay vertex ({x:.2f}, {y:.2f}) leaves the blade outline (half width {w:.2f})")
            break
        if abs(z) - t > 0.07:          # FORK_LIFT 0.05 + chord sag of the plate between two ring heights
            errors.append(f"Y inlay vertex ({x:.2f}, {y:.2f}) floats above the plate")
            break
    base = Image.open(os.path.join(ASSETS, "textures", "item", "solaris_sword.png")).convert("RGB")
    to_px = lambda x, y: (int(4 + (x + 2.35) / 4.70 * 125), int(4 + (BLADE_TIP - y) / 17.4 * 500))  # noqa: E731
    lum = lambda c: 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]  # noqa: E731
    for y in (19.0, 20.0, 21.0, 21.8, 22.4):
        centre = lum(base.getpixel(to_px(0.0, y)))
        if centre > 70:
            errors.append(f"dark rib missing at y {y}: centre luminance {centre:.0f} (> 70)")
        w = ring(y)[0]
        for sx in (-1, 1):
            edge = base.getpixel(to_px(sx * w * 0.93, y))
            if lum(edge) < 150 or edge[0] < edge[2]:
                errors.append(f"neon gold edge missing at y {y}, side {sx:+d}: {edge}")
    return errors


DARK_FLAT_HALF = 0.30        # tools/paint_solaris_sword_hd.py: black band under the Y, straight to BLADE_Y0


def check_ajuste_05():
    """Black rib band runs straight to within 0.05 u of BLADE_Y0 beside the Y stem; the flow stencil stays off it."""
    from PIL import Image
    errors = []
    item = os.path.join(ASSETS, "textures", "item")
    base = Image.open(os.path.join(item, "solaris_sword.png")).convert("RGB")
    flow = Image.open(os.path.join(item, "solaris_sword_current.png")).convert("RGBA")
    to_px = lambda x, y: (int(4 + (x + 2.35) / 4.70 * 125), int(4 + (BLADE_TIP - y) / 17.4 * 500))  # noqa: E731
    lum = lambda c: 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]  # noqa: E731
    groups = _obj_groups(os.path.join(ASSETS, "zionic_mesh", "item", "solaris_sword.obj"))
    half = {}
    for x, y, _ in groups.get("blade_core", []):
        half[round(y, 3)] = max(half.get(round(y, 3), 0.0), abs(x))
    hs = sorted(half)

    def width(y):
        for a, b in zip(hs, hs[1:]):
            if a <= y <= b:
                return half[a] + (half[b] - half[a]) * ((y - a) / (b - a) if b > a else 0.0)
        return 0.0
    for y in (BLADE_Y0 + 0.05, 5.8, 6.0, 6.5, 7.0, 7.5, 8.0, 8.5):
        reach = min(DARK_FLAT_HALF, 0.55 * width(y))          # inside the neon edge where the U narrows
        for x in sorted({0.0, 0.2 * reach, 0.6 * reach, 0.9 * reach}):
            for sx in (-1, 1):
                c = base.getpixel(to_px(sx * x, y))
                if lum(c) > 50:          # graphite core is ~41; the old ochre ramp beside the stem was 55..160
                    errors.append(f"black band missing at ({sx * x:.2f}, {y:.2f}): luminance {lum(c):.0f} (> 50)")
                # the stencil starts on the GOLD facet at the band's own edge: test one texel (0.04 u) inside it
                if x <= reach - 0.04 and flow.getpixel(to_px(sx * x, y))[3] > 0:
                    errors.append(f"flow stencil paints over the black band at ({sx * x:.2f}, {y:.2f})")
    return errors


if __name__ == "__main__":
    extra = check_ajuste_04() + check_ajuste_05()
    for e in extra:
        print("FAIL " + e)
    sys.exit(max(main("solaris_sword", BOXES), check_official_runes(), 1 if extra else 0))
