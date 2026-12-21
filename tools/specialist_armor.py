import os
"""Paints distinctive worn textures (64x32) and item icons (16x16) for the three specialist armor sets."""
import random
from PIL import Image
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/hospimc/textures')
random.seed(7)

def box(u, v, w, h, d):
    return {'top': (u+d, v, w, d), 'bottom': (u+d+w, v, w, d), 'right': (u, v+d, d, h),
            'front': (u+d, v+d, w, h), 'left': (u+d+w, v+d, d, h), 'back': (u+d+w+d, v+d, w, h)}
HEAD = box(0, 0, 8, 8, 8); BODY = box(16, 16, 8, 12, 4); ARM = box(40, 16, 4, 12, 4); LEG = box(0, 16, 4, 12, 4)

def paint(im, part, fn, faces=None):
    px = im.load()
    for face, (x0, y0, w, h) in part.items():
        if faces and face not in faces: continue
        for y in range(h):
            for x in range(w):
                c = fn(face, x, y, w, h)
                if c: px[x0+x, y0+y] = c + (255,) if len(c) == 3 else c

def sh(c, f): return tuple(max(0, min(255, int(v*f))) for v in c)
def noise(c, amt=0.06): return sh(c, 1 + random.uniform(-amt, amt))

# ───────────────────────── SURGEON ─────────────────────────
G=(46,112,100); Gd=(30,80,70); Gl=(78,146,130); M=(160,205,228); Md=(125,175,205); K=(38,38,44); L=(130,210,240)
GLOVE=(96,150,215); GLOVEd=(70,120,185); B=(135,20,20); Bd=(90,10,10); W=(240,240,244); LAMP=(255,248,190)
blood = {(2,7),(3,7),(2,8),(5,9),(6,9),(6,10),(1,10),(4,6)}
def surgeon_head(face, x, y, w, h):
    if face == 'top':
        return W if (x+2*y) % 5 == 0 else noise(G, .04)
    if face == 'bottom': return None
    if face == 'front':
        if y <= 1: return Gd if y == 1 else noise(G, .04)
        if y == 2: return LAMP if x in (3, 4) else (K if x in (2, 5) else None)
        if y == 3: return K
        if y == 4: return L if x in (1, 2, 5, 6) else K
        if y == 5: return Md if x in (0, 7) else M
        if y == 6: return Md if x % 2 else M
        if y == 7: return M if 1 <= x <= 6 else None
        return None
    # sides / back
    if y <= 1: return W if (x+y) % 5 == 0 else noise(G, .04)
    if y == 2: return Gd
    if face == 'back' and y in (3, 4) and x in (3, 4): return Gl   # cap ties
    if face in ('right', 'left') and y == 3: return K if (face == 'right' and x >= 4) or (face == 'left' and x <= 3) else None  # loupe band
    if face in ('right', 'left') and y == 5: return Md    # mask straps
    if face == 'back' and y == 5: return Md
    return None
def surgeon_body(face, x, y, w, h):
    if face == 'bottom': return Gd
    if face == 'top': return Gd if x in (3, 4) else G
    base = noise(G, .05)
    if face == 'front':
        if y == 0 and x in (3, 4): return Gd
        if y == 1 and x in (3, 4): return Gd
        if (x, y) in blood: return Bd if (x+y) % 2 else B
        if y in (2, 3) and x == 6: return W        # ID badge
        if x in (0, 7): return sh(G, .85)
        return base
    if face == 'back':
        if y in (1, 6) and 2 <= x <= 5: return W   # ties
        if x in (3, 4): return Gd                    # opening
        return base
    return sh(base, .85)
def surgeon_arm(face, x, y, w, h):
    if face == 'top': return G
    if face == 'bottom': return GLOVEd
    if y >= 10: return GLOVE if (x+y) % 3 else GLOVEd
    if y in (8, 9): return Gl if (x+y) % 2 else sh(Gl, .9)
    if face == 'front' and (x, y) in {(1, 6), (2, 7)}: return B
    return noise(G if face != 'right' else sh(G, .9), .05)
