#!/usr/bin/env python3
"""Paints the call bosses: assets/hospimc/textures/entity/boss/<look>.png (256x128).

The boxes come from assets/hospimc/boss_shapes.txt, which the game reads too; the brushes from staff_looks.py.
Run: python3 tools/boss_looks.py
"""
import os
from PIL import Image
from staff_looks import SIDES, Skin

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/hospimc')
OUT = os.path.join(ASSETS, 'textures/entity/boss')
WIDTH, HEIGHT = 256, 128


def read_shapes():
    """look -> {box: (bone, xyz, whd, inflate, at)}, the same way BossModel.java reads them."""
    looks, boxes = {}, None
    for line in open(os.path.join(ASSETS, 'boss_shapes.txt'), encoding='utf-8'):
        w = line.split()
        if not w or w[0].startswith('#'): continue
        opt = dict(o.split('=') for o in w if '=' in o)
        if w[0] == 'look': boxes = looks[w[1]] = dict(looks.get('base', {}))
        elif w[0] == 'drop': del boxes[w[1]]
        else: boxes[w[1]] = (w[0], tuple(map(float, w[2:5])), tuple(map(int, w[5:8])), float(opt.get('inflate', 0)),
                             tuple(map(float, opt['at'].split(','))) if 'at' in opt else None)
    return looks


SHAPES = read_shapes()


def pack(boxes):
    """box -> (u, v, w, h, d): left to right, a new row when one is full."""
    u = v = row = 0
    out = {}
    for name, (_, _, (w, h, d), _, _) in boxes.items():
        if u + 2 * (w + d) > WIDTH: u, v, row = 0, v + row, 0
        out[name] = (u, v, w, h, d)
        u += 2 * (w + d); row = max(row, h + d)
    assert v + row <= HEIGHT, 'the boxes do not fit on the texture'
    return out


class Boss(Skin):
    def __init__(self, look, seed):
        super().__init__(seed)
        self.look, self.boxes = look, pack(SHAPES[look])
        self.im = Image.new('RGBA', (WIDTH, HEIGHT))

    def face(self, box, side):
        u, v, w, h, d = self.boxes[box]
        return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
                'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}[side]

    def fills(self, boxes, color, noise=5):
        for b in boxes.split(): self.fill(b, color, noise=noise)

    def stripes(self, box, color, step, sides=SIDES, vertical=True, offset=0):
        for s in sides:
            _, _, w, h = self.face(box, s)
            for i in range(offset, w if vertical else h, step):
                if vertical: self.rect(box, s, i, 0, 1, h, color, 3)
                else: self.rect(box, s, 0, i, w, 1, color, 3)

    def speckle(self, box, colors, chance, sides=SIDES):
        """Single pixels in other colours, only where something is painted already."""
        for s in sides:
            fx, fy, w, h = self.face(box, s)
            for y in range(h):
                for x in range(w):
                    if self.rnd.random() < chance and self.im.getpixel((fx + x, fy + y))[3]:
                        self.rect(box, s, x, y, 1, 1, self.rnd.choice(colors), 3)

    def save(self):
        os.makedirs(OUT, exist_ok=True)
        self.im.save(os.path.join(OUT, self.look + '.png'))


def hypochondriac():
    """A bathrobe, a scarf, an ice bag, bunny slippers, a hot-water bottle, a thermometer. It could be anything."""
    s = Boss('hypochondriac', 101)
    s.person('d8cfae', 'c96a5a', '6b5a44', '6a7a4a', 'a87a6a')
    s.fill('nose', 'd2584c', ('front', 'left', 'right', 'bottom'))
    s.rect('head', 'front', 1, 6, 2, 1, '9a86a0', 2); s.rect('head', 'front', 5, 6, 2, 1, '9a86a0', 2)
    for x, y in ((0, 7), (6, 8), (7, 3), (1, 8)): s.rect('head', 'front', x, y, 1, 1, 'c4685c', 0)          # a rash
    s.hair('6b5a44', 2, 6, 7); s.art('hair', 'front', 0, 2, ['hh.h..hh', '.....h.h'], {'h': '6b5a44'})
    s.clothes('e8e2c8', 'c8c0a0', '8fb0cf', 'd8cfae', 12)
    for b in ('r_leg', 'l_leg'): s.stripes(b, 'f0f4f8', 2)
    s.stripes('body', '8fb0cf', 2, ('front',))
    s.coat('6fa3a8', '4c7a80', 19, 2)
    s.stripes('coat', '86bcc0', 3, ('right', 'left', 'back'))
    s.rect('coat', 'front', 0, 10, 8, 1, 'e9efe8', 2); s.rect('coat', 'front', 3, 11, 1, 4, 'e9efe8', 2)       # belt
    for y in range(0, 19): s.rect('coat', 'front', 2, y, 1, 1, 'e9efe8', 3); s.rect('coat', 'front', 5, y, 1, 1, 'e9efe8', 3)
    for a in ('r_sleeve', 'l_sleeve'): s.stripes(a, '86bcc0', 3); s.fill(a, 'e9efe8', SIDES, 10, 2)
    s.fill('thermometer', 'f4f8fa', noise=2); s.rect('thermometer', 'top', 0, 0, 1, 4, 'd2202c', 0); s.rect('thermometer', 'left', 1, 0, 4, 1, 'd2202c', 0)
    s.fill('thermometer', 'd2202c', ('front',), noise=0)
    s.fill('icebag', '5a93c8'); s.speckle('icebag', ['8fc0e6', '4a7fb4', 'cfe6f6'], .3, SIDES + ('top',)); s.fill('icecap', 'e8ecef')
    s.fill('scarf', 'c23b3b'); s.stripes('scarf', 'e8b923', 4); s.fill('scarf_end', 'c23b3b'); s.stripes('scarf_end', 'e8b923', 3, vertical=False); s.rect('scarf_end', 'front', 0, 7, 3, 1, 'f0dca0', 9)
    s.fill('tissues', 'e9eef6'); s.rect('tissues', 'right', 0, 2, 5, 2, '4a8fd0', 2); s.rect('tissues', 'top', 1, 1, 1, 3, 'ffffff', 0)
    s.fill('bottle', 'c8452e'); s.stripes('bottle', 'a83620', 2, ('front', 'back', 'left', 'right')); s.fill('bottle', 'e8c0a0', ('top',))
    for b in ('r_slipper', 'l_slipper'): s.fill(b, 'f2a8c0'); s.art(b, 'front', 0, 0, ['k..k', '.nn.', 'w..w'], {'k': '2a1a20', 'n': 'd2587c', 'w': 'ffffff'})
    for b in ('r_ears', 'l_ears'): s.fill(b, 'f2a8c0'); s.rect(b, 'front', 1, 0, 1, 2, None); s.rect(b, 'back', 1, 0, 1, 2, None); s.rect(b, 'top', 1, 0, 1, 1, None)
    s.save()


def drunk_student():
    """The lab coat of a student club, never washed, with a sash, a traffic cone and one shoe."""
    s = Boss('drunk_student', 102)
    s.person('e8b99a', 'd86a5a', '8a5a2c', '4a7a9a', '9a4a44')
    s.rect('head', 'front', 0, 7, 2, 2, 'e08a78', 3); s.rect('head', 'front', 6, 7, 2, 2, 'e08a78', 3)            # flushed
    s.rect('head', 'front', 1, 5, 2, 1, 'd8a588', 2); s.rect('head', 'front', 2, 5, 1, 1, '3f5f7f', 0)          # one eye half shut
    s.hair('8a5a2c', 3, 7, 8); s.art('hair', 'front', 0, 3, ['h.h..h.h', 'h......h'], {'h': '8a5a2c'})
    s.clothes('2c4a8a', '1f3666', '4a5a78', 'c8322c', 5)
    s.art('body', 'front', 2, 3, ['yyyy', 'y..y', 'yyyy'], {'y': 'f2d23a'})
    s.fill('l_leg', 'e8b99a', SIDES, 11, 1); s.fill('l_leg', None, ('bottom',)); s.fill('l_leg', 'e8b99a', ('bottom',))
    s.coat('e9e4d2', 'b8ae90', 17, 3)
    s.speckle('coat', ['8a7a3a', 'a8925a', '6f8f4a', 'b0603a'], .13); s.speckle('coat', ['2a5fb0', 'c2202c', '1f8a3a'], .05)
    for a in ('r_sleeve', 'l_sleeve'): s.speckle(a, ['8a7a3a', '6f8f4a', '2a5fb0', 'c2202c'], .12)
    s.art('coat', 'back', 1, 4, ['b.b.bb', 'bbb.b.', 'b.b.bb', '......', '.rrrr.', 'r.rr.r', '.rrrr.'], {'b': '1d2f6a', 'r': 'c2202c'})
    s.fills('cone_base cone_1 cone_2 cone_3', 'f06a1a'); s.fill('cone_2', 'f4f4f0', SIDES, 1, 2); s.shade('cone_1', 'f4f4f0', 0, 1)
    s.fill('cone_3', '1c1c1e', ('top',)); s.rect('cone_base', 'front', 2, 0, 3, 1, 'b84a0c', 0)
    s.fill('sash', None)
    for side in SIDES + ('top', 'bottom'):
        _, _, w, h = s.face('sash', side)
        s.rect('sash', side, 0, 0, 1 if w == 3 else w, h, '1c1c1e' if w == 3 else 'c2202c', 2)
        if w == 3: s.rect('sash', side, 1, 0, 1, h, 'f2d23a', 3); s.rect('sash', side, 2, 0, 1, h, 'c2202c', 3)
    s.art('badges', 'front', 0, 0, ['g.b', '...', '.y.', 'r.w'], {'g': '2fa04a', 'b': '3a7fe0', 'y': 'f2d23a', 'r': 'e0303a', 'w': 'f4f4f4'})
    s.fill('sock', 'e8e8f4'); s.stripes('sock', '2f9a5a', 2, vertical=False)
    s.save()


def chief_resident():
    """Collar up, coat tails flying, three pagers, sixty discharge letters, and it's only the first night shift of four."""
    s = Boss('chief_resident', 103)
    s.person('c99576', 'b78160', '1c1512', '3a2414', '7d4a40')
    s.rect('head', 'front', 1, 6, 2, 1, '7a5a68', 2); s.rect('head', 'front', 5, 6, 2, 1, '7a5a68', 2)
    s.art('head', 'front', 1, 3, ['b....b', '.b..b.'], {'b': '1c1512'})                                         # frown
    s.clothes('26406e', '1a2c4e', '26406e', '101216', 12, True, 'c99576')
    s.hair('1c1512', 2, 5, 9); s.stripes('hair', '33261f', 3, ('back', 'left', 'right')); s.fill('bun', '1c1512'); s.rect('bun', 'front', 0, 2, 4, 1, 'c2202c', 0)
    s.coat('f4f6f8', 'b9c2cc', 19, 4); s.stethoscope()
    s.fills('collar_r collar_l', 'f4f6f8'); s.fills('tail_r tail_l', 'eef1f4')
    for b in ('collar_r', 'collar_l'): s.shade(b, 'cdd5dd', 0)
    for b in ('tail_r', 'tail_l'): s.shade(b, 'b9c2cc', 9)
    for b, c in (('pager_1', 'e23b3b'), ('pager_2', '35c05a'), ('pager_3', 'e8b923')): s.fill(b, '15171b', noise=2); s.rect(b, 'front', 0, 0, 2, 1, c, 0)
    s.spectacles('b01f2a')
    for b in ('files', 'letters'): s.fill(b, 'f2efe2')
    s.stripes('files', 'c8c2ac', 2, ('front', 'back')); s.fill('files', '3a6fb0', ('left', 'right')); s.rect('files', 'left', 2, 2, 5, 2, 'f4f4f4', 0)
    s.fill('files', 'e8e4d4', ('top',)); s.stripes('letters', '8a8f98', 2, ('right', 'left'), False, 1)
    s.save()


def angry_mother():
    """The haircut, the sunglasses, the leopard print, the handbag. She has already written the review."""
    s = Boss('angry_mother', 104)
    s.person('efbf9f', 'dba583', '9a6a34', '3f8f7f', 'd01f3a')
    s.rect('head', 'front', 0, 7, 1, 2, 'e58f80', 3); s.rect('head', 'front', 7, 7, 1, 2, 'e58f80', 3)
    s.art('head', 'front', 0, 3, ['b......b', '.bb..bb.'], {'b': '7a4f22'}); s.rect('head', 'front', 1, 4, 6, 1, 'efbf9f', 2); s.art('head', 'front', 1, 3, ['b....b', 'bb..bb'], {'b': '7a4f22'})
    s.rect('head', 'front', 1, 8, 6, 2, 'efbf9f', 2); s.art('head', 'front', 1, 8, ['.rrrr.', 'rkkkkr'], {'r': 'd01f3a', 'k': '4a0a14'})        # shouting
    s.hair('e6c56a', 3, 8, 10); blond = ['f4dd92', 'c9a244', 'b58a34']
    for b in ('bob_back', 'bob_r', 'bob_l', 'fringe'): s.fill(b, 'e6c56a'); s.stripes(b, 'c9a244', 3); s.speckle(b, blond, .15)
    s.fill('sunglasses', '16171b', noise=2); s.rect('sunglasses', 'front', 4, 1, 1, 1, None); s.rect('sunglasses', 'front', 1, 0, 1, 1, '5a5f6a', 0)
    s.clothes('d9a441', 'b07f2a', 'efbf9f', '16171b', 7)
    for b in ('body', 'bust', 'r_arm', 'l_arm'):
        if b == 'bust': s.fill(b, 'd9a441')
    for b in ('body', 'bust'): s.speckle(b, ['3a2412', '5a3a1a'], .27, SIDES + ('top',))
    s.fills('r_sleeve l_sleeve', 'd9a441')
    for b in ('r_sleeve', 'l_sleeve'): s.speckle(b, ['3a2412', '5a3a1a'], .27, SIDES + ('top',)); s.fill(b, None, SIDES, 8, 4); s.fill(b, None, ('bottom',))
    for b in ('r_arm', 'l_arm'): s.fill(b, 'd01f3a', ('bottom',)); s.fill(b, 'e8c23a', SIDES, 9, 1)               # nails, bracelets
    s.fill('pearls', None)
    for side in SIDES:
        _, _, w, _ = s.face('pearls', side)
        for x in range(w): s.rect('pearls', side, x, 1 if side != 'front' or 1 < x < 6 else 0, 1, 1, 'fdf8ee' if x % 2 else 'cfc4b0', 0)
    s.fill('skirt', '2a2230'); s.stripes('skirt', '3a3044', 3); s.shade('skirt', '18131c', 8)
    s.fill('bag', 'b01f3a'); s.stripes('bag', '8f152c', 4, ('left', 'right')); s.shade('bag', 'e8c23a', 0)
    for side in ('left', 'right'): s.rect('bag', side, 4, 2, 3, 2, 'e8c23a', 3)
    s.fill('strap', None)
    for side in ('left', 'right'): s.rect('strap', side, 0, 0, 1, 6, '7a1226', 2); s.rect('strap', side, 6, 0, 1, 6, '7a1226', 2)
    for side in ('front', 'back'): s.rect('strap', side, 0, 0, 1, 6, '7a1226', 2)
    s.fill('phone', '1b1d22', noise=2); s.rect('phone', 'front', 0, 1, 3, 4, '7fc4f0', 5); s.rect('phone', 'front', 1, 2, 1, 1, 'e23b3b', 0)
    s.save()


