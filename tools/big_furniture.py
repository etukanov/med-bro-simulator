"""Paints the full-size MRI scanner, lab bench and ICU monitor, and the furniture that came with them (TV, CT scanner, computer, office desk, rolling chair,
ventilator, surgical lamp, Crash Trolley, lead apron rack, centrifuge, pill cart, tray rack, printer, aquarium, sink, plastic plant), and writes the models,
blockstates, items, recipes, loot tables and names. Run: python3 tools/big_furniture.py (needs Pillow). --preview FILE.png also draws them.

The boxes work as in room_furniture.py, but a big piece is drawn whole: x to 16 times its width, y to 16 times its height, z to 16 times its length.
One of its blocks shows the whole model and the others show nothing (a model may reach one block past its own block on every side).
The sizes, the order of the blocks (PART) and the block that shows the model must stay the same as in block/BigParts.java."""
import json, math, os, random, sys
from PIL import Image
import bouwwerf_blocks as bb
from bouwwerf_blocks import *
from room_furniture import BIG

bb.MINE.clear()
MINT, LILAC, LEAF, SOIL, BLACK = ((168, 212, 200), 'smooth'), ((176, 160, 214), 'smooth'), ((58, 138, 62), 'cloth'), ((74, 52, 38), 'cloth'), ((28, 29, 34), 'smooth')
LEAD, WATER, GLOW, AMBER = ((62, 74, 128), 'cloth'), ((58, 132, 190), 'smooth'), ((232, 246, 255), 'smooth'), ((255, 170, 60), 'smooth')
SIZE, ALL = {}, []                                                            # name -> (wide, high, long, first row that is high)
NAMES = {}

def big(particle, wide=1, high=1, long=1, high_from=0, title=None, variants=('',), zoom=None):
    """Draws a piece once for every variant; draw(p, variant)."""
    def make(draw):
        name = draw.__name__
        SIZE[name] = (wide, high, long, high_from)
        if title: NAMES[name] = title
        ALL.append(name)
        BIG[name] = zoom or {1: .6, 2: .4, 3: .27}[max(wide, high, long)]
        for v in variants:
            p = Piece(name + v, particle); draw(p, v)
            p.size = SIZE[name]
            PIECES['big:' + name + v] = p
        PIECES[name] = PIECES.get(name) or PIECES['big:' + name + variants[0]]          # the wiki finds it by this name
        return draw
    return make

def shifted(p, dx, dy, dz):
    """The model with every box moved (seen from the front), without cullfaces: the boxes don't lie on the edge of their own block."""
    old = p.elements
    p.elements = [((a[0] + dx, a[1] + dy, a[2] + dz, a[3] + dx, a[4] + dy, a[5] + dz), f, t and (t[0], t[1], (t[2][0] + dx, t[2][1] + dy, t[2][2] + dz)), g) for a, f, t, g in old]
    tex, out = p.model()
    p.elements = old
    for e in out:
        if e.get('light_emission') == 15: e['shade_direction_override'] = 'up'                                                 # lamps and screens are as bright from below
        for f in e['faces'].values():
            f.pop('cullface', None)
            if f['texture'] == '#screen': f['uv'] = getattr(p, 'screen_uv', [0, 0, 16, 16])
        assert all(-16 <= c <= 32 for c in e['from'] + e['to']), (p.name, e['from'], e['to'])
    return tex, out

def save(name, v):
    p = PIECES['big:' + name + v]
    w, h, d, _ = p.size
    model = name + ('_big' if name in FULL_SIZE else '') + v
    tex, out = shifted(p, 0, 0, -16 if d == 3 else 0)
    tex.save(os.path.join(A, f'textures/block/{model}.png')); p.particle.save(os.path.join(A, f'textures/block/{model}_particle.png'))
    t = {'t': f'hospimc:block/{model}', 'particle': f'hospimc:block/{model}_particle'}
    if hasattr(p, 'screen'): t['screen'] = f'hospimc:block/{p.screen}'
    write(f'models/block/{model}.json', {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': t, 'elements': out})
    if v and v != ITEM.get(name): return
    if v == '' or v == ITEM.get(name):
        _, out = shifted(p, 8 - w * 8, 8 - h * 8, 8 - d * 8)
        k = 1 / max(w, h, d)
        write(f'models/item/{name}.json', {'parent': 'minecraft:block/block', 'textures': t, 'elements': out,
              'display': {'gui': {'rotation': [30, 225, 0], 'scale': [round(.62 * k ** .7, 3)] * 3}, 'ground': {'translation': [0, 3, 0], 'scale': [round(.3 * k ** .7, 3)] * 3},
                          'fixed': {'rotation': [0, 180, 0], 'scale': [round(.7 * k, 3)] * 3}, 'thirdperson_righthand': {'rotation': [75, 225, 0], 'translation': [0, 2.5, 0], 'scale': [round(.4 * k ** .7, 3)] * 3},
                          'firstperson_righthand': {'rotation': [0, 225, 0], 'scale': [round(.4 * k ** .7, 3)] * 3}}})
        write(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'hospimc:item/{name}'}})

ITEM = {'surgical_lamp': '_on', 'tv': '_1', 'computer': '_on', 'ventilator': '_on'}       # what the item shows

def ring(p, bands, z0, z1, mat, inside, cx=16, **art):
    """A machine with a tunnel, in layers from the floor up: (y0, y1, half its width, half the width of the tunnel)."""
    for y0, y1, out, hole in bands:
        if hole:
            p.box(cx - out, y0, z0, cx - hole, y1, z1, mat, mat_right=inside); p.box(cx + hole, y0, z0, cx + out, y1, z1, mat, mat_left=inside)
        else: p.box(cx - out, y0, z0, cx + out, y1, z1, mat, mat_top=inside if y0 < 10 else mat, mat_bottom=inside if y0 > 10 else mat)

def halo(p, bands, z, mat, glow, wide=1):
    """A thin light around the mouth of the tunnel."""
    holes = [b for b in bands if b[3]]
    for y0, y1, _, hole in holes:
        p.box(16 - hole - wide, y0, z, 16 - hole, y1, z + .5, mat, glow=glow); p.box(16 + hole, y0, z, 16 + hole + wide, y1, z + .5, mat, glow=glow)
    for y, hole in ((holes[0][0] - wide, holes[0][3]), (holes[-1][1], holes[-1][3])): p.box(16 - hole - wide, y, z, 16 + hole + wide, y + wide, z + .5, mat, glow=glow)