def surgeon_legs(face, x, y, w, h):
    if face in ('top',): return None
    if face == 'bottom': return Gd
    if y >= 11: return Gd
    if face == 'front' and x == 1: return Gl
    if face == 'left' or face == 'right': return sh(G, .88)
    return noise(G, .05)
def surgeon_waist(face, x, y, w, h):
    if face in ('top', 'bottom') or y < 7: return None
    if face == 'front':
        if y == 7 and x in (3, 4): return W
        if y == 8 and x in (2, 5): return W
        if y == 9 and x in (3, 4): return W
        if y == 7: return Gd
    if y == 7: return Gd
    return noise(G, .05)
def surgeon_boots(face, x, y, w, h):
    if face == 'top': return None
    if face == 'bottom': return Md
    if y < 8: return None
    if y == 8: return Md          # elastic
    if y == 11: return sh(M, .8)
    return M if (x+y) % 4 else sh(M, .93)

# ───────────────────────── CONSULTANT ─────────────────────────
N=(32,42,74); Nd=(20,27,50); Np=(64,78,118); T=(175,28,40); Td=(120,15,25); GOLD=(225,185,70); ST=(70,70,78); SIL=(205,205,215)
BR=(105,62,30); BRd=(68,38,18); BRl=(150,95,50); LACE=(190,160,110)
def pin(x, y): return Np if x % 3 == 2 else noise(N, .04)
def cons_head(face, x, y, w, h):
    if face == 'front':
        if y == 3: return K if x in (1, 2, 5, 6) else None
        if y == 4: return (190, 215, 235) if x in (1, 2, 5, 6) else K
        return None
    if face in ('right', 'left') and y == 4:
        return K if (face == 'right' and x >= 2) or (face == 'left' and x <= 5) else None
    return None
def suit_body(face, x, y, w, h):
    if face == 'top': return ST if y == 0 or x in (0, 7) else N
    if face == 'bottom': return Nd
    if face == 'front':
        shirt = {(2,0),(5,0)}
        tie = {(3,0),(4,0),(3,1),(4,1),(3,2),(4,2),(3,3),(4,3),(3,4),(4,4),(3,5),(4,5),(3,6)}
        lapel = {(1,0),(6,0),(2,1),(5,1),(2,2),(5,2),(2,3),(5,3),(2,4),(5,4),(3,7),(4,7)}
        if (x, y) in tie: return Td if (y in (1, 6) or (x == 4 and y > 2)) else T
        if (x, y) in shirt: return W
        if (x, y) in lapel: return Nd
        if x == 1 and 1 <= y <= 4: return ST         # stethoscope tube
        if x == 1 and y == 5: return SIL              # chest piece
        if (x, y) in {(6, 2)}: return W               # pocket square
        if (x, y) in {(6, 3)}: return Nd
        if (x, y) in {(4, 8), (4, 10)}: return GOLD   # buttons
        if x in (0, 7) and y == 9: return Nd          # pocket flaps
        return pin(x, y)
    if face == 'back':
        if y == 0: return ST
        if y >= 9 and x in (3, 4): return Nd          # vent
        return pin(x, y)
    if y == 0: return ST
    return sh(pin(x, y), .9)
def suit_arm(face, x, y, w, h):
    if face == 'top': return N
    if face == 'bottom': return None
    if y == 11: return None
    if y == 10: return GOLD if face == 'right' and x == 1 else W
    if y == 9: return Nd
    return pin(x, y) if face != 'left' else sh(pin(x, y), .9)
def suit_legs(face, x, y, w, h):
    if face == 'top': return None
    if face == 'bottom': return Nd
    if face == 'front' and x == 1: return Np                 # crease
    return pin(x, y) if face in ('front', 'back') else sh(pin(x, y), .9)
# Medicine consultant: the navy suit above with a short-sleeved white coat over it (open at the front).
# The suit is always painted first so the random noise sequence (and the other sets) stays the same.
CW=(236,238,242); CWd=(200,204,212); PEN=(40,90,190)
def coat(x, y):
    return CWd if (x + 2*y) % 11 == 0 else CW