def head_nurse_godelieve():
    """White apron, navy cape with a red lining, a cap from 1961, and her own IV pole. HER corridor."""
    s = Boss('head_nurse_godelieve', 105)
    s.person('e6bfa4', 'd29f82', 'b8b8b4', '5a7f9a', '9a3a40')
    s.art('head', 'front', 1, 3, ['g....g', '.g..g.'], {'g': '8f8f8b'}); s.rect('head', 'front', 2, 8, 4, 1, 'c79a80', 2)
    s.hair('b8b8b4', 2, 6, 8); s.stripes('hair', '9c9c98', 2, ('back', 'left', 'right')); s.fill('bun', 'a9a9a5'); s.stripes('bun', '8f8f8b', 2)
    s.fill('body', 'a9cbe0'); s.fill('body', 'f6f8fa', ('front',)); s.fills('bosom dress', 'f6f8fa'); s.fill('dress', 'a9cbe0', ('back', 'left', 'right'))
    s.stripes('dress', '8fb4cc', 3, ('back', 'left', 'right')); s.shade('dress', 'c9d4dc', 8); s.rect('dress', 'front', 0, 0, 12, 1, 'c9d4dc', 2); s.rect('bosom', 'front', 0, 4, 9, 1, 'd5dee5', 2)
    s.art('dress', 'front', 2, 2, ['dddd....', 'd..d....', 'dddd....'], {'d': 'd5dee5'})
    for a in ('r_arm', 'l_arm'): s.fill(a, 'a9cbe0', SIDES, 0, 5)
    s.fills('r_sleeve l_sleeve', 'a9cbe0')
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, None, SIDES, 6, 6); s.fill(a, None, ('bottom',)); s.fill(a, 'f6f8fa', SIDES, 5, 1)
    for l in ('r_leg', 'l_leg'): s.fill(l, 'f4f4f2'); s.fill(l, 'ffffff', SIDES, 10, 2, 0); s.fill(l, 'c9d4dc', SIDES, 11, 1)
    s.fill('cape', '1f2c55'); s.fill('cape', 'b3222e', ('front', 'bottom')); s.shade('cape', '2f4076', 0)
    for b in ('cape_r', 'cape_l'): s.fill(b, '1f2c55'); s.shade(b, 'b3222e', 4); s.fill(b, 'b3222e', ('bottom',))
    s.fills('cap cap_wing', 'fbfcfd', 2); s.shade('cap', 'd5dee5', 3); s.art('cap', 'front', 3, 0, ['.r.', 'rrr', '.r.'], {'r': 'd2202c'})
    s.spectacles('6a4a2a')
    s.fill('watch', 'd8b23a'); s.rect('watch', 'front', 0, 1, 1, 1, 'ffffff', 0)
    s.fills('pole pole_foot pole_hook', 'b9c3cc', 4); s.stripes('pole', '8f9aa4', 9, vertical=False); s.shade('pole_foot', '3a3f46', 0)
    for b, c in (('drip', '9fd6ea'), ('drip_2', 'b3202c')): s.fill(b, 'dcecf2', noise=3); s.fill(b, c, SIDES, 2, 9); s.rect(b, 'front', 1, 3, 2, 1, 'ffffff', 0)
    s.save()


def big_pharma_rep():
    """A shiny suit, a grin with 32 teeth, sunglasses indoors, and a bag full of free pens."""
    s = Boss('big_pharma_rep', 106)
    s.person('dfa57c', 'cc9068', '2a1a10', '3a2414')
    s.hair('2a1a10', 1, 5, 7); s.stripes('hair', '4a3020', 2, ('top', 'back')); s.fill('quiff', '2a1a10'); s.stripes('quiff', '5a3c28', 2, ('front', 'top', 'back'))
    s.spectacles('0f1014', '1a1d26'); s.rect('glasses', 'front', 1, 1, 1, 1, '7fb4ff', 0); s.rect('glasses', 'front', 5, 1, 1, 1, '7fb4ff', 0); s.fill('glasses', '0f1014', ('left', 'right', 'top', 'bottom'))
    s.fill('grin', 'ffffff', noise=0); s.art('grin', 'front', 0, 1, ['g.g..g'], {'g': 'd3dce4'})
    s.clothes('f8f8fa', 'd8dae0', '2f56c8', '6a3a18')
    s.coat('2f56c8', '1e3a94', 13, 2)
    s.speckle('coat', ['4a74ea', '274ab0'], .2); s.speckle('r_sleeve', ['4a74ea', '274ab0'], .2); s.speckle('l_sleeve', ['4a74ea', '274ab0'], .2)
    s.fill('shoulders', '2f56c8'); s.speckle('shoulders', ['4a74ea', '274ab0'], .2, SIDES + ('top',)); s.rect('shoulders', 'front', 4, 1, 4, 2, 'f8f8fa', 2); s.rect('shoulders', 'top', 4, 2, 4, 3, 'f8f8fa', 2)
    s.art('body', 'front', 3, 0, ['pp', 'pq', 'pp', 'qp', 'pp', 'pq', 'pp', 'qp', 'pp', 'p.'], {'p': 'e0389a', 'q': 'ffffff'})
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, 'f8f8fa', SIDES, 11, 1); s.fill(a, 'e8c23a', SIDES, 10, 1)
    s.fill('lanyard', 'f8f8fa'); s.rect('lanyard', 'front', 0, 0, 3, 1, 'e0389a', 0); s.rect('lanyard', 'front', 0, 2, 1, 1, 'dfa57c', 0)
    s.fill('pens', None); s.art('pens', 'front', 0, 0, ['r.g', 'r.g', 'yby'], {'r': 'e0303a', 'g': '2fb04a', 'y': '1e3a94', 'b': 'f2d23a'})
    s.fill('pill', 'f8f8fa'); s.fill('pill', 'e0303a', SIDES, 0, 4); s.fill('pill', 'e0303a', ('top',)); s.rect('pill', 'back', 0, 1, 1, 6, 'ffb0b4', 0)
    s.fill('case', '1c1e26'); s.shade('case', 'b9c3cc', 0); s.shade('case', 'b9c3cc', 8)
    for side in ('left', 'right'): s.art('case', side, 3, 2, ['rrrrwwww', 'rrrrwwww', 'rrrrwwww'], {'r': 'e0303a', 'w': 'f8f8fa'})
    s.fill('case_grip', None)
    for side in ('left', 'right'): s.rect('case_grip', side, 0, 0, 5, 1, 'b9c3cc', 3); s.rect('case_grip', side, 0, 1, 1, 1, 'b9c3cc', 0); s.rect('case_grip', side, 4, 1, 1, 1, 'b9c3cc', 0)
    s.fill('case_grip', 'b9c3cc', ('top',))
    s.save()


def medical_director():
    """Pinstripes over a business lunch, a white coat worn as a cape, and scissors for the budget."""
    s = Boss('medical_director', 107)
    s.person('e2a78c', 'c97f68', '6a6a68', '4a5a6a', '8a4a44')
    s.art('head', 'front', 1, 3, ['b....b', '.b..b.'], {'b': '6a6a68'}); s.rect('head', 'front', 0, 7, 2, 1, 'd98a74', 2); s.rect('head', 'front', 6, 7, 2, 1, 'd98a74', 2)
    s.hair('8f8f8c', 0, 6, 7); s.fill('hair', None, ('top',)); s.rect('hair', 'front', 0, 0, 8, 1, None)
    s.fill('combover', None); s.fill('combover', '8f8f8c', ('top',)); s.stripes('combover', 'e2a78c', 3, ('top',), False, 1); s.rect('combover', 'left', 0, 0, 9, 2, '8f8f8c'); s.rect('combover', 'right', 0, 0, 9, 1, '8f8f8c')
    s.fill('jowls', 'e2a78c'); s.rect('jowls', 'front', 3, 1, 3, 1, '8a4a44', 0)
    s.fill('monocle', None); s.art('monocle', 'front', 0, 0, ['yyyy', 'y..y', 'y..y', 'yyyy'], {'y': 'e8c23a'})
    s.fill('cigar', '6a3f1f'); s.fill('cigar', 'ff7a2a', ('front',), noise=0)
    for side in ('left', 'right'): s.rect('cigar', side, 0 if side == 'left' else 4, 0, 1, 1, 'd8d8d4', 0)
    suit, line = '34373f', '5f646f'
    s.clothes(suit, '23252b', suit, '0f1012')
    for b in ('body', 'belly', 'belly_side', 'r_sleeve', 'l_sleeve', 'r_leg', 'l_leg'): s.fill(b, suit) if b in ('belly', 'belly_side', 'r_sleeve', 'l_sleeve') else None; s.stripes(b, line, 3, offset=1)
    for l in ('r_leg', 'l_leg'): s.fill(l, '0f1012', SIDES, 10, 2)
    s.rect('body', 'front', 2, 0, 4, 4, 'f4f4f6', 2); s.rect('belly', 'front', 3, 0, 4, 8, 'f4f4f6', 2); s.rect('belly', 'top', 3, 0, 4, 4, 'f4f4f6', 2)
    s.art('belly', 'front', 6, 4, ['yy..', '..yy'], {'y': 'e8c23a'})
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, 'f4f4f6', SIDES, 11, 1)
    s.fill('tie', 'c21f2c'); s.stripes('tie', 'e8c23a', 3, ('front',), False, 1)
    s.fills('mantle mantle_back', 'f6f8fa'); s.rect('mantle', 'front', 4, 0, 7, 3, None); s.rect('mantle', 'top', 4, 0, 7, 3, None); s.shade('mantle', 'c9d2da', 2)
    s.rect('mantle', 'front', 4, 0, 7, 3, None); s.rect('mantle_back', 'back', 7, 8, 1, 11, 'c9d2da', 2); s.shade('mantle_back', 'c9d2da', 18); s.fill('mantle_back', 'dfe5ea', ('front',))
    s.art('mantle_back', 'back', 5, 2, ['e.ee', 'e.e.', 'e.ee'], {'e': 'c9d2da'})
    for b in ('blade_1', 'blade_2'): s.fill(b, 'd5dee6', noise=6); s.stripes(b, 'f8fbff', 3, ('left', 'right')); s.rect(b, 'right', 0, 0, 3, 1, '8f9aa4', 0); s.rect(b, 'left', 0, 0, 3, 1, '8f9aa4', 0); s.rect(b, 'left', 2, 14, 1, 2, None); s.rect(b, 'right', 0, 14, 1, 2, None)
    for b in ('ring_1', 'ring_2'):
        s.fill(b, 'c21f2c')
        for side in ('left', 'right'): s.rect(b, side, 1, 1, 2, 3, '3a0a10', 0)
    s.save()


def professor_boulpaep():
    """Bald where the knowledge pushed the hair out, goggles like jam jars, and the book. The hardcover."""
    s = Boss('professor_boulpaep', 108)
    s.person('e6c2a8', 'd2a488', 'e6c2a8', '4a6a8a')
    s.rect('head', 'front', 0, 1, 8, 1, 'd8b095', 2); s.rect('head', 'front', 1, 2, 6, 1, 'd8b095', 2)               # wrinkles
    s.hair('f0f0ec', 0, 7, 8); s.fill('hair', None, ('top',)); s.fill('hair', None, SIDES, 0, 2); s.rect('hair', 'front', 0, 0, 8, 10, None)
    for b in ('tuft_r', 'tuft_l', 'tuft_b', 'brows', 'moustache'): s.fill(b, 'f0f0ec', noise=6); s.speckle(b, ['d0d0ca', 'ffffff'], .3)
    for b in ('goggles', 'goggles_l'): s.fill(b, '3a2a1e'); s.art(b, 'front', 0, 0, ['kkkk', 'klWk', 'kllk', 'kkkk'], {'k': '3a2a1e', 'l': 'bfe4f4', 'W': 'ffffff'})
    s.clothes('f4f0e4', 'd8d2c0', '4f4436', '2f1d12')
    s.coat('5f7048', '445234', 14, 2)
    for side in SIDES:                                                                                             # tweed
        for b, h in (('coat', 13), ('r_sleeve', 11), ('l_sleeve', 11)):
            fx, fy, fw, _ = s.face(b, side)
            for y in range(h):
                for x in range(fw):
                    if (x - y) % 4 == 0 and s.im.getpixel((fx + x, fy + y))[3]: s.rect(b, side, x, y, 1, 1, '7d8f60', 3)
    for a in ('r_sleeve', 'l_sleeve'): s.rect(a, 'back', 0, 4, 4, 3, '6a4526', 3)
    s.fill('bow', 'c2202c'); s.art('bow', 'front', 0, 0, ['r.k.r', 'rrkrr', 'r.k.r'], {'r': 'c2202c', 'k': '7a1018'}); s.rect('bow', 'front', 1, 0, 1, 1, None); s.rect('bow', 'front', 3, 0, 1, 1, None); s.rect('bow', 'front', 1, 2, 1, 1, None); s.rect('bow', 'front', 3, 2, 1, 1, None)
    s.fill('tome', '961e1e'); s.fill('tome', 'f0ead8', ('top', 'bottom', 'right')); s.stripes('tome', 'd0c8b0', 2, ('right',), True); s.fill('tome', '640f0f', ('left',))
    s.art('tome', 'back', 0, 0, ['dddddddddddd', 'd..........d', 'd.yyyyyyyy.d', 'd..........d', 'd..yyyyyy..d', 'd..........d', 'd...rr.....d', 'd..rRRr.w..d', 'd..RRRRww..d',
                                 'd..rRRRw...d', 'd...rRR....d', 'd....r.....d', 'd..........d', 'd.yyyy.yyy.d', 'd..........d', 'dddddddddddd'], {'d': '640f0f', 'y': 'e6c85a', 'r': 'e05a4a', 'R': 'f08a74', 'w': '6aa0e0'})
    s.fills('strap_r strap_l', '3a2414', 3); s.fill('strap_r', '3a2414'); s.fill('notes', 'f6f2dc'); s.stripes('notes', '8a90a0', 2, ('front',), False, 1)
    s.save()


def professor_boron():
    """Gown, mortarboard, a beard with tenure, and element number 5 on the chest. All of this will be on the exam."""
    s = Boss('professor_boron', 109)
    s.person('dcb498', 'c69a7c', 'b8b4ac', '5a4a34')
    s.hair('b8b4ac', 1, 8, 9); s.stripes('hair', '9a968e', 2, ('back', 'left', 'right'))
    s.fill('skullcap', '17181d'); s.fill('board', '17181d', noise=3); s.shade('board', '2c2e36', 0); s.rect('board', 'top', 6, 6, 2, 2, 'e8c23a', 2)
    for x in range(7, 14): s.rect('board', 'top', x, 6 - (x - 7), 1, 1, 'e8c23a', 2)
    s.fill('tassel', 'e8c23a'); s.stripes('tassel', 'c09a20', 2, vertical=False); s.rect('tassel', 'front', 0, 1, 1, 1, 'a07a10', 0)
    for b in ('beard', 'beard_tip', 'brows'): s.fill(b, 'b8b4ac', noise=6); s.stripes(b, '9a968e', 2, ('front', 'left', 'right')); s.speckle(b, ['d8d4cc'], .2)
    s.rect('beard', 'front', 2, 1, 3, 1, '8a4f44', 0)
    s.clothes('f4f4f6', 'd4d6dc', '2a2c34', '0f1012')
    s.coat('1b1d26', '101118', 19, 2)
    s.fills('yoke gown r_wide l_wide', '1b1d26', 4); s.stripes('gown', '2b2e3b', 3); s.stripes('r_wide', '2b2e3b', 3); s.stripes('l_wide', '2b2e3b', 3)
    s.rect('yoke', 'front', 3, 0, 1, 4, 'b3222e', 3); s.rect('yoke', 'front', 7, 0, 1, 4, 'b3222e', 3); s.rect('yoke', 'front', 4, 0, 3, 4, 'f4f4f6', 2)
    s.rect('gown', 'front', 4, 0, 1, 11, 'b3222e', 3); s.rect('gown', 'front', 6, 0, 1, 11, 'b3222e', 3); s.rect('gown', 'front', 5, 0, 1, 11, '101118', 2)
    for b in ('r_wide', 'l_wide'): s.shade(b, 'b3222e', 6); s.fill(b, '7a141e', ('bottom',)); s.rect(b, 'bottom', 1, 1, 4, 4, 'dcb498', 3)
    s.fill('hood', '1b1d26'); s.art('hood', 'back', 0, 0, ['r......r', 'r......r', '.r....r.', '.rr..rr.', '..rrrr..', '..ryyr..', '..ryyr..', '...rr...'], {'r': 'b3222e', 'y': 'e8c23a'})
    s.fill('element', '2f9a6a', noise=2)
    s.art('element', 'front', 0, 0, ['gBBBBg', 'gBggBg', 'gBBBgg', 'gBggBg', 'gBBBBg', 'gggggw'], {'B': 'ffffff', 'g': '2f9a6a', 'w': 'd8f4e6'})
    s.fill('pointer', '8a5a30'); s.fill('pointer', 'f4f4f0', ('front',)); s.rect('pointer', 'top', 0, 0, 1, 2, 'f4f4f0', 0); s.rect('pointer', 'left', 0, 0, 2, 1, 'f4f4f0', 0); s.rect('pointer', 'right', 18, 0, 2, 1, 'f4f4f0', 0)
    s.save()


