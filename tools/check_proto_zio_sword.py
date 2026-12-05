"""Validate the Proto-Zio Sword hybrid assets (OBJ mesh + 512x512 textures).

Usage (system Python, needs Pillow):  python tools/check_proto_zio_sword.py
Exits 1 with one line per problem; prints a per-group summary on success.
"""
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "cosmic-zionic", "src", "main", "resources", "assets", "cosmiczionic")
NAME = "proto_zio_sword"
TRI_BUDGET = 12000

# group: (min [x,y,z], max [x,y,z], per-axis tolerance on min, per-axis tolerance on max) in .geo.json units.
# Boxes from docs/prompts/proto_zio_sword_ajuste_01.md.
BOXES = {
    "hilt_group": ((-4.20, -3.40, -0.67), (4.20, 8.20, 0.67), (0.3, 0.1, 0.1), (0.3, 0.3, 0.1)),
    "guard_gem": ((-0.90, 2.20, -0.75), (0.90, 4.00, 0.75), (0.1,) * 3, (0.1,) * 3),
    "pommel_crystal": ((-0.81, -5.11, -0.78), (0.81, -3.35, 0.78), (0.1,) * 3, (0.1,) * 3),
    "blade_core": ((-1.35, 3.60, -0.31), (1.35, 24.50, 0.31), (0.1, 0.6, 0.1), (0.1,) * 3),
    "blade_runes": ((-0.36, 4.50, -0.26), (0.36, 19.00, 0.26), (0.1,) * 3, (0.1,) * 3),
}


def read_obj(path):
    verts, uvs, norms = [], [], []
    groups, order, current = {}, [], None
    errors = []
    with open(path, encoding="utf-8") as f:
        for ln, line in enumerate(f, 1):
            parts = line.split()
            if not parts:
                continue
            tag = parts[0]
            if tag == "v":
                verts.append(tuple(float(c) for c in parts[1:4]))
            elif tag == "vt":
                uvs.append(tuple(float(c) for c in parts[1:3]))
            elif tag == "vn":
                norms.append(tuple(float(c) for c in parts[1:4]))
            elif tag in ("o", "g"):
                current = parts[1] if len(parts) > 1 else ""
                if current not in groups:
                    groups[current] = {"verts": set(), "tris": 0}
                    order.append(current)
            elif tag == "f":
                if current is None:
                    errors.append(f"line {ln}: face before any 'o' group")
                    continue
                corners = parts[1:]
                if len(corners) != 3:
                    errors.append(f"line {ln}: face in '{current}' has {len(corners)} corners, expected 3")
                for c in corners:
                    idx = c.split("/")
                    if len(idx) < 3 or not idx[1] or not idx[2]:
                        errors.append(f"line {ln}: face in '{current}' is missing UV or normal ('{c}')")
                        break
                    groups[current]["verts"].add(int(idx[0]) - 1)
                groups[current]["tris"] += 1
    return verts, uvs, norms, groups, order, errors


def check_obj(errors, OBJ, BOXES):
    if not os.path.isfile(OBJ):
        errors.append(f"missing OBJ: {OBJ}")
        return {}
    verts, uvs, norms, groups, order, obj_errors = read_obj(OBJ)
    errors.extend(obj_errors[:20])
    if len(obj_errors) > 20:
        errors.append(f"... {len(obj_errors) - 20} more face errors")
    expected = set(BOXES)
    found = {g for g in order if groups[g]["tris"] > 0}
    if found != expected:
        missing, extra = sorted(expected - found), sorted(found - expected)
        errors.append(f"OBJ groups must be exactly {sorted(expected)}; missing {missing}, unexpected {extra}")
    for i, (u, v) in enumerate(uvs):
        if not (0.0 <= u <= 1.0 and 0.0 <= v <= 1.0):
            errors.append(f"vt {i + 1} = ({u:.4f}, {v:.4f}) is outside 0..1")
            break
    summary = {}
    total = 0
    for name in order:
        g = groups[name]
        total += g["tris"]
        if name not in BOXES or not g["verts"]:
            continue
        pts = [tuple(c * 16 for c in verts[i]) for i in g["verts"]]
        lo = [min(p[a] for p in pts) for a in range(3)]
        hi = [max(p[a] for p in pts) for a in range(3)]
        blo, bhi, tlo, thi = BOXES[name]
        for a, axis in enumerate("xyz"):
            if lo[a] < blo[a] - tlo[a] or hi[a] > bhi[a] + thi[a]:
                errors.append(f"{name}: {axis} range [{lo[a]:.3f}, {hi[a]:.3f}] exceeds box "
                              f"[{blo[a]}, {bhi[a]}] (tolerance -{tlo[a]} / +{thi[a]} u)")
        summary[name] = (g["tris"], lo, hi)
    if total > TRI_BUDGET:
        errors.append(f"{total} triangles exceeds the {TRI_BUDGET} budget")
    summary["_total"] = total
    return summary


