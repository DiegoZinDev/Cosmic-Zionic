"""Bake Sgardian's VFX atlases and cut the window to the approved Blender layout."""

import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

import sgardian_sword_layout as layout


ROOT = Path(__file__).resolve().parents[1]
FX = ROOT / 'zionic-fx/src/main'
TEXTURES = FX / 'resources/assets/zionicfx/textures/effect'
ART = ROOT / 'cosmic-zionic/src/main/resources/assets/cosmiczionic/textures/item'
SIZE = 512
TAU = math.tau


def premultiply(image):
    return Image.frombytes('RGBA', image.size, bytes(
        channel for r, g, b, a in image.get_flattened_data()
        for channel in (r * a // 255, g * a // 255, b * a // 255, a)))


def glow_textures():
    with Image.open(ART / 'sgardian_sword_glowmask.png') as art:
        premultiply(art).save(TEXTURES / 'sgardian_glow.png')
        runes = Image.new('RGBA', art.size)
        for _, (cx, cy, sx, sy) in layout.rune_frames()[::2]:
            u0, v0 = layout.frame_uv_px(cx - sx, cy - sy)
            u1, v1 = layout.frame_uv_px(cx + sx, cy + sy)
            for v in range(math.floor(v0), math.ceil(v1)):
                for u in range(math.floor(u0), math.ceil(u1)):
                    r, g, b, a = art.getpixel((u, v))
                    amber = max(0, min(1, (g - b) / 32)) if r >= g else 0
                    runes.putpixel((u, v), (255, 181, 54, round(a * amber)))
        premultiply(runes).save(TEXTURES / 'sgardian_runes.png')


def atlas():
    """Padded tiles: nebula, spiral galaxy, pulsar, black hole, supernova, planet, binary and star."""
    tile_size = 128
    atlas_image = Image.new('RGBA', (SIZE, SIZE))
    randomizer = random.Random(4004)
    for tile in range(12):
        img = Image.new('RGBA', (tile_size * 2, tile_size * 2))
        pixels = []
        for j in range(img.height):
            for i in range(img.width):
                x, y = (i + .5) / 128 - 1, (j + .5) / 128 - 1
                fade = max(0, 1 - x*x - y*y) ** 1.15
                if 2 <= tile <= 7 or tile >= 9:
                    x, y = .83*x, .83*y
                r = math.hypot(x, y)
                a = math.atan2(y, x)
                if tile < 2:
                    wisps = .5 + .5 * math.sin(9*x + 7*y + 2*math.sin(6*y - x))
                    cloud = fade * (.3 + .7*wisps) * (.47 + .53*math.sin(7*x - 5*y)**2)
                    rgb = ((173, 70, 255), (103, 157, 255))[tile]
                    opacity = .78*cloud
                elif tile == 2:
                    yy = y * 1.85
                    radius = math.hypot(x, yy)
                    arms = (.5 + .5*math.cos(2*math.atan2(yy, x) + 10*radius)) ** 4
                    opacity = math.exp(-13*radius*radius) + .94*arms*max(0, 1-radius)**.55
                    rgb = (243, 140 + int(98*min(1, opacity)), 255)
                elif tile == 3:
                    beam = math.exp(-63*y*y) * max(0, 1-abs(x)) ** .5
                    pulse = math.exp(-35*r*r) + .7*math.exp(-280*(r-.25)**2)
                    opacity = .88*beam + pulse
                    rgb = (108 + int(144*math.exp(-20*r*r)), 237, 255)
                elif tile == 4:
                    ring = math.hypot(x, y*1.9)
                    opacity = .96*math.exp(-175*(ring-.69)**2)
                    opacity += .95*math.exp(-195*(r-.43)**2) * (.78 + .22*math.sin(a))
                    opacity *= min(1, max(0, (r-.29)*38))
                    rgb = (255, 115 + int(126*math.exp(-210*(r-.43)**2)), 190)
                elif tile == 5:
                    spokes = (.55 + .45*math.cos(7*a + 2*r)) ** 3
                    opacity = .83*math.exp(-105*(r-.59)**2) + .84*spokes + math.exp(-33*r*r)
                    rgb = (255, 104 + int(148*math.exp(-12*r*r)), 128)
                elif tile == 6:
                    surface = max(0, 1-(r/.53)**2) ** .35
                    bands = .68 + .32*math.sin(24*(y+x*.23) + 2*math.sin(3*x))**2
                    ring = math.hypot(x, (y+x*.30)*3.5)
                    opacity = surface*bands + .95*math.exp(-100*(ring-.77)**2)*(r > .52)
                    rgb = (148, 192 + int(55*surface), 255)
                elif tile == 7:
                    opacity = (1.4*math.exp(-28*((x+.29)**2+y*y))
                               + 1.25*math.exp(-38*((x-.28)**2+(y+.08)**2)))
                    rgb = (255, 196, 129) if x < 0 else (146, 219, 255)
                elif tile == 8:
                    cross = math.exp(-58*abs(x*y)-3.6*r)
                    opacity = .86*cross + math.exp(-24*r*r)
                    rgb = (245, 237, 255)
                elif tile == 9:
                    rays = max(abs(x), abs(y)) - .63*min(abs(x), abs(y))
                    opacity = 1.3*math.exp(-17*r*r) + .94*math.exp(-6*rays-24*min(abs(x), abs(y)))
                    opacity += .86*math.exp(-175*(r-.54)**2)
                    rgb = (255, 249, 190 + int(65*math.exp(-13*r*r)))
                elif tile == 10:
                    cone = math.exp(-((y-.13*math.sin(4*x))/(.05+.14*abs(x)))**2)
                    opacity = .96*cone * min(1, 4*abs(x)) + 1.3*math.exp(-42*r*r)
                    opacity += .8*math.exp(-100*(math.hypot(x*2.4,y)-.39)**2)
                    rgb = (201 + int(54*math.exp(-23*r*r)), 148 + int(107*math.exp(-17*r*r)), 255)
                else:
                    cloud = math.exp(-3*(x*x+1.8*y*y))
                    cloud *= .48 + .52*math.sin(6*x+6*y+2*math.sin(5*y))**2
                    opacity = .95*cloud + .32*math.exp(-22*r*r)
                    rgb = (241, 104 + int(114*cloud), 231)
                pixels.append((*rgb, round(255 * min(1, opacity * fade))))
        img.putdata(pixels)
        if tile < 2:
            draw = ImageDraw.Draw(img)
            for _ in range(30):
                x, y = randomizer.randrange(18, 238), randomizer.randrange(18, 238)
                if math.hypot(x-128, y-128) < 104:
                    draw.point((x, y), fill=(225, 211, 255, randomizer.randrange(90, 240)))
        # Resize first: Pillow un-premultiplies RGBA while resampling.
        img = premultiply(img.resize((120, 120), Image.Resampling.BOX))
        atlas_image.paste(img, ((tile % 4)*tile_size+4, (tile // 4)*tile_size+4))
    atlas_image.save(TEXTURES / 'sgardian_cosmos.png')


def space():
    """Dark backgrounds and the black hole's silhouette use straight alpha."""
    img = Image.new('RGBA', (SIZE, SIZE))
    for tile in (0, 1, 4):
        pixels = []
        for j in range(120):
            for i in range(120):
                x, y = (i + .5) / 60 - 1, (j + .5) / 60 - 1
                if tile == 4:
                    r = .83*math.hypot(x, y)
                    pixels.append((1, 0, 5, round(255*max(0, min(1, (.47-r)*22)))))
                    continue
                cloud = (.5 + .5*math.sin(6*x+4*y+1.8*math.sin(6*y-2*x)))**3
                cloud *= .38 + .62*math.sin(3*x-4*y)**2
                if tile == 0:
                    pixels.append((9+int(38*cloud), 3+int(11*cloud), 21+int(61*cloud), 250))
                else:
                    pixels.append((8+int(28*cloud), 4+int(10*cloud), 21+int(49*cloud), 253))
        patch = Image.new('RGBA', (120, 120))
        patch.putdata(pixels)
        img.paste(patch, ((tile % 4)*128+4, (tile // 4)*128+4))
    img.save(TEXTURES / 'sgardian_space.png')


def rivers():
    """A straight-alpha violet body and a three-track emissive atlas (edges, filaments, particles)."""
    body = Image.new('RGBA', (SIZE, SIZE))
    light = Image.new('RGBA', body.size)
    band = 170
    colors, margins, threads = [], [], []
    for j in range(SIZE):
        t = TAU*j/SIZE
        for i in range(SIZE):
            x = 2*i/(SIZE-1)-1
            fade = min(1, 12*(1-abs(x)))
            dye = .5+.5*math.sin(2*t+6*x+1.4*math.sin(t-2*x))
            rim = .78*math.exp(-340*(abs(x)-.87)**2)
            color = (113+66*dye, 19+18*dye, 218+33*dye)
            rgb = tuple(round((1-rim)*component + rim*edge) for component, edge in zip(color, (255, 204, 245)))
            colors.append((*rgb, round(221*fade)))
        for i in range(band):
            x = 2*i/(band-1)-1
            rim = math.exp(-240*(abs(x)-.86-.019*math.sin(3*t+x))**2)
            rim *= .91+.09*math.sin(2*t+4*x)
            filament = max(math.exp(-520*(x-center-.13*math.sin((2+k%2)*t+k*2.2))**2)
                           for k, center in enumerate((-.47, -.04, .40)))
            shimmer = (.44+.14*math.sin(2*t+4*x))*min(1, 14*(1-abs(x)))
            edge_rgb = (255, 215, 251)
            plasma_rgb = (173, 33, 255)
            alpha = rim + (1-rim)*shimmer
            rgb = tuple(round((a*rim + b*(1-rim)*shimmer)/alpha) if alpha > 0 else 0
                        for a,b in zip(edge_rgb, plasma_rgb))
            margins.append((*rgb, round(255*alpha)))
            threads.append((245, 196, 255, round(196*filament)))
    body.putdata(colors)
    body.save(TEXTURES / 'sgardian_river_body.png')
    patch = Image.new('RGBA', (band, SIZE))
    for track, pixels in enumerate((margins, threads)):
        patch.putdata(pixels)
        light.paste(patch, (track*band, 0))
    stars = Image.new('RGBA', patch.size)
    draw = ImageDraw.Draw(stars)
    rng = random.Random(942)
    for _ in range(31):
        x, y = rng.randrange(20, 151), rng.randrange(SIZE)
        w, length = rng.randint(2, 4), rng.randint(4, 15)
        for py in (y-SIZE, y, y+SIZE):
            draw.ellipse((x-w*2, py-length, x+w*2, py+length), fill=(196, 107, 255, 119))
            draw.ellipse((x-w, py-length//2, x+w, py+length//2), fill=(247, 228, 255, 231))
    light.paste(stars, (2*band, 0))
    premultiply(light).save(TEXTURES / 'sgardian_river.png')


def flame():
    """Paint a stationary star field. The moving mesh clips its silhouette in game.

    Bodies sit where the flame shows beside the blade: u 0.13-0.37 and 0.63-0.87 below the middle, and the narrow
    bands at u ~0.34 and ~0.66 near the top (v 0.16-0.33), which used to be only dark smoke.
    """
    sky = Image.new('RGBA', (SIZE, SIZE))
    light = Image.new('RGBA', sky.size)
    pixels, cores = [], []
    galaxies = ((.245, .744, .127, .065, -.55), (.683, .306, .078, .042, -.51), (.352, .222, .034, .018, -.32))
    planets = ((.749, .800, .033, 1), (.267, .555, .022, 0), (.696, .599, .019, 0), (.673, .435, .014, 1),
               (.771, .680, .013, 0), (.647, .168, .010, 1), (.318, .318, .011, 0))
    # Black holes: dark core, thin photon ring and a tilted accretion disk hidden behind the shadow.
    holes = ((.300, .475, .026, .40), (.660, .245, .019, -.50), (.205, .858, .020, .20))
    clouds = ((.244, .624, .104, .086, 3.2, (202, 42, 140), (53, 162, 255)),
              (.739, .671, .115, .119, 5.1, (170, 46, 228), (36, 205, 239)),
              (.332, .396, .075, .121, 1.1, (107, 39, 226), (29, 123, 222)),
              (.678, .220, .062, .107, 2.1, (170, 32, 159), (34, 72, 199)),
              (.327, .799, .09, .087, 6.1, (176, 47, 196), (64, 102, 216)),
              (.345, .262, .048, .088, 4.2, (150, 40, 220), (60, 140, 255)),
              (.662, .318, .044, .072, .7, (200, 50, 170), (40, 180, 240)))
    rng = random.Random(541)
    noise = []
    for scale in (15, 37, 86):
        raster = Image.new('L', (scale, scale))
        raster.putdata([rng.randrange(256) for _ in range(scale*scale)])
        noise.append(raster.resize(sky.size, Image.Resampling.BICUBIC).tobytes())
    for j in range(SIZE):
        v = (j+.5)/SIZE
        for i in range(SIZE):
            u = (i+.5)/SIZE
            at = j*SIZE+i
            grain = (.53*noise[0][at]+.30*noise[1][at]+.17*noise[2][at])/255
            rgb = [6+3*grain, 4+4*grain, 19+11*grain]
            for x, y, sx, sy, seed, magenta, blue in clouds:
                dx, dy = (u-x)/sx, (v-y)/sy
                if abs(dx) > 2.8 or abs(dy) > 2.8:
                    continue
                wave = math.sin(3*dy + 1.7*math.sin(2*dx-seed) + seed + 1.5*grain)
                braid = math.sin(4*dx+3*dy+1.7*math.sin(4*dy+seed)+3.8*grain)
                dust = math.exp(-1.1*(dx*dx+dy*dy))*(.29+.37*braid**2+.43*grain)
                for k in range(3):
                    rgb[k] += dust*(magenta[k]*(.5+.5*wave) + blue[k]*(.5-.5*wave))
                orange = math.exp(-6*((dx+.18)**2+(dy-.10)**2))*grain
                rgb[0] += 134*orange
                rgb[1] += 67*orange
            emission = 0
            nebula = min(.52, .0042*max(rgb[0]-14, rgb[1]-12, rgb[2]-32, 0))
            for x, y, sx, sy, turn in galaxies:
                dx, dy = u-x, v-y
                a = (dx*math.cos(turn)+dy*math.sin(turn))/sx
                b = (dy*math.cos(turn)-dx*math.sin(turn))/sy
                r = math.hypot(a,b)
                if r > 1.27:
                    continue
                angle = math.atan2(b,a)
                arm = (.5+.5*math.cos(2*angle+12*r))**2.6
                dust = arm*math.exp(-2.1*r*r)*min(1, 5*(1.27-r))*(.57+.88*grain)
                nucleus = math.exp(-24*r*r)
                emission = max(emission, .78*nucleus+.16*dust)
                for k, (arm_rgb, core_rgb) in enumerate(zip((188,112,255), (255,245,250))):
                    rgb[k] += arm_rgb*dust + core_rgb*nucleus
            for x, y, r, ringed in planets:
                dx, dy = (u-x)/r, (v-y)/r
                radius = math.hypot(dx,dy)
                if radius < 1:
                    rim = radius**7*max(0, .61-.54*dx-.54*dy)
                    band = .5+.5*math.sin(16*(dy+dx*.23)+2*math.sin(3*dx))
                    rgb = [6+61*band*max(0,-dy)+137*rim, 12+62*band+83*rim, 30+64*band+172*rim]
                    emission = .30*rim
                if ringed and (radius >= 1 or dy+dx*.37 > .16):
                    ring = math.hypot(dx, (dy+dx*.37)*3.5)
                    if 1.26 <= ring < 1.98:
                        arc = min(1, 15*(ring-1.26), 16*(1.98-ring))*(.62+.38*math.cos(57*ring)**2)
                        for k, value in enumerate((212,156,213)):
                            rgb[k] = rgb[k]*(1-arc*.62)+arc*value
                        emission = max(emission, arc*.24)
            glow = (229, 211, 255)
            for x, y, r, turn in holes:
                dx, dy = (u-x)/r, (v-y)/r
                radius = math.hypot(dx, dy)
                if radius > 3.2:
                    continue
                a = dx*math.cos(turn)+dy*math.sin(turn)
                b = dy*math.cos(turn)-dx*math.sin(turn)
                disk = math.exp(-((math.hypot(a, 3.6*b)-1.75)/.42)**2)*(.55+.45*grain)
                if radius < 1:
                    rgb = [2, 0, 6]
                    nebula = emission = 0
                    if b > 0:
                        disk = 0
                ring = math.exp(-((radius-1.08)/.07)**2)
                for k, (ring_rgb, disk_rgb) in enumerate(zip((255, 236, 255), (255, 168, 104))):
                    rgb[k] += ring_rgb*ring + disk_rgb*disk*.85
                emission = max(emission, .95*ring, .72*disk)
                if ring > .05 or disk > .05:
                    glow = (255, 214, 176)
            pixels.append(tuple(min(255, round(c)) for c in rgb)+(255,))
            alpha = max(emission, nebula)
            lit = glow if emission > nebula else tuple(min(255, round(c*1.53)) for c in rgb)
            cores.append((*lit, round(255*alpha)))
    sky.putdata(pixels)
    sky.save(TEXTURES / 'sgardian_flame.png')
    light.putdata(cores)
    stars = Image.new('RGBA', sky.size)
    draw = ImageDraw.Draw(stars)
    rng = random.Random(541)
    for i in range(820):
        x, y = rng.randrange(5, 507), rng.randrange(6, 501)
        if any(math.hypot(x/SIZE-hx, y/SIZE-hy) < 1.4*hr for hx, hy, hr, _ in holes):
            continue
        r = rng.choices((.35, .8, 1.4, 2.2), (30, 48, 18, 4))[0]
        color = rng.choice(((237, 209, 255), (181, 218, 255), (255, 230, 205)))
        draw.ellipse((x-r, y-r, x+r, y+r), fill=(*color, rng.randrange(75, 243)))
        if i % 23 == 0:
            draw.polygon(((x-7,y), (x-1,y-1), (x,y-5), (x+1,y-1),
                          (x+7,y), (x+1,y+1), (x,y+5), (x-1,y+1)), fill=(*color, 246))
    light = Image.alpha_composite(light, stars.filter(ImageFilter.GaussianBlur(.75)))
    light = Image.alpha_composite(light, stars)
    ImageDraw.Draw(light).rectangle((0, 0, 5, 5), fill=(255, 255, 255, 255))
    premultiply(light).save(TEXTURES / 'sgardian_flame_light.png')


def current():
    """U crosses the stream. V repeats, so incrementing distance and scrolling V have no seam."""
    img = Image.new('RGBA', (SIZE, SIZE))
    pixels = []
    for j in range(SIZE):
        t = TAU * j / SIZE
        for i in range(SIZE):
            x = 2*i/(SIZE-1) - 1
            envelope = max(0, 1-x*x)**2
            wisps = sum(math.exp(-190*(x - .51*math.sin(k*2 + 1.9*x + t) - .17*math.sin(4*t+k))**2)
                        for k in range(3))
            streaks = (.5 + .5*math.cos(7*t + 17*x + 2*math.sin(2*t)))**6
            a = min(1, (.24 + .26*wisps + .29*streaks) * envelope)
            pixels.append((201 + int(49*streaks), 112 + int(117*streaks), 255, round(a*255)))
    img.putdata(pixels)
    stars = Image.new('RGBA', img.size)
    draw = ImageDraw.Draw(stars)
    rng = random.Random(44)
    for _ in range(70):
        x, y = rng.randrange(70, 442), rng.randrange(SIZE)
        w = rng.choice((1, 1, 2, 3))
        color = (226, 213, 255, rng.randrange(115, 235))
        for py in (y-SIZE, y, y+SIZE):
            draw.ellipse((x-w, py-w*2, x+w, py+w*2), fill=color)
    premultiply(Image.alpha_composite(img, stars)).save(TEXTURES / 'sgardian_current.png')


def distance(x, y, a, b):
    dx, dy = b[0]-a[0], b[1]-a[1]
    f = max(0, min(1, ((x-a[0])*dx + (y-a[1])*dy) / (dx*dx + dy*dy)))
    return math.hypot(x-a[0]-f*dx, y-a[1]-f*dy)


def crossings(edges, y):
    return sorted((x0 + (y-y0)*(x1-x0)/(y1-y0), a, b)
                  for a, b in edges for (x0, y0), (x1, y1) in [(a, b)] if min(y0, y1) < y < max(y0, y1))


def width_at(a, b, y):
    return a[0] + (y-a[1])*(b[0]-a[0])/(b[1]-a[1])


def clipped_quads(outline, padding):
    boundary = list(zip(outline, outline[1:] + outline[:1]))
    inset = layout.inset(outline, padding)
    edges = list(zip(inset, inset[1:] + inset[:1]))
    # Corresponding left/right heights are equal within floating-point error.
    heights = sorted(set(round(y, 8) for _, y in inset))
    quads = []
    area = 0
    for low, high in zip(heights, heights[1:]):
        middle = (low+high)/2
        hits = crossings(edges, middle)
        assert len(hits) % 2 == 0
        for (_, a, b), (_, c, d) in zip(hits[::2], hits[1::2]):
            x0, x1, x2, x3 = width_at(a, b, low), width_at(c, d, low), width_at(c, d, high), width_at(a, b, high)
            quads.append((x0, low, x1, low, x2, high, x3, high))
            area += ((x1-x0)+(x2-x3))*(high-low)/2
            for j in range(1, 10):
                y = low + j*(high-low)/10
                limits = [x for x, _, _ in crossings(boundary, y)]
                left, right = width_at(a, b, y), width_at(c, d, y)
                assert any(l <= left <= right <= r for l, r in zip(limits[::2], limits[1::2]))
    assert math.isclose(area, sum(a[0]*b[1]-b[0]*a[1] for a, b in edges)/2, abs_tol=1e-6)
    return quads


def place_bodies(outline, tiles, shard=False):
    boundary = list(zip(outline, outline[1:] + outline[:1]))
    xs, ys = zip(*outline)
    randomizer = random.Random(2612)
    bodies = []
    # Radius includes the full rotated quad and the maximum XY drift.
    for i, tile in enumerate(tiles):
        radius = randomizer.uniform(.15, .25) if tile == 8 else randomizer.uniform(.39, .53)
        if shard:
            radius *= .44
        elif 18 <= i < 24:
            radius *= .68
        margin = 1.42*radius*(1.12 if tile == 5 else 1) + (.035 if shard else .095)
        for _ in range(4000):
            x = randomizer.uniform(min(xs), max(xs))
            y = randomizer.uniform(min(ys), 7.9 if not shard and 18 <= i < 24 else max(ys))
            limits = [p for p, _, _ in crossings(boundary, y)]
            if (any(a < x < b for a, b in zip(limits[::2], limits[1::2]))
                    and min(distance(x, y, a, b) for a, b in boundary) > margin
                    and all(math.hypot(x-p[0], y-p[1]) > .74*(radius+p[2]) for p in bodies)):
                bodies.append((x, y, radius, randomizer.random(), i%3, tile))
                break
        else:
            raise ValueError(f'No room for celestial body {i} (tile {tile}, radius {radius:.2f})')
    return bodies


def geometry():
    outline = layout.ccw(layout.full_loop(layout.right_window()))
    quads = clipped_quads(outline, .016)
    types = (4, 9, 10, 2, 3, 5, 6, 7, 11, 4, 2, 9, 6, 3, 10, 5, 7, 11)
    bodies = place_bodies(outline, types + types[:6] + (8,)*22)
    shard = layout.inset(layout.ccw(layout.shard_poly(1)), layout.SHARD_INSET)
    shard_quads = clipped_quads(shard, .017)
    shard_bodies = place_bodies(shard, (2, 4, 7, 9, 8, 8, 8), shard=True)
    def array(name, rows):
        return f'    static final float[] {name} = {{\n' + ''.join(
            '        ' + ', '.join(f'{v:.6f}f' for v in row) + ',\n' for row in rows) + '    };\n'

    river_rows = [tuple(start)+tuple(end) for start, end in layout.rivers().values()]
    # Seat the large arms' rivers just inside their lower bevel, aligned with the artwork.
    x = river_rows[1][2]
    outer = layout.right_outer()[layout.N_BLADE + layout.N_ARM_UP:]
    lower = next(width_at((y0, x0), (y1, x1), x)
                 for (x0, y0), (x1, y1) in zip(outer, outer[1:]) if x1 < x < x0)
    for i in (1, 2):
        river_rows[i] = river_rows[i][:3] + (lower + .19,)
    # Upper edge of the large arms, from the blade junction to the tip: the flame's base follows it.
    arm = layout.right_outer()[layout.N_BLADE:layout.N_BLADE + layout.N_ARM_UP + 1]
    guard_top = [tuple(p[:2]) for p in arm if p[0] >= 2.9]
    out = ('package com.zionic.fx.client.render;\n\n'
           '// Generated by tools/generate_sgardian_vfx.py from the approved sword layout.\n'
           'final class SgardianLayout {\n    private SgardianLayout() {}\n\n'
           + array('WINDOW', quads) + '\n' + array('BODIES', bodies) + '\n'
           + array('SHARD', shard_quads) + array('SHARD_BODIES', shard_bodies)
           + array('SHARD_FACE', shard) + array('SHARD_Z', [(layout.SHARD_HALF,)])
           + array('RIVERS', river_rows) + array('GUARD_TOP', guard_top) + '\n'
           # Outer contour of the blade and of the large arm's upper edge (tip -> arm tip), raw and pushed FLAME_GAP
           # outward: the flame lives outside FLAME_EDGE and never covers the cutting edge (ajuste 07).
           + array('BLADE_EDGE', [tuple(p) for p in layout.right_outer()[:len(layout.flame_edge())]])
           + array('FLAME_EDGE', [tuple(p) for p in layout.flame_edge()])
           # Where the straight blade edge ends and the fillet into the arm begins (wing columns stay vertical below).
           + array('FLAME_SHOULDER', [tuple(layout.flame_edge()[layout.N_BLADE])]) + '\n'
           + array('GRIP', [(layout.GRIP_BOTTOM, layout.GRIP_TOP, layout.GRIP_R_MID, layout.GRIP_R)])
           + array('DISK', [(layout.DISK_R0, layout.DISK_R1, layout.DISK_TILT, layout.DISK_HALF)])
           + array('ORB', [(layout.ORB_CORE_R, layout.POMMEL_R, layout.POMMEL_C[1])])
           + array('RUNE_Y', [(r[1][1] for r in layout.rune_frames()[::2])]) + '}\n')
    data = FX / 'java/com/zionic/fx/client/render/SgardianLayout.java'
    data.write_text(out, encoding='utf-8', newline='\n')
    print(f'Window: {len(quads)} quads per layer/face; {len(bodies)} celestial bodies per face.')


if __name__ == '__main__':
    geometry()
    if '--flows-only' not in sys.argv:
        atlas()
        space()
        current()
        glow_textures()
    rivers()
    flame()
