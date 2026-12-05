"""Bake Solaris VFX masks from the Solaris Blender mesh, without modifying scene or sword art.

Run: blender -b artifacts/blender/solaris_sword.blend --python-exit-code 1 --python tools/generate_solaris_current.py
"""
from pathlib import Path
import sys

import numpy as np

TOOLS = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
import paint_proto_zio_sword_hd as paint
import sculpt_solaris_sword as solar

ROOT = TOOLS.parent
ITEM = ROOT / "cosmic-zionic/src/main/resources/assets/cosmiczionic/textures/item"
FX = ROOT / "zionic-fx/src/main/resources/assets/zionicfx/textures/effect"


def save(path, colors, alpha):
    paint.save_png(np.dstack((*colors, alpha)), str(path))


def bake_masks():
    _, _, groups, tags = paint.rasterise(paint.gather(("blade_core", "blade_runes", "hilt_group", "guard_gem")))
    gold = (groups == 0) & (tags == solar.GOLD)
    # The Y has its own UV island. Project its front/back faces into the blade island too.
    y_faces = []
    x0, y0, x1, y1 = solar.RECT_BLADE
    half = solar.CONTOUR[0][1] * solar.BLADE_SCALE_X
    for group, tag, _, positions, normals in paint.gather(("blade_runes",)):
        if tag != solar.FORK_TOP_FACE:
            continue
        uvs = [((x0 + (x + half) / (2 * half) * (x1 - x0)) * paint.SS,
                (y0 + (solar.BLADE_TIP - y) / (solar.BLADE_TIP - solar.BLADE_Y0) * (y1 - y0)) * paint.SS) for x, y, _ in positions]
        y_faces.append((group, tag, uvs, positions, normals))
    _, _, y_group, _ = paint.rasterise(y_faces)
    gold &= y_group < 0
    cyan = (groups == 1) | (groups == 3) | ((groups == 2) & np.isin(tags, (solar.CHANNEL, solar.CONDUIT, solar.CONDUIT_CORE)))
    assert np.any(gold) and np.any(cyan) and np.any(y_group >= 0)
    assert not np.any(gold & ((tags != solar.GOLD) | (y_group >= 0)))
    assert not np.any(gold & (groups != 0))
    assert np.all(cyan[groups == 1]) and np.all(cyan[groups == 3])
    for tag in (solar.CHANNEL, solar.CONDUIT, solar.CONDUIT_CORE):
        assert np.any(cyan & (groups == 2) & (tags == tag)), tag
    assert not np.any(cyan & (groups == 2) & np.isin(tags, (solar.ARM, solar.CLAW, solar.SUN_CORE)))
    for group in (1, 2, 3):
        assert np.any(cyan & (groups == group))
    # Above the Y, each row spans both panels with one uninterrupted gap for the rib.
    blade_rows = range((y0 + 15) * paint.SS, (y0 + 370) * paint.SS)
    middle = (x0 + x1) * paint.SS // 2
    for row in blade_rows:
        for panel in (gold[row, :middle], gold[row, middle:]):
            inside = np.flatnonzero(panel)
            assert len(inside) and panel[inside[0]:inside[-1] + 1].all(), row
    assert not gold[(y0 + 20) * paint.SS:(y0 + 370) * paint.SS, middle].any()

    for coverage, path in ((gold, ITEM / "solaris_sword_current.png"), (cyan, FX / "solaris_guard_current.png")):
        alpha = paint.downsample(coverage[..., None])[..., 0]
        white = np.ones_like(alpha)
        save(path, (white, white, white), alpha)
        print(f"{path.name}: {np.count_nonzero(alpha)} covered texels")


def light_textures():
    sy, sx = np.indices((paint.SIZE, paint.SIZE), dtype=float)
    x = (sx + .5) * 2 / paint.SIZE - 1
    y = (sy + .5) * 2 / paint.SIZE - 1
    # First rows of the ribbon texture provide a solid sample for the Proto-Zio aura.
    ribbon = np.maximum(0, 1 - x * x) ** 2.6
    ribbon[:32, :] = 1
    save(FX / "sword_light.png", (ribbon,) * 3, ribbon)

    radius = np.hypot(x, y)
    falloff = np.clip(1 - radius, 0, 1)
    ring = np.exp(-((radius - .58) / .13) ** 2)
    kernel = np.exp(-(radius / .26) ** 2)
    light = np.minimum(1, falloff * (.32 + 1.2 * ring) + .75 * kernel) * np.minimum(1, 9 * falloff)
    save(FX / "solar_halo.png", (light, .85 * light, (.09 + .34 * kernel) * light), light)


if __name__ == "__main__":
    bake_masks()
    light_textures()