def anatomy_skeleton():
    """Het skelet van de anatomieles: every bone has a number, and forty years of students have pulled its arm off."""
    s = Boss('anatomy_skeleton', 110)
    bone, old, origin, insertion = 'ece5cf', 'cbbf9c', 'c2453a', '4a7fc0'
    for b in 'head jaw body collarbone pelvis r_arm l_arm r_hand l_hand r_leg l_leg r_foot l_foot'.split(): s.fill(b, bone, noise=5); s.speckle(b, [old], .1)
    s.art('head', 'front', 0, 1, ['........', '.kkk.kkk', '.kwk.kwk', '.kkk.kkk', '....k...', '...k.k..'], {'k': '1a1512', 'w': '7ff0ff'}); s.art('head', 'front', 0, 1, ['........', 'kkk..kkk', 'kwk..kwk', 'kkk..kkk'], {'k': '1a1512', 'w': '7ff0ff'})
    s.rect('head', 'front', 3, 2, 2, 3, bone, 3); s.art('head', 'front', 3, 4, ['kk', 'kk'], {'k': '1a1512'})
    s.art('jaw', 'front', 0, 0, ['wkwkwk', 'wwwwww'], {'w': 'f8f4e6', 'k': '3a2f26'})
    s.art('head', 'right', 1, 2, ['.rrr', 'rrrr', '.rr.'], {'r': origin}); s.art('head', 'left', 3, 2, ['bbb.', 'bbbb', '.bb.'], {'b': insertion})     # where the muscles attach
    s.fill('ribs', None)
    for side in SIDES:
        _, _, w, _ = s.face('ribs', side)
        for y in range(0, 7, 2): s.rect('ribs', side, 0, y, w, 1, bone, 5)
    s.rect('ribs', 'front', 3, 0, 2, 6, bone, 4); s.rect('ribs', 'back', 3, 0, 2, 7, old, 4); s.rect('ribs', 'front', 3, 6, 2, 1, None)
    s.stripes('body', old, 2, SIDES, False)
    s.art('pelvis', 'front', 0, 0, ['bbb..rrr', '.b....r.', '...kk...'], {'b': insertion, 'r': origin, 'k': '3a2f26'})
    for a, c in (('r_arm', origin), ('l_arm', insertion), ('r_leg', insertion), ('l_leg', origin)): s.fill(a, c, SIDES, 2, 2); s.fill(a, old, SIDES, 5, 1)
    for h in ('r_hand', 'l_hand', 'r_foot', 'l_foot'): s.stripes(h, '3a2f26', 2, ('front',)); s.stripes(h, old, 2, ('top', 'bottom'))
    s.fill('klak', '1f7a4a'); s.shade('klak', 'f2d23a', 2); s.art('klak', 'front', 3, 0, ['y.y', '.y.'], {'y': 'f2d23a'}); s.fill('klak_brim', '15171b')   # a student cap
    s.speckle('klak', ['e0303a', 'f4f4f0', '2f6fd0'], .06, SIDES + ('top',))
    for b in ('scarf', 'scarf_end'): s.fill(b, '1f3f8a'); s.stripes(b, 'f4f4f0', 3, SIDES, b == 'scarf')
    s.fills('stand stand_hook', 'b9c3cc', 4); s.fills('foot_1 foot_2', '3a3f46'); s.fills('wheel_r wheel_l wheel_f wheel_b', '17191d')
    for b in ('wheel_r', 'wheel_l', 'wheel_f', 'wheel_b'): s.rect(b, 'right', 0, 0, 1, 1, '8f9aa4', 0); s.rect(b, 'left', 1, 0, 1, 1, '8f9aa4', 0)
    for i, b in enumerate(('tag_1', 'tag_2', 'tag_3', 'tag_4')): s.fill(b, 'fff2a0', noise=2); s.art(b, 'front', 0, 0, (['k.k', 'k.k'], ['kk.', '.kk'], ['k.k', '.kk'], ['kkk', '..k'])[i], {'k': '23262b'})
    s.fill('pointer', '8a5a30'); s.fill('pointer', 'e0303a', ('front',)); s.rect('pointer', 'top', 0, 0, 1, 2, 'f4f4f0', 0); s.rect('pointer', 'left', 0, 0, 2, 1, 'f4f4f0', 0); s.rect('pointer', 'right', 16, 0, 2, 1, 'f4f4f0', 0)
    s.save()


# ───────────────────────────── Code Zwart ─────────────────────────────

def private_clinic_ceo():
    """Fur over cream over money. The champagne is on your bill, and the bill is still printing."""
    s = Boss('private_clinic_ceo', 201)
    s.person('e4b090', 'cf9676', '9aa0a6', '3f7fb0', 'a85a50')
    s.rect('head', 'front', 2, 8, 4, 1, 'ffffff', 0)                                                           # that smile
    s.hair('c4c9ce', 1, 6, 8); s.stripes('hair', 'a4aab0', 2, ('back', 'left', 'right')); s.fill('wave', 'd4d9dd'); s.stripes('wave', 'a4aab0', 2)
    s.clothes('fbf7ec', 'd9d2bd', 'efe6cc', '8a5a2a'); s.coat('f2ead4', 'd1c29a', 19, 3)
    s.stripes('coat', 'e6dabb', 3, ('left', 'right', 'back'))
    for b in ('fur', 'fur_r', 'fur_l'): s.fill(b, '8a5f3c', noise=10); s.speckle(b, ['b98a5e', '5e3d24', 'd3ab7e'], .4, SIDES + ('top', 'bottom'))
    s.fill('gold', None); s.art('gold', 'front', 0, 0, ['y..y', 'y..y', 'Y..Y', '.yy.', '.YY.'], {'y': 'e8c23a', 'Y': 'ffe680'})
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, 'e8c23a', SIDES, 11, 1)
    s.fill('watch', 'e8c23a', noise=8); s.rect('watch', 'left', 1, 0, 3, 2, '1b1d22', 0); s.rect('watch', 'left', 2, 0, 1, 1, 'ffffff', 0)
    s.fill('stem', 'e4f2f6'); s.fill('flute', 'dcecf0'); s.fill('flute', 'f2d679', SIDES, 1, 3); s.speckle('flute', ['fff6c8'], .3); s.fill('flute', 'fff6c8', ('top',))
    for b in ('bill', 'bill_end'):
        s.fill(b, 'fbfbf6', noise=2)
        for side in ('front', 'back'):
            for y in range(1, 14, 2): s.rect(b, side, 0, y, s.rnd.choice((2, 3)), 1, '8a8f98', 2); s.rect(b, side, 4, y, 1, 1, 'c2202c', 2)
    s.save()


def burns_unit_head():
    """Third degree, and proud of it. Bandages, embers, half a lab coat and a flamethrower for sterilising."""
    s = Boss('burns_unit_head', 202)
    s.fill('head', 'e8dfc8', noise=8); s.stripes('head', 'c9bd9e', 3, SIDES, False, 1); s.fill('nose', '3a2a24')
    s.rect('head', 'front', 0, 4, 8, 2, '2a1d1a', 4); s.art('head', 'front', 1, 4, ['oo..oo', 'OY..YO'], {'o': 'c2410c', 'O': 'ff8a1e', 'Y': 'ffe97a'})
    s.rect('head', 'front', 2, 8, 4, 1, '2a1d1a', 0); s.rect('head', 'front', 3, 8, 2, 1, 'ff8a1e', 0)
    s.fill('hair', None); s.speckle('head', ['6a5a48', '3a2f28'], .08, SIDES + ('top',))
    for b in ('flame_1', 'flame_2', 'flame_3'):
        s.fill(b, 'ff8a1e', noise=8); s.fill(b, 'd2300c', SIDES, 0, 1); s.fill(b, 'ffe97a', SIDES, 3, 9); s.fill(b, 'ffb52e', ('top',))
        for side in SIDES:
            _, _, w, _ = s.face(b, side)
            for x in range(w):
                if s.rnd.random() < .5: s.rect(b, side, x, 0, 1, s.rnd.choice((1, 2)), None)
    s.clothes('d9ceb2', 'b3a584', '2b2522', '16120f'); s.stripes('body', 'b3a584', 3, SIDES, False)
    for b in ('r_leg', 'l_leg'): s.speckle(b, ['ff8a1e', 'c2410c', '4a3a30'], .12)
    for a in ('r_arm', 'l_arm'): s.fill(a, 'e8dfc8'); s.stripes(a, 'c0b491', 3, SIDES, False); s.fill(a, '4a1f16', SIDES, 10, 2)
    s.coat('e9ebe6', 'a8a498', 19, 4, 7)
    for side in SIDES:                                                                                         # burnt away from below
        fx, fy, w, h = s.face('coat', side)
        for x in range(w):
            top = s.rnd.choice((10, 11, 12, 13, 14))
            s.rect('coat', side, x, top, 1, 19, None)
            for dy, c in ((0, 'ff8a1e'), (1, '1a1412'), (2, '4a3a30')):
                if s.im.getpixel((fx + x, fy + top - 1 - dy))[3]: s.rect('coat', side, x, top - 1 - dy, 1, 1, c, 4)
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, None, SIDES, 7, 9); s.fill(a, '1a1412', SIDES, 6, 1); s.speckle(a, ['ff8a1e', '4a3a30'], .1); s.fill(a, None, ('bottom',))
    s.fill('r_ember', '2a1d1a'); s.speckle('r_ember', ['ff8a1e', 'ffe97a', 'c2410c'], .35, SIDES + ('top',))
    s.fill('tank', 'c2202c'); s.shade('tank', '8a141e', 12); s.shade('tank', 'e8e8e4', 2); s.art('tank', 'back', 1, 5, ['kkkkk', '.k.k.', '..k..'], {'k': 'ffe97a'}); s.fill('tank_neck', '3a3f46')
    s.fills('strap_r strap_l', '2a2320', 3); s.fill('nozzle', '4a4f58'); s.stripes('nozzle', '2e3238', 3, ('left', 'right', 'top')); s.fill('muzzle', '2a2d33'); s.fill('muzzle', 'ff8a1e', ('front',)); s.rect('muzzle', 'front', 1, 1, 2, 2, 'ffe97a', 0)
    s.fill('bucket', 'c2202c'); s.shade('bucket', 'f4f4f0', 2, 2); s.fill('bucket', 'd9c08a', ('top',)); s.speckle('bucket', ['b89a60'], .3, ('top',))
    s.save()


def closed_ward_nurse():
    """Thirty years of night shifts. She has all the keys, she hears everything, and visiting hours are over."""
    s = Boss('closed_ward_nurse', 203)
    s.person('b9c4c0', '94a3a0', '4a5654', '7ff0e0', '4a2a34')
    s.rect('head', 'front', 0, 4, 8, 3, '3c4a4c', 5); s.art('head', 'front', 1, 5, ['eE..Ee'], {'e': '29dfeb', 'E': 'c8fffa'}); s.rect('head', 'front', 3, 4, 2, 3, 'b9c4c0', 3)
    s.art('head', 'front', 0, 3, ['kk....kk', '..k..k..'], {'k': '2b3436'}); s.rect('head', 'front', 1, 8, 1, 2, '94a3a0', 2); s.rect('head', 'front', 6, 8, 1, 2, '94a3a0', 2)
    s.hair('3a4244', 2, 7, 9); s.stripes('hair', '4f5a5c', 2, ('back', 'left', 'right', 'top')); s.fill('bun', '3a4244'); s.stripes('bun', '59666a', 2)
    s.fills('cap cap_wing', 'dfe6e4', 4); s.art('cap', 'front', 3, 0, ['.r.', 'rrr', '.r.'], {'r': '7a1620'}); s.shade('cap', '9fb0ae', 3)
    dress, fold = '22424c', '183038'
    for b in ('body', 'shoulders', 'dress', 'r_sleeve', 'l_sleeve', 'r_leg', 'l_leg'): s.fill(b, dress)
    for b in ('dress', 'shoulders'): s.stripes(b, fold, 3)
    s.shade('dress', '0f2228', 11); s.speckle('dress', ['29dfeb', '1b8f98'], .03); s.speckle('shoulders', ['29dfeb'], .04)
    s.rect('shoulders', 'front', 4, 0, 5, 2, 'dfe6e4', 3); s.fill('r_leg', '0e1416', SIDES, 9, 3); s.fill('l_leg', '0e1416', SIDES, 9, 3)
    s.fill('apron', 'cfd9d6', noise=6); s.shade('apron', '9fb0ae', 17); s.rect('apron', 'front', 0, 6, 8, 1, '9fb0ae', 3); s.art('apron', 'front', 1, 9, ['dddddd', 'd....d', 'd....d', 'dddddd'], {'d': '9fb0ae'})
    s.speckle('apron', ['8fa09d'], .08)
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, 'dfe6e4', SIDES, 8, 1); s.fill(a, None, SIDES, 9, 5); s.fill(a, None, ('bottom',))
    for b in ('r_hand', 'l_hand'): s.fill(b, 'b9c4c0'); s.stripes(b, '94a3a0', 2, SIDES); s.fill(b, '94a3a0', ('bottom',))
    s.fill('ring', None)
    for side in ('front', 'back'): s.art('ring', side, 0, 0, ['.yyy.', 'y...y', 'y...y', 'y...y', '.yyy.'], {'y': 'd8a93a'})
    for b in ('key_1', 'key_2'):
        s.fill(b, None)
        for side in ('front', 'back'): s.art(b, side, 0, 0, ['yy', 'yy', 'y.', 'y.', 'yy', 'y.', 'yy'], {'y': 'c79a3a' if b == 'key_1' else 'aeb9c0'})
        s.fill(b, 'c79a3a' if b == 'key_1' else 'aeb9c0', ('left' if b == 'key_2' else 'right',))
    s.fill('torch', '1b1d22'); s.fill('torch_head', '3a3f46'); s.fill('torch_head', 'fff6c0', ('front',), noise=0)
    s.save()