def check_png(path, errors, need_transparent):
    if not os.path.isfile(path):
        errors.append(f"missing texture: {path}")
        return
    im = Image.open(path)
    if im.size != (512, 512) or im.mode != "RGBA":
        errors.append(f"{os.path.basename(path)}: {im.size[0]}x{im.size[1]} {im.mode}, expected 512x512 RGBA")
        return
    lo, _ = im.getchannel("A").getextrema()
    if need_transparent and lo != 0:
        errors.append(f"{os.path.basename(path)}: no transparent pixels; the glowmask must be (0,0,0,0) outside emissive areas")


def check_base_covers_uvs(errors, OBJ, BASE):
    """Every UV triangle corner must land on an opaque base texel (the shader cuts alpha)."""
    if not (os.path.isfile(OBJ) and os.path.isfile(BASE)):
        return
    alpha = Image.open(BASE).convert("RGBA").getchannel("A")
    _, uvs, _, _, _, _ = read_obj(OBJ)
    holes = 0
    for u, v in uvs:
        x = min(511, max(0, int(u * 512)))
        y = min(511, max(0, int((1 - v) * 512)))
        if alpha.getpixel((x, y)) < 255:
            holes += 1
    if holes:
        errors.append(f"{holes} UV coordinates sample transparent base texels (would render as holes)")


def main(name=NAME, boxes=BOXES):
    """Validate assets <name>.obj / <name>.png / <name>_glowmask.png against the per-group boxes."""
    OBJ = os.path.join(ASSETS, "zionic_mesh", "item", name + ".obj")
    BASE = os.path.join(ASSETS, "textures", "item", name + ".png")
    GLOW = os.path.join(ASSETS, "textures", "item", name + "_glowmask.png")
    errors = []
    summary = check_obj(errors, OBJ, boxes)
    check_png(BASE, errors, need_transparent=False)
    check_png(GLOW, errors, need_transparent=True)
    check_base_covers_uvs(errors, OBJ, BASE)
    if errors:
        print("FAIL " + name)
        for e in errors:
            print("  - " + e)
        return 1
    print("OK " + name)
    for group in boxes:
        tris, lo, hi = summary[group]
        print(f"  {group:15s} {tris:5d} tris  min [{lo[0]:6.2f} {lo[1]:6.2f} {lo[2]:6.2f}]  "
              f"max [{hi[0]:6.2f} {hi[1]:6.2f} {hi[2]:6.2f}]")
    print(f"  total {summary['_total']} triangles (budget {TRI_BUDGET}); textures 512x512 RGBA")
    return 0


def check_official_runes():
    """Official proto_zio rune chain (Refs Design, Narrativo e Animações/README.md) glowing on its slots."""
    import zionic_runes
    glow = os.path.join(ASSETS, "textures", "item", "proto_zio_sword_glowmask.png")
    # blade_runes UV: sculpt RECT_RUNES (72, 4, 88, 323), x +-RUNE_HALF 0.36, y RUNE_Y0..RUNE_Y1 4.5..19
    errors = zionic_runes.check() + zionic_runes.check_glowmask(
        glow, "proto_zio", zionic_runes.PROTO_ZIO_SLOTS, lambda x, y: (72 + (x + 0.36) / 0.72 * 16, 4 + (19.0 - y) / 14.5 * 319))
    for e in errors:
        print("FAIL " + e)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(max(main(), check_official_runes()))
