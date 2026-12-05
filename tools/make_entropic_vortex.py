"""Generate the 512 px Entropic VFX textures from the layout and authored rune glowmask."""
from math import atan2, cos, exp, hypot, pi, sin
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

import entropic_sword_layout as layout

SIZE = 512
FRAMES = 44
COLUMNS = FRAMES // 2
X0, Y0, X1, Y1 = layout.SPINE_RECT
WIDTH, HEIGHT = (X1 - X0) // 2, (Y1 - Y0) // 2
TILE_W, TILE_H = WIDTH + 2, HEIGHT + 2
PLASMA = (402, 4, 506, 108)
GRADIENT = (402, 112, 506, 114)
ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "zionic-fx/src/main/resources/assets/zionicfx/textures/effect/entropic_vortex.png"
GLOWMASK = ROOT / "cosmic-zionic/src/main/resources/assets/cosmiczionic/textures/item/entropic_sword_glowmask.png"


def vortex_frame(t):
    dark, violet, crimson = (36, 0, 70), (200, 60, 255), (255, 23, 68)
    pixels = []
    for row in range(HEIGHT):
        y = 105 + 420 * (row + .5) / HEIGHT
        dy = (y - 330) * .22
        w = .5 + .5 * sin(.045 * y + 2 * pi * t)
        bright = tuple(a + (b - a) * w for a, b in zip(violet, crimson))
        for column in range(WIDTH):
            x = 11 * (2 * (column + .5) / WIDTH - 1)
            v = .5 + .5 * sin(.20 * hypot(x, dy) + 2 * atan2(dy, x) + 4 * pi * t)
            center = .63 * exp(-(x / 1.2) ** 2)
            band = (a + (b - a) * v for a, b in zip(dark, bright))
            pixels.append(tuple(round(c + (255 - c) * center) for c in band) + (255,))
    frame = Image.new("RGBA", (WIDTH, HEIGHT))
    frame.putdata(pixels)
    for i in range(14):
        age = (2 * t + i * .61803398875) % 1
        side = 1 if i % 2 else -1
        x = WIDTH * (.5 + side * (.26 + .10 * cos(i)) * (1 - age))
        y = HEIGHT * ((i * .41421356237) % .88 + .06)
        y += (HEIGHT * .5 - y) * .38 * age
        strength = sin(pi * age) ** 2
        for row in range(max(0, int(y) - 3), min(HEIGHT, int(y) + 4)):
            for column in range(max(0, int(x) - 2), min(WIDTH, int(x) + 3)):
                alpha = strength * exp(-(((column + .5 - x) / .85) ** 2 + ((row + .5 - y) / 1.55) ** 2))
                rgb = frame.getpixel((column, row))[:3]
                frame.putpixel((column, row), tuple(round(c + (255 - c) * alpha) for c in rgb) + (255,))
    return frame


def rune_bounds(name):
    x0, y0, x1, y1 = layout.rune_decal_box(name)
    padding = 1.5 / layout.RUNE_UV_K
    x0, y0, x1, y1 = x0 - padding, y0 - padding, x1 + padding, y1 + padding
    return (x0, y0, x1, y1), (*layout.rune_uv_px(name, x0, y1), *layout.rune_uv_px(name, x1, y0))


