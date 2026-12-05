"""Original cuboid sword assets. Run with --check to validate without rewriting assets."""
from pathlib import Path
import json, struct, zlib, sys

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'cosmic-zionic/src/main/resources/assets/cosmiczionic'
NAMES = ['proto_zio_sword', 'solaris_sword', 'entropic_sword', 'sgardian_sword', 'hell_annihilator']
COLORS = ['#1E0B2E', '#38204D', '#100819', '#00E5FF', '#8FF6FF', '#FFB300', '#FFE49A',
          '#FF1744', '#FF94B0', '#F8FAFC', '#7B2CBF', '#D500F9', '#FFFFFF', '#00E676', '#050508']


def png(path, width, height, pixels):
    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    raw = b''.join(b'\0' + bytes(pixels[y * width * 3:(y + 1) * width * 3]) for y in range(height))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 2, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(raw)) + chunk(b'IEND', b''))


def create(tier):
    elements = []
    accent, light = [(3, 4), (5, 6), (7, 8), (11, 9), (11, 9)][tier]

    def box(name, x1, y1, z1, x2, y2, z2, color, angle=0, axis='z', origin=None):
        uv = [color + .2, .2, color + .8, .8]
        element = {'name': name, 'from': [x1, y1, z1], 'to': [x2, y2, z2],
                   'faces': {face: {'uv': uv, 'texture': '#metal'} for face in ['north', 'south', 'east', 'west', 'up', 'down']}}
        if angle:
            element['rotation'] = {'origin': origin or [(x1+x2)/2, (y1+y2)/2, (z1+z2)/2], 'axis': axis, 'angle': angle}
        elements.append(element)

    # Thick grip and raised fittings, centered on the hand pivot at (8, 8, 8).
    box('grip', 7.25, 2.8, 7.25, 8.75, 8.6, 8.75, 0)
    for y in [3.2, 4.3, 5.4, 6.5, 7.6]:
        box('grip_band', 7.12, y, 7.12, 8.88, y+.28, 8.88, 10 if tier>=3 else 1)
    box('pommel_socket', 7, 1.8, 7, 9, 3, 9, 1)
    box('pommel_crystal', 7.25, .4, 7.25, 8.75, 2, 8.75, light, 45, 'y')
    guard = 3.5 + tier * .32
    box('crossguard', 8-guard, 8.2, 7, 8+guard, 9.35, 9, 1)
    for sign in [-1, 1]:
        cx=8+sign*guard
        box('guard_hook', cx-.55, 8.3, 7.15, cx+.55, 11.2, 8.85, light if tier>=3 else accent, sign*22.5)
    box('guard_medallion', 6.8, 8.15, 6.55, 9.2, 10.2, 9.45, 0, 45)
    box('front_gem', 7.35, 8.7, 6.2, 8.65, 9.9, 6.7, accent, 45)
    box('rear_gem', 7.35, 8.7, 9.3, 8.65, 9.9, 9.8, accent, 45)
    # Beveled profile: narrow spine, raised fuller and two independent edge rails.
    half = [2.0, 2.1, 2.2, 3.15, 3.55][tier]
    top = [26, 27, 28, 29, 30][tier]
    box('blade_body', 8-half, 10, 7.25, 8+half, top-4, 8.75, 14)
    box('raised_fuller', 7.55, 10.4, 6.9, 8.45, top-3.7, 9.1, 0)
    for sign in [-1,1]:
        x=8+sign*(half+.18)
        box('beveled_edge', x-.22, 10.4, 7.65, x+.22, top-4, 8.35, accent)
        box('edge_glint', x-sign*.26-.10, 10.5, 6.97, x-sign*.26+.10, top-4.2, 7.18, light)
        if tier>=3:
            x_light=8+sign*(half-.34)
            box('starlight_edge',x_light-.16,10.6,6.64,x_light+.16,top-4.5,6.88,light)
        box('tapered_tip', 8+sign*.8-.42, top-5, 7.45, 8+sign*.8+.42, top-.4, 8.55, accent, sign*22.5)
    box('tip_plate', 8-half*.55, top-4, 7.25, 8+half*.55, top-1.5, 8.75, 14)
    box('tip_spine', 7.65, top-3.2, 7.5, 8.35, top+.3, 8.5, 14)
    for y in [12,15,18,21,24]:
        for z in [6.72,9.12]:
            box('inlaid_rune',7.75,y,z,8.25,y+.8,z+.16,accent)
    if tier==1:
        for sign in [-1,1]:
            box('solar_guard_fin',8+sign*2.5-.3,10,7.3,8+sign*2.5+.3,13,8.7,5,sign*22.5)
    if tier==2:
        for y in [12,17,22]:
            for sign in [-1,1]:
                box('entropic_barb',8+sign*2-.3,y,7.45,8+sign*2+.3,y+1.8,8.55,7,sign*22.5)
    if tier>=3:
        for sign in [-1,1]:
            box('ascending_wing',8+sign*3-.45,9.5,7.5,8+sign*3+.45,15,8.5,light,sign*22.5)
            box('wing_energy',8+sign*3.7-.2,10.5,7.7,8+sign*3.7+.2,14,8.3,accent,sign*22.5)
            box('white_guard_sweep', 8+sign*4.4-.3, 8.8, 6.7,
                8+sign*4.4+.3, 14.8, 7.4, 9, -sign*22.5)
        for y in [5,11,16,21,26]:
            box('cosmic_star',8.65,y,6.98,8.95,y+.32,7.21,3 if tier==3 else 11)
    if tier==3:
        # Segmented magenta tongues trace the preview's violet flame aura beyond the white edges.
        for sign in [-1, 1]:
            for index, y in enumerate((12.5, 16.4, 20.2, 24.0)):
                reach = (0.65, 1.2, 0.8, 1.35)[index]
                x = 8 + sign * (half + 1.05 + reach * .5)
                box('violet_flame', x-.18, y, 7.45, x+.18, y+2.2+reach, 8.15,
                    11, -sign*22.5)
                box('flame_core', x-.09, y+.4, 7.15, x+.09, y+1.8, 7.4,
                    9, -sign*22.5)
    if tier==4:
        box('eye_iris',7.1,8.95,5.95,8.9,9.7,6.25,3)
        box('eye_pupil',7.8,8.7,5.8,8.2,9.95,6.0,9)
        for sign in [-1,1]:
            for y in [12,17,22]:
                x=8+sign*2.5
                box('white_flame',x-.22,y,7.6,x+.22,y+2.5,8.4,9,sign*22.5)
        for i,y in enumerate([3.5,4.6,5.7]):
            box('chain_link',6.8,y,6.8,9.2,y+.3,9.2,9,45 if i%2 else 0,'y')
    display = {
        'gui': {'rotation':[25,35,-35], 'translation':[0,-3,0], 'scale':[.52,.52,.52]},
        'ground': {'rotation':[0,0,0], 'translation':[0,2,0], 'scale':[.45,.45,.45]},
        'fixed': {'rotation':[0,180,-35], 'translation':[0,-3,0], 'scale':[.55,.55,.55]}}
    for hand,sign in [('righthand',1),('lefthand',-1)]:
        display['thirdperson_'+hand]={'rotation':[0,-90*sign,0],'translation':[0,0,0],'scale':[.85,.85,.85]}
        display['firstperson_'+hand]={'rotation':[0,-70*sign,12*sign],'translation':[1*sign,-1,-2],'scale':[.8,.8,.8]}
    return {'credit':'Original ZioNic volumetric design', 'textures':{'metal':'cosmiczionic:item/sword_metal_palette','particle':'cosmiczionic:item/sword_metal_palette'},'ambientocclusion':False,'gui_light':'front','display':display,'elements':elements}


