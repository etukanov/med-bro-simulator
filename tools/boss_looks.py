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


def magere_hein():
    """The Grim Reaper on palliative care duty: robe, scythe, toe tags. Always on time."""
    s = Boss('magere_hein', 110)
    robe, fold, dark = '1a1a22', '292935', '0c0c11'
    s.fill('head', 'dcd6c2', noise=6)
    s.art('head', 'front', 0, 0, ['........', '........', '........', '.kkk.kkk', '.kEk.kEk', '.kkk.kkk', '....k...', '........', 'dkdkdkdk', 'kdkdkdkd'], {'k': '14110f', 'E': '7ff0ff', 'd': 'b8b09a'})
    s.art('head', 'front', 0, 3, ['kkk..kkk', 'kEk..kEk', 'kkk..kkk', '...kk...'], {'k': '14110f', 'E': '7ff0ff'}); s.rect('head', 'front', 3, 3, 2, 3, 'dcd6c2', 3)
    for b in 'hood hood_brim hood_side_r hood_side_l hood_tip mantle robe robe_low r_wide l_wide'.split():
        s.fill(b, robe, noise=4); s.stripes(b, fold, 3)
    s.rect('hood', 'front', 1, 1, 9, 11, None); s.rect('hood', 'bottom', 0, 0, 99, 99, None); s.shade('hood_brim', fold, 2)
    s.fill('hood_side_r', dark, ('left',)); s.fill('hood_side_l', dark, ('right',)); s.fill('hood_brim', dark, ('bottom',))
    s.fill('body', robe)
    for side in SIDES:                                                                                             # frayed hem
        _, _, w, h = s.face('robe_low', side)
        for x in range(w): s.rect('robe_low', side, x, h - s.rnd.choice((0, 1, 1, 2, 3)), 1, 3, None)
        _, _, w, h = s.face('r_wide', side)
        for b in ('r_wide', 'l_wide'):
            for x in range(w): s.rect(b, side, x, h - s.rnd.choice((0, 1, 2)), 1, 2, None)
    s.fill('robe_low', None, ('bottom',)); s.fill('r_wide', dark, ('bottom',)); s.fill('l_wide', dark, ('bottom',))
    for a in ('r_arm', 'l_arm'): s.fill(a, 'dcd6c2', noise=6); s.stripes(a, 'a8a08a', 2, vertical=False)
    s.fill('rope', '9a8660'); s.stripes('rope', '75643f', 2)
    for b in ('tag_1', 'tag_2'): s.fill(b, 'e8d9b0'); s.rect(b, 'front', 1, 0, 1, 1, '5a4a2a', 0); s.rect(b, 'front', 0, 2, 3, 1, '6a5f4a', 0)
    s.fill('snath', '5a4028'); s.stripes('snath', '3f2c1a', 5, vertical=False); s.fill('grip', '5a4028')
    for b in ('blade_1', 'blade_2', 'blade_3'):
        s.fill(b, 'aeb9c6', noise=6)
        h = s.boxes[b][3]
        for side in ('left', 'right'): s.rect(b, side, 0, h - 1, 9, 1, 'f0f8ff', 0); s.rect(b, side, 0, 0, 9, 1, '6f7a88', 3)
        s.fill(b, 'f0f8ff', ('bottom',), noise=0)
    s.save()


if __name__ == '__main__':
    for paint in (hypochondriac, drunk_student, chief_resident, angry_mother, head_nurse_godelieve, big_pharma_rep,
                  medical_director, professor_boulpaep, professor_boron, magere_hein): paint()
