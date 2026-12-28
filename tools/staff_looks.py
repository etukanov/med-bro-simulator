#!/usr/bin/env python3
"""Paints the outfits of the hospital staff: assets/hospimc/textures/entity/staff/<look>.png (128x128).

The boxes are those of client/staff/StaffModel.java; change them together. A look leaves the boxes it doesn't use
transparent. Run: python3 tools/staff_looks.py
"""
import os, random, sys
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/hospimc/textures/entity/staff')

# name: (u, v, width, height, depth)
BOXES = {
    'head': (0, 0, 8, 10, 8), 'hair': (32, 0, 8, 10, 8), 'nose': (24, 0, 2, 4, 2), 'glasses': (64, 0, 9, 3, 1),
    'bun': (64, 4, 4, 4, 3), 'beard': (78, 4, 6, 5, 2), 'cap': (64, 12, 9, 3, 9), 'lamp': (94, 4, 3, 3, 2),
    'phone': (104, 0, 1, 3, 3), 'mic': (112, 0, 1, 1, 5), 'body': (0, 24, 8, 12, 6), 'coat': (28, 24, 8, 19, 6),
    'apron': (56, 24, 8, 17, 6), 'badge': (84, 24, 2, 3, 1), 'pack': (96, 24, 8, 11, 4), 'r_arm': (0, 50, 4, 12, 4), 'r_sleeve': (16, 50, 4, 12, 4),
    'l_arm': (32, 50, 4, 12, 4), 'l_sleeve': (48, 50, 4, 12, 4), 'r_leg': (64, 50, 4, 12, 4), 'l_leg': (80, 50, 4, 12, 4),
    'visor': (0, 68, 9, 1, 4),
}
SIDES = ('right', 'front', 'left', 'back')


def rgb(c): return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))


class Skin:
    def __init__(self, seed):
        self.im = Image.new('RGBA', (128, 128))
        self.rnd = random.Random(seed)

    @staticmethod
    def face(box, side):
        u, v, w, h, d = BOXES[box]
        return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
                'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}[side]

    def rect(self, box, side, x, y, w, h, color, noise=5):
        """Part of one side; color None erases. x and y count from the side's top left, seen from outside."""
        fx, fy, fw, fh = self.face(box, side)
        for j in range(max(0, y), min(fh, y + h)):
            for i in range(max(0, x), min(fw, x + w)):
                if color is None:
                    self.im.putpixel((fx + i, fy + j), (0, 0, 0, 0))
                    continue
                n = self.rnd.randint(-noise, noise)
                self.im.putpixel((fx + i, fy + j), tuple(max(0, min(255, c + n)) for c in rgb(color)) + (255,))

    def fill(self, box, color, sides=SIDES + ('top', 'bottom'), y=0, h=99, noise=5):
        for s in sides: self.rect(box, s, 0, y if s in SIDES else 0, 99, h if s in SIDES else 99, color, noise)

    def art(self, box, side, x, y, rows, colors):
        """Pixel art: one letter per pixel, '.' leaves what is there."""
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != '.': self.rect(box, side, x + i, y + j, 1, 1, colors[ch], 0)

    def shade(self, box, color, y, h=1):
        self.fill(box, color, SIDES, y, h, 2)

    # ── shared pieces ──

    def person(self, skin, dark, brow, eye='3f7f3f', lip=None):
        self.fill('head', skin); self.fill('nose', dark, noise=3)
        self.rect('head', 'front', 1, 4, 6, 1, brow, 3)
        self.art('head', 'front', 1, 5, ['we..ew'], {'w': 'f4f4f0', 'e': eye})
        self.rect('head', 'front', 2, 9, 4, 1, lip or dark, 2)
        for a in ('r_arm', 'l_arm'): self.fill(a, skin)

    def clothes(self, top, dark, trousers, shoes, sleeve=12, vneck=None, skin=None):
        """Shirt and trousers. sleeve = how many of the arm's 12 pixels are covered."""
        self.fill('body', top); self.shade('body', dark, 11)
        for a in ('r_arm', 'l_arm'):
            self.fill(a, top, SIDES, 0, sleeve); self.fill(a, top, ('top',))
            if sleeve < 12: self.shade(a, dark, sleeve - 1)
        for l in ('r_leg', 'l_leg'):
            self.fill(l, trousers); self.fill(l, shoes, SIDES, 10, 2); self.fill(l, shoes, ('bottom',))
        if vneck: self.art('body', 'front', 2, 0, ['ssss', '.ss.'], {'s': skin})

    def hair(self, color, front=3, side=6, back=8):
        self.fill('hair', color, ('top',))
        self.rect('hair', 'front', 0, 0, 8, front, color)
        for s in ('right', 'left'): self.rect('hair', s, 0, 0, 8, side, color)
        self.rect('hair', 'back', 0, 0, 8, back, color)

    def coat(self, color, dark, length=19, gap=2, sleeves=12):
        """An open coat, with lapels, pockets and a slit in the back."""
        self.fill('coat', color, SIDES, 0, length); self.fill('coat', color, ('top',))
        self.shade('coat', dark, length - 1)
        g = (8 - gap) // 2
        if gap: self.rect('coat', 'front', g, 0, gap, 19, None)
        self.rect('coat', 'front', 2, 0, 4, 2, None)
        self.art('coat', 'front', 0, 0, ['.d....d.', '.d....d.', '..d..d..', '..d..d..'], {'d': dark})
        self.rect('coat', 'front', 0, 10, 2, 1, dark, 2); self.rect('coat', 'front', 6, 10, 2, 1, dark, 2)
        self.rect('coat', 'back', 3, 13, 1, length - 13, dark, 2)
        for a in ('r_sleeve', 'l_sleeve'):
            self.fill(a, color, SIDES, 0, sleeves); self.fill(a, color, ('top',)); self.shade(a, dark, sleeves - 1)

    def gloves(self, color):
        for a in ('r_arm', 'l_arm'): self.fill(a, color, SIDES, 10, 2); self.fill(a, color, ('bottom',))

    def stethoscope(self, box='body', y=0):
        self.art(box, 'front', 1, y, ['k....k', 'k....k', 'k....k', '.k..k.', '..kk..', '...k..', '...s..'], {'k': '23262b', 's': 'c9d2da'})
        self.rect(box, 'back', 1, y, 6, 1, '23262b', 0)

    def spectacles(self, frame, lens=None):
        self.art('glasses', 'front', 0, 0, ['fffffffff', 'f' + 'l' * 3 + 'f' + 'l' * 3 + 'f', '.fff.fff.'], {'f': frame, 'l': lens} if lens else {'f': frame, 'l': 'cfe6f2'})
        if not lens:  # see through: only the rims
            for x in (1, 5): self.rect('glasses', 'front', x, 1, 3, 1, None)

    def badge(self, stripe):
        self.fill('badge', 'f2f4f6', noise=2)
        self.rect('badge', 'front', 0, 0, 2, 1, stripe, 0)
        self.rect('badge', 'front', 0, 1, 1, 1, 'c79a78', 0)

    def save(self, name):
        os.makedirs(OUT, exist_ok=True)
        self.im.save(os.path.join(OUT, name + '.png'))


