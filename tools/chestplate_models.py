"""Build the shared sculpted chestplate in four tier colors. Use --check to validate."""
from pathlib import Path
import json
import sys

from sword_models import png

ASSETS = Path(__file__).resolve().parents[1] / 'cosmic-zionic/src/main/resources/assets/cosmiczionic'
TIERS = {'proto_zio': (3, 4, '#00E5FF', '#8FF6FF'),
         'solaris': (5, 6, '#FFB300', '#FFE49A'),
         'entropic': (7, 8, '#FF1744', '#FF94B0'),
         'sgardian': (11, 9, '#D500F9', '#F8FAFC')}


def item_model(accent, light):
    elements = []

    def box(name, bounds, color, angle=0):
        x1, y1, z1, x2, y2, z2 = bounds
        face = {'uv': [color + .2, .2, color + .8, .8], 'texture': '#metal'}
        e = {'name': name, 'from': [x1, y1, z1], 'to': [x2, y2, z2],
             'faces': {f: face.copy() for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
        if angle:
            e['rotation'] = {'origin': [(x1+x2)/2, (y1+y2)/2, (z1+z2)/2],
                             'axis': 'z', 'angle': angle}
        elements.append(e)

    box('torso', [4, 3, 6.2, 12, 13, 9.8], 0)
    box('raised_breastplate', [4.4, 5.5, 5.55, 11.6, 12.3, 6.25], 9)
    box('waist', [5, 3, 5.7, 11, 5, 9.4], 1)
    box('neck_guard', [5, 12.4, 5.8, 11, 13.6, 9.5], 9)
    for side in (-1, 1):
        x = 8 + side * 5.05
        box('pauldron', [x-1.45, 10.2, 5.8, x+1.45, 13.8, 10.2], 1)
        box('pauldron_inlay', [x-.9, 11.1, 5.48, x+.9, 13.1, 5.82], accent)
        box('horn', [x-.4, 13.2, 7.2, x+.4, 16.4, 8.2], light, -side*22.5)
        box('side_arc', [8+side*3.35-.28, 6, 5.26, 8+side*3.35+.28, 10.8, 5.6], accent, side*22.5)
    box('core_frame', [6.6, 8.15, 5.05, 9.4, 11.15, 5.55], 1, 45)
    box('core_gem', [7.05, 8.65, 4.78, 8.95, 10.65, 5.1], accent, 45)
    box('core_light', [7.6, 9.25, 4.56, 8.4, 10.05, 4.8], light, 45)
    for side in (-1, 1):
        box('lower_plate', [8+side*2-.95, 3.6, 5.3, 8+side*2+.95, 7.4, 5.65], accent)
    return {'credit': 'ZioNic shared chestplate silhouette',
            'textures': {'metal': 'cosmiczionic:item/sword_metal_palette',
                         'particle': 'cosmiczionic:item/sword_metal_palette'},
            'ambientocclusion': False, 'gui_light': 'front',
            'display': {'gui': {'rotation': [20, 35, 0], 'translation': [0, 0, 0], 'scale': [.85]*3},
                        'ground': {'translation': [0, 3, 0], 'scale': [.65]*3},
                        'fixed': {'rotation': [0, 180, 0], 'scale': [.85]*3}},
            'elements': elements}


def worn_texture(accent, light):
    dark, metal, white = '#1E0B2E', '#38204D', '#F8FAFC'
    pixels = []
    for y in range(64):
        for x in range(64):
            color = dark if (x+y) % 7 else metal
            if y >= 32:
                color = metal
                if 32 <= y < 51 and x < 20:
                    color = white if 5 <= x <= 14 and 37 <= y <= 44 else (accent if x in (4, 15) else dark)
                elif 32 <= y < 43 and 22 <= x < 38:
                    color = light
                elif 32 <= y < 43 and 38 <= x < 54:
                    color = accent
                elif 43 <= y < 54 and 22 <= x < 50:
                    color = white
                elif y >= 55 and x < 36:
                    color = accent if x % 7 == 0 else white
            pixels.extend(bytes.fromhex(color[1:]))
    return pixels


def validate():
    for tier in TIERS:
        name = tier + '_chestplate'
        model = json.loads((ASSETS / f'models/item/{name}.json').read_text())
        assert len(model['elements']) >= 15 and 'parent' not in model
        assert all(all(-16 <= a < b <= 32 for a, b in zip(e['from'], e['to'])) for e in model['elements'])
        assert all(0 <= v <= 16 for e in model['elements'] for f in e['faces'].values() for v in f['uv'])
        assert (ASSETS / f'textures/entity/equipment/chestplate/{tier}.png').exists()
        assert json.loads((ASSETS / f'items/{name}.json').read_text())['model']['model'] == 'cosmiczionic:item/' + name
    print('Four chestplate items, shared geometry, UVs, equipment textures and references valid')


if __name__ == '__main__':
    if '--check' not in sys.argv:
        for tier, (accent_idx, light_idx, accent, light) in TIERS.items():
            path = ASSETS / f'models/item/{tier}_chestplate.json'
            path.write_text(json.dumps(item_model(accent_idx, light_idx), indent=2) + '\n')
            png(ASSETS / f'textures/entity/equipment/chestplate/{tier}.png', 64, 64, worn_texture(accent, light))
    validate()
