#!/usr/bin/env python3
"""Paints the worn textures (64x32) and item icons (16x16) of the armor pieces that belong to no set.
Run from anywhere: python3 tools/odd_armor.py (needs Pillow)."""
import os
import random
from PIL import Image

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/hospimc/textures')
random.seed(11)


def box(u, v, w, h, d):
    return {'top': (u+d, v, w, d), 'bottom': (u+d+w, v, w, d), 'right': (u, v+d, d, h),
            'front': (u+d, v+d, w, h), 'left': (u+d+w, v+d, d, h), 'back': (u+d+w+d, v+d, w, h)}


HEAD = box(0, 0, 8, 8, 8); BODY = box(16, 16, 8, 12, 4); ARM = box(40, 16, 4, 12, 4); LEG = box(0, 16, 4, 12, 4)


def paint(im, part, fn):
    px = im.load()
    for face, (x0, y0, w, h) in part.items():
        for y in range(h):
            for x in range(w):
                c = fn(face, x, y)
                if c: px[x0+x, y0+y] = c + (255,)


def shade(c, f): return tuple(max(0, min(255, int(v*f))) for v in c)
def noise(c, amt=.04): return shade(c, 1 + random.uniform(-amt, amt))


MASK = (150, 200, 226); MASKd = (112, 165, 196); WHITE = (238, 240, 243); GREY = (196, 201, 209)
WELL = (52, 122, 66); WELLd = (34, 86, 46); MUD = (104, 72, 44); MUDd = (78, 53, 32); RED = (205, 44, 44)
SOCK = (222, 186, 150); SOCKd = (196, 156, 120); FOAM = (236, 226, 204); FOAMd = (206, 192, 164); BLUE = (62, 104, 176)
PAD = (206, 214, 226); PADd = (166, 176, 194); HI = (240, 240, 244); SUIT = (244, 246, 248); SUITd = (208, 214, 222)
TAPE = (70, 140, 214); VISOR = (150, 196, 214)
NAVY = (44, 58, 92); NAVYd = (30, 40, 66); POCKET = (62, 78, 118); BELT = (74, 52, 36); DECT = (110, 214, 130); SOLE = (58, 60, 68)


# Neusmasker: covers mouth and chin, the nose stays proudly outside.
def mask(face, x, y):
    if face == 'front': return (MASKd if y == 6 and x % 2 else MASK) if y >= 6 else None
    if face in ('right', 'left'): return WHITE if y == 5 or (y == 6 and x in (3, 4)) else None
    return None


# Halskraag: foam collar with a chin rest and a blue closing strip.
def collar(face, x, y):
    if face in ('top', 'bottom'): return FOAMd if face == 'bottom' else None
    if y < 6: return None
    if face == 'back' and x in (3, 4): return BLUE
    return noise(FOAM) if y == 6 else FOAMd


def wellies(face, x, y):
    if face == 'top': return None
    if face == 'bottom': return MUDd
    if y < 5: return None
    if y == 5: return WELLd
    if y >= 10 or (y == 9 and x % 2): return noise(MUD, .1)
    if face in ('right', 'left') and (x, y) in {(1, 7), (2, 7), (1, 6), (2, 8), (1, 8), (2, 6)}: return RED if y == 7 else WHITE
    return noise(WELL)


def stockings(face, x, y):
    if face == 'top': return None
    if y == 0: return WHITE
    if y == 1: return SOCKd
    if face == 'bottom': return SOCKd
    return SOCKd if y % 3 == 0 else noise(SOCK, .02)


def stockings_waist(face, x, y):
    if face in ('top', 'bottom') or y < 9: return None
    return WHITE if y == 9 else noise(SOCK, .02)


# Wachtbroek: navy cargo trousers with thigh pockets, a pen and the DECT on the belt.
def duty_legs(face, x, y):
    if face == 'top': return None
    if face == 'bottom': return NAVYd
    if face in ('right', 'left') and 4 <= y <= 7:
        if y == 4: return NAVYd
        if (x, y) == (1, 5): return HI
        return POCKET if x in (1, 2) else NAVYd
    if face == 'front' and y == 6: return POCKET
    if y == 11: return NAVYd
    return noise(NAVY, .06)


def duty_waist(face, x, y):
    if face in ('top', 'bottom') or y < 8: return None
    if y == 8: return GREY if face == 'front' and x in (3, 4) else BELT
    if face == 'front' and x == 6: return DECT if y == 9 else BELT
    return noise(NAVY, .06)


# Loopgips: a plaster walking cast up to the knee, blue straps, signatures and a rubber sole.
def cast(face, x, y):
    if face == 'top': return None
    if face == 'bottom': return SOLE
    if y < 5: return None
    if y == 11: return SOLE
    if y in (6, 9): return BLUE
    if (face, x, y) in {('front', 1, 7), ('front', 2, 8), ('right', 2, 7), ('left', 1, 8)}: return RED
    if (face, x, y) in {('right', 1, 8), ('left', 2, 7), ('back', 2, 8)}: return WELL
    return noise(WHITE, .03)


def hip_legs(face, x, y):
    if face == 'top': return None
    if face in ('right', 'left') and 1 <= y <= 5: return PADd if y in (1, 5) or x in (0, 3) else PAD
    if y <= 6: return noise(HI, .02)
    if y == 7: return BLUE
    return None


def hip_waist(face, x, y):
    if face in ('top', 'bottom') or y < 7: return None
    if y == 7: return BLUE
    if face in ('right', 'left'): return PAD
    return noise(HI, .02)