def validate():
    for name in NAMES:
        model=json.loads((ASSETS/f'models/item/{name}.json').read_text())
        assert len(model['elements'])>=30 and 'parent' not in model
        for e in model['elements']:
            assert all(-16<=a<b<=32 for a,b in zip(e['from'],e['to'])), e
            assert len(e['faces'])==6
            assert all(0<=v<=16 for f in e['faces'].values() for v in f['uv'])
            assert e.get('rotation',{}).get('angle',0) in [-45,-22.5,0,22.5,45]
        item=json.loads((ASSETS/f'items/{name}.json').read_text())
        assert item['model']['model']=='cosmiczionic:item/'+name
    assert (ASSETS/'textures/item/sword_metal_palette.png').exists()
    print('Five volumetric sword models: geometry, rotations, UVs and item references valid')


if __name__=='__main__':
    if '--check' not in sys.argv:
        pixels=[]
        for y in range(16):
            for x in range(16):
                color=COLORS[min(x,len(COLORS)-1)]
                pixels.extend(bytes.fromhex(color[1:]))
        png(ASSETS/'textures/item/sword_metal_palette.png',16,16,pixels)
        for tier,name in enumerate(NAMES):
            (ASSETS/f'models/item/{name}.json').write_text(json.dumps(create(tier),indent=2)+'\n')
    validate()