def decompression_chamber():
    """Hyperbaric oxygen therapy, one patient at a time. Nobody remembers when it opened its eye."""
    s = Boss('decompression_chamber', 204)
    steel, seam = 'e2b52c', 'b58a18'
    for b in ('body', 'wide', 'tall'):
        s.fill(b, steel, noise=6)
        for side in SIDES + ('top', 'bottom'):
            _, _, w, h = s.face(b, side)
            s.rect(b, side, 0, 0, w, 1, seam, 4); s.rect(b, side, 0, h - 1, w, 1, seam, 4); s.rect(b, side, 0, 0, 1, h, seam, 4); s.rect(b, side, w - 1, 0, 1, h, seam, 4)
            for x in range(2, w - 1, 4): s.rect(b, side, x, 1, 1, 1, 'fbe38a', 0); s.rect(b, side, x, h - 2, 1, 1, '8a6810', 0)
        s.speckle(b, ['a8661e', '8a4f1a', '6f9a5a'], .035, SIDES + ('top',))
    for side in ('left', 'right'):                                                                             # portholes, and one patient
        s.rect('wide', side, 4, 3, 5, 6, '4a5560', 3); s.rect('wide', side, 5, 4, 3, 4, '8fd4e8', 4); s.rect('wide', side, 11, 3, 5, 6, '4a5560', 3); s.rect('wide', side, 12, 4, 3, 4, '8fd4e8', 4)
        s.art('wide', side, 12, 5, ['sss', 'ksk', 'sos'], {'s': 'e6bfa4', 'k': '1a1a1a', 'o': '6a2a24'})
    for i in range(20): s.rect('body', 'top', i, 18, 1, 3, '1c1c1e' if i // 2 % 2 else 'f2d23a', 2)
    s.art('body', 'back', 7, 1, ['rrrrrr', 'rwwwwr', 'rrrrrr'], {'r': 'c2202c', 'w': 'f4f4f4'})
    s.fill('porthole', '59646e'); s.rect('porthole', 'front', 2, 2, 8, 8, '14323c', 4); s.rect('porthole', 'front', 3, 3, 6, 6, 'f4efe0', 3)
    for x, y in ((1, 1), (10, 1), (1, 10), (10, 10), (5, 0), (6, 11), (0, 5), (11, 6)): s.rect('porthole', 'front', x, y, 1, 1, 'c9d2da', 0)
    s.fill('eye', 'f4efe0', noise=2); s.art('eye', 'front', 0, 0, ['wroorw', 'rokkor', 'ookkoo', 'ookkoo', 'rokWor', 'wroorw'], {'w': 'f4efe0', 'r': 'd2584c', 'o': 'e07a1e', 'k': '14110f', 'W': 'ffffff'})
    s.fill('lid', '4a555e'); s.shade('lid', '6f7c88', 0); s.shade('lid', '2c343a', 3)                             # it is not amused
    s.fill('siren', 'd2202c'); s.shade('siren', 'ff8a7a', 1); s.shade('siren', '3a3f46', 3)
    s.fill('gauge', '3a3f46'); s.art('gauge', 'front', 0, 0, ['.kkkk.', 'kwwrrk', 'kwkrrk', 'kwwkwk', 'kwwwwk', '.kkkk.'], {'k': '23262b', 'w': 'f4f4f0', 'r': 'e0303a'}); s.art('gauge', 'back', 0, 0, ['.kkkk.'], {'k': '3a3f46'})
    for b in ('oxygen_r', 'oxygen_l'): s.fill(b, 'e8ecee'); s.fill(b, '2f9a5a', SIDES, 0, 4); s.fill(b, '2f9a5a', ('top',)); s.shade(b, 'aeb9c0', 16); s.art(b, 'back', 1, 7, ['.oo.', 'o..o', 'o..o', '.oo.'], {'o': '2f6fb0'})
    s.fills('skid_r skid_l', '3a3f46')
    for a in ('r_arm', 'l_arm'): s.fill(a, '2e3238'); s.stripes(a, '4a515a', 2, ('left', 'right', 'top', 'bottom'))
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, 'd8602a'); s.fill(a, 'b84a1a', ('front',)); s.stripes(a, 'b84a1a', 2, ('front',)); s.rect(a, 'left', 4, 0, 2, 5, '23262b', 2) if a == 'l_sleeve' else s.rect(a, 'right', 0, 0, 2, 5, '23262b', 2)
    s.save()


def big_pharma_ceo():
    """He got so close to the product that he now lives in it. Take two with food. Do not read the leaflet."""
    s = Boss('big_pharma_ceo', 205)
    s.person('e8a987', 'd08a68', '2a1a10', '2a5a3a')
    s.rect('head', 'front', 1, 8, 6, 1, 'ffffff', 0); s.rect('head', 'front', 4, 8, 1, 1, 'e8c23a', 0)              # gold tooth
    s.hair('1c1410', 2, 6, 8); s.stripes('hair', '3a2a20', 2, ('back', 'left', 'right'))
    s.spectacles('e8c23a', '15171b'); s.fill('glasses', 'e8c23a', ('left', 'right', 'top', 'bottom'))
    s.fill('cigar', '6a3f1f'); s.fill('cigar', 'ff7a2a', ('front',), noise=0); s.rect('cigar', 'top', 0, 4, 1, 1, 'e8c23a', 0)
    s.fill('lid', 'f4f6f8', noise=3); s.stripes('lid', 'c9d2da', 2); s.shade('lid', 'dde4ea', 0); s.art('lid', 'top', 4, 4, ['.ggg.', 'g...g', 'g.g.g', 'g...g', '.ggg.'], {'g': 'b9c3cc'})
    s.fill('body', 'e07a1e', noise=5); s.fill('neck', 'e98a30', noise=5); s.stripes('neck', 'c4640f', 3)
    for side in SIDES:                                                                                         # what's inside
        for _ in range(26):
            x, y = s.rnd.randrange(17), s.rnd.randrange(5, 18); a, b = s.rnd.choice((('f4f4f0', 'c2202c'), ('f2d23a', '2f6fd0'), ('f4a0c0', 'f4f4f0')))
            s.rect('body', side, x, y, 1, 1, a, 3); s.rect('body', side, x + 1, y, 1, 1, b, 3)
        s.rect('body', side, 1, 0, 1, 18, 'f6b06a', 3); s.rect('body', side, 0, 18, 18, 1, 'a8520a', 3)
    s.fill('label', 'fbfcfd', noise=2); s.art('label', 'front', 0, 0, ['gggggggggggggggg', '................', '.rrr....kkkkkkk.', '.r..r...........', '.rrr.r.rkkkkk...', '.r.r..r.........', '.r..rr.rkkkkkk..', '................', 'gggggggggggggggg'], {'g': '2f8f6a', 'r': 'c2202c', 'k': '6a707a'})
    s.fill('chain', None); s.art('chain', 'front', 0, 0, ['y......y', 'y......y', 'Y......Y', '.y....y.', '.Y....Y.', '..yYYy..'], {'y': 'e8c23a', 'Y': 'ffe680'})
    s.fill('medal', 'e8c23a', noise=4); s.art('medal', 'front', 0, 0, ['..kkk', '.k...', 'kkk..', '.k...', '..kkk'], {'k': '7a5a0a'})
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, '1f2a4a'); s.stripes(a, '2f3d66', 2); s.fill(a, 'f8f8fa', SIDES, 10, 1); s.fill(a, 'e8c23a', SIDES, 9, 1); s.fill(a, None, SIDES, 11, 1); s.fill(a, None, ('bottom',))
    for a in ('r_arm', 'l_arm'): s.speckle(a, ['e8c23a'], .5, ('bottom',))
    for l in ('r_leg', 'l_leg'): s.fill(l, '1f2a4a'); s.stripes(l, '2f3d66', 2); s.fill(l, '0f1012', SIDES, 5, 2); s.fill(l, 'f4f4f6', SIDES, 5, 1)
    s.fill('money', 'c9b182'); s.speckle('money', ['a98f5e'], .2); s.art('money', 'front', 1, 2, ['..kkk', '.k...', 'kkk..', '.k...', '..kkk'], {'k': '2f6a3a'}); s.art('money', 'left', 1, 2, ['..kkk', '.k...', 'kkk..', '.k...', '..kkk'], {'k': '2f6a3a'})
    s.fill('money_top', '4fa05a'); s.stripes('money_top', '2f7a3a', 2)
    s.save()


def minister_of_health():
    """Frank Vandenbroucke: grey hair, glasses, a sober suit with a red tie, all the reforms under one arm and scissors for the budget under the other."""
    s = Boss('minister_of_health', 230)
    s.person('e2b294', 'c98f70', '9a9ea4', '4a6478')
    s.rect('head', 'front', 0, 7, 1, 1, 'cf9a7c', 2); s.rect('head', 'front', 7, 7, 1, 1, 'cf9a7c', 2)            # he has read all the footnotes
    s.hair('b4b8bd', 2, 5, 7); s.stripes('hair', '9a9ea5', 2, ('back', 'left', 'right')); s.stripes('hair', 'cdd1d5', 3, ('top',))
    s.fill('tuft', 'bcc0c5'); s.stripes('tuft', '9fa3aa', 2, ('front', 'back', 'left', 'right')); s.stripes('tuft', 'd6d9dc', 3, ('top',))
    s.fill('glasses', None); s.art('glasses', 'front', 0, 0, ['ffff.ffff', 'f..fff..f', 'ffff.ffff'], {'f': '3a3f48'})
    s.fill('ears', None); s.fill('ears', 'e2b294', ('left', 'right'))
    for side in ('front', 'back', 'top', 'bottom'): s.rect('ears', side, 0, 0, 1, 3, 'e2b294'); s.rect('ears', side, 9, 0, 1, 3, 'c98f70')
    suit = '2b303b'
    s.clothes(suit, '20242d', suit, '14161a')
    for b in ('jacket', 'r_sleeve', 'l_sleeve'): s.fill(b, suit); s.speckle(b, ['333946', '262a34'], .2)
    s.fill('jacket', None, ('bottom',)); s.rect('jacket', 'front', 3, 8, 1, 1, '101216', 0); s.rect('jacket', 'front', 3, 11, 1, 1, '101216', 0)
    s.art('lapel', 'front', 0, 0, ['swrrws', 'swrrws', 'sswrws', '.srrs.', '.srrs.', '..rr..'], {'s': '1d212a', 'w': 'f6f8fb', 'r': 'd8202c'})
    for side in ('left', 'right', 'top', 'bottom', 'back'): s.fill('lapel', None, (side,))
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, 'f6f8fb', SIDES, 11, 1)
    s.fill('sash', None)
    for side in ('front', 'back'):
        for i, c in enumerate(('17181c', 'f2c81e', 'd0202c')): s.rect('sash', side, i, 0, 1, 18, c, 3)
    for side, c in (('left', 'd0202c'), ('right', '17181c')): s.rect('sash', side, 0, 0, 8, 18, c, 3)
    for l in ('r_leg', 'l_leg'): s.fill(l, '14161a', SIDES, 10, 2)
    s.fill('dossiers', 'f1ecdc', noise=4)                                                                         # hospital reform, fee reform, reform of the reform
    for side in ('left', 'right', 'front', 'back'):
        w = 8 if side in ('left', 'right') else 3
        for i, c in enumerate(('c8453a', '3f78b8', 'e0b23a')): s.rect('dossiers', side, 0, i * 3, w, 2, c, 5)
    s.fill('loose_page', 'fbfaf4', noise=2)
    for b in ('blade_1', 'blade_2'): s.fill(b, 'e8c23a', noise=6); s.stripes(b, 'fff0a8', 4, ('left', 'right')); s.rect(b, 'left', 3, 16, 1, 3, None); s.rect(b, 'right', 0, 16, 1, 3, None)
    for b in ('ring_1', 'ring_2'):
        s.fill(b, 'd0202c')
        for side in ('left', 'right'): s.rect(b, side, 1, 1, 3, 5, '3a0a10', 0)
    s.save()


# ───────────────────────────── Kerstwacht ─────────────────────────────

def landlord():
    """Vest, slippers, a ring with every key but yours. The contract is longer than the cellar."""
    s = Boss('landlord', 225)
    s.person('dba27e', 'c07f5e', '4a3a2c', '4a5a3a', '8a4a3e'); s.rect('head', 'front', 0, 7, 8, 3, '9a8674', 6); s.rect('head', 'front', 2, 8, 4, 1, '7a2f2a', 0)      # five o'clock, all day
    s.fill('hair', None); s.fill('hair', '4a3a2c', ('back',)); s.rect('hair', 'left', 3, 0, 5, 6, '4a3a2c', 5); s.rect('hair', 'right', 0, 0, 5, 6, '4a3a2c', 5)
    for x in (1, 3, 5, 7): s.rect('hair', 'top', x, 0, 1, 8, '4a3a2c', 5)                                                                        # combed over
    s.fill('mullet', '4a3a2c', noise=8); s.stripes('mullet', '362a1e', 2)
    s.fill('moustache', '4a3a2c', noise=6); s.fill('brows', '3a2c20'); s.rect('brows', 'front', 3, 0, 2, 1, None)
    s.fill('cigar', '7a4a26', noise=6); s.fill('cigar', 'ff7a2a', ('front',), noise=0)
    s.clothes('f0ece0', 'dba27e', '4a4a52', 'dba27e', 0)
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, None)
    for a in ('r_arm', 'l_arm'): s.fill(a, 'dba27e'); s.speckle(a, ['8a5a3e'], .16)
    s.rect('body', 'front', 0, 0, 2, 3, 'dba27e', 3); s.rect('body', 'front', 6, 0, 2, 3, 'dba27e', 3); s.speckle('body', ['d8c26a', 'b8642e'], .06, ('front',))
    s.fill('belly', 'f0ece0'); s.speckle('belly', ['d8c26a', 'b8642e', 'c22a2a'], .09); s.stripes('belly', 'dcd6c6', 2); s.rect('belly', 'front', 3, 7, 2, 2, 'dba27e', 3)
    s.fill('chain', None); s.art('chain', 'front', 0, 0, ['y.....y', 'y.....y', '.y...y.', '..y.y..', '..yYy..'], {'y': 'f2c21a', 'Y': 'fff0a0'})
    s.fill('belt', '3a2616'); s.rect('belt', 'front', 4, 0, 2, 2, 'f2c21a', 0)
    for b, c in (('keys_1', 'f2c21a'), ('keys_2', 'c9d2da'), ('keys_3', 'd08a3a')): s.fill(b, c); s.rect(b, 'front', 0, 3, 1, 9, None); s.rect(b, 'back', 1, 3, 1, 9, None)
    s.fill('contract', 'f6f2e2', noise=2); s.stripes('contract', '8a8f98', 2, ('top',), False, 1); s.fill('contract_end', 'f6f2e2', noise=2); s.stripes('contract_end', '8a8f98', 2, ('front', 'back'), False, 1); s.rect('contract_end', 'front', 4, 7, 3, 1, 'c2202c', 0)
    s.fill('watch', 'f2c21a'); s.rect('watch', 'left', 1, 0, 3, 2, 'fbfbf8', 0)
    s.stripes('r_leg', '5a5a64', 2); s.stripes('l_leg', '5a5a64', 2)
    for b in ('r_slipper', 'l_slipper'): s.fill(b, '7a2f34'); s.stripes(b, 'b0906a', 2, ('top',)); s.fill(b, 'e8dcc0', ('back',))
    s.save()


def bingo_caller():
    """The jacket has more sequins than the residents have teeth. The smile is painted on. The ball is not a prop."""
    s = Boss('bingo_caller', 226)
    s.person('f0b48a', 'd88a5e', '1c1512', '2a5a9a', 'b03a3a'); s.rect('head', 'front', 0, 6, 2, 2, 'e08a6a', 3); s.rect('head', 'front', 6, 6, 2, 2, 'e08a6a', 3)
    s.fill('toupee', '8a4a1c', noise=8); s.stripes('toupee', '6a3410', 2); s.fill('quiff', 'a85a24', noise=8); s.stripes('quiff', '6a3410', 3)
    s.spectacles('f2c21a'); s.fill('grin', 'ffffff', noise=0); s.stripes('grin', 'c8c8c8', 2, ('front',))
    s.clothes('f4f4f0', 'd4d4cc', '1a1a22', '0c0c10', 12)
    s.stripes('body', 'd8d4e4', 3, ('front',)); s.rect('body', 'front', 4, 3, 1, 1, '1a1a22', 0); s.rect('body', 'front', 4, 6, 1, 1, '1a1a22', 0)
    s.coat('b01f6a', '7a1248', 15, 3); s.speckle('coat', ['ff9ad0', 'ffe0f0', 'e03a94', '8a1450'], .5)
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, 'b01f6a'); s.speckle(a, ['ff9ad0', 'ffe0f0', 'e03a94', '8a1450'], .5); s.fill(a, 'f4f4f0', SIDES, 11, 1); s.fill(a, None, ('bottom',))
    for b in ('collar_r', 'collar_l'): s.fill(b, '15151b')
    for b in ('bow_r', 'bow_l'): s.fill(b, 'f2c21a'); s.speckle(b, ['c2202c'], .3)
    s.fill('knot', 'c2202c'); s.stripes('r_leg', '3a3a48', 4, ('left', 'right')); s.stripes('l_leg', '3a3a48', 4, ('left', 'right'))
    s.fill('mic', '1c1c20'); s.fill('mic_head', 'aeb6be'); s.speckle('mic_head', ['6a727c'], .5, SIDES + ('top', 'bottom'))
    s.fill('ball', 'f8f4e8', noise=2)
    for side in SIDES: s.art('ball', side, 1, 1, ['rrrrrr', 'rwwwwr', 'r2w22r', 'r2ww2r', 'r2w2wr', 'r2w22r'], {'r': 'e0202c', 'w': 'f8f4e8', '2': '1a1a22'})
    for side in ('top', 'bottom'): s.rect('ball', side, 0, 0, 8, 8, 'e0202c', 3)
    s.fill('card', 'fbfbf8', noise=2)
    for x in range(1, 7, 2):
        for y in range(1, 7, 2): s.rect('card', 'back', x, y, 1, 1, 'e0202c' if (x + y) % 4 else '1a1a22', 0)
    s.save()