def suit_body(face, x, y):
    if face == 'top': return SUITd if x in (3, 4) else SUIT
    if face == 'bottom': return SUITd
    if face == 'front':
        if x in (3, 4): return TAPE if x == 3 else SUITd
        if (x, y) in {(6, 2), (6, 3), (5, 2)}: return (232, 190, 40)
    if face in ('right', 'left') and x in (1, 2): return TAPE
    if y == 8: return SUITd
    return noise(SUIT, .015)


def suit_arm(face, x, y):
    if face == 'top': return SUIT
    if face == 'bottom' or y >= 10: return TAPE
    if y == 9: return SUITd
    return TAPE if face == 'right' and x == 1 else noise(SUIT, .015)


# name: (humanoid layer parts, leggings layer parts)
WORN = {
    'neusmasker': ([(HEAD, mask)], []),
    'halskraag': ([(HEAD, collar)], []),
    'festival_wellies': ([(LEG, wellies)], []),
    'steunkousen': ([], [(LEG, stockings), (BODY, stockings_waist)]),
    'heupbeschermer': ([], [(LEG, hip_legs), (BODY, hip_waist)]),
    'covid_suit': ([(BODY, suit_body), (ARM, suit_arm)], []),
    'wachtbroek': ([], [(LEG, duty_legs), (BODY, duty_waist)]),
    'loopgips': ([(LEG, cast)], []),
}
for name, layers in WORN.items():
    for folder, parts in zip(('humanoid', 'humanoid_leggings'), layers):
        im = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
        for part, fn in parts: paint(im, part, fn)
        im.save(f'{A}/entity/equipment/{folder}/{name}.png')

PAL = {'m': MASK, 'M': MASKd, 'w': WHITE, 'g': GREY, 'e': WELL, 'E': WELLd, 'u': MUD, 'U': MUDd, 'r': RED, 's': SOCK, 'S': SOCKd,
       'f': FOAM, 'F': FOAMd, 'b': BLUE, 'p': PAD, 'P': PADd, 'c': SUIT, 'C': SUITd, 't': TAPE, 'n': NAVY, 'N': NAVYd, 'k': POCKET, 'B': BELT, 'd': DECT, 'o': SOLE, 'y': (232, 190, 40)}
ICONS = {
'neusmasker': """
................
................
................
.w............w.
w.w..........w.w
w..wmmmmmmmmw..w
w..mmmmmmmmmm..w
w..MMMMMMMMMM..w
w..mmmmmmmmmm..w
w..MMMMMMMMMM..w
.w.mmmmmmmmmm.w.
..wmMMMMMMMMmw..
....mmmmmmmm....
.....MMMMMM.....
................
................""",
'halskraag': """
................
................
................
.....FFFFFF.....
...FFffffffFF...
..FffFFFFFFffF..
..FfF......FfF..
..FffF....FffF..
..FfffFFFFfffFb.
..FffffffffffFbb
..FffffFFffffFbb
..FfffFffFfffFb.
...FffffffffF...
....FFFFFFFF....
................
................""",
'festival_wellies': """
................
................
..EEEE....EEEE..
..eeee....eeee..
..ewre....ewre..
..errr....errr..
..ewre....ewre..
..eeee....eeee..
..eeeu....eeeu..
..eeeee...ueeee.
..ueeeeu..eueeeu
..uuuuuu..uuuuuu
..UUUUUU..UUUUUU
................
................
................""",
'steunkousen': """
................
...wwwwwwwwww...
...ssssssssss...
...SSSSSSSSSS...
...ssss..ssss...
...ssss..ssss...
...SSSS..SSSS...
...ssss..ssss...
...ssss..ssss...
...SSSS..SSSS...
...ssss..ssss...
...ssss..ssss...
...SSSS..SSSS...
...ssss..ssss...
................
................""",
'wachtbroek': """
................
...BBBBggBBBB...
...nnnnNNnndn...
...nnnnNNnndn...
...nnnnNNnnnn...
...nnnnNNnnnn...
..NNNnn..nnNNN..
..kwkNn..nNkkk..
..kkkNn..nNkkk..
..NNNnn..nnNNN..
...nnnn..nnnn...
...nnnn..nnnn...
...nnnn..nnnn...
...NNNN..NNNN...
................
................""",
'loopgips': """
................
................
..wwww....wwww..
..wwww....wwww..
..bbbb....bbbb..
..wrww....wwew..
..wwew....wrww..
..wwww....wwww..
..bbbb....bbbb..
..wwwww...wwwww.
..wrwwww..wwewww
..wwwwww..wwwwww
..oooooo..oooooo
...oooo....oooo.
................
................""",
'heupbeschermer': """
................
................
...bbbbbbbbbb...
..PwwwwwwwwwwP..
.PppwwwwwwwwppP.
.PppwwwwwwwwppP.
.PppwwwggwwwppP.
.PppwwwggwwwppP.
.PppwwwggwwwppP.
..PwwwwggwwwwP..
...wwww..wwww...
...bbbb..bbbb...
................
................
................
................""",
'covid_suit': """
................
...ccc....ccc...
..ccccCttCcccc..
.cccccctCcccccc.
.ctc.cctCyy.ctc.
.ctc.cctCyc.ctc.
.ctc.cctCcc.ctc.
.ccc.cctCcc.ccc.
.CCC.CCtCCC.CCC.
.ttt.cctCcc.ttt.
.....cctCcc.....
.....cctCcc.....
.....cctCcc.....
.....CCCCCC.....
................
................""",
}
for name, grid in ICONS.items():
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(grid.strip('\n').split('\n')):
        for x, ch in enumerate(row):
            if ch in PAL: im.putpixel((x, y), PAL[ch] + (255,))
    im.save(f'{A}/item/{name}.png')
