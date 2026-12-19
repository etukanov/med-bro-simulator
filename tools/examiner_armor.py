import os
"""Worn outfits (64x32) for the five exam bosses. Heads cover the face where the boss should look human."""
import random, json, os
from PIL import Image
random.seed(11)
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/hospimc')
def box(u, v, w, h, d):
    return {'top': (u+d, v, w, d), 'bottom': (u+d+w, v, w, d), 'right': (u, v+d, d, h),
            'front': (u+d, v+d, w, h), 'left': (u+d+w, v+d, d, h), 'back': (u+d+w+d, v+d, w, h)}
HEAD = box(0, 0, 8, 8, 8); HAT = box(32, 0, 8, 8, 8); BODY = box(16, 16, 8, 12, 4); ARM = box(40, 16, 4, 12, 4); LEG = box(0, 16, 4, 12, 4)
def paint(im, part, fn):
    px = im.load()
    for face, (x0, y0, w, h) in part.items():
        for y in range(h):
            for x in range(w):
                c = fn(face, x, y, w, h)
                if c: px[x0+x, y0+y] = c + (255,)
def sh(c, f): return tuple(max(0, min(255, int(v*f))) for v in c)
def nz(c, a=.05): return sh(c, 1 + random.uniform(-a, a))
SKIN=(214,170,130); SKINd=(180,135,100); K=(30,30,34); W=(238,238,242); EYE=(60,90,150)

def face(x, y, hair, hair_rows=2, glasses=None, mustache=None, brows=K):
    if y < hair_rows: return hair
    if y == hair_rows and x in (1, 2, 5, 6): return brows
    if y == 4:
        if glasses and x in (0, 3, 4, 7): return glasses
        return W if x in (1, 5) else (EYE if x in (2, 6) else SKIN)
    if glasses and y == 3 and x in (1, 2, 5, 6): return glasses
    if mustache and y == 6 and 2 <= x <= 5: return mustache
    if y == 6 and x in (3, 4): return SKINd
    if y == 5 and x in (3, 4): return SKINd
    return nz(SKIN, .03)
def human_head(hair, **kw):
    def f(fc, x, y, w, h):
        if fc == 'top': return nz(hair)
        if fc == 'bottom': return SKINd
        if fc == 'front': return face(x, y, hair, **kw)
        if fc == 'back': return nz(hair) if y < 6 else SKINd
        return nz(hair) if y < 3 or (y < 5 and ((fc == 'right' and x < 5) or (fc == 'left' and x > 2))) else nz(SKIN, .03)
    return f

def suit(cloth, shirt, tie, pin=None, extra=None):
    def body(fc, x, y, w, h):
        if fc in ('top', 'bottom'): return sh(cloth, .85)
        c = nz(cloth, .04)
        if pin and x % 3 == 2: c = pin
        if fc == 'front':
            if extra:
                e = extra(x, y)
                if e: return e
            if y <= 1 and x in (2, 5): return shirt
            if x in (3, 4) and y <= 6: return tie if y >= 1 or True else shirt
            if x in (2, 5) and 2 <= y <= 4: return sh(cloth, .75)
        return c if fc in ('front', 'back') else sh(c, .9)
    def arm(fc, x, y, w, h):
        if fc == 'top': return cloth
        if fc == 'bottom' or y == 11: return None
        if y == 10: return shirt
        return nz(cloth, .04) if fc != 'left' else sh(nz(cloth, .04), .9)
    return body, arm
def trousers(cloth, belt=K, buckle=(200,200,210)):
    def legs(fc, x, y, w, h):
        if fc == 'top': return None
        if fc == 'bottom': return sh(cloth, .8)
        return nz(cloth, .04) if fc in ('front', 'back') else sh(nz(cloth, .04), .9)
    def waist(fc, x, y, w, h):
        if fc in ('top', 'bottom') or y < 7: return None
        if y == 7: return buckle if fc == 'front' and x in (3, 4) else belt
        return nz(cloth, .04)
    return legs, waist