def spoedarts():
    """Red scrubs with reflective bands, a headlamp, stubble and the eyes of someone who hasn't slept since Tuesday."""
    s = Skin(1)
    s.person('c99a7c', 'b98568', '3a2a20', '4a6a8a')
    s.rect('head', 'front', 1, 6, 2, 1, '8d6a75', 2); s.rect('head', 'front', 5, 6, 2, 1, '8d6a75', 2)     # eye bags
    s.rect('head', 'front', 0, 8, 8, 2, 'a37c63', 6); s.rect('head', 'front', 2, 9, 4, 1, '7d5546', 2)       # stubble
    s.clothes('c8272d', '94191f', 'c8272d', 'e8e8e8', 5, True, 'c99a7c')
    s.hair('3a2a20', 2, 5, 7)
    s.art('hair', 'front', 0, 2, ['h.hh.h.h', '...h....'], {'h': '3a2a20'})
    s.fill('body', 'f2e14a', SIDES, 7, 1); s.fill('body', 'd8dde2', SIDES, 8, 1); s.fill('body', 'f2e14a', SIDES, 9, 1)
    for l in ('r_leg', 'l_leg'): s.fill(l, 'f2e14a', SIDES, 5, 1); s.fill(l, 'd8dde2', SIDES, 6, 1)
    s.shade('hair', '1d1f23', 1)                                                                        # strap
    s.fill('lamp', '2b2e34'); s.rect('lamp', 'front', 0, 0, 3, 3, '2b2e34', 0); s.rect('lamp', 'front', 1, 1, 1, 1, 'fffbd0', 0)
    s.art('lamp', 'front', 0, 0, ['.y.', 'yWy', '.y.'], {'y': 'ffe97a', 'W': 'ffffff'})
    s.art('body', 'back', 2, 2, ['..ww..', '..ww..', 'wwwwww', '..ww..'], {'w': 'f4f4f4'})
    s.stethoscope()
    s.save('spoedarts')


def radiologisch_technoloog():
    """Teal scrubs under a lead apron with the trefoil, a thyroid collar and dark lead glasses."""
    s = Skin(2)
    s.person('e0b08c', 'cf9a76', '7a4a22')
    s.clothes('1f9aa0', '146d72', '1f9aa0', '2b3138', 5, False)
    s.hair('9a5a28', 3, 8, 10)
    s.fill('bun', '9a5a28'); s.rect('bun', 'front', 0, 0, 4, 4, '2fb3b9', 3)                            # ponytail knot
    s.fill('apron', '2a3560', SIDES); s.fill('apron', '2a3560', ('top',)); s.shade('apron', '1b2342', 16)
    s.rect('apron', 'back', 2, 3, 4, 14, None); s.fill('apron', 'e8b923', SIDES, 1, 1)                 # collar trim
    s.rect('apron', 'back', 0, 8, 8, 1, '1b2342', 2)
    s.art('apron', 'front', 1, 4, ['yyyyyy', 'kkyykk', 'kkyykk', 'yykkyy', 'ykkkky', 'ykkkky'], {'y': 'f4cf2c', 'k': '15161a'})
    s.spectacles('30343c', '161a22')
    s.badge('1f9aa0')
    s.save('radiologisch_technoloog')


def klinisch_bioloog():
    """A long white coat buttoned up, safety goggles, purple gloves, and test tubes in the breast pocket."""
    s = Skin(3)
    s.person('8a5a3c', '774a30', '1e1512', '3a2414')
    s.clothes('7a4fa0', '5a3678', '3a3f4c', '20232a')
    s.hair('1e1512', 2, 6, 8)
    s.fill('bun', '1e1512')
    s.coat('f3f5f7', 'c3cad2', gap=0)
    for y in (4, 7, 10, 13): s.rect('coat', 'front', 4, y, 1, 1, '8b95a0', 0)
    s.rect('coat', 'front', 3, 4, 1, 14, 'd5dbe1', 2)
    s.art('coat', 'front', 5, 3, ['r.b', 'r.b', 'ddd'], {'r': 'c2202c', 'b': '7b3fb0', 'd': 'c3cad2'})
    s.gloves('8a4fd0'); s.fill('r_sleeve', None, SIDES, 10, 2); s.fill('l_sleeve', None, SIDES, 10, 2)
    s.shade('r_sleeve', 'c3cad2', 9); s.shade('l_sleeve', 'c3cad2', 9)
    s.art('glasses', 'front', 0, 0, ['ggggggggg', 'glllgLllg', 'ggggggggg'], {'g': 'e07a1f', 'l': '9fdcf0', 'L': 'd4f2fb'})
    s.fill('glasses', 'e07a1f', ('left', 'right', 'top', 'bottom')); s.shade('hair', '2b2e34', 5); s.rect('hair', 'front', 0, 5, 8, 1, None)
    s.save('klinisch_bioloog')


def anatoom_patholoog():
    """Green theatre clothes, a surgical cap, a grey beard, and a yellow apron nobody wants to look at too closely."""
    s = Skin(4)
    s.person('d9c3b0', 'c7ab95', '9a9a98', '56707a')
    s.clothes('2f5d4a', '20443a', '2f5d4a', 'f0f0ea', 12)
    s.hair('a9a9a6', 0, 6, 7); s.fill('hair', None, ('top',)); s.shade('hair', None, 0, 3)
    s.fill('cap', '3f7a62', ('front', 'right', 'left', 'back', 'top')); s.shade('cap', '2c5848', 2)
    s.fill('beard', 'b4b4b0'); s.art('beard', 'front', 0, 0, ['b....b', 'bb..bb'], {'b': 'c8c8c4'})
    s.rect('beard', 'front', 2, 0, 2, 1, '8a5f55', 0); s.rect('beard', 'front', 0, 4, 1, 1, None); s.rect('beard', 'front', 5, 4, 1, 1, None)
    s.fill('apron', 'e6d27a', ('front',)); s.rect('apron', 'front', 0, 0, 1, 4, None); s.rect('apron', 'front', 7, 0, 1, 4, None)
    s.rect('apron', 'right', 3, 4, 3, 13, 'd9c46c'); s.rect('apron', 'left', 0, 4, 3, 13, 'd9c46c')
    s.rect('apron', 'back', 0, 7, 8, 1, 'cdb75e'); s.rect('apron', 'right', 0, 7, 3, 1, 'cdb75e'); s.rect('apron', 'left', 3, 7, 3, 1, 'cdb75e')
    s.art('apron', 'front', 0, 5, ['...r....', '..rrr..r', '.rrRr...', '..rr....', '....r...', '......r.', '.r...rr.', '......r.'], {'r': '9c1c1c', 'R': '6d0f12'})
    s.gloves('e9efe8')
    s.save('anatoom_patholoog')