def kerstman():
    """BMI 41, LDL 240, sooty from the chimney. The sack holds presents and a leaflet about statins he didn't read."""
    s = Boss('kerstman', 206)
    red, dark, fur, soot = 'c4202a', '921820', 'f4f1ea', ['3a3230', '5a4c48']
    s.person('eab596', 'd8705a', 'f4f1ea', '3f6fa0', 'a0443c')
    s.rect('head', 'front', 0, 7, 2, 2, 'e07a68', 3); s.rect('head', 'front', 6, 7, 2, 2, 'e07a68', 3); s.fill('nose', 'd2504a', noise=3)
    s.fills('brim bobble', fur, 6)
    for b in ('hat_1', 'hat_2', 'hat_3', 'hat_tip'): s.fill(b, red, noise=6); s.shade(b, dark, 2)
    for b in ('beard', 'beard_tip', 'moustache', 'brows'): s.fill(b, 'f0ede4', noise=5)
    s.stripes('beard', 'dcd8cc', 2, SIDES); s.stripes('beard_tip', 'dcd8cc', 2, SIDES); s.rect('moustache', 'front', 3, 1, 1, 1, 'dcd8cc', 0)
    s.speckle('beard', ['c9a06a', '8a5a30'], .05)                                                              # cookie crumbs
    s.spectacles('d5b23a')
    s.clothes(red, dark, red, '1c1a1c')
    for b in ('belly', 'belly_side'): s.fill(b, red, noise=6); s.shade(b, dark, 10)
    for y in range(11): s.rect('belly', 'front', 5, y, 2, 1, fur, 5)                                           # the trim down the front
    for x, y in ((3, 4), (8, 4)): s.rect('belly', 'front', x, y, 1, 1, dark, 0)                                # buttons that hold on for dear life
    s.fill('belt', '201c1c'); s.fill('buckle', 'e8c23a'); s.rect('buckle', 'front', 1, 1, 1, 1, '201c1c', 0)
    s.fills('hem r_cuff l_cuff', fur, 6)
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, red, noise=6); s.fill(a, None, SIDES, 10, 2); s.fill(a, None, ('bottom',))
    for a in ('r_arm', 'l_arm'): s.fill(a, '2a2626', SIDES, 10, 2); s.fill(a, '2a2626', ('bottom',))            # gloves
    s.fills('r_boot l_boot r_toe l_toe', '201c1c', 4); s.fill('r_boot', fur, SIDES, 0, 1); s.fill('l_boot', fur, SIDES, 0, 1)
    s.fill('sack', '8a6238', noise=7); s.stripes('sack', '7a5530', 4); s.shade('sack', '6a4826', 15); s.fill('sack_knot', '8a6238'); s.shade('sack_knot', 'e8c23a', 2)
    s.rect('sack', 'back', 1, 3, 12, 13, 'f8f8f4', 2)                                                          # his file, stapled on
    s.art('sack', 'back', 1, 4, ['kk..k...k.k', 'k.k.kk.kk.k', 'kk..k.k.k.k', 'k.k.k...k.k', 'kk..k...k.k', '...........',
                                 '..r.r...r..', '..r.r..rr..', '..rrr...r..', '....r...r..', '....r...r..'], {'k': '2a2a30', 'r': 'd2202c'})
    for b in ('hat_1', 'hat_2', 'belly', 'belly_side', 'r_sleeve', 'l_sleeve', 'brim', 'hem'): s.speckle(b, soot, .06, SIDES)
    s.save()


# ───────────────────────────── exams ─────────────────────────────

def number_743():
    """Came in with a cough in 1953. Bald, tired, and right: it really is his turn."""
    s = Boss('number_743', 215)
    s.person('dcbca4', 'c49c86', 'd8d8d4', '7a92a0'); s.art('head', 'front', 0, 7, ['d......d', '.dd..dd.'], {'d': 'c49c86'}); s.speckle('head', ['c8a48c'], .06, ('top', 'back'))
    for b in ('rim', 'moustache'): s.fill(b, 'd4d4cf'); s.stripes(b, 'b4b4ae', 2)
    for b in ('beard_1', 'beard_2', 'beard_3', 'beard_4'): s.fill(b, 'd4d4cf'); s.stripes(b, 'b2b2ac', 2); s.stripes(b, 'e6e6e2', 5, offset=1)
    s.speckle('beard_3', ['5f8a4a', 'b98a4a'], .08); s.speckle('beard_4', ['5f8a4a', '8a6a4a', 'b98a4a'], .14)          # what it swept up since 1953
    s.clothes('b4d8da', '94bcc0', 'dcbca4', '3a8c7c', 5)
    for b in ('body', 'gown', 'r_sleeve', 'l_sleeve'):
        h = 6 if 'sleeve' in b else 99
        s.fill(b, None); s.fill(b, 'b4d8da', SIDES, 0, h); s.fill(b, 'b4d8da', ('top',)); s.speckle(b, ['6f9ea6', '88b4ba'], .1)
    s.rect('gown', 'back', 3, 0, 2, 99, 'dcbca4', 3); s.rect('gown', 'back', 2, 3, 4, 1, 'f4f4f0', 0)                      # open at the back, like all of them
    for b in ('r_leg', 'l_leg'): s.fill(b, 'dcbca4', SIDES, 0, 10); s.speckle(b, ['b98a9a'], .05)
    for b in ('r_slipper', 'l_slipper'): s.fill(b, '3a8c7c'); s.shade(b, '2c6c60', 2)
    s.fill('bracelet', 'f4f4f0'); s.rect('bracelet', 'front', 1, 0, 2, 1, 'd03030', 0)
    s.fill('ticket', 'f6efd6', noise=2); s.rect('ticket', 'front', 0, 0, 11, 2, 'd03030', 2)
    s.art('ticket', 'front', 0, 3, ['kkk.k.k.kkk', '..k.k.k...k', '..k.kkk..kk', '..k...k...k', '..k...k.kkk'], {'k': '1a1a1a'})
    s.save()


def ships_cook():
    """Nobody ever got sick from his mussels. Nobody who can still be reached, anyway."""
    s = Boss('ships_cook', 216)
    s.person('d8a282', 'c4806a', '2a2018', '4a5a3a', '7a3a34'); s.speckle('head', ['a8c46a', 'c4806a'], .08)
    s.rect('head', 'front', 0, 7, 2, 2, 'd06a58', 3); s.rect('head', 'front', 6, 7, 2, 2, 'd06a58', 3)
    s.fill('toque_band', 'f2f2ec'); s.stripes('toque_band', 'dcdcd2', 2); s.fill('toque', 'fafaf6'); s.stripes('toque', 'e2e2da', 3); s.speckle('toque', ['a8c23a', 'c8a03a'], .05, SIDES + ('top',))
    s.fills('moustache chin', '2a2018'); s.stripes('moustache', '4a3a2a', 2)
    s.clothes('f4f4ee', 'd0d0c4', '3a4a6a', '1a1a1e'); s.stripes('r_leg', 'f0f0ea', 2); s.stripes('l_leg', 'f0f0ea', 2)
    s.coat('f4f4ee', 'd0d0c4', 14, 0)
    s.fill('belly', 'f4f4ee'); s.art('belly', 'front', 2, 1, ['k.....k', '.......', 'k.....k'], {'k': '2a2a2e'})
    s.fill('apron', 'e8e6da'); s.speckle('apron', ['8fae34', '7a9a2a', 'b8862a', 'a8c23a'], .3, ('front',)); s.rect('apron', 'front', 3, 6, 4, 4, '8fae34', 8)
    s.fill('scarf', '2a4a9a'); s.stripes('scarf', 'f4f4f0', 3)
    s.fill('ladle', '9aa2aa'); s.fill('ladle_cup', '8a929a'); s.fill('ladle_cup', '9bc23a', ('top',)); s.shade('ladle_cup', '9bc23a', 0, 2)
    for b in ('mussel_1', 'mussel_2'): s.fill(b, '1c2030'); s.stripes(b, '3a4058', 2); s.fill(b, 'e8963a', ('front',))
    s.save()


def clerk_loket_4():
    """On her break since 1987. The mug says so."""
    s = Boss('clerk_loket_4', 217)
    s.person('b8b4a4', '8a867a', '5a5a58', 'c23a2a', '7a2a34'); s.rect('head', 'front', 1, 6, 2, 1, '6a6470', 2); s.rect('head', 'front', 5, 6, 2, 1, '6a6470', 2)
    s.hair('8a8a88', 3, 7, 9); s.stripes('hair', '6e6e6c', 2, ('back', 'left', 'right')); s.fill('bun', '8a8a88'); s.stripes('bun', '6e6e6c', 2); s.rect('bun', 'front', 1, 1, 3, 1, 'f2c21a', 0)       # a pencil
    s.spectacles('b02a3a'); s.fill('chain', None)
    for y in range(5):
        s.rect('chain', 'front', 0 if y < 3 else y - 2, y, 1, 1, 'e0b83a', 0); s.rect('chain', 'front', 9 if y < 3 else 11 - y, y, 1, 1, 'e0b83a', 0)
    s.clothes('e8dcc0', 'c4b898', '4a4448', '1a1618', 12)
    s.fill('cardigan', '7a8a5a'); s.stripes('cardigan', '6a7a4c', 2); s.rect('cardigan', 'front', 3, 0, 3, 99, 'e8dcc0', 3)
    for y in (3, 6, 9, 12): s.rect('cardigan', 'front', 2, y, 1, 1, '3a2a1c', 0)
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, '7a8a5a'); s.stripes(a, '6a7a4c', 2); s.fill(a, None, ('bottom',)); s.rect(a, 'back', 1, 5, 2, 3, '8a5a34', 3)
    s.fill('skirt', '6a5a4a'); s.stripes('skirt', '7a6a58', 3); s.stripes('skirt', '4f4438', 3, SIDES, False)
    s.fill('sign', 'f6f2e2', noise=2); s.art('sign', 'front', 0, 1, ['r..r..rr..', 'rr.r.r..r.', 'r.rr.r..r.', 'r..r..rr..'], {'r': 'c2202c'})
    s.fill('stamp_pad', 'c2202c'); s.fill('stamp_pad', 'e04a4a', ('bottom',)); s.fill('stamp_grip', '5a3a22')
    s.fill('mug', 'f4f4f0'); s.rect('mug', 'front', 1, 1, 2, 2, 'd2202c', 0); s.fill('mug', '3a2414', ('top',)); s.fill('mug_ear', 'e0e0da')
    s.save()


def barrier():
    """A car park barrier that has refused one ticket too many."""
    s = Boss('barrier', 218)
    s.fill('head', 'f2c81e'); s.rect('head', 'front', 1, 1, 8, 6, '16241a', 1)
    s.art('head', 'front', 1, 2, ['.rr..rr.', '..r..r..', '........', '.rrrrrr.', 'r......r'], {'r': 'ff3a2a'}); s.rect('head', 'front', 2, 8, 6, 1, '2a2a2e', 0)
    s.fill('visor', '2a2a2e'); s.fill('light', 'ff8a1e', noise=10); s.stripes('light', 'ffd24a', 2)
    s.fill('body', '3a3e46'); s.fill('housing', 'f2c81e')
    for side in SIDES:
        _, _, w, h = s.face('housing', side)
        for x in range(w):
            for y in range(h - 4, h):
                if (x + y) % 4 < 2: s.rect('housing', side, x, y, 1, 1, '1c1c20', 2)
    s.art('housing', 'front', 4, 0, ['bbbb', 'bwwb', 'bwbb', 'bwbb'], {'b': '1f5ab0', 'w': 'f4f4f4'})
    s.fill('slot', '1c1c20'); s.fill('ticket', 'f6f2e2'); s.rect('ticket', 'top', 1, 1, 2, 1, 'c2202c', 0)
    for a in ('r_arm', 'l_arm'): s.fill(a, '5a606a'); s.stripes(a, '3a3e46', 3, SIDES, False)
    for l in ('r_leg', 'l_leg'): s.fill(l, '5a606a'); s.stripes(l, '3a3e46', 2, SIDES, False)
    for b in ('r_foot', 'l_foot'): s.fill(b, '2a2a2e'); s.rect(b, 'front', 0, 0, 5, 1, 'f2c81e', 2)
    s.fill('boom', 'f4f4f0')
    for side in ('left', 'right'):
        for x in range(0, 26, 8): s.rect('boom', side, x, 0, 4, 3, 'd2202c', 3)
    for side in ('top', 'bottom'):
        for y in range(0, 26, 8): s.rect('boom', side, 0, y, 3, 4, 'd2202c', 3)
    s.fill('boom_end', 'd2202c'); s.fill('boom_end', 'ffd24a', ('front',))
    s.save()


def giscorrectie():
    """An answer sheet on legs with a red minus for a head. Every bubble is filled in, and every one is wrong."""
    s = Boss('giscorrectie', 219)
    s.fill('head', 'd2202c', noise=6); s.stripes('head', 'b01822', 7, SIDES, False, 5)
    s.art('head', 'front', 1, 1, ['www......www', 'wkk......kkw', 'www......www', '..kkkkkkkk..', '.k........k.'], {'w': 'ffffff', 'k': '1a1014'})
    s.fill('brows', '7a0f18')
    s.fill('body', '2a3550'); s.fill('sheet', 'f8f6ee', noise=2); s.fill('sheet_back', 'f8f6ee', noise=2)
    s.rect('sheet', 'front', 1, 2, 8, 1, '4a5a78', 0); s.rect('sheet', 'front', 1, 4, 5, 1, '9aa0a8', 0)
    for i, y in enumerate(range(6, 18, 2)):                      # A B C D: filled in, corrected in red
        for k in range(4): s.rect('sheet', 'front', 3 + k * 2, y, 1, 1, '23262b' if (i * 7 + 2) % 4 == k else 'c4c8d0', 0)
        s.rect('sheet', 'front', 1, y, 1, 1, '8a8f98', 0); s.rect('sheet', 'front', 11, y, 2, 1, 'd2202c', 0)
    s.art('sheet', 'front', 10, 1, ['rrr', 'r.r', 'r.r', 'rrr'], {'r': 'd2202c'})
    s.art('sheet_back', 'back', 1, 3, ['rr.r.r.rr...', 'r..r.r.r.r..', 'rr.r.r.rr...', 'r..r.r.r.r..', 'rr.rrr.rr...'], {'r': 'd2202c'}); s.stripes('sheet_back', 'c4c8d0', 2, ('back',), False, 10)
    s.fill('clip', 'c9d2da'); s.rect('clip', 'front', 2, 1, 2, 1, '5a606a', 0)
    for a in ('r_arm', 'l_arm'): s.fill(a, '2a3550'); s.stripes(a, '384668', 2); s.fill(a, 'e8c0a0', SIDES, 10, 2); s.fill(a, 'e8c0a0', ('bottom',))
    for l in ('r_leg', 'l_leg'): s.fill(l, '23262e'); s.stripes(l, '2e323c', 2)
    for b in ('r_shoe', 'l_shoe'): s.fill(b, '4a2a18'); s.rect(b, 'front', 0, 2, 5, 1, '1c1008', 0)
    s.fill('pen', 'd2202c'); s.rect('pen', 'front', 1, 3, 1, 12, 'f4f4f0', 0); s.rect('pen', 'back', 1, 3, 1, 12, 'f4f4f0', 0); s.fill('pen_tip', 'c9d2da'); s.fill('pen_tip', 'ff2a36', SIDES, 3, 1); s.fill('pen_tip', 'ff2a36', ('bottom',)); s.fill('pen_cap', '8f1019')
    s.fill('calculator', '3a3e46'); s.rect('calculator', 'front', 1, 1, 3, 2, 'a8c49a', 0)
    for x in (0, 2, 4):
        for y in (4, 6, 8): s.rect('calculator', 'front', x, y, 1, 1, 'f4f4f0' if x < 4 else 'e8602a', 0)
    s.save()


