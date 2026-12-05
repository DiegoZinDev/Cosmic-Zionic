"""Generate the deterministic, dark nebula backdrop used only by Oversgard."""
from pathlib import Path
import json
import math
import random
import sys

from sword_models import png

OUT = Path(__file__).resolve().parents[1] / 'cosmic-zionic/src/main/resources/assets/cosmiczionic/textures/environment/oversgard_sky.png'
SIZE = 256


def generate():
    rng = random.Random(0x05A4D105)
    pixels = bytearray(SIZE * SIZE * 3)
    for y in range(SIZE):
        for x in range(SIZE):
            # Two slow color clouds; the render layer animates their bright wisps.
            a = math.exp(-(((x-82)/58)**2 + ((y-91)/43)**2))
            b = math.exp(-(((x-186)/48)**2 + ((y-168)/55)**2))
            curl = .68 + .32 * math.sin(x*.09 + math.sin(y*.055)*2.3)
            k = (y*SIZE+x)*3
            pixels[k:k+3] = (int(3+30*a*curl+6*b), int(4+7*a+19*b*curl), int(16+47*a+57*b))
    for _ in range(360):
        x, y = rng.randrange(4, SIZE-4), rng.randrange(4, SIZE-4)
        strength = rng.choice((55, 85, 125, 180, 235))
        k = (y*SIZE+x)*3
        pixels[k:k+3] = (strength, min(255, strength+10), 255)
        if strength > 150:
            for dx, dy in ((-1,0),(1,0),(0,-1),(0,1)):
                j = ((y+dy)*SIZE+x+dx)*3
                pixels[j:j+3] = (50, 42, 93)
    return pixels


if __name__ == '__main__':
    if '--check' not in sys.argv:
        png(OUT, SIZE, SIZE, generate())
    data = OUT.read_bytes()
    assert data[:8] == b'\x89PNG\r\n\x1a\n'
    assert int.from_bytes(data[16:20], 'big') == SIZE == int.from_bytes(data[20:24], 'big')
    dimension = OUT.parents[4] / 'data/cosmiczionic/dimension_type/the_oversgard.json'
    assert json.loads(dimension.read_text())['attributes']['neoforge:custom_skybox'] == 'cosmiczionic:oversgard'
    print('Oversgard sky texture valid')