# ── the three room blocks at their real size ──
@big(WHITE, 2, 2, 3, 1)
def mri_scanner(p, v):
    bands = [(0, 7, 15, 0), (7, 9, 15, 6), (9, 11, 15, 8), (11, 20, 15, 9), (20, 22, 15, 8), (22, 24, 15, 6), (24, 27, 14, 0), (27, 29.5, 12, 0), (29.5, 31, 8, 0)]
    ring(p, bands, 18, 47, WHITE, PALE)
    halo(p, bands, 17.5, BLUE, 8)
    for z in (24, 32, 40): halo(p, bands, z, GLOW, 13, .3)                                                          # light rings in the tunnel
    p.box(8, 25.2, 17.5, 24, 31, 18, NAVY, front=['', '..w...w.ww..w', '..ww.ww.w.w.w', '..w.w.w.ww..w', '..w...w.w.w.w'])
    p.box(9, 0, 4, 23, 7.5, 18, PLASTIC, front=['', '.bbbbbbbbbbbb.', '', '......kk......'], left=['', 'bbbbbbbbbbbbb'], right=['', '.bbbbbbbbbbbbb'])
    p.box(8.5, 7.5, .5, 23.5, 9, 46, PLASTIC)                                                                         # the table, all the way through
    p.box(9.5, 9, 1, 22.5, 10, 44, NAVY); p.box(11, 10, 30, 21, 11.5, 38, SHEET)
    p.box(9, 10, 5, 23, 10.75, 14, MINT, top=['', '..ww..ww..ww', '', '..ww..ww..ww'])                                 # blanket
    for x in (2, 25.5): p.box(x, 13, 17.25, x + 4.5, 19, 18, DARK, front=['cccc', 'cbcc', 'cccc', '', 'g.r.', '']) # controls on both sides
    p.box(26, 21, 17, 28, 23, 17.75, GOLD, front=['yy', 'yy'], turn=('z', 22.5, (27, 22, 17))); p.box(26.5, 18.5, 17.2, 27.25, 21, 17.6, GOLD, turn=('z', 22.5, (27, 22, 17)))   # the last guy's keys
    p.box(3.5, 20.5, 17, 4.25, 25, 17.6, CHROME, turn=('z', -22.5, (4, 22, 17))); p.box(4.5, 20.5, 17, 5.25, 25, 17.6, CHROME, turn=('z', 22.5, (4, 22, 17)))                 # and somebody's scissors
    for x in (17, 20): p.box(x + 8, 0, 9, x + 9.75, 1.25, 13, RED, mat_top=PAPER)                                    # slippers
    p.box(1, 1, 17.75, 9, 5, 18, YELLOW, front=['kkkkkkkk', 'k.k..k.k', 'k..kk..k', 'kkkkkkkk'])                    # strong magnet

@big(PLASTIC, 2, 2)
def lab_bench(p, v):
    door, drawers = ['SSSSSSSS', 'S......S', 'S.....sS', 'S.....sS', 'S......S', 'S......S', 'S......S', 'S......S', 'SSSSSSSS'], ['SSSSSSSS', 'S......S', 'S..ss..S', 'SSSSSSSS', 'S..ss..S', 'S......S', 'S..ss..S', 'S......S', 'SSSSSSSS']
    p.box(0, 1, 1, 32, 10, 16, WHITE, front=[a + b + a + b for a, b in zip(drawers, door)])
    p.box(0, 0, 2, 32, 1, 16, GREY); p.box(0, 10, 0, 32, 11, 16, GREY)
    for x in (0, 31): p.box(x, 11, 13, x + 1, 30, 15, STEEL)
    p.box(1, 11, 14.5, 31, 17, 15, PALE)                                                                              # splashback
    for y in (18.5, 25): p.box(0, y, 8, 32, y + .75, 15, PLASTIC); p.box(0, y + .75, 8, 32, y + 1.5, 8.4, CHROME)
    p.box(4, 17.9, 9, 28, 18.5, 12, GLOW, glow=13)                                                                    # light under the shelf
    p.box(2, 11, 5, 8, 12, 11, DARK); p.box(4, 12, 9.5, 6, 17, 11, WHITE)                                             # microscope
    p.box(3.5, 13, 6, 6.5, 13.5, 9.5, DARK); p.box(4.25, 14, 6.5, 5.75, 17.5, 8, WHITE); p.box(4.5, 17.5, 6.75, 5.5, 18.4, 7.75, DARK); p.box(4, 16, 8, 6, 17, 9.5, WHITE)
    for y in (11, 13): p.box(10, y, 9, 18, y + .5, 12, OAK)                                                           # test tubes
    for x in (10, 17.5): p.box(x, 11.5, 9, x + .5, 13, 12, OAK)
    for i, m in enumerate((GREEN, RED, BLUE, YELLOW, RED)): p.box(11 + i * 1.35, 11.5, 10, 12 + i * 1.35, 14.5, 11, m); p.box(11 + i * 1.35, 14.5, 10, 12 + i * 1.35, 15.5, 11, WHITE)
    p.box(19.5, 11, 6, 23, 13.5, 9.5, GREEN); p.box(20.5, 13.5, 7, 22, 16, 8.5, PALE)                                 # something bubbling
    p.box(12, 11, 2, 16, 11.25, 7, PAPER, top=['SSS', '', 'SS', '', 'rr'])
    p.box(24.5, 11.05, 3, 30.5, 11.2, 11, STEEL, top=['', '.SSSS.', '.SSSS.', '.SkkS.', '.SkkS.', '.SSSS.', '.SSSS.'])   # sink
    p.box(27, 11, 11.5, 28, 16, 12.5, CHROME); p.box(27, 15, 7, 28, 16, 11.5, CHROME)
    for x, w, h, m, cap in ((2, 3, 4, ORANGE, DARK), (5.5, 2, 3, WHITE, BLUE), (8.5, 3, 4.5, PALE, RED), (12.5, 2, 2.5, GREEN, WHITE), (15.5, 3.5, 3.5, WHITE, RED), (20, 2, 4, BLUE, WHITE), (23, 3, 3, YELLOW, DARK), (27, 3, 4.5, ORANGE, WHITE)):
        p.box(x, 19.25, 10, x + w, 19.25 + h, 10 + w, m, front=['', 'www'[:math.ceil(w)]]); p.box(x + .5, 19.25 + h, 10.5, x + w - .5, 20 + h, 9.5 + w, cap)
    p.box(2, 25.75, 9, 9, 28.75, 14, RED, front=['.wwwww.', '.wkkkw.']); p.box(10, 25.75, 9, 15, 29.5, 14, WHITE, front=['', '.ooo.', '.oko.', '.ooo.'])
    p.box(17, 25.75, 9.5, 24, 27.5, 14, BLUE); p.box(17.5, 27.5, 9.5, 24, 29, 14, GREEN); p.box(26, 25.75, 10, 30, 28.5, 14, YELLOW, front=['kkkk', '', '.kk.'])