def cons_body(face, x, y, w, h):
    suit = suit_body(face, x, y, w, h)
    if face == 'top': return CWd if x in (0, 7) else (CW if x in (1, 2, 5, 6) else suit)
    if face == 'bottom': return suit
    if face == 'front':
        if x in (0, 1, 6, 7):                         # coat panels
            if x == 1 and 1 <= y <= 5: return suit    # stethoscope stays on top
            if (x, y) == (6, 2): return PEN           # pen in the breast pocket
            if x == 6 and y == 3: return CWd          # breast pocket
            if x in (0, 7) and y == 8: return CWd     # side pockets
            if x in (1, 6): return CWd if y == 0 else CW   # coat edge
            return coat(x, y)
        return suit
    if face == 'back':
        if y >= 9 and x in (3, 4): return CWd          # coat vent
        return coat(x, y)
    return sh(coat(x, y), .93)
def cons_arm(face, x, y, w, h):
    suit = suit_arm(face, x, y, w, h)
    if face == 'top': return CW
    if suit is None: return None
    if y <= 4: return coat(x, y) if face != 'left' else sh(coat(x, y), .93)   # short coat sleeve
    if y == 5: return CWd                                                       # sleeve hem
    return suit
def cons_legs(face, x, y, w, h):
    suit = suit_legs(face, x, y, w, h)
    if suit is None or face == 'bottom': return suit
    if y <= 3 and (face in ('back', 'left', 'right') or x in (0, 3)):   # coat tails over the thighs
        return CWd if y == 3 else (coat(x, y) if face != 'left' else sh(coat(x, y), .93))
    return suit
def cons_waist(face, x, y, w, h):
    if face in ('top', 'bottom') or y < 7: return None
    if y == 7:
        if face == 'front' and x in (3, 4): return GOLD
        return BRd
    return pin(x, y)
def cons_boots(face, x, y, w, h):
    if face == 'top': return None
    if face == 'bottom': return BRd
    if y < 9: return None
    if y == 11: return BRd
    if face == 'front' and y == 9: return LACE if x in (1, 2) else BR
    if face == 'front' and y == 10: return BRl if x == 1 else BR
    return BR

# ───────────────────────── HUISARTS ─────────────────────────
TW=(122,92,62); TWd=(92,68,44); TWl=(158,124,86); MU=(192,150,52); MUd=(160,120,38); MUl=(214,176,80)
WOOD=(105,65,32); SH=(150,188,224); SUEDE=(112,76,46); CO=(152,86,44); COd=(122,66,32); BOOT=(84,54,30); BOOTd=(56,36,20)
SOLE=(42,32,26); RED=(190,40,35); SOCK=(88,112,62)
def tweed(x, y):
    k = (x*7 + y*13) % 5
    return TWd if k == 0 else (TWl if k == 3 else noise(TW, .04))
def ha_head(face, x, y, w, h):
    if face == 'top': return WOOD if (x, y) in {(3, 3), (4, 3), (3, 4), (4, 4)} and False else (TWd if (x, y) == (3, 3) else tweed(x, y))
    if face == 'bottom': return None
    if face == 'front':
        if y == 0: return tweed(x, y)
        if y == 1: return TWd           # brim shadow
        if y == 2: return sh(TWd, .8) if 1 <= x <= 6 else None
        return None
    if face == 'back':
        if y <= 1: return tweed(x, y)
        if y == 2: return TWd if x in (3, 4) else None   # little strap
        return None
    if y <= 1: return tweed(x, y)
    return None
def knit(x, y, base=MU):
    if y % 2: base = sh(base, .93)
    return noise(base, .03)
def ha_body(face, x, y, w, h):
    if face == 'top': return SH if x in (3, 4) else MU
    if face == 'bottom': return MUd
    if face == 'front':
        if y <= 1 and x in (2, 5): return SH        # shirt collar
        if y <= 1 and x in (3, 4): return SH if y == 1 else (240, 240, 244)
        if x in (3, 4):                              # placket with buttons
            if y in (3, 6, 9) and x == 3: return WOOD
            return MUd if x == 4 else MUl
        if y in (8, 9) and x in (1, 2, 5, 6): return MUd if y == 8 else knit(x, y)   # pockets
        if x in (1, 6) and 2 <= y <= 7: return MUl if (y % 2) else MUd   # cable
        if y == 11: return MUd                        # ribbed hem
        return knit(x, y)
    if face == 'back':
        if y == 11: return MUd
        if x in (2, 5): return MUl if y % 2 else MUd
        return knit(x, y)
    return sh(knit(x, y), .9)