def shoes(col, sole=(30,26,22)):
    def f(fc, x, y, w, h):
        if fc == 'top' or y < 9: return None
        if fc == 'bottom' or y == 11: return sole
        return nz(col, .05)
    return f

OUT = {}
# 1. Admission Exam Proctor: gray cardigan, round glasses, gray mustache, clipboard look
GR=(120,122,128); GRd=(90,92,98)
b, a = suit(GR, W, (60,90,150), extra=lambda x, y: (W if (x, y) in {(6,3),(6,4)} else None))
l, wa = trousers((70,72,80))
OUT['proctor'] = (human_head((150,150,155), glasses=K, mustache=(170,170,175)), b, a, shoes((40,36,32)), l, wa)
# 2. Professor of Anatomy (skeleton): mortarboard + round glasses over the skull, lab coat, red bow tie
MB=(25,25,30); GOLD=(225,185,70); LC=(236,236,240)
def anat_head(fc, x, y, w, h):
    if fc == 'top': return GOLD if (x, y) in {(3,3),(4,3),(4,4),(5,5),(6,6)} else MB
    if fc == 'bottom': return None
    if y == 0: return MB
    if fc == 'front' and y == 4 and x in (0, 3, 4, 7): return (180,180,190)
    if fc == 'front' and y == 3 and x in (1, 2, 5, 6): return (180,180,190)
    if fc == 'right' and y == 1 and x == 4: return GOLD          # tassel
    if fc == 'right' and y in (2, 3) and x == 4: return GOLD
    return None
def anat_body(fc, x, y, w, h):
    if fc in ('top', 'bottom'): return LC
    if fc == 'front':
        if y == 0 and x in (3, 4): return (190,30,40)
        if y == 0 and x in (2, 5): return (150,20,30)
        if x in (3, 4): return (60,60,66)          # open coat shows dark shirt
        if (x, y) in {(1,3),(1,4)}: return (60,110,200)   # pens in pocket
    return nz(LC, .03)
def anat_arm(fc, x, y, w, h):
    if fc == 'top': return LC
    if fc == 'bottom' or y == 11: return None
    return nz(LC, .03)
l, wa = trousers((40,40,46))
OUT['anatomy'] = (anat_head, anat_body, anat_arm, shoes((30,28,26)), l, wa)
# 3. Clinical Skills Examiner: royal blue scrubs, navy surgical cap, stethoscope, stern face
RB=(40,80,170); NV=(25,35,80); ST=(60,60,66); SIL=(205,205,215)
def clin_head(fc, x, y, w, h):
    if fc == 'top': return nz(NV)
    if fc == 'bottom': return SKINd
    if fc == 'front': return face(x, y, NV, brows=(40,30,20))
    if fc == 'back': return nz(NV) if y < 4 else SKINd
    return nz(NV) if y < 3 else nz(SKIN, .03)
def clin_body(fc, x, y, w, h):
    if fc in ('top', 'bottom'): return ST if fc == 'top' and y == 0 else RB
    if fc == 'front':
        if y == 0 and 2 <= x <= 5: return sh(RB, .7)
        if y == 1 and x in (3, 4): return sh(RB, .7)
        if x in (1, 6) and 0 <= y <= 3: return ST
        if (x, y) == (6, 4): return SIL
        if y in (6, 7) and x in (1, 2): return sh(RB, .8)          # pocket
        if (x, y) in {(1,5),(2,5)}: return W                        # pen
    if fc == 'back' and y == 0: return ST
    return nz(RB, .04) if fc in ('front', 'back') else sh(nz(RB, .04), .9)
def clin_arm(fc, x, y, w, h):
    if fc == 'top': return RB
    if fc == 'bottom' or y >= 6: return None if y >= 6 and y != 5 else RB      # short sleeves
    return nz(RB, .04)