def psychiater():
    """A tweed jacket with elbow patches, a turtleneck, round glasses and Freud's beard."""
    s = Skin(5)
    s.person('e3bd9e', 'd2a585', '8d8d8a', '5b4a36')
    s.clothes('2e3b36', '222c28', '6a5a44', '4a2c1a')
    s.rect('head', 'front', 0, 9, 8, 1, 'b9b9b5', 3)
    s.hair('b9b9b5', 1, 6, 8); s.rect('hair', 'top', 1, 2, 6, 6, None)                                    # going bald on top
    s.fill('beard', 'b9b9b5'); s.rect('beard', 'front', 2, 1, 2, 1, '9a6555', 0)
    s.rect('beard', 'front', 0, 3, 1, 2, None); s.rect('beard', 'front', 5, 3, 1, 2, None)
    s.coat('8a6238', '5f4225', 14)
    for side in SIDES:                                                                                     # tweed
        for b, h in (('coat', 13), ('r_sleeve', 11), ('l_sleeve', 11)):
            fx, fy, fw, _ = s.face(b, side)
            for y in range(h):
                for x in range(fw):
                    if (x + y) % 3 == 0 and s.im.getpixel((fx + x, fy + y))[3]: s.rect(b, side, x, y, 1, 1, '9b744a', 3)
    for a in ('r_sleeve', 'l_sleeve'): s.rect(a, 'back', 0, 4, 4, 3, '4a2f18', 3)
    s.art('coat', 'front', 5, 4, ['rr'], {'r': 'c23b3b'})
    s.spectacles('caa13a')
    s.save('psychiater')


def apotheker():
    """A short white coat with the green pharmacy cross, front and back, and a green tie. The neatest person in the building."""
    s = Skin(6)
    s.person('efc4a0', 'dfad86', '4a3322')
    s.clothes('dcebf5', 'b9ccd9', '3b4653', '2a1d16')
    s.hair('4a3322', 2, 5, 8); s.art('hair', 'front', 0, 2, ['hhh.....', 'h.......'], {'h': '4a3322'}); s.rect('hair', 'top', 5, 0, 1, 7, '36251a', 2)
    s.coat('fafcfb', 'c9d6cf', 15)
    s.art('body', 'front', 3, 0, ['tt', 'tt', 'tt', 'tT', 'tt', 'tT', 'tt', 'tt', '.t'], {'t': '0f6a34', 'T': '0a4d25'})
    s.fill('coat', '1fa04a', SIDES, 13, 1); s.rect('coat', 'front', 3, 13, 2, 1, None)
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, '1fa04a', SIDES, 10, 1)
    s.art('coat', 'back', 1, 2, ['..gg..', '..gg..', 'gggggg', 'gggggg', '..gg..', '..gg..'], {'g': '17b04b'})
    s.art('coat', 'front', 5, 3, ['.g.', 'ggg', '.g.'], {'g': '17b04b'})
    s.art('r_sleeve', 'right', 0, 2, ['.gg.', 'gggg', 'gggg', '.gg.'], {'g': '17b04b'}); s.art('l_sleeve', 'left', 0, 2, ['.gg.', 'gggg', 'gggg', '.gg.'], {'g': '17b04b'})
    s.spectacles('2a2d33'); s.rect('glasses', 'front', 0, 2, 9, 1, None)                                  # half-moon rims
    s.save('apotheker')


def boekhouder():
    """A grey cardigan with elbow patches, a green eyeshade, a pencil behind the ear and eyebrows that already found the mistake."""
    s = Skin(8)
    s.person('e6bf9f', 'd2a582', '8a8580', '4a4a3a', 'a8705c')
    s.rect('head', 'front', 1, 4, 6, 1, 'e6bf9f', 3)
    s.art('head', 'front', 0, 3, ['bb....bb', '.bb..bb.'], {'b': '6f6a66'})                                    # the frown
    s.clothes('f1f1ec', 'd2d2ca', '4a4038', '231a15')
    s.hair('9a9590', 0, 6, 7); s.fill('hair', None, ('top',))                                              # what's left of it
    s.art('body', 'front', 3, 0, ['tt', 'tT', 'tt', 'Tt', 'tt', 'tT', 'tt', 'Tt', '.t'], {'t': '7a2430', 'T': 'c9a24a'})
    s.coat('80858c', '62666d', 13)
    for y in (5, 8, 11): s.rect('coat', 'front', 2, y, 1, 1, '3a3330', 0)
    for a in ('r_sleeve', 'l_sleeve'): s.rect(a, 'back', 0, 4, 4, 3, '6b4a2e', 3)                             # elbow patches
    s.art('coat', 'front', 5, 8, ['r.b'], {'r': 'c2202c', 'b': '2a5fb0'})                                  # pens
    s.fill('cap', '1c5a34', SIDES, 1, 2); s.fill('visor', '2fa85a', noise=4)                              # the eyeshade
    s.rect('visor', 'front', 0, 0, 9, 1, '1c5a34', 2)
    s.art('phone', 'right', 0, 1, ['pyy'], {'p': 'f0a8a0', 'y': 'f2c230'}); s.rect('phone', 'front', 0, 1, 1, 1, '2a2a2a', 0)
    s.spectacles('2b2622')
    s.save('boekhouder')