def ha_arm(face, x, y, w, h):
    if face == 'top': return MU
    if face == 'bottom': return None
    if y == 11: return None
    if y == 10: return MUd if x % 2 else sh(MUd, .9)        # ribbed cuff
    if face in ('right', 'back') and 5 <= y <= 7 and 1 <= x <= 2: return SUEDE   # elbow patch
    return knit(x, y) if face != 'left' else sh(knit(x, y), .9)
def ha_legs(face, x, y, w, h):
    if face == 'top': return None
    if face == 'bottom': return COd
    if y == 11: return COd
    return CO if x % 2 == 0 else COd      # corduroy ribs
def ha_waist(face, x, y, w, h):
    if face in ('top', 'bottom') or y < 7: return None
    if y == 7:
        if face == 'front' and x in (3, 4): return SIL
        return BOOTd
    return CO if x % 2 == 0 else COd
def ha_boots(face, x, y, w, h):
    if face == 'top': return None
    if face == 'bottom': return SOLE
    if y < 8: return None
    if y == 8: return SOCK if x % 2 else sh(SOCK, .85)
    if y == 11: return SOLE if (x + face.__len__()) % 2 else (60, 48, 38)
    if face == 'front' and x in (1, 2): return RED if (x + y) % 2 else BOOTd
    return BOOT if y == 9 else noise(BOOT, .05)

SETS = {
    'surgeon': (surgeon_head, surgeon_body, surgeon_arm, surgeon_boots, surgeon_legs, surgeon_waist),
    'consultant': (cons_head, cons_body, cons_arm, cons_boots, cons_legs, cons_waist),
    'huisarts': (ha_head, ha_body, ha_arm, ha_boots, ha_legs, ha_waist),
}
for name, (hd, bd, ar, bo, lg, wa) in SETS.items():
    top = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    paint(top, HEAD, hd); paint(top, BODY, bd); paint(top, ARM, ar); paint(top, LEG, bo)
    top.save(f'{A}/entity/equipment/humanoid/{name}.png')
    low = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    paint(low, LEG, lg); paint(low, BODY, wa)
    low.save(f'{A}/entity/equipment/humanoid_leggings/{name}.png')

# ───────────────────────── item icons ─────────────────────────
PAL = {'.': None, 'k': K, 'K': (20, 20, 24), 'g': G, 'G': Gd, 'l': Gl, 'm': M, 'M': Md, 'L': L, 'y': LAMP, 'b': GLOVE, 'r': B, 'w': W,
       'n': N, 'N': Nd, 'p': Np, 't': T, 'T': Td, 'o': GOLD, 's': ST, 'S': SIL, 'u': BR, 'U': BRd, 'h': BRl, 'e': LACE,
       'a': TW, 'A': TWd, 'z': TWl, 'q': MU, 'Q': MUd, 'Z': MUl, 'd': WOOD, 'c': SH, 'v': SUEDE, 'x': CO, 'X': COd,
       'W': (236,238,242), 'C': (200,204,212), 'B': (40,90,190), 'f': BOOT, 'F': BOOTd, 'i': SOLE, 'R': RED, 'j': SOCK, '1': (60, 60, 66)}