l, wa = trousers(RB, belt=sh(RB, .7), buckle=W)
OUT['clinical'] = (clin_head, clin_body, clin_arm, shoes((235,235,240), (180,180,185)), l, wa)
# 4. Head of Department: black suit, gold tie, gold glasses, slicked gray hair
BL=(28,28,32)
b, a = suit(BL, W, GOLD, extra=lambda x, y: (GOLD if (x, y) in {(1,2)} else (W if (x, y) == (6, 2) else None)))
l, wa = trousers(BL, belt=(60,40,25), buckle=GOLD)
OUT['head'] = (human_head((130,130,135), hair_rows=2, glasses=GOLD), b, a, shoes((20,18,16)), l, wa)
# 5. RIZIV Board Examiner (wither skeleton): white judge wig, black robe, gold chain with medallion, white collar bands
WIG=(232,228,215); WIGd=(200,195,180); ROBE=(18,18,22); RED=(150,20,30)
def riz_head(fc, x, y, w, h):
    curl = WIGd if (x + y) % 3 == 0 else WIG
    if fc == 'top': return curl
    if fc == 'bottom': return None
    if fc == 'front': return curl if y < 2 or (x in (0, 7) and y < 7) else None
    if fc == 'back': return curl
    return curl                     # sides fully curled, down to the jaw
def riz_body(fc, x, y, w, h):
    if fc in ('top', 'bottom'): return ROBE
    if fc == 'front':
        chain = {(1,0),(1,1),(2,2),(2,3),(3,4),(4,4),(5,3),(5,2),(6,1),(6,0)}
        if (x, y) in chain: return GOLD
        if (x, y) in {(3,5),(4,5),(3,6),(4,6)}: return (240,200,80) if (x + y) % 2 else RED
        if y in (0, 1, 2) and x in (3, 4): return W                       # collar bands
        if x in (3, 4) and y > 7: return sh(ROBE, 1.6)
    if fc == 'back' and y in (0, 1): return GOLD if x in (0, 7) else ROBE
    return nz(ROBE, .1)
def riz_arm(fc, x, y, w, h):
    if fc == 'top': return ROBE
    if fc == 'bottom' or y == 11: return None
    if y in (8, 9): return RED                       # red sleeve bands
    return nz(ROBE, .1)
def riz_legs(fc, x, y, w, h):
    if fc == 'top': return None
    if fc == 'bottom': return ROBE
    return nz(ROBE, .1) if y < 10 else None           # robe hangs to the shins
def riz_waist(fc, x, y, w, h):
    if fc in ('top', 'bottom') or y < 7: return None
    if y == 8: return RED
    return nz(ROBE, .1)
OUT['riziv'] = (riz_head, riz_body, riz_arm, shoes((20,18,16)), riz_legs, riz_waist)

for name, (hd, bd, ar, bo, lg, wa) in OUT.items():
    top = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    paint(top, HEAD, hd); paint(top, BODY, bd); paint(top, ARM, ar); paint(top, LEG, bo)
    top.save(f'{A}/textures/entity/equipment/humanoid/examiner_{name}.png')
    low = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    paint(low, LEG, lg); paint(low, BODY, wa)
    low.save(f'{A}/textures/entity/equipment/humanoid_leggings/examiner_{name}.png')
    json.dump({"layers": {k: [{"texture": f"hospimc:examiner_{name}"}] for k in ("humanoid", "humanoid_baby", "humanoid_leggings")}},
              open(f'{A}/equipment/examiner_{name}.json', 'w'), indent=2)
    for slot in ('head', 'chest', 'legs', 'feet'):
        json.dump({"model": {"type": "minecraft:model", "model": "minecraft:item/paper"}}, open(f'{A}/items/examiner_{name}_{slot}.json', 'w'), indent=2)
lp = A + '/lang/en_us.json'; L = json.load(open(lp))
for name in OUT:
    for slot in ('head', 'chest', 'legs', 'feet'): L[f'item.hospimc.examiner_{name}_{slot}'] = f'Examiner outfit ({name}, {slot})'
json.dump(L, open(lp, 'w'), indent=2, ensure_ascii=False)
print('ok')