def stamp():
    """The model and texture of what the Boekhouder holds. Not an item of its own, like the flashlight."""
    import json
    base = os.path.join(OUT, '../../..')
    im = Image.new('RGBA', (16, 16))
    for (x, y), c in (((0, 0), '8a5630'), ((8, 0), '2b2622'), ((0, 8), 'c2202c'), ((8, 8), '5f3819')):
        for j in range(8):
            for i in range(8): im.putpixel((x + i, y + j), tuple(max(0, min(255, k + (10 if (i + j) % 3 == 0 else 0))) for k in rgb(c)) + (255,))
    im.save(os.path.join(base, 'textures/item/stamp.png'))
    WOOD, DARK, INK, KNOB = [0, 0, 8, 8], [8, 0, 16, 8], [0, 8, 8, 16], [8, 8, 16, 16]
    def box(frm, to, uv):
        return {'from': frm, 'to': to, 'faces': {f: {'uv': uv, 'texture': '#t'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
    model = {'textures': {'t': 'hospimc:item/stamp', 'particle': 'hospimc:item/stamp'}, 'elements': [
        box([4.5, 4.5, 1], [11.5, 11.5, 2], INK), box([4, 4, 2], [12, 12, 5], WOOD), box([7, 7, 5], [9, 9, 10], DARK), box([6, 6, 10], [10, 10, 14], KNOB)],
        'display': {h: {'rotation': [0, 0, 0], 'translation': [0, 2, -1], 'scale': [0.7, 0.7, 0.7]} for h in ('thirdperson_righthand', 'thirdperson_lefthand')}}
    with open(os.path.join(base, 'models/item/stamp.json'), 'w') as f: json.dump(model, f, indent=2); f.write('\n')
    with open(os.path.join(base, 'items/stamp.json'), 'w') as f:
        f.write('{\n  "model": {\n    "type": "minecraft:model",\n    "model": "hospimc:item/stamp"\n  }\n}\n')


def receptionist(name, patrick):
    """A navy blazer, a scarf (Patrick: a tie), and a headset that is always on another call."""
    s = Skin(7 + patrick)
    s.person('ecc0a2', 'dca888', '6e5130' if not patrick else '4a3a2c', '3f6f9f', None if patrick else 'c2404a')
    s.clothes('f4f4f6', 'd4d6dc', '232c4a', '15171c')
    s.coat('2b3a6b', '1c274b', 13)
    if patrick:
        s.hair('4a3a2c', 1, 6, 8); s.rect('hair', 'front', 1, 0, 6, 1, None); s.rect('hair', 'top', 1, 3, 6, 5, None)
        s.fill('beard', '4a3a2c', ('front', 'left', 'right', 'top'), 0, 2); s.fill('beard', None, SIDES, 1, 9)
        s.art('body', 'front', 3, 0, ['tT', 'Tt', 'tT', 'Tt', 'tT', 'Tt', 'tT', 'Tt'], {'t': 'e07b2a', 'T': 'b85c18'})
    else:
        s.hair('e2c26a', 3, 9, 10); s.rect('hair', 'front', 0, 3, 1, 5, 'e2c26a'); s.rect('hair', 'front', 7, 3, 1, 5, 'e2c26a')
        s.fill('bun', 'd4b258'); s.fill('body', 'e0567a', SIDES, 0, 2)
        s.art('body', 'front', 2, 0, ['pppp', 'pPpp', '.pp.', '.Pp.'], {'p': 'e0567a', 'P': 'f6a5b8'})
    for x in (3, 4): s.rect('hair', 'top', 0, x, 8, 1, '23262b', 0)
    for side in ('right', 'left'): s.rect('hair', side, 3, 0, 2, 5, '23262b', 0)
    s.fill('phone', '23262b', noise=2); s.fill('mic', '23262b', noise=2)
    s.badge('1fa0c8')
    s.save(name)


def receptionist_retired():
    """Two weeks to go: a lilac cardigan, pearls, a grey perm in a bun and glasses to look over."""
    s = Skin(30)
    s.person('ecc9b2', 'd9b096', 'a8a8a6', '5b7a9a', 'b8425a')
    s.rect('head', 'front', 1, 8, 1, 1, 'd9b096', 2); s.rect('head', 'front', 6, 8, 1, 1, 'd9b096', 2)
    s.clothes('f3ece0', 'd8cdbb', '5d5470', '3a2f3f')
    s.hair('c9c9cc', 3, 7, 8); s.fill('bun', 'bdbdc1')
    for side in SIDES:                                                                                     # the perm
        for y in range(0, 7, 2): s.art('hair', side, y % 4 // 2, y, ['d..d..d'], {'d': 'aeaeb4'}) if y < 3 or side != 'front' else None
    s.coat('a98bc9', '8568a6', 14)
    for y in (5, 8, 11): s.rect('coat', 'front', 2, y, 1, 1, 'f2e6b8', 0)
    s.art('body', 'front', 2, 0, ['w..w', '.ww.'], {'w': 'ffffff'})
    s.spectacles('8a2f4f')
    s.badge('8a2f4f')
    s.save('receptionist_retired')


def receptionist_student():
    """A mint hoodie, a cap, ripped jeans and earphones. Started Monday, still looking for the toilets."""
    s = Skin(31)
    s.person('c68f68', 'b07b56', '2a1a12', '3a2414')
    s.clothes('58c9a5', '3a9c7d', '6f93bd', 'f4f4f4')
    s.hair('2a1a12', 3, 6, 8); s.art('hair', 'front', 0, 3, ['hh.h..hh'], {'h': '2a1a12'})
    s.fill('cap', 'f2a33a', ('front', 'right', 'left', 'back', 'top')); s.shade('cap', 'c77d1c', 2); s.rect('cap', 'front', 4, 0, 2, 2, 'ffffff', 0)
    s.art('body', 'front', 2, 0, ['d..d', 'w..w', 'w..w', 'w...'], {'d': '3a9c7d', 'w': 'f4f4f0'})
    s.rect('body', 'front', 1, 8, 6, 3, '4ab592', 3); s.rect('body', 'front', 1, 8, 6, 1, '3a9c7d', 2)     # pouch
    s.rect('r_leg', 'front', 1, 4, 2, 1, 'c68f68', 3); s.rect('l_leg', 'front', 0, 6, 3, 1, 'c68f68', 3)     # ripped jeans
    s.fill('phone', 'f4f4f4', noise=2)
    s.badge('e8b923')
    s.save('receptionist_student')


def receptionist_night():
    """All black, pale as the corridor lights, with eye bags you could check in at Zaventem and coffee on the shirt."""
    s = Skin(32)
    s.person('dcd6d2', 'c6bebb', '1a1a22', '7a4a4a', '5a3a4a')
    s.rect('head', 'front', 1, 6, 2, 1, '7a6a86', 2); s.rect('head', 'front', 5, 6, 2, 1, '7a6a86', 2)
    s.clothes('2a2b33', '1b1c22', '1f2027', '0f1013')
    s.hair('1a1a22', 3, 10, 10); s.rect('hair', 'front', 0, 3, 1, 6, '1a1a22'); s.rect('hair', 'front', 7, 3, 1, 6, '1a1a22')
    s.rect('hair', 'front', 6, 0, 1, 4, '7a3fc0', 4); s.rect('hair', 'left', 1, 0, 2, 10, '7a3fc0', 4)       # one purple streak
    s.coat('4a4d5c', '363845', 16)
    s.art('body', 'front', 3, 4, ['b.', 'bb', '.b'], {'b': '6b4426'})
    s.fill('phone', '7a3fc0', noise=2); s.fill('mic', '23262b', noise=2)
    s.badge('7a3fc0')
    s.save('receptionist_night')


def receptionist_tenerife():
    """Sunburnt, except where the sunglasses were. Hawaiian shirt, straw hat, shorts, and no intention of working."""
    s = Skin(33)
    s.person('e58a6a', 'd2664c', 'b8863a', '3f6f9f')
    s.clothes('1fa7b8', '14808f', 'e9d9ae', 'e58a6a', 6, True, 'e58a6a')
    for l in ('r_leg', 'l_leg'): s.fill(l, 'e58a6a', SIDES, 5, 6); s.fill(l, '7a4a2a', SIDES, 11, 1)         # shorts and flip-flops
    s.hair('c99a4a', 2, 6, 7)
    s.fill('cap', 'e8cf8a', ('front', 'right', 'left', 'back', 'top')); s.shade('cap', 'c2402f', 2)
    for box, side, x, y in (('body', 'front', 0, 3), ('body', 'front', 5, 5), ('body', 'front', 1, 8), ('body', 'back', 1, 1), ('body', 'back', 4, 5),
                            ('body', 'back', 0, 8), ('r_arm', 'right', 0, 1), ('l_arm', 'left', 1, 2), ('r_arm', 'front', 1, 2), ('l_arm', 'front', 0, 1)):
        s.art(box, side, x, y, ['.p.', 'pyp', '.p.'], {'p': 'ff7fa8', 'y': 'ffe45a'})                       # hibiscus
    s.spectacles('17181c', '2b2e34')
    s.badge('ff7fa8')
    s.save('receptionist_tenerife')


def receptionist_kerst():
    """A Santa hat and the ugliest jumper in the building: nobody told them the party is over."""
    s = Skin(34)
    s.person('f0c8a8', 'e08a78', '7a3f1f', '3f7f4f')
    s.rect('head', 'front', 0, 7, 2, 1, 'e8a08c', 3); s.rect('head', 'front', 6, 7, 2, 1, 'e8a08c', 3)     # glühwein
    s.clothes('b5202c', '861520', '22402f', '2a1d16')
    s.hair('7a3f1f', 3, 7, 9)
    s.fill('cap', 'c8202c', ('front', 'right', 'left', 'back', 'top')); s.fill('cap', 'f6f6f4', SIDES, 2, 1)
    s.fill('lamp', 'ffffff')                                                                             # pompom
    for side in ('front', 'back'):
        s.art('body', side, 0, 1, ['w.w.w.w.', '........', '...yy...', '...gg...', '..gggg..', '..rggy..', '.gggggg.', '.gygrgg.', '...bb...', '.w.w.w.w'],
              {'w': 'f4f4f0', 'y': 'ffd84a', 'g': '2f9a4a', 'r': 'ff6a6a', 'b': '6b4426'})
    for a in ('r_arm', 'l_arm'): s.fill(a, 'f4f4f0', SIDES, 4, 1); s.fill(a, '2f9a4a', SIDES, 5, 1); s.fill(a, 'f4f4f0', SIDES, 6, 1); s.fill(a, 'f0c8a8', SIDES, 11, 1)
    s.badge('2f9a4a')
    s.save('receptionist_kerst')


# ── portraits: the face of a look as a menu icon ──

def portrait(look):
    """16x16, drawn from the front of the skin's own boxes, plus the small item model files that show it."""
    skin = Image.open(os.path.join(OUT, look + '.png'))
    im = Image.new('RGBA', (16, 16))
    def put(box, x, y):
        u, v, w, h, d = BOXES[box]
        part = skin.crop((u + d, v + d, u + d + w, v + d + h)); im.alpha_composite(part, (x, y))
    for box in ('body', 'coat'): im.alpha_composite(skin.crop(tuple(a + b for a, b in zip(Skin.face(box, 'front')[:2] * 2, (0, 0, 8, 4)))), (4, 12))
    for box, x in (('r_arm', 1), ('r_sleeve', 1), ('l_arm', 12), ('l_sleeve', 12)):
        fx, fy, _, _ = Skin.face(box, 'front'); im.alpha_composite(skin.crop((fx, fy, fx + 3, fy + 3)), (x, 13))
    put('head', 4, 2); put('hair', 4, 2); put('nose', 7, 9); put('beard', 5, 10); put('cap', 3, 1); put('lamp', 6, 0); put('glasses', 3, 6)
    base = os.path.join(OUT, '../../..')
    for path, text in (('items/portrait', '{\n  "model": {\n    "type": "minecraft:model",\n    "model": "hospimc:item/portrait/%s"\n  }\n}\n'),
                       ('models/item/portrait', '{\n  "parent": "minecraft:item/generated",\n  "textures": {\n    "layer0": "hospimc:item/portrait/%s"\n  }\n}\n')):
        os.makedirs(os.path.join(base, path), exist_ok=True)
        with open(os.path.join(base, path, look + '.json'), 'w') as f: f.write(text % look)
    os.makedirs(os.path.join(base, 'textures/item/portrait'), exist_ok=True)
    im.save(os.path.join(base, 'textures/item/portrait', look + '.png'))


# ── hired helpers on a call (helper/HelperType) ──

def co_assistent():
    """A white coat two sizes too big, a student's hoodie under it, bags under the eyes and a badge that says nobody."""
    s = Skin(20)
    s.person('f0cdb0', 'e0b594', '8a5a2c', '4f7f4a')
    s.rect('head', 'front', 1, 6, 2, 1, 'c9a0a0', 2); s.rect('head', 'front', 5, 6, 2, 1, 'c9a0a0', 2)
    s.clothes('d9552b', 'a83d1c', '3d5578', 'f2f2f0')
    s.hair('8a5a2c', 3, 6, 7); s.art('hair', 'front', 0, 3, ['h.hh..hh', '...h...h'], {'h': '8a5a2c'}); s.art('hair', 'top', 2, 2, ['.dd.', 'd..d'], {'d': '6b441f'})
    s.art('body', 'front', 2, 0, ['d..d', 'w..w', 'w..w', 'w...'], {'d': 'a83d1c', 'w': 'f4f4f0'})                 # hoodie strings
    s.coat('f6f7f8', 'c6ccd3', 19)
    s.art('coat', 'front', 0, 9, ['b', 'b'], {'b': '2a5fb0'}); s.art('coat', 'front', 1, 9, ['r'], {'r': 'c2202c'})   # too many pens
    s.stethoscope()
    s.badge('e8b923')
    s.save('co_assistent')


def verpleegkundige():
    """Light blue tunic, white trousers and clogs, a watch pinned to the chest and no patience left."""
    s = Skin(21)
    s.person('a06c4a', '8c5b3c', '20150f', '3a2414', '8f3f3a')
    s.rect('head', 'front', 1, 4, 2, 1, '20150f', 0); s.rect('head', 'front', 5, 4, 2, 1, '20150f', 0)
    s.clothes('7cc3e0', '4f98b8', 'f2f4f6', 'ffffff', 5, True, 'a06c4a')
    s.hair('20150f', 2, 6, 7); s.fill('bun', '20150f')
    s.fill('body', 'f2f4f6', SIDES, 10, 1)
    s.art('body', 'front', 1, 3, ['s.', 'w.', 'w.'], {'s': 'b8c0c8', 'w': 'fdfdf6'})                                 # fob watch
    s.art('body', 'front', 5, 4, ['r.b', 'ddd'], {'r': 'c2202c', 'b': '2a5fb0', 'd': '4f98b8'})
    s.art('body', 'back', 2, 3, ['.ww.', 'wwww', '.ww.'], {'w': 'f2f4f6'})
    s.gloves('b9a6e8')
    s.save('verpleegkundige')


def ambulancier():
    """Belgian ambulance yellow with red and reflective bands, a red cap and the build of someone who carries stretchers."""
    s = Skin(22)
    s.person('d8a582', 'c69070', '5a3a22', '4a6a8a')
    s.rect('head', 'front', 0, 8, 8, 2, 'a98063', 5); s.rect('head', 'front', 2, 9, 4, 1, '84594a', 2)
    s.clothes('f0d420', 'c4a910', '1f2a4a', '17181c')
    s.hair('5a3a22', 0, 5, 6); s.fill('hair', None, ('top',))
    s.fill('cap', 'c2202c', ('front', 'right', 'left', 'back', 'top')); s.shade('cap', '8f161f', 2); s.rect('cap', 'front', 3, 0, 3, 2, 'f4f4f4', 0)
    s.coat('f0d420', 'c4a910', 14)
    for y, c in ((5, 'c2202c'), (6, 'dfe5ea'), (7, 'c2202c'), (11, 'dfe5ea')):
        s.fill('coat', c, SIDES, y, 1); s.rect('coat', 'front', 3, y, 2, 1, None)
    for a in ('r_sleeve', 'l_sleeve'): s.fill(a, 'c2202c', SIDES, 5, 1); s.fill(a, 'dfe5ea', SIDES, 6, 1)
    for l in ('r_leg', 'l_leg'): s.fill(l, 'dfe5ea', SIDES, 6, 1); s.fill(l, 'f0d420', SIDES, 7, 1)
    s.art('coat', 'back', 1, 0, ['..bb..', 'b.bb.b', '.bbbb.', 'b.bb.b', '..bb..'], {'b': '2a5fb0'})                # star of life
    s.fill('phone', '23262b', noise=2)
    s.gloves('2b3a8a')
    s.save('ambulancier')


def stagiair():
    """First week: pale, a little green, glasses, a short white coat with the creases still in it and a backpack with everything."""
    s = Skin(23)
    s.person('dfe0c0', 'c3c79c', 'b5562a', '3f6fa0', 'a9b48a')
    s.rect('head', 'front', 0, 7, 2, 1, 'c2d0a0', 2); s.rect('head', 'front', 6, 7, 2, 1, 'c2d0a0', 2)          # green around the gills
    s.clothes('5fb7a5', '43907f', '5fb7a5', 'f2f2f0', 12, True, 'dfe0c0')
    s.hair('c4622d', 2, 5, 6); s.art('hair', 'front', 0, 2, ['hhh..h.h', 'h......h'], {'h': 'c4622d'}); s.art('hair', 'top', 1, 1, ['.dd..d', 'd...d.', '..dd..'], {'d': '9c4a1e'})
    s.spectacles('2b2f38')
    s.coat('fbfcfd', 'cfd5db', 13, 2, 9)
    s.rect('coat', 'front', 0, 5, 1, 7, 'dfe4e9', 0); s.rect('coat', 'back', 1, 6, 6, 1, 'dfe4e9', 0)           # still folded this morning
    s.badge('3fae5a')
    s.fill('pack', '2f6fb5'); s.shade('pack', '1f4f86', 10); s.fill('pack', '1f4f86', ('top', 'bottom')); s.shade('pack', '1f4f86', 4)
    s.rect('pack', 'back', 1, 5, 6, 4, '3f84cf', 3); s.rect('pack', 'back', 2, 6, 4, 1, 'e8b923', 0)              # front pocket
    s.art('pack', 'back', 1, 1, ['rr....', 'rr.ww.'], {'r': 'c2202c', 'w': 'f4f4f0'})                             # badges
    s.rect('coat', 'front', 1, 0, 1, 7, '1f4f86', 2); s.rect('coat', 'front', 6, 0, 1, 7, '1f4f86', 2)          # straps
    s.save('stagiair')


# ── the Bewakingsagent (world/GuardEntity) ──

def bewakingsagent():
    """Navy uniform, a cap, sunglasses indoors, a moustache, an earpiece, a hi-vis vest and a belly that has seen every vending machine."""
    s = Skin(40)
    s.person('e0ac8a', 'cc9270', '3a2618', '2a2a2a', '9a5a4a')
    s.rect('head', 'front', 0, 8, 8, 2, 'c08e70', 5)                                                         # stubble
    s.clothes('24304f', '18213a', '1b2236', '101114')
    s.fill('hair', '3a2618', ('right', 'left'), 3, 3); s.fill('hair', '3a2618', ('back',), 3, 5)
    s.fill('cap', '1b2440', ('front', 'right', 'left', 'back', 'top')); s.shade('cap', '0e1326', 2)
    s.art('cap', 'front', 3, 0, ['.y.', 'yWy'], {'y': 'e8b923', 'W': 'fff3b0'})                              # cap badge
    s.fill('beard', '3a2618', ('front', 'left', 'right', 'top'), 0, 2); s.fill('beard', None, SIDES, 2, 9)     # moustache
    s.rect('beard', 'front', 0, 0, 1, 1, None); s.rect('beard', 'front', 5, 0, 1, 1, None); s.rect('beard', 'front', 2, 1, 2, 1, None)
    s.spectacles('0d0e12', '1a1d26'); s.rect('glasses', 'front', 1, 1, 1, 1, '55617a', 0); s.rect('glasses', 'front', 5, 1, 1, 1, '55617a', 0)
    s.fill('phone', '101114', noise=2)                                                                    # earpiece
    s.fill('coat', 'e6ee2e', SIDES, 0, 11); s.fill('coat', 'e6ee2e', ('top',)); s.shade('coat', 'b9c016', 10)   # vest
    s.art('coat', 'front', 0, 0, ['..dbbd..', '..dbbd..', '...bb...', '...dd...'], {'d': 'b9c016', 'b': '24304f'})
    s.rect('coat', 'front', 4, 4, 1, 7, 'b9c016', 2)
    s.fill('coat', 'd8dde2', SIDES, 6, 1); s.fill('coat', 'd8dde2', SIDES, 8, 1)
    s.art('coat', 'back', 0, 2, ['kkkkkkkk', 'kwkwwkwk', 'kkkkkkkk'], {'k': '18213a', 'w': 'f4f4f4'})        # SECURITY, from far away
    s.fill('body', '101114', SIDES, 11, 1); s.rect('body', 'front', 3, 11, 2, 1, 'c9d2da', 0)                # belt
    for a, side in (('r_arm', 'right'), ('l_arm', 'left')): s.art(a, side, 1, 2, ['yy', 'yr', 'yy'], {'y': 'e8b923', 'r': 'c2202c'})
    s.badge('e8b923')
    s.gloves('101114')
    s.save('bewakingsagent')


def flashlight():
    """The model and texture of what the guard holds. Not an item of its own: a stick that looks like this."""
    import json
    base = os.path.join(OUT, '../../..')
    im = Image.new('RGBA', (16, 16))
    for (x, y, w, h), c in (((0, 0, 8, 8), '23262d'), ((8, 0, 8, 8), '3a3f4a'), ((0, 8, 8, 8), 'fff2a0'), ((8, 8, 8, 8), 'c2202c')):
        for j in range(h):
            for i in range(w): im.putpixel((x + i, y + j), tuple(max(0, min(255, k + (12 if (i + j) % 3 == 0 else 0))) for k in rgb(c)) + (255,))
    for i in range(2, 6):
        for j in range(10, 14): im.putpixel((i, j), (255, 255, 235, 255))
    im.save(os.path.join(base, 'textures/item/flashlight.png'))
    DARK, GREY, LENS, RED = [0, 0, 8, 8], [8, 0, 16, 8], [0, 8, 8, 16], [8, 8, 16, 16]
    def box(frm, to, uv):
        return {'from': frm, 'to': to, 'faces': {f: {'uv': uv, 'texture': '#t'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
    model = {'textures': {'t': 'hospimc:item/flashlight', 'particle': 'hospimc:item/flashlight'}, 'elements': [
        box([7, 7, 6], [9, 9, 15], DARK), box([6, 6, 2], [10, 10, 6], GREY), dict(box([6.5, 6.5, 1.8], [9.5, 9.5, 2.2], LENS), light_emission=15), box([7.5, 9, 8], [8.5, 9.5, 10], RED)],
        'display': {h: {'rotation': [0, 0, 0], 'translation': [0, 2, -1], 'scale': [0.9, 0.9, 0.9]} for h in ('thirdperson_righthand', 'thirdperson_lefthand')}}
    with open(os.path.join(base, 'models/item/flashlight.json'), 'w') as f: json.dump(model, f, indent=2); f.write('\n')
    with open(os.path.join(base, 'items/flashlight.json'), 'w') as f:
        f.write('{\n  "model": {\n    "type": "minecraft:model",\n    "model": "hospimc:item/flashlight"\n  }\n}\n')


# ── the patients of the Spreekuur (world/Spreekuur) ──

def patient_senior():
    """Grey perm, a flowery cardigan, reading glasses, and all day to talk about it."""
    s = Skin(50)
    s.person('ecc8b0', 'd9b098', 'b8b4b0', '5a7a9a', 'c0707a')
    s.rect('head', 'front', 1, 6, 1, 1, 'd2a48e', 2); s.rect('head', 'front', 6, 6, 1, 1, 'd2a48e', 2)
    s.clothes('9a6fa8', '7a5488', '5a5560', '3a3036')
    s.hair('dcdcd8', 3, 7, 8); s.fill('bun', 'd0d0cc'); s.art('hair', 'front', 0, 3, ['h......h', 'h......h'], {'h': 'dcdcd8'})
    for side in ('front', 'back'): s.art('body', side, 0, 2, ['.p....y.', 'pyp..ypy', '.p....y.', '...y....', '..ypy...', '...y....'], {'p': 'f0a8c0', 'y': 'f4e08a'})
    s.spectacles('8a6a3a')
    s.save('patient_senior')


def patient_student():
    """Hoodie, headphones around the neck, last seen in daylight in September."""
    s = Skin(51)
    s.person('e6c3a4', 'd0a585', '3a2a1c', '4a3a2a')
    s.rect('head', 'front', 1, 6, 2, 1, 'b08a8a', 2); s.rect('head', 'front', 5, 6, 2, 1, 'b08a8a', 2)
    s.clothes('3f8f6a', '2c6b4e', '39465f', 'f0f0ee')
    s.hair('4a3220', 3, 6, 8); s.art('hair', 'front', 0, 3, ['hh.h..hh', 'h......h'], {'h': '4a3220'})
    s.art('body', 'front', 0, 0, ['k.w..w.k', 'k.w..w.k'], {'k': '23262b', 'w': 'f4f4f0'})
    s.rect('body', 'front', 2, 7, 4, 3, '347a5a', 3)
    s.save('patient_student')


def patient_tourist():
    """Sunburnt in stripes, a Hawaiian shirt, shorts, sandals with socks."""
    s = Skin(52)
    s.person('e88a70', 'd8705a', 'c9a050', '3f7fa0')
    s.rect('head', 'front', 0, 4, 8, 2, 'f2c8ac', 2); s.art('head', 'front', 1, 5, ['we..ew'], {'w': 'f4f4f0', 'e': '3f7fa0'})
    s.clothes('2f9fc0', '237f9c', 'e8dcb8', 'e88a70', 4)
    for l in ('r_leg', 'l_leg'): s.fill(l, 'e88a70', SIDES, 5, 3); s.fill(l, 'f6f6f2', SIDES, 8, 3); s.fill(l, '7a5030', SIDES, 11, 1)
    for side in ('front', 'back'): s.art('body', side, 0, 1, ['.r....y.', 'ryr..yry', '.r....y.', '...r....', '..ryr...', '...r....', '.y....r.', 'yry..ryr'], {'r': 'f0506a', 'y': 'f8e060'})
    s.fill('cap', 'f2e4b0', ('front', 'right', 'left', 'back', 'top')); s.shade('cap', 'c0402c', 2)
    s.save('patient_tourist')


def patient_office():
    """White shirt, loose tie, a coffee stain and three unread e-mails too many."""
    s = Skin(53)
    s.person('b98a68', 'a07554', '20180f', '3a2a1a')
    s.clothes('e8eef4', 'c4ccd6', '3a3f4c', '1c1a18')
    s.hair('2a2018', 2, 5, 6); s.fill('beard', '2a2018', ('front', 'left', 'right'), 2, 3)
    s.art('body', 'front', 3, 0, ['bb', 'bb', 'bb', 'bb', 'bb', 'bb', 'b.'], {'b': '9c2434'}); s.art('body', 'front', 5, 6, ['cc', '.c'], {'c': 'a07850'})
    s.fill('body', '1c1a18', SIDES, 11, 1); s.badge('2a5fb0')
    s.save('patient_office')


def patient_farmer():
    """Blue overalls, checked shirt, a flat cap. Only comes when something has fallen off."""
    s = Skin(54)
    s.person('d49a78', 'be8262', '8a8078', '4a6a4a')
    s.rect('head', 'front', 1, 6, 1, 1, 'd0705a', 2); s.rect('head', 'front', 6, 6, 1, 1, 'd0705a', 2)
    s.clothes('b8402c', '8c2c1e', '3a5a8a', '4a3624')
    for y in (1, 4, 7, 10):
        for a in ('body', 'r_arm', 'l_arm'): s.fill(a, 'e8d8c0', SIDES, y, 1)
    s.fill('body', '3a5a8a', SIDES, 5, 7); s.rect('body', 'front', 1, 2, 6, 3, '3a5a8a')
    s.art('body', 'front', 1, 0, ['b....b', 'b....b', 'y....y'], {'b': '3a5a8a', 'y': 'e8c040'}); s.art('body', 'back', 1, 0, ['b....b', '.b..b.', '..bb..', '..bb..', '..bb..'], {'b': '3a5a8a'})
    s.hair('9a9088', 2, 5, 6); s.fill('beard', '9a9088', ('front', 'left', 'right', 'top'), 0, 3)
    s.fill('cap', '6a6048', ('front', 'right', 'left', 'back', 'top')); s.shade('cap', '4a4232', 2)
    s.save('patient_farmer')


def patient_gymbro():
    """Tank top, arms like legs, a headband, and a story about a personal record."""
    s = Skin(55)
    s.person('cf9468', 'b87c52', '2a1c12', '3a5a3a')
    s.clothes('22252c', '15171c', '6a6e78', 'e8402c', 0)
    for a in ('r_arm', 'l_arm'): s.fill(a, 'cf9468'); s.art(a, 'front', 1, 3, ['dd', '..', 'dd'], {'d': 'b87c52'}); s.fill(a, 'e8402c', SIDES, 9, 1)
    s.rect('body', 'front', 2, 0, 4, 2, 'cf9468'); s.art('body', 'front', 1, 4, ['w.w.ww', 'www.ww', 'w.w.w.'], {'w': 'f4f4f0'})
    s.hair('2a1c12', 2, 4, 5); s.shade('hair', 'e8402c', 2)
    for l in ('r_leg', 'l_leg'): s.fill(l, 'f4f4f0', SIDES, 9, 1)
    s.save('patient_gymbro')


def inspector():
    """Grey suit, green tie, a lanyard, and the face of somebody who has found dust."""
    s = Skin(70)
    s.person('e6c0a4', 'cfa184', '6a6460', '4a5a6a')
    s.art('head', 'front', 2, 6, ['dddd'], {'d': 'b8886e'})
    s.clothes('5c636e', '444a54', '444a54', '1c1a18')
    s.art('body', 'front', 2, 0, ['wwww', '.gw.', '.gg.', '.gg.', '.g..'], {'w': 'f0f2f4', 'g': '2f7a50'})
    s.hair('8a8480', 2, 5, 6); s.spectacles('20242a'); s.badge('2f7a50')
    s.save('inspector')


def farma_rep():
    """A suit that is a bit too blue, a smile that is a bit too white, and a pink tie from the brand."""
    s = Skin(71)
    s.person('dfa680', 'c68c66', '2a1a10', '2f7fd0')
    s.art('head', 'front', 2, 6, ['wwww'], {'w': 'ffffff'})
    s.clothes('2450b4', '183a88', '183a88', '7a4a20')
    s.art('body', 'front', 2, 0, ['wwww', '.pw.', '.pp.', '.pp.', '.pp.', '.p..'], {'w': 'ffffff', 'p': 'f050a0'})
    s.hair('2a1a10', 2, 5, 7); s.badge('f050a0')
    s.save('farma_rep')


def minister():
    """Black suit, a sash in the national colours, a grey head of hair with a leaf in it. Made up: not a real minister."""
    s = Skin(72)
    s.person('ecc4aa', 'd4a68a', 'a8a49e', '5a6a4a')
    s.rect('head', 'front', 1, 6, 1, 1, 'd48a7a', 2); s.rect('head', 'front', 6, 6, 1, 1, 'd48a7a', 2)
    s.clothes('24262e', '16181e', '1c1e26', '5a4028')
    sash = ['kyr.....', '.kyr....', '..kyr...', '...kyr..', '....kyr.', '.....kyr', '......ky']
    s.art('body', 'front', 0, 1, sash, {'k': '0a0a0a', 'y': 'f4d020', 'r': 'd8202c'}); s.art('body', 'back', 0, 1, [r[::-1] for r in sash], {'k': '0a0a0a', 'y': 'f4d020', 'r': 'd8202c'})
    s.art('body', 'front', 3, 0, ['ww'], {'w': 'f0f2f4'})
    s.hair('c4c0ba', 2, 5, 7); s.art('hair', 'front', 5, 1, ['gg', '.g'], {'g': '4f9a3a'})
    for l in ('r_leg', 'l_leg'): s.fill(l, '6a4a2c', SIDES, 9, 2)   # mud
    s.save('minister')


VISITORS = ('inspector', 'farma_rep', 'minister')   # the surprise events (world/RandomEvents)
PATIENTS = ('patient_senior', 'patient_student', 'patient_tourist', 'patient_office', 'patient_farmer', 'patient_gymbro')   # Spreekuur.LOOKS


if __name__ == '__main__':
    for look in PATIENTS: globals()[look](); portrait(look)
    for look in VISITORS: globals()[look]()
    bewakingsagent(); portrait('bewakingsagent'); flashlight()
    co_assistent(); verpleegkundige(); ambulancier(); stagiair()
    spoedarts(); radiologisch_technoloog(); klinisch_bioloog(); anatoom_patholoog(); psychiater(); apotheker(); boekhouder(); stamp()
    receptionist('receptionist', False); receptionist('receptionist_patrick', True)
    receptionist_retired(); receptionist_student(); receptionist_night(); receptionist_tenerife(); receptionist_kerst()
    for look in ('', '_patrick', '_retired', '_student', '_night', '_tenerife', '_kerst'): portrait('receptionist' + look)   # Receptionist.Look