ICONS = {
'surgeon_loupes': """
................
................
....gggggggg....
...glgglgglgg...
..gggggggggggg..
..GGGGGGGGGGGG..
..k....yy....k..
..kkkkkkkkkkkk..
..kLLk.kk.kLLk..
...kkk....kkk...
...kLk....kLk...
...kkk....kkk...
................
....mmmmmmmm....
.....MmMmMm.....
................""",
'surgeon_gown': """
................
...ggg....ggg...
..gggggGGggggg..
.ggggggGGgggggg.
.ggg.gggggg.ggg.
.ggg.ggggwg.ggg.
.ggg.ggggwg.ggg.
.lll.grgggg.lll.
.bbb.grrggg.bbb.
.bb..ggggrg..bb.
.....gggggg.....
.....gggggg.....
.....ggggrg.....
.....GGGGGG.....
................
................""",
'surgeon_trousers': """
................
...GGGGGGGGGG...
...gggwwwwggg...
...ggggwwgggg...
...gggw..wggg...
...gggggggggg...
...ggggg.gggg...
...glgg..glgg...
...glgg..glgg...
...glgg..glgg...
...glgg..glgg...
...glgg..glgg...
...gggg..gggg...
...GGGG..GGGG...
................
................""",
'surgeon_shoes': """
................
................
................
................
................
................
..MMMM....MMMM..
..mmmm....mmmm..
..mmmm....mmmm..
..mmmmm...mmmmm.
..mmmmmm..mmmmmm
..MMMMMM..MMMMMM
................
................
................
................""",
'consultant_glasses': """
................
................
................
................
................
k..............k
k..............k
.kkkkkk..kkkkkk.
.kccccckkkccccck
.kccccck..kccck.
.kcccckk..kcccck
..kkkk.....kkkk.
................
................
................
................""",
'consultant_jacket': """
................
...WWWw..wWWW...
..WWWWNttNWWWW..
.WWWWWNttNWWWWW.
.WWWW.NttNWBWWW.
.CCCC.sNtN.WWWW.
.npn.WSnnN.WWWW.
.nnp.WnNNnW.nnp.
.npn.WnonnW.pnn.
.www.WnnnnW.www.
.....WnonnW.....
.....WnnnnW.....
.....WWnnWW.....
.....CCCCCC.....
................
................""",
'consultant_trousers': """
................
...UUUUooUUUU...
...nnpnnnnpnn...
...npnnnnnnpn...
...nnpnn.npnn...
...npnn..nnpn...
...nppn..nppn...
...npnn..npnn...
...nppn..nppn...
...npnn..npnn...
...nppn..nppn...
...npnn..npnn...
...nppn..nppn...
...NNNN..NNNN...
................
................""",
'consultant_shoes': """
................
................
................
................
................
................
..uuu.....uuu...
..ueeu....ueeu..
..uuehu...uuehu.
..uuuuhu..uuuuhu
..uuuuuu..uuuuuu
..UUUUUU..UUUUUU
................
................
................
................""",
'consultant_lens': "",
'huisarts_cap': """
................
................
................
................
.....aazaAa.....
...aAazaaAzaa...
..azaaAazaazaa..
..aaAazaaAazaA..
..AAAAAAAAAAAAa.
...AAAAAAAAAAAAA
....AAAAAAAAAA..
................
................
................
................
................""",
'huisarts_cardigan': """
................
...qqqc..cqqq...
..qqqqccccqqqq..
.qqqqqZccQqqqqq.
.qZq.qZdZQqZqZ.
.qqq.qqZZQq.qqq.
.qZq.qZZdQq.qZq.
.vvq.qqZZQq.qvv.
.vvq.qZZZQq.qvv.
.qqq.QQZdQQ.qqq.
.QQQ.qqZZQq.QQQ.
.....qqZZQq.....
.....qqZdQq.....
.....QQQQQQ.....
................
................""",
'huisarts_corduroys': """
................
...FFFFSSFFFF...
...xXxXxXxXxX...
...xXxXxXxXxX...
...xXxXx.XxXx...
...xXxX..XxXx...
...xXxX..XxXx...
...xXxX..XxXx...
...xXxX..XxXx...
...xXxX..XxXx...
...xXxX..XxXx...
...xXxX..XxXx...
...xXxX..XxXx...
...XXXX..XXXX...
................
................""",
'huisarts_boots': """
................
................
................
................
..jjj.....jjj...
..jjj.....jjj...
..fRf.....fRf...
..fRff....fRff..
..fRfff...fRfff.
..fffffF..fffffF
..ffffffF.ffffff
..iiiiiii.iiiiii
................
................
................
................""",
}
for name, g in ICONS.items():
    if not g: continue
    rows = g.strip('\n').split('\n')
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = im.load()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row[:16]):
            c = PAL.get(ch)
            if c: px[x, y] = c + (255,)
    im.save(f'{A}/item/{name}.png')
print('ok')