def exam_proctor():
    """Two hours, no phones, no talking, no breathing. The clock is always five minutes fast."""
    s = Boss('exam_proctor', 211)
    s.person('ecc8ac', 'd8a98c', 'a8a29a', '5a6a7a', 'a04a50')
    s.rect('head', 'front', 2, 9, 4, 1, 'a04a50', 2); s.art('head', 'front', 1, 3, ['b....b', '.b..b.'], {'b': '8a847c'})
    s.hair('b0aaa2', 2, 6, 8); s.stripes('hair', '928c84', 2, ('back', 'left', 'right')); s.fill('bun', 'b0aaa2'); s.stripes('bun', '928c84', 2); s.rect('bun', 'front', 0, 2, 3, 1, '7a3a8a', 0)
    s.spectacles('7a3a8a')
    s.fill('pencil', 'f2c21a'); s.fill('pencil', '2a2320', ('front',)); s.fill('pencil', 'e88a9a', ('back',)); s.rect('pencil', 'left', 0, 0, 1, 1, 'e8c9a0', 0)
    s.clothes('8a5a9a', '6a4078', 'd8b8a0', '4a2f1c'); s.stripes('body', '9a6aaa', 2)
    s.art('body', 'front', 2, 0, ['wwww', '.ww.', '.yy.', '....', '.yy.', '....', '....', '.yy.', '....', '.yy.'], {'w': 'f8f4ea', 'y': 'e8c23a'})
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, '8a5a9a'); s.stripes(a, '9a6aaa', 2); s.fill(a, '6a4078', SIDES, 10, 2); s.fill(a, None, ('bottom',))
    s.fill('skirt', '5a5348'); s.stripes('skirt', '6a6254', 2); s.stripes('skirt', '4a4338', 3, SIDES, False)
    s.fill('whistle', 'c9d2da'); s.rect('whistle', 'front', 0, 0, 1, 1, '3a3f46', 0)
    s.fill('clock', 'c2202c')
    for side in ('left', 'right'):
        s.rect('clock', side, 1, 1, 9, 9, 'fbfbf6', 2)
        s.art('clock', side, 1, 1, ['...kkk...', '.k..k..k.', '....k....', 'k...k...k', 'k...krrrk', 'k.......k', '.........', '.k.....k.', '...kkk...'], {'k': '23262b', 'r': 'c2202c'})
    s.fills('bell_r bell_l', 'e8c23a')
    s.fill('papers', 'f6f4ea'); s.stripes('papers', 'c8c4b4', 2, SIDES, False); s.stripes('papers', '9aa0a8', 2, ('top',), False, 1)
    s.save()


def anatomy_professor():
    """Left half: professor. Right half: teaching material."""
    s = Boss('anatomy_professor', 212)
    s.person('dfb290', 'c9956f', '8a8478', '4a6a4a')
    muscle, dark, bone = 'c2453a', '8f2a24', 'ece4cc'
    s.rect('head', 'front', 0, 0, 4, 10, muscle, 8); s.rect('head', 'right', 0, 0, 8, 10, muscle, 8); s.stripes('head', dark, 2, ('right',)); s.rect('head', 'back', 4, 0, 4, 10, muscle, 8)
    s.art('head', 'front', 0, 4, ['.ddd', 'dWkd', '.dd.', '....', '.bbb', '.bbb'], {'d': dark, 'W': 'ffffff', 'k': '1a1a1a', 'b': bone}); s.rect('head', 'front', 2, 8, 1, 2, dark, 0)
    s.hair('8a8478', 2, 6, 8); s.rect('hair', 'right', 0, 0, 8, 10, None); s.rect('hair', 'front', 0, 0, 4, 10, None); s.rect('hair', 'top', 0, 0, 99, 99, None); s.rect('hair', 'back', 4, 0, 4, 10, None)
    s.fill('brain', 'e8a0a8', noise=6); s.stripes('brain', 'c97a86', 2, SIDES + ('top',)); s.rect('brain', 'top', 3, 0, 1, 7, 'a85a68', 0)
    s.spectacles('4a3a24')
    s.clothes('4a6a8a', '3a5470', '4a4238', '2a1d12', 12)
    s.fill('ribs', '5a1f1c')
    for y in range(0, 8, 2): s.rect('ribs', 'front', 0, y, 5, 1, bone, 5); s.rect('ribs', 'right', 0, y, 2, 1, bone, 5)
    s.rect('ribs', 'front', 4, 0, 1, 7, bone, 4); s.art('ribs', 'front', 1, 3, ['rr', 'rr'], {'r': 'e0303a'})
    s.coat('f0ead8', 'c4b998', 18, 6)
    for side in ('front', 'right'): s.rect('r_sleeve', side, 0, 0, 4, 12, None)
    for side in ('left', 'back', 'top', 'bottom'): s.fill('r_sleeve', None, (side,))
    s.fill('r_arm', muscle, noise=8); s.stripes('r_arm', dark, 2); s.fill('r_arm', bone, SIDES, 5, 1); s.fill('r_arm', bone, SIDES, 10, 2); s.fill('r_arm', bone, ('bottom',))
    s.speckle('coat', ['b8584a'], .04)
    for b in ('femur', 'femur_top', 'femur_end'): s.fill(b, bone, noise=5); s.speckle(b, ['cfc4a4'], .2)
    s.fill('apron', '7a4a2a'); s.shade('apron', '5a3418', 9); s.speckle('apron', ['a83a30', '8f2a24'], .14); s.rect('apron', 'front', 1, 2, 2, 3, '5a3418', 2); s.rect('apron', 'front', 5, 1, 1, 4, 'd5dee6', 0)
    s.save()


def clinical_examiner():
    """Station 7: you have five minutes. Did you wash your hands? You did not say that you washed your hands."""
    s = Boss('clinical_examiner', 213)
    s.person('b87a56', 'a06844', '1c1410', '3a2414', '7a3a34')
    s.rect('head', 'front', 2, 8, 4, 1, '7a3a34', 2)
    s.hair('1c1410', 2, 6, 8); s.fill('tail', '1c1410'); s.fill('tail', '35c05a', SIDES, 1, 1)
    s.fills('headset mic', '23262b'); s.fill('mic', 'e0303a', ('front',)); s.shade('hair', '23262b', 1)
    s.clothes('f4f6f8', 'cdd5dd', '2a3a5a', 'f4f4f4', 6)
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, 'f4f6f8', SIDES, 0, 6); s.shade(a, '2f9a6a', 5); s.fill(a, 'f4f6f8', ('top',))
    s.gloves('9fd0ea')
    for b in ('bib', 'bib_back'): s.fill(b, '2fb06a', noise=4); s.shade(b, '1f7a48', 9)
    s.art('bib', 'front', 0, 2, ['..wwwwww.', '......ww.', '.....ww..', '....ww...', '...ww....', '...ww....'], {'w': 'ffffff'}); s.art('bib_back', 'back', 0, 2, ['..wwwwww.', '......ww.', '.....ww..', '....ww...', '...ww....', '...ww....'], {'w': 'ffffff'})
    s.fill('stopwatch', 'c9d2da'); s.art('stopwatch', 'front', 0, 0, ['.k.', 'www', 'wrw', 'www'], {'k': '3a3f46', 'w': 'f8f8f4', 'r': 'e0303a'})
    s.fill('shaft', 'd5dee6'); s.fill('hammer', 'e8602a'); s.stripes('hammer', 'c4480f', 3, SIDES, False); s.fill('hammer', '23262b', SIDES, 3, 1)
    s.fill('board', '8a5a30'); s.fill('sheet', 'fbfbf6', noise=2)
    for side in ('left', 'right'): s.art('sheet', side, 0, 1, ['x.kkkk.', '.......', 'x.kkk..', '.......', 'x.kkkk.', '.......', 'v.kk...'], {'x': 'e0303a', 'k': '8a8f98', 'v': '2f9a5a'})
    s.save()


def head_of_department():
    """BEST BOSS, says the mug. He bought it himself. His office is now."""
    s = Boss('head_of_department', 214)
    s.person('e2a88c', 'c98468', '5a4a3c', '3a4a5a')
    s.rect('head', 'front', 0, 6, 2, 2, 'd98a78', 3); s.rect('head', 'front', 6, 6, 2, 2, 'd98a78', 3); s.art('head', 'front', 2, 2, ['v..v', '.v..'], {'v': 'c96a5a'})
    s.hair('5a4a3c', 0, 5, 7); s.fill('hair', None, ('top',)); s.rect('hair', 'front', 0, 0, 8, 10, None); s.fill('hair', None, SIDES, 0, 1)
    for b in ('moustache', 'brows'): s.fill(b, '5a4a3c'); s.stripes(b, '3f3228', 2, ('front',))
    s.clothes('9fc0e0', '7fa0c4', '2f343e', '15120f'); s.coat('fbfcfd', 'c3ccd5', 18, 4)
    s.fill('shoulders', 'fbfcfd'); s.rect('shoulders', 'front', 4, 0, 4, 3, '9fc0e0', 3); s.shade('shoulders', 'c3ccd5', 2); s.rect('shoulders', 'front', 4, 0, 4, 3, '9fc0e0', 3)
    s.fill('belly', '9fc0e0'); s.rect('belly', 'front', 0, 0, 2, 6, 'fbfcfd', 2); s.rect('belly', 'front', 7, 0, 2, 6, 'fbfcfd', 2); s.fill('belly', 'fbfcfd', ('left', 'right')); s.shade('belly', '3a2414', 5)
    s.fill('tie', '7a1f2c'); s.stripes('tie', 'c9a23a', 3, ('front',), False, 1)
    s.fill('plate', 'e8c23a'); s.rect('plate', 'front', 1, 1, 2, 1, '4a3a10', 0)
    s.fill('dect', '2a2d33'); s.rect('dect', 'front', 0, 0, 3, 2, '8fe08a', 3); s.art('dect', 'front', 0, 3, ['www', 'www', 'grr'], {'w': 'aeb6be', 'g': '35c05a', 'r': 'e0303a'}); s.fill('antenna', '15171b')
    s.fills('mug mug_ear', 'f4f4f0', 3); s.fill('mug', '4a2a14', ('top',)); s.rect('mug_ear', 'left', 0, 1, 1, 1, None)
    for side in ('front', 'left', 'right'): s.art('mug', side, 0, 1, ['r.rr', 'rrrr', '.rr.'], {'r': 'd2202c'})
    s.save()


def riziv_examiner():
    """Article 73, paragraph 2: denied. The wig is reimbursed at 40%."""
    s = Boss('riziv_examiner', 215)
    s.person('d9c8b0', 'bfa98c', '8f887c', '4a5a4a')
    s.rect('head', 'front', 1, 6, 2, 1, 'a8957c', 2); s.rect('head', 'front', 5, 6, 2, 1, 'a8957c', 2); s.fill('hair', None)
    for b in ('wig_top', 'wig_r', 'wig_l', 'wig_back'): s.fill(b, 'eeeae0', noise=4); s.stripes(b, 'c9c3b4', 2, SIDES, False); s.speckle(b, ['ffffff'], .15, SIDES + ('top',))
    s.spectacles('2a2320')
    robe, fold = '5a1420', '7a2430'
    s.clothes(robe, '3f0c14', '1b1518', '0f0c0e'); s.coat(robe, '3f0c14', 19, 0)
    for b in ('yoke', 'gown', 'r_wide', 'l_wide'): s.fill(b, robe); s.stripes(b, fold, 3)
    s.fill('yoke', 'f2efe6', SIDES, 3, 1); s.speckle('yoke', ['1a1a1a'], .1); s.shade('gown', 'f2efe6', 12)
    for b in ('r_wide', 'l_wide'): s.shade(b, 'f2efe6', 6); s.rect(b, 'bottom', 1, 1, 4, 4, 'd9c8b0', 3)
    s.fill('jabot', 'fbfaf4', noise=2); s.stripes('jabot', 'd8d4c6', 2, ('front',), False, 1); s.rect('jabot', 'front', 0, 6, 1, 1, None); s.rect('jabot', 'front', 3, 6, 1, 1, None)
    s.fill('stamp_grip', '8a4a24'); s.shade('stamp_grip', 'b06a3a', 0); s.fill('stamp', '3a2414'); s.shade('stamp', 'd2202c', 2); s.fill('stamp', 'd2202c', ('bottom',)); s.art('stamp', 'bottom', 1, 1, ['w...w', '.w.w.', '..w..', '.w.w.', 'w...w'], {'w': 'f4d0d0'})
    s.fill('binder', '2f6a4a'); s.fill('binder', 'f4f0e2', ('top', 'bottom', 'back')); s.rect('binder', 'front', 0, 1, 3, 3, 'f4f4f0', 2); s.rect('binder', 'left', 2, 2, 5, 3, 'f4f4f0', 2); s.rect('binder', 'left', 3, 3, 3, 1, 'c2202c', 0)
    s.save()


def hoofdgeneesheer():
    """Runs the hospital from the ninth hole. Fore!"""
    s = Boss('hoofdgeneesheer', 216)
    s.person('dba282', 'c58662', 'c9c6be', '3f6f9f'); s.rect('head', 'front', 0, 0, 8, 4, 'e8b898', 2); s.rect('head', 'front', 1, 4, 6, 1, 'c9c6be', 3)
    s.hair('c9c6be', 0, 7, 8); s.rect('hair', 'front', 0, 0, 8, 10, None); s.fill('moustache', 'c9c6be')
    for b in ('flatcap', 'visor'):
        s.fill(b, 'a8352f')
        for side in SIDES + ('top',):
            _, _, w, h = s.face(b, side)
            for y in range(h):
                for x in range(w):
                    if (x % 4 == 0) != (y % 4 == 0): s.rect(b, side, x, y, 1, 1, 'e8d23a', 3)
                    elif x % 4 == 0: s.rect(b, side, x, y, 1, 1, '1f3f6a', 3)
    s.clothes('2f7f5a', '1f5f40', 'e8dcc0', 'f4f4f4'); s.art('body', 'front', 2, 0, ['wwww', '.ww.', '..w.'], {'w': 'fbfbf8'})
    for l in ('r_leg', 'l_leg'):
        for side in SIDES:
            for y in range(10):
                for x in range(4):
                    if x == 1 or y % 4 == 1: s.rect(l, side, x, y, 1, 1, 'a8352f' if x == 1 and y % 4 == 1 else 'c9a878', 3)
        s.fill(l, '6a3a1c', SIDES, 11, 1)
    s.coat('fbfcfd', 'c3ccd5', 16, 4)
    for b in ('shoulder_r', 'shoulder_l'): s.fill(b, 'e8c23a'); s.stripes(b, 'b8901a', 2, SIDES); s.rect(b, 'top', 2, 2, 1, 1, 'ffffff', 0)
    s.fill('bag', '1f4f3a'); s.shade('bag', 'e8dcc0', 2, 2); s.shade('bag', 'e8dcc0', 14); s.rect('bag', 'back', 1, 6, 4, 5, '163a2a', 3); s.fill('bag', '0f1512', ('top',))
    s.fill('irons', None)
    for side in SIDES: s.art('irons', side, 0, 0, ['ss.r', 'ss.r', 's..r', 's..k', 's..k', 's..k'], {'s': 'd5dee6', 'r': 'c2202c', 'k': '8f9aa4'})
    s.fill('medals', None); s.art('medals', 'front', 0, 0, ['r.b.', 'y.y.', 'y.y.'], {'r': 'c2202c', 'b': '2f5fc0', 'y': 'e8c23a'})
    s.fill('club', 'c9d2da'); s.fill('club', '23262b', SIDES, 0, 4); s.fill('club_head', '6a3a1c'); s.fill('club_head', 'd5dee6', ('left',)); s.shade('club_head', 'e8c23a', 1)
    s.fill('glove', 'f8f8fa'); s.shade('glove', 'c9d2da', 0)
    s.save()