def generate_runes():
    mask = Image.open(GLOWMASK).convert("RGBA")
    result = Image.new("RGBA", (SIZE, SIZE))
    occupied = Image.new("1", result.size)
    for name in layout.PIECE_ORDER:
        _, rect = rune_bounds(name)
        rect = tuple(round(v) for v in rect)
        assert occupied.crop(rect).getbbox() is None, name
        occupied.paste(1, rect)
        crop = mask.crop(rect)
        alpha = Image.new("L", crop.size)
        alpha.putdata([a if b > r else 0 for r, _, b, a in crop.getdata()])
        assert alpha.getextrema()[1] > 200, name
        soft = alpha.filter(ImageFilter.GaussianBlur(1.4))
        tile = Image.new("RGBA", crop.size)
        rgba = []
        for core, halo in zip(alpha.getdata(), soft.getdata()):
            a = min(255, round(.55 * core + halo))
            rgba.append((min(255, 170 + core // 3) * a // 255, min(255, 25 + core // 3) * a // 255, a, a))
        tile.putdata(rgba)
        result.paste(tile, rect[:2])
    result.save(OUT.with_name("entropic_runes.png"))


def generate_wing():
    """Seamless clouds; the renderer scrolls V from the wing tips to the iris."""
    tile = Image.new("RGBA", (SIZE, SIZE))
    pixels = []
    for y in range(SIZE):
        phase = 2 * pi * (y + .5) / SIZE
        for x in range(SIZE):
            u = 2 * (x + .5) / SIZE - 1
            vein = exp(-((u - .39 * sin(phase)) / .13) ** 2)
            band = .5 + .5 * sin(2 * phase + 4 * u + .7 * cos(phase - 8 * u))
            cloud = .5 + .5 * sin(phase - 6 * u)
            star = max(0, cos(4 * phase + 6 * u)) ** 38 * max(0, cos(18 * u - phase)) ** 32
            pixels.append((min(255, round(42 + 120 * band + 67 * vein + 66 * star)),
                           round(5 + 30 * band + 79 * vein + 125 * star),
                           min(255, round(75 + 122 * cloud * band + 51 * vein + 78 * star)), 255))
    tile.putdata(pixels)
    tile.save(OUT.with_name("entropic_wing_flow.png"))


def generate_plasma_glow(atlas):
    """Plasma halo with the alpha baked into RGB, for shader packs.

    Iris draws the emissive pipeline with the pack's eyes program, and packs such as Bliss blend it ONE ONE: the
    texture alpha no longer fades the colour, so the straight-alpha halo turns into a flat solid disc.
    """
    halo = atlas.crop(PLASMA)
    halo.putdata([(round(r * a / 255), round(g * a / 255), round(b * a / 255), a) for r, g, b, a in halo.getdata()])
    halo.save(OUT.with_name("entropic_plasma_glow.png"))


def generate():
    assert COLUMNS * TILE_W < PLASMA[0] and 2 * TILE_H <= SIZE
    atlas = Image.new("RGBA", (SIZE, SIZE))
    for index in range(FRAMES):
        frame = vortex_frame(index / FRAMES)
        # Duplicate edge texels so bilinear filtering never samples an adjacent frame.
        tile = frame.resize((TILE_W, TILE_H), Image.Resampling.NEAREST)
        tile.paste(frame, (1, 1))
        atlas.paste(tile, (index % COLUMNS * TILE_W, index // COLUMNS * TILE_H))
    assert vortex_frame(0).tobytes() == vortex_frame(1).tobytes()

    draw = ImageDraw.Draw(atlas)
    for y in range(PLASMA[1], PLASMA[3]):
        for x in range(PLASMA[0], PLASMA[2]):
            u = (2 * (x + .5) - PLASMA[0] - PLASMA[2]) / (PLASMA[2] - PLASMA[0])
            v = (2 * (y + .5) - PLASMA[1] - PLASMA[3]) / (PLASMA[3] - PLASMA[1])
            radius = min(1, hypot(u, v))
            halo = exp(-((radius - .68) / .22) ** 2)
            draw.point((x, y), (145, 28, 255, int((45 * (1 - radius) + 120 * halo) * min(1, (1 - radius) * 8))))
    for x in range(GRADIENT[0], GRADIENT[2]):
        distance = abs(2 * (x - GRADIENT[0]) / (GRADIENT[2] - GRADIENT[0] - 1) - 1)
        alpha = round(255 * (1 - distance ** 2) ** 3)
        draw.line((x, GRADIENT[1], x, GRADIENT[3] - 1), fill=(alpha, alpha, alpha, alpha))

    atlas.save(OUT)
    generate_plasma_glow(atlas)
    generate_runes()
    generate_wing()
    print(OUT)


if __name__ == "__main__":
    generate()