@big(PLASTIC, 2, 2)
def icu_monitor(p, v):
    # left: the tower with the pumps and the bags
    p.box(2, 1, 6, 13, 2, 8, GREY); p.box(6.5, 1, 2, 8.5, 2, 13, GREY)
    for x, z in ((2, 6.25), (11.5, 6.25), (6.75, 2), (6.75, 11.5)): p.box(x, 0, z, x + 1.5, 1, z + 1.5, DARK)
    p.box(7, 2, 7, 8, 30, 8, CHROME); p.box(2, 29.5, 7.1, 13, 30.25, 7.9, CHROME)
    for i, y in enumerate((5, 9, 13, 17)): p.box(3, y, 3.5, 12, y + 3.5, 7, WHITE, front=['.dddddd.g', '.dlldld..', ('......r.b' if i == 2 else '......g.b')])
    for x, m in ((2, RED), (5.2, PALE), (9.8, YELLOW)): p.box(x, 23, 6.5, x + 3, 28.5, 8.5, m, front=['', 'www', 'wkw', 'www']); p.box(x + 1.25, 28.5, 7.25, x + 1.75, 29.5, 7.75, CHROME); p.box(x + 1.25, 20.5, 6.75, x + 1.75, 23, 7.25, m)
    # right: the monitor on its trolley
    p.box(16, 1.5, 2.5, 31, 12, 15, WHITE, front=['', '.sssssssssssss.', '......kkk......', '', '.sssssssssssss.', '......kkk......', '', '.sssssssssssss.', '......kkk......', '', ''])
    for x in (16.5, 28.5):
        for z in (3, 12): p.box(x, 0, z, x + 2, 1.5, z + 2, DARK)
    p.box(15.5, 12, 2, 31.5, 13, 15.5, GREY); p.box(18, 13, 3.5, 27, 13.6, 6.5, DARK, top=['sSsSsSsSs', 'SsSsSsSsS'])
    p.box(28.25, 13, 4, 30, 13.75, 6.5, WHITE)
    p.box(22.5, 13, 9, 24.5, 18, 11, CHROME)
    p.box(15, 17, 8, 32, 30.5, 11.5, PLASTIC, back=['', '', '...SSSSSSSSSSS...', '', '...SSSSSSSSSSS...', '', '...SSSSSSSSSSS...'])
    p.box(15.75, 18.75, 7.75, 31.25, 29.75, 8, DARK, glow=15, screen='front')
    p.box(17, 17.4, 7.75, 30, 18.4, 8, PLASTIC, front=['g.r.s.s.s.s.y'])
    p.box(21, 30.5, 9, 26, 31.75, 10.5, GREY); p.box(23, 30.75, 8.75, 24, 31.5, 9, RED, glow=12)                     # alarm light
    p.screen = 'icu_monitor_screen'

# ── TV ──
@big(BLACK, 2, title='TV', variants=[f'_{i}' for i in range(6)])
def tv(p, v):
    p.box(10, 4, 15, 22, 12, 16, GREY); p.box(1, 0, 13.5, 31, 16, 15, BLACK)
    if v == '_0': p.box(2, 1.25, 13.4, 30, 15.25, 13.5, BLACK, front=['', '..................SSS', '.................SSS', '................SSS'])
    else:
        p.box(2, 1.25, 13.4, 30, 15.25, 13.5, BLACK, glow=15, screen='front'); p.screen = 'tv' + v + '_screen'; p.screen_uv = [0, 0, 16, 8]
    p.box(28, .4, 13.35, 28.75, .9, 13.5, GREEN if v != '_0' else RED, glow=12)

def clip(name, frames, paint, time=2, size=32):
    """An animated texture. paint(put, f): put(x, y, colour letter or rgb)."""
    im = Image.new('RGBA', (size, size * frames), (10, 12, 18, 255))
    for f in range(frames):
        def put(x, y, c):
            if 0 <= x < size and 0 <= y < size: im.putpixel((x, y + size * f), (INK[c] if isinstance(c, str) else c) + (255,))
        paint(put, f)
    path = os.path.join(A, f'textures/block/{name}.png'); im.save(path)
    if frames > 1: json.dump({'animation': {'frametime': time}}, open(path + '.mcmeta', 'w'))

def area(put, x0, y0, x1, y1, c): [put(x, y, c) for x in range(x0, x1) for y in range(y0, y1)]
def rows(put, x0, y0, art): [put(x0 + x, y0 + y, c) for y, r in enumerate(art) for x, c in enumerate(r) if c != '.']

def news(put, f):
    area(put, 0, 0, 32, 32, (26, 44, 96)); [put(x, y, (40, 66, 132)) for x in range(32) for y in range(11) if (x + y) % 6 == 0]
    rows(put, 5, 2, ['..nnnn', '.nnnnnn', '.nttttn', '.tktkt', '.tttttt', '..trrt' if f % 4 < 2 else '..tttt', '.kkwkk', 'kkkrkkk', 'kkkrkkk'])
    area(put, 16, 2, 30, 9, 'w'); rows(put, 17, 3, ['rrr..rrrr..r', 'r.r..r.....r', 'rrr..rrr...r', 'r....r......', 'r....rrrr..r'])
    area(put, 0, 11, 32, 13, 'r'); area(put, 0, 13, 32, 16, 'w')
    [put(x, 14, 'k') for x in range(32) if (x + f * 2) % 32 % 9 not in (3, 7, 8)]