def accreditation_inspector():
    """Here to check whether the practice is up to standard. It isn't. There's a form for that."""
    s = Boss('accreditation_inspector', 217)
    s.person('e0b494', 'c8967a', '7a5a34', '4a7a5a'); s.hair('7a5a34', 1, 5, 7); s.rect('head', 'front', 2, 8, 4, 1, '9a5a4a', 2)
    s.fill('dome', 'f4f6f8', noise=3); s.stripes('dome', 'd5dce2', 4); s.rect('dome', 'top', 4, 0, 1, 9, 'c9d2da', 2); s.art('dome', 'front', 2, 1, ['g...g', '.g.g.', '..g..'], {'g': '2f9a5a'}); s.fill('brim', 'f4f6f8'); s.shade('brim', 'd5dce2', 0)
    s.spectacles('23262b')
    s.clothes('8fb0d0', '6f90b4', '3a3f4a', '5a4a24'); s.fill('vest', 'f07a1a', noise=4); s.fill('vest', 'e8ecee', SIDES, 4, 1); s.fill('vest', 'f2e14a', SIDES, 3, 1); s.fill('vest', 'e8ecee', SIDES, 9, 1); s.fill('vest', 'f2e14a', SIDES, 8, 1)
    s.rect('vest', 'front', 4, 0, 1, 12, 'a84f0a', 2); s.art('vest', 'back', 2, 5, ['kkkkk', 'k.k.k', 'kkkkk'], {'k': '4a2408'})
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, '8fb0d0'); s.fill(a, None, ('bottom',)); s.shade(a, '6f90b4', 11)
    for b in ('tape_1', 'tape_2', 'tape_end'):
        for side in SIDES + ('top', 'bottom'):
            _, _, w, h = s.face(b, side)
            for y in range(h):
                for x in range(w): s.rect(b, side, x, y, 1, 1, 'e0303a' if (x + y) // 2 % 2 else 'fbfbf8', 3)
        if b != 'tape_end': s.fill(b, None, ('top', 'bottom'))
    s.fill('roll', 'e0303a')
    for side in ('left', 'right'): s.rect('roll', side, 2, 2, 2, 2, '3a2a1a', 0); s.rect('roll', side, 1, 1, 4, 1, 'fbfbf8', 2)
    s.stripes('roll', 'fbfbf8', 2, ('front', 'back', 'top'))
    s.fill('board', '2a5fa0'); s.fill('sheet', 'fbfbf6', noise=2)
    for side in ('left', 'right'):
        for y in range(1, 13, 2): s.rect('sheet', side, 0, y, 1, 1, 'e0303a', 0); s.rect('sheet', side, 2, y, s.rnd.choice((3, 4)), 1, '8a8f98', 2)
    s.save()


def chairman():
    """Never met a patient. Owns eleven of them."""
    s = Boss('chairman', 218)
    s.person('f0c4ac', 'dca088', 'f0f0ec', '3a5a7a', 'a85a50'); s.rect('head', 'front', 0, 7, 2, 2, 'e89a8a', 3); s.rect('head', 'front', 6, 7, 2, 2, 'e89a8a', 3)
    s.hair('f0f0ec', 1, 7, 8); s.fill('moustache', 'f8f8f4', noise=3); s.rect('moustache', 'front', 4, 1, 1, 1, None); s.rect('moustache', 'front', 0, 0, 1, 1, None); s.rect('moustache', 'front', 8, 0, 1, 1, None)
    s.fills('hat brim', '17171c', 3); s.stripes('hat', '24242c', 3); s.fill('hat', 'b0202c', SIDES, 7, 2); s.rect('hat', 'top', 0, 0, 8, 8, '24242c', 3)
    s.fill('monocle', None); s.art('monocle', 'front', 0, 0, ['yyyy', 'y..y', 'y..y', 'yyyy'], {'y': 'e8c23a'})
    s.clothes('17171c', '0c0c10', '4a4a54', '0c0c10'); s.stripes('r_leg', '5f5f6a', 2); s.stripes('l_leg', '5f5f6a', 2); s.coat('17171c', '2c2c36', 12, 4)
    s.fill('vest', 'b0202c'); s.stripes('vest', '8a1420', 3, ('front',)); s.rect('vest', 'front', 3, 0, 2, 2, 'fbfbf8', 0); s.art('vest', 'front', 0, 3, ['...y....', '.......y', '...yyyy.', 'yyy.....'], {'y': 'e8c23a'}); s.rect('vest', 'front', 3, 7, 1, 1, 'e8c23a', 0)
    s.fill('bow', 'fbfbf8'); s.rect('bow', 'front', 2, 0, 1, 3, 'c9c9c4', 0); s.rect('bow', 'front', 1, 0, 1, 1, None); s.rect('bow', 'front', 3, 0, 1, 1, None); s.rect('bow', 'front', 1, 2, 1, 1, None); s.rect('bow', 'front', 3, 2, 1, 1, None)
    s.fills('tail_r tail_l', '17171c'); s.fill('tail_r', 'b0202c', ('front',)); s.fill('tail_l', 'b0202c', ('front',))
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, 'fbfbf8', SIDES, 10, 1)
    for a in ('r_arm', 'l_arm', 'r_sleeve', 'l_sleeve'): s.fill(a, 'fbfbf8', SIDES, 11, 1); s.fill(a, 'fbfbf8', ('bottom',))
    s.fill('chart', 'fbfbf8', noise=2); s.fill('chart', '6a4a2a', ('left', 'right', 'top', 'bottom', 'front')); s.art('chart', 'back', 0, 0, ['kkkkkkkkkkkkkk', 'k............k', 'k.r..........k', 'k.rr.........k', 'k..rr..r.....k', 'k...rrrrr....k', 'k....r..rr...k', 'k........rr.rk', 'k.........rrrk', 'k..........rrk', 'kkkkkkkkkkkkkk'], {'k': '6a4a2a', 'r': 'e0303a'})
    s.fill('cane', '2a1a10'); s.fill('knob', 'e8c23a'); s.rect('knob', 'front', 0, 0, 1, 1, 'fff2b0', 0)
    s.fill('case', 'e8c23a', noise=6); s.shade('case', 'b8901a', 3); s.shade('case', 'b8901a', 7); s.rect('case', 'left', 5, 3, 2, 2, '5a4408', 0); s.rect('case', 'left', 1, 0, 1, 2, 'fff2b0', 0)
    s.save()


def controlearts():
    """You prescribed ONE antibiotic too many. He has the receipt. He has all the receipts."""
    s = Boss('controlearts', 219)
    s.person('c9a78c', 'ae8a6e', '3a2f28', '6a6a3a'); s.rect('head', 'front', 0, 7, 8, 3, 'a88a74', 5); s.rect('head', 'front', 2, 9, 4, 1, '6a4a40', 2); s.rect('head', 'front', 0, 0, 8, 4, '9a7c66', 3)
    s.hair('3a2f28', 0, 6, 8); s.rect('hair', 'front', 0, 0, 8, 10, None)
    s.fills('crown brim', '5a4a38', 4); s.fill('crown', '1f1a16', SIDES, 2, 2); s.rect('crown', 'top', 3, 1, 2, 6, '4a3c2c', 3)
    s.clothes('f0ece0', 'cfc9b8', '3a3f4a', '1a1512'); s.art('body', 'front', 3, 0, ['rr', 'rr', 'rr', 'rr', 'rr', 'rr'], {'r': '2f4f8a'})
    trench, dark = 'b89a68', '8f7448'
    s.coat(trench, dark, 11, 2); s.fills('collar_r collar_l skirt', trench); s.stripes('skirt', 'a88a5a', 4); s.shade('skirt', dark, 8); s.rect('skirt', 'front', 5, 0, 1, 9, dark, 2)
    for b in ('collar_r', 'collar_l'): s.shade(b, dark, 0)
    s.art('coat', 'front', 0, 3, ['k......k', '........', '........', 'k......k'], {'k': '4a3a20'})
    s.fill('belt', '6a5230'); s.rect('belt', 'front', 3, 0, 3, 2, 'd5b23a', 0); s.rect('belt', 'front', 4, 0, 1, 2, '6a5230', 0)
    for a in ('r_sleeve', 'l_sleeve'): s.shade(a, '6a5230', 9)
    s.fill('handle', '3a2414'); s.fill('lens', None)
    for side in ('front', 'back'): s.art('lens', side, 0, 0, ['.yyyyy.', 'yggggGy', 'ygggGgy', 'yggGggy', 'yggggGy', 'ygggGgy', 'yGggggy', '.yyyyy.'], {'y': 'd5b23a', 'g': 'bfe4f4', 'G': 'ffffff'})
    for b in ('receipt', 'receipt_end'):
        s.fill(b, 'fbfbf6', noise=2)
        for side in ('front', 'back'):
            for y in range(1, 12, 2): s.rect(b, side, 0, y, s.rnd.choice((2, 3)), 1, '8a8f98', 2); s.rect(b, side, 4, y, 1, 1, '2f4f8a', 2)
        s.rect(b, 'front', 1, 5, 3, 1, 'e0303a', 0)
    s.save()


def statistician():
    """Knows exactly how likely you are to pass. p = 0.051 is printed on the back: not significant, so they'll run it again."""
    s = Boss('statistician', 220)
    s.person('e2bfa2', 'c89c7e', '9a9488', '3f7a5a', '9a5a4a')
    s.hair('9a9488', 2, 7, 8); s.stripes('hair', '7d776c', 2, ('back', 'left', 'right')); s.fill('goatee', '9a9488', noise=4)
    for b, c, hi in (('curve_1', '6ab4e8', 'a8d6f6'), ('curve_2', '3f7fd0', '6aa2e4'), ('curve_3', '2f5fb8', '4f82d4'), ('curve_4', 'd2303a', 'f0606a')):
        s.fill(b, c, noise=3); s.fill(b, hi, ('top',), noise=3)
        for side in ('front', 'back'):
            _, _, w, h = s.face(b, side); s.rect(b, side, 0, 0, w, 1, hi, 2)
            for x in range(0, w, 2): s.rect(b, side, x, 0, 1, h, hi, 2)                                          # the bars of the histogram
    s.fill('glasses', None); s.art('glasses', 'front', 0, 0, ['kkkkkkkkk', 'kw.k.kw.k', 'k..k.k..k', 'kkkk.kkkk'], {'k': '1a1a1e', 'w': 'd8f0ff'})
    for side in ('left', 'right'): s.rect('glasses', side, 0, 0, 1, 4, '1a1a1e', 0)
    s.clothes('f4f4ee', 'd4d4cc', '5a4a3a', '2a1c12')
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, '6a5a3e'); s.stripes(a, '7d6c4c', 3); s.fill(a, '8a4a2a', ('back',), 4, 4); s.fill(a, 'f4f4ee', SIDES, 11, 1)
    s.fill('vest', 'f6f2de', noise=3)                                                                          # a scatter plot, knitted
    s.stripes('vest', 'dcd6bc', 3, SIDES); s.stripes('vest', 'dcd6bc', 3, SIDES, vertical=False)
    s.art('vest', 'front', 0, 3, ['k......br', 'k....b.r.', 'k.b...rb.', 'k...br...', 'k..br..b.', 'kb.r.b...', 'k.r.b....', 'kkkkkkkkk'], {'k': '2a2a30', 'b': '2f6fd0', 'r': 'e0303a'})
    s.fill('bow', 'd2303a'); s.art('bow', 'front', 0, 0, ['r.k.r', 'rrkrr', 'r.k.r'], {'r': 'd2303a', 'k': '8a1420'})
    for x, y in ((1, 0), (3, 0), (1, 2), (3, 2)): s.rect('bow', 'front', x, y, 1, 1, None)
    for b in ('jacket_r', 'jacket_l'): s.fill(b, '6a5a3e'); s.stripes(b, '7d6c4c', 3); s.shade(b, '54472f', 16)
    s.art('jacket_l', 'front', 0, 4, ['rgb', 'kkk'], {'r': 'e0303a', 'g': '2f9a4a', 'b': '2f6fd0', 'k': '3a3020'})     # three colours of pen
    for b in ('printout', 'printout_end'):
        s.fill(b, 'fbfbf6', noise=2)
        for side in ('front', 'back'):
            _, _, w, h = s.face(b, side)
            for y in range(1, h, 2): s.rect(b, side, 0, y, w, 1, 'dcefdc', 2)
            for y in range(0, h, 2): s.rect(b, side, 0, y, 1, 1, 'b0b0a8', 0); s.rect(b, side, w - 1, y, 1, 1, 'b0b0a8', 0)
    s.art('printout', 'back', 1, 2, ['....k.....', '...kkk....', '..kkkkk...', 'kkkkkkkkkk'], {'k': '2f6fd0'})
    s.rect('printout', 'back', 1, 7, 10, 11, 'fbfbf6', 2)
    s.art('printout', 'back', 0, 8, ['..kkk......', '..k.k..kkk.', '..kkk......', '..k....kkk.', '..k........', '..rrr.rrr.r', '..r.r.r...r', '..r.r.rrr.r', '..r.r...r.r', 'r.rrr.rrr.r'], {'k': '2a2a30', 'r': 'e0303a'})
    s.fill('stick', '3a2414')
    s.fill('die', 'fbfbf8', noise=2)
    pips = {'front': ((3, 3),), 'back': ((1, 1), (5, 1), (1, 3), (5, 3), (1, 5), (5, 5)), 'right': ((1, 1), (5, 5)), 'left': ((1, 1), (5, 1), (3, 3), (1, 5), (5, 5)),
            'top': ((1, 1), (3, 3), (5, 5)), 'bottom': ((1, 1), (5, 1), (1, 5), (5, 5))}
    for side, ps in pips.items():
        for x, y in ps: s.rect('die', side, x, y, 1, 1, 'e0303a' if side == 'front' else '1a1a1e', 0)
    s.fill('calculator', '2a2c34', noise=3)
    s.art('calculator', 'left', 1, 1, ['ggggggg', 'g.kk.kk', 'ggggggg', '.......', 'w.w.w.r', '.......', 'w.w.w.o', '.......', 'w.w.w.o', '.......', 'w.w.w.o'], {'g': 'a8c890', 'k': '2a3a20', '.': '2a2c34', 'w': 'e8e8ec', 'r': 'e0303a', 'o': 'f08a2a'})
    s.save()


# ───────────────────────────── PhD ─────────────────────────────

def reviewer_2():
    """Anonymous, but everybody knows. Three pages of comments, two of them about citing Reviewer 2."""
    s = Boss('reviewer_2', 221)
    s.fills('head r_arm l_arm', '9a8a7c'); s.fill('bag', 'c79a62', noise=4); s.stripes('bag', 'b58850', 4); s.shade('bag', 'a87a44', 11)
    s.art('bag', 'front', 0, 1, ['...kkkk...', '..kk..kk..', '......kk..', '.....kk...', '....kk....', '..........', '....kk....'], {'k': '6a4420'})
    s.rect('bag', 'front', 1, 3, 2, 2, '140f0c', 0); s.rect('bag', 'front', 8, 3, 1, 2, '140f0c', 0); s.rect('bag', 'front', 7, 3, 2, 2, '140f0c', 0); s.rect('bag', 'front', 2, 3, 1, 1, 'ff4a3a', 0); s.rect('bag', 'front', 7, 3, 1, 1, 'ff4a3a', 0)
    s.art('bag', 'front', 2, 8, ['.rrrr.', 'r....r'], {'r': 'c2202c'})
    s.art('bag', 'back', 2, 3, ['rr..rr', 'r.r..r', 'rr..rr', 'r.r.r.', 'r.r.rr'], {'r': 'c2202c'}); s.fill('bag_top', 'c79a62'); s.stripes('bag_top', 'a87a44', 2)
    s.clothes('2a2d33', '1b1d22', '23262b', '101114'); s.coat('3a3f4a', '23262b', 19, 0); s.stripes('coat', '444a56', 3, SIDES); s.rect('coat', 'front', 4, 0, 1, 19, '1b1d22', 2); s.fill('hood', '3a3f4a'); s.shade('hood', '23262b', 3)
    s.rect('coat', 'front', 1, 11, 6, 3, '2e323c', 2)
    s.fill('pen', 'd2202c'); s.shade('pen', '8a141e', 8); s.fill('pen', '8a141e', ('top',)); s.fill('pen', 'c9d2da', SIDES, 9, 1); s.fill('pen', 'c9d2da', SIDES, 22, 2); s.fill('pen_tip', 'c9d2da'); s.fill('pen_tip', 'ff2a2a', SIDES, 2, 1); s.fill('pen_clip', 'e8c23a')
    s.fill('manuscript', 'fbfbf6', noise=2); s.stripes('manuscript', '9aa0a8', 2, ('left', 'right'), False, 1)
    for side in ('left', 'right'):
        s.art('manuscript', side, 0, 1, ['r......r', '.r....r.', '..r..r..', '...rr...', '...rr...', '..r..r..', '.r....r.', 'r......r'], {'r': 'e0202c'}); s.speckle('manuscript', ['e0202c'], .1, (side,))
    s.save()


def promotor():
    """Will read your draft this weekend. Has been saying so since 2019."""
    s = Boss('promotor', 222)
    s.person('e6bfa0', 'd29f80', '9a8a72', '5a6a4a'); s.rect('head', 'front', 1, 6, 2, 1, 'b08a90', 2); s.rect('head', 'front', 5, 6, 2, 1, 'b08a90', 2)
    s.hair('b8a88c', 1, 6, 8)
    for b in ('tuft_r', 'tuft_l', 'beard'): s.fill(b, 'b8a88c', noise=6); s.speckle(b, ['d8ccb4', '9a8a6e'], .3)
    s.rect('beard', 'front', 2, 1, 4, 1, '8a4f44', 0); s.spectacles('6a4a2a')
    s.clothes('f0ece0', 'cfc9b8', '6a5a44', 'd8c9a8'); s.fill('r_leg', 'e8e8f0', SIDES, 9, 1); s.fill('l_leg', 'e8e8f0', SIDES, 9, 1)
    s.coat('9a5a2c', '7a421c', 13, 2)
    for b in ('coat', 'r_sleeve', 'l_sleeve'): s.speckle(b, ['b06a38', '84481f'], .3)
    for a in ('r_sleeve', 'l_sleeve'): s.rect(a, 'back', 0, 4, 4, 3, '4a3a24', 2); s.fill(a, '7a421c', SIDES, 11, 1)
    s.fill('scarf', '3a6a5a'); s.stripes('scarf', 'd8c04a', 4); s.rect('scarf', 'front', 6, 0, 3, 3, '2f5a4a', 3)
    s.fill('mug', '2f6fa0'); s.fill('mug', '3a2010', ('top',)); s.art('mug', 'front', 0, 1, ['w..w', 'w..w', '.ww.'], {'w': 'ffffff'}); s.shade('mug', '1f5078', 4)
    for b, c in (('thesis_1', '2f7f5a'), ('thesis_2', 'b0302c'), ('thesis_3', '2f4f9a')): s.fill(b, 'f4f0e2'); s.fill(b, c, ('top', 'bottom', 'left')); s.rect(b, 'top', 1, 2, 4, 1, 'f4f0e2', 0); s.rect(b, 'front', 5, 0, 1, 2, c, 0)
    s.save()


def co_promotor():
    """At a congress in Honolulu. Then Lisbon. Then Honolulu again. Joins the defense straight from the airport."""
    s = Boss('co_promotor', 223)
    s.person('d99a72', 'c27e58', '4a3420', '3a2414'); s.rect('head', 'front', 0, 7, 8, 1, 'e07a5a', 3); s.rect('head', 'front', 2, 8, 4, 1, 'ffffff', 0); s.hair('4a3420', 1, 5, 7)
    s.fill('cap', 'f4f4f0'); s.fill('visor', '2f9ac0'); s.art('cap', 'front', 3, 0, ['bbb', 'b.b', 'bbb'], {'b': '2f9ac0'})
    s.spectacles('15171b', '2a2f3a'); s.fill('glasses', '15171b', ('left', 'right', 'top', 'bottom')); s.rect('glasses', 'front', 1, 1, 1, 1, 'ff9a5a', 0); s.rect('glasses', 'front', 5, 1, 1, 1, 'ff9a5a', 0)
    s.clothes('1fa0a8', '147a84', 'e8dcbc', 'c98a4a', 6)
    for b in ('body', 'r_sleeve', 'l_sleeve'):
        if b != 'body': s.fill(b, '1fa0a8', SIDES, 0, 6); s.fill(b, '1fa0a8', ('top',))
        for side in SIDES:
            _, _, w, h = s.face(b, side)
            for _ in range(5 if b == 'body' else 2):
                x, y = s.rnd.randrange(max(1, w - 2)), s.rnd.randrange((h if b == 'body' else 6) - 2); c = s.rnd.choice(('ff6a8a', 'ffd23a', 'f4f4f0'))
                s.art(b, side, x, y, ['.c.', 'cyc', '.c.'], {'c': c, 'y': 'f28a1a'})
    s.fill('r_leg', 'd99a72', SIDES, 6, 4); s.fill('l_leg', 'd99a72', SIDES, 6, 4); s.fill('r_leg', 'f4f4f0', SIDES, 9, 1); s.fill('l_leg', 'f4f4f0', SIDES, 9, 1)
    s.fill('pillow', '5a4a9a', noise=4); s.shade('pillow', '4a3a84', 2); s.rect('pillow', 'front', 5, 0, 2, 3, None); s.rect('pillow', 'top', 4, 6, 4, 5, None)
    for b, c in (('pass_1', 'e0303a'), ('pass_2', '2f9a5a'), ('pass_3', 'e8a21a')): s.fill(b, 'fbfbf8', noise=2); s.rect(b, 'front', 0, 0, 3, 2, c, 2); s.rect(b, 'front', 0, 3, 2, 1, '6a707a', 0)
    s.fill('trolley', '2f3f6a'); s.stripes('trolley', '3f5284', 2, ('left', 'right')); s.speckle('trolley', ['e0303a', 'f2d23a', '35c05a', 'f4f4f0'], .1, ('left', 'right', 'back')); s.shade('trolley', '15171b', 8)
    s.fill('trolley_grip', None); s.fill('trolley_grip', 'aeb6be', ('top', 'front', 'back'))
    for side in ('left', 'right'): s.art('trolley_grip', side, 0, 0, ['sssss', 's...s', 's...s', 's...s'], {'s': 'aeb6be'})
    s.fill('phone', '15171b'); s.rect('phone', 'front', 0, 0, 3, 4, '8fd0f0', 3)
    s.save()


def external_jury_member():
    """The only person on earth who read the whole thesis. Has 143 questions. Starts on page 4."""
    s = Boss('external_jury_member', 224)
    s.person('d8b498', 'bd937a', 'd8d4c8', '3f5f3f'); s.rect('head', 'front', 2, 9, 4, 1, '8a5a50', 0); s.art('head', 'front', 0, 7, ['d......d', '.d....d.'], {'d': 'bd937a'})
    s.hair('d8d4c8', 1, 7, 9); s.stripes('hair', 'b8b4a8', 2, ('back', 'left', 'right')); s.fill('brows', 'd8d4c8'); s.stripes('brows', 'b8b4a8', 2, ('front',)); s.rect('brows', 'front', 4, 1, 1, 1, None); s.rect('brows', 'front', 3, 1, 1, 1, None)
    s.fill('beret', '1b2a5a', noise=4); s.shade('beret', '2f4484', 2); s.fill('pom', 'e8c23a'); s.spectacles('c79a1a')
    s.clothes('f4f4f0', 'd4d4cc', '1a1a20', '0c0c10'); s.coat('15151b', '24242e', 19, 0)
    for b in ('yoke', 'gown', 'r_wide', 'l_wide'): s.fill(b, '15151b'); s.stripes(b, '262630', 3)
    s.rect('gown', 'front', 3, 0, 1, 13, '1b3f8a', 3); s.rect('gown', 'front', 7, 0, 1, 13, '1b3f8a', 3)
    for b in ('r_wide', 'l_wide'): s.shade(b, '1b3f8a', 5, 2); s.rect(b, 'bottom', 1, 1, 4, 4, 'd8b498', 3)
    s.fill('bef', 'fbfbf8', noise=2); s.rect('bef', 'front', 1, 1, 1, 5, 'd4d4cc', 0)
    s.fill('sash', '1b3f8a'); s.shade('sash', 'f4f4f0', 12, 2); s.speckle('sash', ['1a1a1a'], .06, ('front', 'back', 'left', 'right'))
    s.fill('thesis', '7a2f6a'); s.fill('thesis', 'f4f0e2', ('top', 'bottom', 'front')); s.rect('thesis', 'left', 2, 2, 5, 1, 'e8c23a', 0); s.rect('thesis', 'left', 3, 4, 3, 1, 'e8c23a', 0)
    s.fill('tabs', None)
    for side in ('front', 'top'):
        _, _, w, h = s.face('tabs', side)
        for i in range(h): s.rect('tabs', side, 0, i, w, 1, ('ffe04a', '5fd07a', 'ff8ab0', '6ab8ff', 'ffa04a')[i % 5], 3) if i % 4 != 3 else None
    for side in ('left', 'right'):
        for y in range(11):
            if y % 4 != 3: s.rect('tabs', side, 0 if side == 'left' else 8, y, 1, 1, ('ffe04a', '5fd07a', 'ff8ab0', '6ab8ff', 'ffa04a')[y % 5], 3)
    s.save()


def feestvarken():
    """The birthday kid. In Flanders that is the party pig, and this one took it literally."""
    s = Boss('feestvarken', 227)
    s.person('f4b6b0', 'e88f92', 'c98a5a', '2a5a9a', 'a83a4a')
    s.art('nose', 'front', 0, 0, ['pppp', 'pkkp', 'pppp'], {'p': 'f08f9c', 'k': '7a2a3a'}); s.art('nose', 'front', 0, 1, ['kppk'], {'k': '7a2a3a', 'p': 'f08f9c'})
    s.rect('head', 'front', 0, 6, 1, 2, 'e8707c', 3); s.rect('head', 'front', 7, 6, 1, 2, 'e8707c', 3)
    s.fills('ear_r ear_l', 'f08f9c')
    s.fill('cake_mouth', 'fff4e8', noise=3); s.speckle('cake_mouth', ['7a4424', 'e0303a'], .35)
    for b, c in (('hat_1', '3f7fe0'), ('hat_2', 'f2d23a'), ('hat_3', 'e0303a')): s.fill(b, c); s.speckle(b, ['ffffff'], .15)
    s.fill('pompom', 'ffffff', noise=12)
    s.clothes('62c4e8', '3f9cc4', '3a5a9a', 'e0303a', 5); s.stripes('body', 'ffffff', 3, vertical=False)
    for b in ('belly', 'belly_side'): s.fill(b, '62c4e8'); s.stripes(b, 'ffffff', 3, vertical=False)
    s.speckle('belly', ['7a4424', 'fff4c8'], .08)
    s.fill('sash', 'e84a9a')
    for side in ('top', 'bottom'): s.fill('sash', None, (side,))
    s.art('sash', 'front', 2, 0, ['y..y.yy.y', 'yy.y.yy.y', 'y.yy.y.yy'], {'y': 'ffe680'})
    s.fill('plate', 'f4f6f8', noise=2); s.fill('cake', '7a4424'); s.fill('cake', 'fff0f4', ('top',)); s.shade('cake', 'fff0f4', 0); s.speckle('cake', ['e0303a', 'f2d23a', '3f7fe0'], .2, ('top',))
    for b, c in (('candle_1', 'e0303a'), ('candle_2', '3f7fe0')): s.fill(b, c); s.shade(b, 'ffd040', 0); s.fill(b, 'ffd040', ('top',))
    s.fill('string', 'e8e8e8'); s.fill('balloon', 'e0303a', noise=3); s.rect('balloon', 'front', 1, 1, 2, 2, 'ff9aa0', 0); s.rect('balloon', 'right', 4, 1, 2, 2, 'ff9aa0', 0)
    s.save()


def bomma_germaine():
    """She has been dead since 1987, but she has never been to the rusthuis."""
    s = Boss('bomma_germaine', 228)
    s.person('b8d4dc', '94b4c0', 'e4ecf0', '7ff0ff', '5a7a8a')
    for x, y in ((1, 6), (6, 6), (0, 8), (7, 8)): s.rect('head', 'front', x, y, 1, 1, '88a8b4', 0)              # wrinkles
    s.hair('dfe8ec', 2, 6, 9); s.fill('bun', 'dfe8ec', noise=10); s.stripes('bun', 'b4c4cc', 2)
    s.fill('curlers', 'e89ab8'); s.stripes('curlers', 'f8d0e0', 2); s.stripes('curlers', 'c87898', 3, ('top',))
    s.spectacles('8a6a3a')
    s.clothes('d4dce8', 'a8b4c8', 'b8d4dc', '94b4c0', 12); s.fill('r_leg', None); s.fill('l_leg', None)          # a ghost has no legs
    s.fill('shawl', '6a4a8a'); s.stripes('shawl', '8a6aac', 2, vertical=False); s.speckle('shawl', ['e8d8f0'], .1); s.fill('shawl_tip', '6a4a8a'); s.stripes('shawl_tip', '8a6aac', 2, vertical=False)
    s.fill('gown', 'd4dce8'); s.speckle('gown', ['e89ab8', '9ac8a0'], .1); s.shade('gown', 'a8c0d4', 9); s.shade('gown', '8ab0c8', 11, 2)
    for side in SIDES:                                                                                          # torn at the bottom
        _, _, w, _ = s.face('gown', side)
        for x in range(0, w, 2): s.rect('gown', side, x, 12 - s.rnd.randint(0, 2), 1, 3, None)
    s.fill('gown', None, ('bottom',))
    s.fill('apron', 'f4efe0'); s.stripes('apron', 'd06a6a', 3, ('front',)); s.speckle('apron', ['8a4a24', 'c8a060'], .12, ('front',))
    s.fill('pin', 'c89a5c', noise=8); s.fills('grip_f grip_b', '8a5a30')
    s.fill('slipper', 'b04a5a'); s.stripes('slipper', 'd87a88', 2); s.fill('slipper', 'f0d8c0', ('top',))
    s.save()


if __name__ == '__main__':
    for paint in (hypochondriac, drunk_student, chief_resident, angry_mother, head_nurse_godelieve, big_pharma_rep,
                  medical_director, professor_boulpaep, professor_boron, anatomy_skeleton,
                  private_clinic_ceo, burns_unit_head, closed_ward_nurse, decompression_chamber, big_pharma_ceo, minister_of_health, number_743, ships_cook, clerk_loket_4, barrier, giscorrectie, landlord, bingo_caller, kerstman, feestvarken, bomma_germaine,
                  exam_proctor, anatomy_professor, clinical_examiner, head_of_department, riziv_examiner, hoofdgeneesheer,
                  accreditation_inspector, chairman, controlearts, statistician,
                  reviewer_2, promotor, co_promotor, external_jury_member): paint()