def football(put, f):
    [put(x, y, (52, 140, 60) if x // 4 % 2 else (62, 158, 70)) for x in range(32) for y in range(32)]
    [put(16, y, 'w') for y in range(16)]; [put(x, y, 'w') for x, y in ((14, 6), (13, 7), (13, 8), (14, 9), (18, 6), (19, 7), (19, 8), (18, 9), (15, 5), (17, 5), (15, 10), (17, 10))]
    [put(x, y, 'w') for x in (3, 28) for y in range(4, 12)]; [put(x, y, 'w') for y in (4, 11) for x in (0, 1, 2, 29, 30, 31)]
    for i, (x, y) in enumerate(((6, 3), (9, 12), (12, 7), (1, 8), (20, 4), (24, 10), (21, 13), (30, 7))):
        dx, dy = ((f + i * 3) // 4 % 3 - 1), ((f + i * 5) // 5 % 2)
        put(x + dx, y + dy, 't'); put(x + dx, y + dy + 1, 'r' if i < 4 else 'b')
    a = f / 16 * 2 * math.pi; put(round(16 + 9 * math.sin(a)), round(7 + 4 * math.sin(2 * a)), 'w')
    area(put, 1, 0, 11, 3, 'k'); rows(put, 2, 1, ['r.w.w.b'])

def weather(put, f):
    area(put, 0, 0, 32, 32, (110, 160, 206))
    rows(put, 5, 2, ['...gggggg', '.gggggggggggg', 'ggggggggggggggg', '.ggggggggggggggg', '...ggggggggggggg', '.....gggggggggg', '.......ggggggggg', '.........ggggggg', '...........gggg', '............ggg'])
    for cx, cy in ((7, 1), (14, 3), (20, 2), (17, 7)):
        rows(put, cx, cy, ['.SS.', 'SSSS'])
        for i in range(4):
            if (f + i * 2 + cx) % 4 < 2: put(cx + i, cy + 2 + (f + i) % 3, 'b')
    area(put, 25, 1, 31, 7, 'w'); rows(put, 26, 2, ['b.bb', 'b..b', 'b.bb', 'b.b.'])                                                # 12 degrees, all year
    area(put, 0, 13, 32, 16, (30, 60, 120)); rows(put, 2, 14, ['w.ww.w.www.w.ww.w.www.ww.w'])

def soap(put, f):
    area(put, 0, 0, 32, 32, (214, 170, 160)); area(put, 0, 12, 32, 16, (150, 90, 70)); area(put, 20, 1, 29, 8, (250, 224, 170))
    lean = 1 if 4 <= f < 14 else 0
    rows(put, 5 + lean, 2, ['.nnnn', 'nnnnnn', 'ntttt', 'ntktk', '.tttt', '.ttr', 'wwwww', 'wwbww', 'wwbwww', 'wwwww', 'wwwww'])
    rows(put, 18 - lean, 3, ['.yyyy', 'yyyyyy', '.tttty', '.ktkty', '.ttttyy', '..rtty', '.rrrrr', 'rrrrrr', '.rrrrr', '.rrrrr'])
    if 6 <= f < 14: rows(put, 12, max(0, 6 - (f - 6) // 2), ['r.r', 'rrr', '.r.'])

def snow(put, f):
    r = random.Random(f)
    [put(x, y, (r.choice((30, 80, 130, 190, 235)),) * 3) for x in range(32) for y in range(32)]
    area(put, 9, 5, 23, 11, 'b'); rows(put, 11, 6, ['w..w..ww', 'ww.w.w..w', 'w.ww.w..w', 'w..w..ww'])

# ── the CT scanner ──
@big(PLASTIC, 2, 2, 3, 2, title='CT Scanner', variants=('', '_on'))
def ct_scanner(p, v):
    on = v == '_on'
    bands = [(0, 5, 14, 0), (5, 7, 15, 6), (7, 9, 15, 8.5), (9, 20, 15, 10), (20, 22, 15, 8.5), (22, 24, 15, 6), (24, 27, 14, 0), (27, 30, 11, 0)]
    ring(p, bands, 33, 46, MINT, WHITE)
    halo(p, bands, 32.5, AMBER if on else WHITE, 15 if on else 0, 1.25); halo(p, bands, 39, AMBER if on else GREY, 15 if on else 0, .4)
    p.box(9, 25, 32.5, 23, 29.5, 33, DARK, front=['.ww.www.......', 'w....w..lllll.' if on else 'w....w........', 'w....w..l.l.l.' if on else 'w....w..rr....', '.ww..w........'], glow=0)
    p.box(15.75, 24, 32.4, 16.25, 25, 33, RED, glow=15 if on else 0)
    p.box(10, 0, 5, 22, 2, 28, GREY); p.box(11, 2, 7, 21, 8.5, 26, MINT, left=['', 'wwwwwwwwwwwwwwwwwww'], right=['', 'wwwwwwwwwwwwwwwwwww'], front=['', '', '....rr....', '...rrrr...', '....rr....'])
    z = 8 if on else 0                                                                                               # the table moves in
    p.box(9.5, 8.5, 1 + z, 22.5, 10, 36 + z, PLASTIC); p.box(10.5, 10, 1.5 + z, 21.5, 11, 35 + z, DARK)
    p.box(12, 11, 27 + z, 20, 12.5, 33 + z, SHEET)
    for y in (13, 15.5): p.box(3, y, 32.25, 5.5, y + 1.5, 33, GREEN if y > 14 else RED, glow=8)
    p.box(26.5, 12, 32.25, 29.5, 18, 33, DARK, front=['ccc', 'cbc', 'ccc', '', 'g.r'])

# ── the office ──
@big(OAK, 2, title='Office Desk')
def office_desk(p, v):
    p.box(0, 14.5, 0, 32, 16, 16, OAK)
    p.box(.5, 0, 1, 2, 14.5, 15, WHITE); p.box(2, 4, 13.5, 21, 14.5, 14.5, WHITE)
    p.box(21, .5, 1, 31.5, 14.5, 15, WHITE, front=['', '.ssssssss.', '....kk....', '', '.ssssssss.', '....kk....', '', '.ssssssss.', '....kk....', '', '', '.ssssssss.'])
    p.box(21.5, 0, 1.5, 31, .5, 14.5, GREY)
    p.box(22, 10.75, .75, 28, 12, 1, PAPER, front=['kk.kkk'])                                                          # "do not open"
    p.box(3.5, 0, 5, 9, 5.5, 10.5, DARK); p.box(4, 5.5, 5.5, 8.5, 6.5, 10, PAPER, top=['SS', '..SS'])                 # bin
    p.box(1.25, 16, 11, 4, 16.1, 14, PAPER)

@big(DARK, title='Computer', variants=('', '_on'))
def computer(p, v):
    p.box(5.5, 0, 9, 10.5, .5, 13, GREY); p.box(7.25, .5, 11, 8.75, 5, 12, GREY)
    p.box(.5, 3.5, 9.75, 15.5, 14, 11, BLACK, back=['', '', '......SSS......'])
    if v: p.box(1, 4.25, 9.65, 15, 13.5, 9.75, BLACK, glow=13, screen='front'); p.screen = 'computer_screen'; p.screen_uv = [0, 0, 16, 11]
    else: p.box(1, 4.25, 9.65, 15, 13.5, 9.75, BLACK, front=['', '...........SS', '..........SS', '.........SS'])
    p.box(1.5, 0, 3, 11, .75, 6.5, PLASTIC, top=['sSsSsSsSs', 'SsSsSsSsS', '.sssssss.'])
    p.box(12.25, 0, 3.5, 14, .75, 6.5, PLASTIC, top=['S.'])
    p.box(10.5, 11, 9.5, 13, 13.25, 9.6, YELLOW, front=['kk', '', 'k.'], turn=('z', 22.5, (12, 12, 9.5)))              # the password
    p.box(.5, 0, 9, 3, 3, 11.5, RED, top=['..', 'NN'], front=['.w'])

def desktop(put, f):
    area(put, 0, 0, 32, 32, (36, 92, 150)); area(put, 0, 0, 32, 3, (230, 232, 238)); rows(put, 1, 1, ['r.S.S.S'])
    area(put, 3, 5, 29, 18, 'w'); area(put, 3, 5, 29, 7, (90, 100, 120)); rows(put, 5, 8, ['kkk.kkkk.kk', '', 'SSSSSSSSSSSSSSSSSSS', '', 'SSSSSSSSSSSS'])
    area(put, 5, 14, 27, 16, (200, 204, 212)); n = min(f, 13); area(put, 5, 14, 5 + n + 7, 16, 'g')                               # updating: 97%, then it starts again
    a = f % 8; put(24 + (0, 1, 2, 2, 2, 1, 0, 0)[a], 8 + (0, 0, 0, 1, 2, 2, 2, 1)[a], 'b')
    area(put, 0, 20, 32, 22, (24, 30, 44)); rows(put, 1, 20, ['g.r.b'])

@big(DARK, title='Rolling Chair')
def rolling_chair(p, v):
    for a in ((2, 7.25, 14, 8.75), (7.25, 2, 8.75, 14)): p.box(a[0], 1.25, a[1], a[2], 2.25, a[3], GREY)
    for x, z in ((1.75, 7), (12.25, 7), (7, 1.75), (7, 12.25)): p.box(x, 0, z, x + 2, 1.5, z + 2, BLACK)
    p.box(7.25, 2.25, 7.25, 8.75, 6, 8.75, CHROME)
    p.box(2, 6, 1.5, 14, 8, 13, BLUE, top=['', '', '....SS'])
    p.box(7, 7, 13, 9, 11, 14, GREY); p.box(2.5, 10, 12.5, 13.5, 20, 14, BLUE, front=['', '', '.bbbbbbbbb.', '', '', '.bbbbbbbbb.'])
    for x in (.75, 14): p.box(x, 7, 7, x + 1.25, 11, 8.5, GREY); p.box(x, 11, 4, x + 1.25, 12, 11, BLACK)
    p.box(3, 14, 14, 9, 19, 14.25, PAPER, back=['kk.kkk', '', 'k.kkk'])                                                # "Property of ward 3"

# ── ICU, operating room, emergency department ──
@big(WHITE, 1, 2, title='Ventilator', variants=('', '_on'))
def ventilator(p, v):
    on = bool(v)
    p.box(2, 1.5, 3, 14, 2.5, 14, GREY)
    for x in (2, 12):
        for z in (3, 12): p.box(x, 0, z, x + 2, 1.5, z + 2, DARK)
    p.box(4, 2.5, 5, 12, 12, 13, WHITE, front=['', '.bbbbbb.', '', '.SSSSSS.', '.SSSSSS.', '.SSSSSS.'])
    p.box(2.5, 12, 4, 13.5, 18, 14, PLASTIC, front=['', '.kk.....kk.', '.kk.s.s.kk.', '', '...ggg.....'])
    p.box(4, 13, 2.5, 6, 15, 4, BLUE); p.box(10, 13, 2.5, 12, 15, 4, RED)
    p.box(4.5, 8, 2, 5.5, 13, 3, PALE); p.box(10.5, 8, 2, 11.5, 13, 3, PALE); p.box(4.5, 7, 1, 11.5, 8, 2.5, PALE); p.box(7, 6, 0, 9, 8.5, 1.5, WHITE)            # the hoses and the Y
    p.box(1.5, 19, 6, 14.5, 29, 8, DARK, back=['', '', '...SSSSSSS...']); p.box(7, 18, 7, 9, 19, 9, GREY)
    if on: p.box(2.25, 20.5, 5.8, 13.75, 28.25, 6, DARK, glow=15, screen='front'); p.screen = 'ventilator_screen'; p.screen_uv = [0, 0, 16, 11]
    else: p.box(2.25, 20.5, 5.8, 13.75, 28.25, 6, BLACK, front=['', '.......SS', '......SS'])
    p.box(3, 19.4, 5.8, 13, 20.2, 6, GREY, front=['g.s.s.s..r'])
    p.box(14, 3, 9, 15.5, 16, 10.5, GREEN); p.box(14.25, 16, 9.25, 15.25, 17.25, 10.25, CHROME)                        # oxygen

def breaths(put, f):
    area(put, 0, 0, 32, 32, (8, 16, 24))
    for x in range(32):
        age = (f * 1 - x) % 32
        if age > 28: continue
        t = x % 16; y = 9 - (round(7 * (1 - math.exp(-t / 2.5))) if t < 7 else round(7 * math.exp(-(t - 7) / 2)))
        put(x, y, 'y'); [put(x, yy, (90, 74, 20)) for yy in range(y + 1, 10)]
        put(x, 16 - round(3 * math.sin(t * math.pi / 8)), 'c')
    rows(put, 24, 1, ['ggg.gg', 'g.g.g.', 'ggg.gg'])

@big(WHITE, title='Surgical Lamp', variants=('', '_on'))
def surgical_lamp(p, v):
    p.box(5.5, 15, 5.5, 10.5, 16, 10.5, WHITE); p.box(7.25, 9.5, 7.25, 8.75, 15, 8.75, CHROME)
    p.box(6, 8.5, 6, 10, 9.5, 10, GREY)
    p.box(3, 6, 0, 13, 8.5, 16, WHITE); p.box(0, 6, 3, 3, 8.5, 13, WHITE); p.box(13, 6, 3, 16, 8.5, 13, WHITE); p.box(1.25, 6, 1.25, 3, 8.5, 3, WHITE)
    for x, z in ((13, 1.25), (1.25, 13), (13, 13)): p.box(x, 6, z, x + 1.75, 8.5, z + 1.75, WHITE)
    for x, z in ((6, 6), (6, 1.25), (6, 10.75), (1.25, 6), (10.75, 6)): p.box(x, 5.6, z, x + 4, 6.1, z + 4, YELLOW if v else GREY, mat_bottom=GLOW if v else GREY, glow=15 if v else 0)
    p.box(7.25, 3.5, 7.25, 8.75, 5.75, 8.75, GREEN)                                                                  # the handle you never touch

def trolley(p, red, open, filled=False):
    m = RED if red else MINT
    face = ['SSSSSSSSSSSS', '....ssss....', ''] 
    for x in (2, 12.5):
        for z in (2.5, 12.5): p.box(x, 0, z, x + 1.5, 2, z + 1.5, DARK)
    p.box(1.5, 2, 2, 14.5, 13.5, 15, m)
    for i, y in enumerate((2.5, 6.25, 10)):
        out = 5 if open and i == 2 else 0
        p.box(2, y, 1.25 - out, 14, y + 3.25, 2 - out, m, front=['ssssssssssss', '....kkkk....' if red else '....wwww....', ''])
        if out:
            p.box(2, y, 2 - out, 14, y + .5, 2, WHITE); p.box(2, y, 2 - out, 2.5, y + 2.75, 2, WHITE); p.box(13.5, y, 2 - out, 14, y + 2.75, 2, WHITE)
            for x, c in ((3, BLUE), (6, WHITE), (9, ORANGE), (11.5, GREEN)): p.box(x, y + .5, -2, x + 1.75, y + 2.75, 1, c)

@big(RED, title='Crash Trolley', variants=('', '_open'))
def crash_trolley(p, v):
    trolley(p, True, bool(v))
    p.box(1, 13.5, 1.5, 15, 14.25, 15.5, GREY)
    p.box(3, 14.25, 7, 12, 19.5, 13, YELLOW, front=['', '.dddd.r..', '.dlld.g..', '.dddd....', ''], glow=0)                    # the defibrillator
    for x in (3.25, 8.25): p.box(x, 19.5, 8, x + 3.5, 20.5, 12, DARK); p.box(x + 1, 20.5, 9.25, x + 2.5, 22, 10.75, RED)
    p.box(12.5, 14.25, 3, 14.5, 17, 5, WHITE, front=['.r']); p.box(2, 14.25, 2.5, 7, 14.75, 5.5, PAPER, top=['SSSS', '', 'rrr'])
    p.box(14.5, 4, 5, 15.75, 15, 7, GREEN); p.box(14.75, 15, 5.25, 15.5, 16, 6.75, CHROME)

@big(MINT, title='Pill Cart', variants=('', '_open', '_filled', '_open_filled'))
def pill_cart(p, v):
    trolley(p, False, 'open' in v)
    p.box(1, 13.5, 1.5, 15, 14, 15.5, WHITE)
    for a in ((1, 1.5, 15, 2), (1, 15, 15, 15.5), (1, 2, 1.5, 15), (14.5, 2, 15, 15)): p.box(a[0], 14, a[1], a[2], 15, a[3], WHITE)
    if 'filled' in v:
        for i, (x, z) in enumerate((x, z) for z in (3, 6.5, 10) for x in (2.5, 5.25, 8, 10.75)):
            p.box(x, 14, z, x + 2, 15.5, z + 2, WHITE); p.box(x + .25, 15.5, z + .25, x + 1.75, 15.75, z + 1.75, (RED, YELLOW, BLUE, ORANGE, GREEN)[i * 3 % 5])
    p.box(11, 14, 12.5, 14, 17.5, 14, PAPER, front=['kkk', '', 'SS'])

# ── radiology, lab, cafeteria, facturation, reception, any room ──
@big(LEAD, 1, 2, title='Lead Apron Rack')
def apron_rack(p, v):
    p.box(1, 0, 6, 15, 1, 7.5, CHROME); p.box(1, 0, 9, 15, 1, 10.5, CHROME)
    for x in (1.5, 13.5): p.box(x, 1, 7.75, x + 1, 27, 8.75, CHROME); p.box(x, 0, 3, x + 1, 1, 14, CHROME)
    p.box(1.5, 27, 7.75, 14.5, 28, 8.75, CHROME)
    trim = lambda c: [c + '....' + c] * 16 + [c * 6]
    for x, m, c in ((2.75, LEAD, 'c'), (5.75, TEAL, 'w'), (8.75, LILAC, 'v')):
        z = 5.25 if x == 5.75 else 6.25
        p.box(x + 2, 26.5, z, x + 2.75, 27.5, z + 3, STEEL)
        p.box(x - .5, 9 if x != 5.75 else 7, z, x + 5, 26, z + 1.25, m, front=trim(c), back=trim(c))
    p.box(5, 1, 7, 11, 3.5, 9.5, BLUE, front=['.wwww.'])                                                            # thyroid collar, on the floor of course
    p.box(5, 20, 5, 9, 23, 5.25, PAPER, front=['kkkk', '', 'k.kk'])

@big(WHITE, title='Centrifuge', variants=('', '_on'))
def centrifuge(p, v):
    p.box(1.5, 0, 1.5, 14.5, 1, 14.5, DARK); p.box(1, 1, 1, 15, 8, 15, WHITE, front=['', '.kkkkkk.......', '.klllkk..r.g..' if v else '.kkkkkk..r.g..', '.kkkkkk.......'])
    if v:
        p.box(2, 8, 2, 14, 9.5, 14, GREY, glow=0); p.box(3, 9.5, 3, 13, 9.75, 13, DARK, screen='top'); p.screen = 'centrifuge_spin'
        p.box(12, 9.5, 12.5, 13, 10.5, 13.5, RED, glow=14)
    else:
        p.box(2, 8, 2, 14, 8.5, 14, GREY, top=['', '...kkkkkk', '..kk....kk', '..k.rrrr.k', '..k.r..r.k', '..k.y..b.k', '..k.bbyy.k', '..kk....kk', '...kkkkkk'])
        p.box(2, 8, 13.5, 14, 19, 14.75, PLASTIC, front=['', '.PPPPPPPPPP.', '.P........P.', '.P..kkkk..P.', '.P........P.', '.PPPPPPPPPP.'])

def spin(put, f):
    area(put, 0, 0, 16, 16, (50, 52, 60))
    for i in range(6):
        a = f * math.pi / 12 + i * math.pi / 3
        for k in range(3): put(round(7.5 + 5 * math.cos(a - k * .16)), round(7.5 + 5 * math.sin(a - k * .16)), shade(INK['rybgov'[i]], 1 - k * .25))
    area(put, 6, 6, 10, 10, 's')

@big(STEEL, 1, 2, title='Tray Rack')
def tray_rack(p, v):
    for x in (1, 14):
        for z in (2, 13.5): p.box(x, 1.5, z, x + 1, 28, z + 1, CHROME); p.box(x - .25, 0, z - .25, x + 1.25, 1.5, z + 1.25, DARK)
    p.box(1, 28, 2, 15, 29, 14.5, STEEL)
    food = ((SKIN, GREEN), (WHITE, ORANGE), (SKIN, YELLOW), (PALE, GREEN), (SKIN, RED))
    for i, (a, b) in enumerate(food):
        y = 3 + i * 5
        p.box(1.25, y, 2.5, 14.75, y + .5, 14, STEEL); p.box(2, y + .5, 1.5, 14, y + 1.25, 13, (ORANGE, BLUE, RED, GREEN, BLUE)[i])
        p.box(3, y + 1.25, 3, 9, y + 1.75, 9, WHITE); p.box(3.75, y + 1.75, 4.5, 7.5, y + 2.5, 6.5, a, top=['...k']); p.box(7.5, y + 1.75, 5, 8.5, y + 2.75, 6, a)     # always fish
        p.box(4, y + 1.75, 7, 8, y + 2.25, 8.5, b); p.box(10.5, y + 1.25, 3.5, 13, y + 3.5, 6, WHITE, top=['oo', 'oo'])
    p.box(3, 24, 1.4, 13, 28, 1.9, PAPER, front=['.kkkkkkkk.', '', '.SSS.SSSS.', '.bbbbbb...'])

@big(PLASTIC, title='Printer')
def printer(p, v):
    p.box(1, .5, 3, 15, 9, 15.5, PLASTIC, front=['', '.ssssssssssss.', '.....kkkk.....', '', '.ssssssssssss.', '.....kkkk.....', '', ''])
    for x in (1.5, 12.5): p.box(x, 0, 3.5, x + 2, .5, 15, DARK)
    p.box(1, 9, 9, 15, 13, 15.5, PLASTIC); p.box(1, 9, 3, 3, 13, 9, PLASTIC); p.box(3, 9, 3, 15, 9.5, 9, DARK)
    p.box(5, 9.5, 3.5, 12, 10, 9, PAPER, top=['SSSSS', '', 'SSS'])
    p.box(.5, 13, 2.5, 15.5, 15, 15.5, WHITE); p.box(4, 15, 5, 14.5, 16, 15, GREY)
    p.box(1, 15, 2.75, 7, 15.5, 5, DARK, top=['rrrr.g', 'r..r.g'], glow=6)
    p.box(4, 10.5, 7, 11, 12, 9.5, PAPER, turn=('x', 22.5, (8, 11, 9)), front=['S.SS.S', 'k'])                                     # the jam
    p.box(8, 11.5, 2.3, 14, 14.5, 2.5, YELLOW, front=['kk.kkk', '', 'kkk.k'])                                                          # "out of order (again)"

@big(WALNUT, 2, 2, title='Aquarium')
def aquarium(p, v):
    door = ['NNNNNNNNNNNNNNN', 'N.............N', 'N.............N', 'N...........y.N', 'N.............N', 'N.............N', 'NNNNNNNNNNNNNNN']
    p.box(1, 0, 1.5, 31, 9, 15.5, WALNUT, front=['', *[r + r for r in door]]); p.box(.5, 9, 1, 31.5, 10, 16, OAK)
    p.box(1, 10, 1.5, 31, 25, 15.5, WATER, glow=9, screen='front', skip=('back',), mat_left=WATER, mat_right=WATER)
    p.box(1, 10, 15.5, 31, 25, 15.6, WATER, glow=9, screen='back')
    for x in (.75, 30.75): p.box(x, 10, 1.25, x + .5, 25, 1.75, CHROME); p.box(x, 10, 15.25, x + .5, 25, 15.75, CHROME)
    p.box(.5, 25, 1, 31.5, 27, 16, BLACK); p.box(12, 27, 5, 18, 27.75, 10, GREY)
    p.box(22, 27, 4, 25, 30, 7, ORANGE, front=['www', 'wow', 'www']); p.box(22.25, 30, 4.25, 24.75, 30.5, 6.75, WHITE)                  # fish food, empty
    p.screen = 'aquarium_water'; p.screen_uv = [0, 0, 16, 8]

def fishes(put, f):
    for y in range(16):
        for x in range(32): put(x, y, shade((64, 150, 206), 1.12 - y * .035 + (.06 if (x + f // 2 + y // 3) % 11 < 2 and y < 9 else 0)))
    for x in range(32): put(x, 15, (214, 190, 130)); put(x, 14, (200, 176, 118) if (x * 7) % 5 else (150, 130, 96))
    for x, h in ((3, 7), (5, 5), (27, 8), (29, 5)): [put(x + (1 if (y + f // 6) % 4 < 2 else 0), 13 - y, 'G' if y % 2 else 'g') for y in range(h)]
    rows(put, 19, 9, ['.SSSS', 'SSkkS', 'SSkkSS', 'SSkkSS', 'SSkkSS'])                                                                 # a tiny hospital, abandoned
    put(21, 8, 'r'); n = 24
    t = f if f < n else 2 * n - f - 1; x, y = 2 + t, 4 + round(1.6 * math.sin(f / 4))
    art = ['..ooo.', 'o.oowoo', 'ooooook', 'o.oowoo', '..ooo.'] if f < n else ['.ooo..', 'oowoo.o', 'koooooo', 'oowoo.o', '.ooo..']
    rows(put, x - 3 if x > 3 else 0, y, art)
    b = f % 16; put(9, 13 - b, 'c'); put(10, 13 - (b + 7) % 16, 'c')

@big(WHITE, title='Sink')
def sink(p, v):
    p.box(3, 0, 6, 13, 9, 15, WHITE, front=['', '.ssssssss.', '.s......s.', '.s.....ks.', '.s.....ks.', '.s......s.', '.s......s.', '.ssssssss.'])
    p.box(1, 9, 2, 15, 9.75, 16, WHITE)
    for a in ((1, 2, 15, 3.5), (1, 12.5, 15, 16), (1, 3.5, 2.5, 12.5), (13.5, 3.5, 15, 12.5)): p.box(a[0], 9.75, a[1], a[2], 13, a[3], WHITE)
    p.box(2.5, 9.75, 3.5, 13.5, 10, 12.5, PALE, top=['', '', '', '....kk', '....kk'])
    p.box(7.25, 13, 13, 8.75, 18, 14.25, CHROME); p.box(7.25, 17, 8, 8.75, 18, 13, CHROME); p.box(7.25, 16, 8, 8.75, 17, 9, CHROME)
    p.box(4, 13, 13, 5.25, 14.5, 14.25, RED); p.box(10.75, 13, 13, 12, 14.5, 14.25, BLUE); p.box(12.5, 13, 13, 14.25, 16.5, 14.75, GREEN, front=['w', 'w'])
    p.box(2, 13, 15.5, 14, 22, 16, STEEL, front=['', '.kk.kkkk.kk.', '', '.S.SSS.SS.S.', '.SS.SS.SSSS.', '', '.rrr.rr.rrr.'])           # how to wash your hands, in 34 steps

@big(LEAF, 1, 2, title='Plastic Plant')
def plastic_plant(p, v):
    p.box(4, 0, 4, 12, 7, 12, WHITE, front=['wwwwwwww', '', '', '..kkkk..', '..k.kk..', '']); p.box(3.5, 6, 3.5, 12.5, 8, 12.5, WHITE); p.box(4.25, 8, 4.25, 11.75, 8.1, 11.75, SOIL)
    p.box(7.5, 8, 7.5, 8.5, 22, 8.5, WOOD)
    r = random.Random(4)
    for i in range(16):
        y, a = 11 + i * 1.05, i * 2.4
        x, z, l = 8 + 3 * math.cos(a), 8 + 3 * math.sin(a), 3.2 - i * .06
        p.box(round(x - l, 2), round(y, 2), round(z - l * .7, 2), round(x + l, 2), round(y + .6, 2), round(z + l * .7, 2), LEAF if i % 3 else GREEN,
              turn=(('x', 'z')[i % 2], (22.5, -22.5)[i // 2 % 2], (round(x, 2), round(y, 2), round(z, 2))), top=['', '..GGG', '.GGGGG'][:max(1, math.ceil(l * 1.4) - 1)] if l > 2.6 else None)
    p.box(6, 27, 6, 10, 28, 10, GREEN); p.box(10.5, 13, 2.5, 13, 16, 2.75, PAPER, front=['kkk', '', 'rr'])                                # the price tag is still on it

if __name__ == '__main__':
    clip('tv_1_screen', 16, news); clip('tv_2_screen', 16, football, 4); clip('tv_3_screen', 12, weather, 3); clip('tv_4_screen', 20, soap, 5); clip('tv_5_screen', 8, snow, 2)
    clip('computer_screen', 24, desktop, 10); clip('ventilator_screen', 32, breaths, 2); clip('centrifuge_spin', 24, spin, 1, 16); clip('aquarium_water', 48, fishes, 4)
    for key in [k for k in PIECES if k.startswith('big:')]:
        n = key[4:]; name = max((a for a in ALL if n == a or n.startswith(a + '_')), key=len); save(name, n[len(name):])
    TF = ('false', 'true')
    kinds = {'tv': {'channel': [str(i) for i in range(6)]}, **{n: {'lit': TF} for n in ('ct_scanner', 'computer', 'ventilator', 'surgical_lamp', 'centrifuge')},
             'crash_trolley': {'open': TF}, 'pill_cart': {'open': TF, 'filled': TF}}
    def suffix(s): return ('_' + s['channel'] if 'channel' in s else '') + ('_on' if s.get('lit') == 'true' else '') + ('_open' if s.get('open') == 'true' else '') + ('_filled' if s.get('filled') == 'true' else '')
    for n in ALL:
        w, h, d, hf = SIZE[n]
        cells, shows = w * d + (w * (d - hf) if h == 2 else 0), 3 if d == 3 else 1
        full = n + ('_big' if n in FULL_SIZE else '')
        empty = f'{n}_part'
        if cells > 1: write(f'models/block/{empty}.json', {'textures': {'particle': f'hospimc:block/{full}{kinds.get(n) and suffix({k: v[0] for k, v in kinds[n].items()}) or ""}_particle'}})
        def model(part=None, **s):
            part = part and int(part)
            if n in FULL_SIZE and part == 0: return n
            if part and part != shows and part <= cells: return empty
            return full + suffix(s)
        states(n, model, **(dict(part=[str(i) for i in range(11)]) if cells > 1 or 'lit' in kinds.get(n, {}) else {}), **kinds.get(n, {}))
        path = f'loot_table/blocks/{n}.json'
        parts = ('0', '1') if n in FULL_SIZE else ('1',)
        entry = lambda part: {'type': 'minecraft:item', 'name': f'hospimc:{n}', **({'condition': {'type': 'minecraft:match_block', 'blocks': f'hospimc:{n}', 'state': {'part': part}}} if cells > 1 else {})}
        dump(path, {'type': 'minecraft:block', 'pools': [{'condition': {'type': 'minecraft:survives_explosion'}, 'entries': [entry(x) for x in parts], 'rolls': 1}], 'random_sequence': f'hospimc:blocks/{n}'})
    m = lambda n: 'minecraft:' + n
    I, N, P, G, R, S, Q = m('iron_ingot'), m('iron_nugget'), m('paper'), m('glass_pane'), m('redstone'), m('stick'), m('copper_ingot')
    W, K = '#minecraft:wool', '#minecraft:planks'
    shaped('tv', ['III', 'GGG', 'NRN'], {'I': I, 'G': G, 'N': N, 'R': R})
    shaped('ct_scanner', ['III', 'RBR', 'III'], {'I': I, 'R': R, 'B': 'hospimc:hospital_bed'})
    shaped('computer', ['NGN', 'NRN', ' I '], {'N': N, 'G': G, 'R': R, 'I': I})
    shaped('office_desk', ['KKK', 'N K', 'N K'], {'K': K, 'N': N})
    shaped('rolling_chair', ['W  ', 'WWW', 'NIN'], {'W': W, 'I': I, 'N': N})
    shaped('ventilator', ['IGI', 'RLR', 'IPI'], {'I': I, 'G': G, 'R': R, 'L': m('leather'), 'P': m('piston')})
    shaped('surgical_lamp', [' I ', 'NRN', 'GLG'], {'I': I, 'N': N, 'R': R, 'G': G, 'L': 'hospimc:tl_lamp'})
    shaped('crash_trolley', ['NRN', 'DCD', 'N N'], {'N': N, 'R': R, 'D': m('red_dye'), 'C': m('chest')})
    shaped('pill_cart', ['NNN', 'DCD', 'N N'], {'N': N, 'D': m('green_dye'), 'C': m('chest')})
    shaped('apron_rack', ['III', 'WWW', 'N N'], {'I': I, 'W': W, 'N': N})
    shaped('centrifuge', ['NGN', 'IRI', 'IMI'], {'N': N, 'G': G, 'I': I, 'R': R, 'M': m('minecart')})
    shaped('tray_rack', ['NBN', 'NKN', 'NBN'], {'N': N, 'B': m('bowl'), 'K': K})
    shaped('printer', ['IPI', 'IRI', 'PPP'], {'I': I, 'P': P, 'R': R})
    shaped('aquarium', ['GGG', 'GFG', 'KKK'], {'G': G, 'F': m('tropical_fish'), 'K': K})
    shaped('sink', [' N ', 'IBI', ' I '], {'N': N, 'I': I, 'B': m('bucket')})
    shaped('plastic_plant', ['DDD', ' S ', ' F '], {'D': m('green_dye'), 'S': S, 'F': m('flower_pot')})
    path = os.path.join(A, 'lang/en_us.json')
    lang = json.load(open(path, encoding='utf-8'))
    lang.update({f'block.hospimc.{k}': v for k, v in NAMES.items()})
    with open(path, 'w', encoding='utf-8') as f: json.dump(lang, f, indent=2, ensure_ascii=False)
    if '--preview' in sys.argv:
        s, cols = 420, 5
        sheet = Image.new('RGBA', (s * cols, s * -(-len(ALL) // cols)), (92, 100, 112, 255))
        for i, n in enumerate(ALL): sheet.alpha_composite(draw('item/' + n, s, (22, 205), BIG[n] * (1.2 if max(SIZE[n]) > 1 else 1)), (i % cols * s, i // cols * s))
        sheet.convert('RGB').save(sys.argv[sys.argv.index('--preview') + 1])
