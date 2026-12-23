"""Paints the Spoedbord (a digital screen of 3 by 2 blocks, on the wall or on legs; plus the small one-block board from older worlds)
and writes its models and blockstates. What the screen shows is drawn by SpoedbordRenderer.java; keep the frame, legs and depth in step.
Run: python3 tools/spoedbord_assets.py (needs Pillow)"""
import json, os
from PIL import Image

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/hospimc')

def write(path, obj):
    json.dump(obj, open(os.path.join(A, path), 'w'), indent=2)

def shade(c, k): return tuple(max(0, min(255, round(v * k))) for v in c)

# ── textures ──
CASE, GLASS, RED, WHITE = (206, 212, 216), (15, 25, 38), (200, 30, 32), (244, 244, 240)
case = Image.new('RGB', (16, 16))
for y in range(16):
    for x in range(16): case.putpixel((x, y), shade(CASE, (1.0, .97, 1.02, .98, 1.01)[(x * 3 + y * 7) % 5]))
case.save(os.path.join(A, 'textures/block/spoedbord_case.png'))

glass = Image.new('RGB', (16, 16))
for y in range(16):
    for x in range(16): glass.putpixel((x, y), shade(GLASS, 1.12 if y % 4 == 0 else 1.0))
glass.save(os.path.join(A, 'textures/block/spoedbord_glass.png'))

# the item: a tiny screen with a header, a running call and three waiting ones
icon = Image.new('RGB', (32, 32), GLASS)
def bar(x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1): icon.putpixel((x, y), c)
bar(0, 0, 28, 4, RED); bar(2, 1, 3, 4, WHITE); bar(1, 2, 4, 3, WHITE); bar(6, 2, 14, 3, WHITE)
bar(1, 5, 27, 10, (27, 44, 63)); bar(1, 5, 3, 10, (255, 170, 0)); bar(5, 6, 16, 7, WHITE); bar(5, 8, 25, 9, (53, 73, 94)); bar(5, 8, 17, 9, (255, 170, 0))
for i, c in enumerate(((85, 255, 85), (255, 255, 85), (255, 85, 85))):
    bar(2, 11 + 2 * i, 6, 12 + 2 * i, c); bar(8, 11 + 2 * i, 21 - 3 * i, 12 + 2 * i, (127, 149, 168))
icon.save(os.path.join(A, 'textures/block/spoedbord_item.png'))

# ── models: seen from the front, x from the left and y from the top; the front looks north ──
def box(x, y, w, h, z0, z1, tex, glow=0, uv=None):
    e = {'from': [16 - x - w, 16 - y - h, z0], 'to': [16 - x, 16 - y, z1], 'faces': {}}
    if glow: e['light_emission'] = glow
    for f in ('north', 'south', 'east', 'west', 'up', 'down'):
        a, b = (w, h) if f in ('north', 'south') else (z1 - z0, h) if f in ('east', 'west') else (w, z1 - z0)
        e['faces'][f] = {'texture': tex, 'uv': uv if uv and f == 'north' else [0, 0, a, b]}
    return e

def screen(w, h, front, back, legs=()):
    """A screen of w by h pixels: glass with a frame of 1 pixel that sticks out. back = how deep it is; legs = where they start."""
    out = [box(1, 1, w - 2, h - 2, front, front + .25, '#glass', 15), box(1, 1, w - 2, h - 2, front + .25, back, '#case')]
    for x, y, a, b in ((0, 0, w, 1), (0, h - 1, w, 1), (0, 1, 1, h - 2), (w - 1, 1, 1, h - 2)): out.append(box(x, y, a, b, front - .75, back, '#case'))
    for x in legs: out += [box(x, h, 2, 3, 7.25, 8.75, '#case'), box(x, h + 3, 2, 1, 4, 12, '#case')]
    return out

def piece(elements, col, row):
    """The part of a big model (its top left block at 0, 0) that lies in one block. Faces on the cut are left out."""
    out = []
    for e in elements:
        # a block further to the right lies further to the west (lower x)
        lo, hi = [e['from'][0] + 16 * col, e['from'][1] + 16 * row, e['from'][2]], [e['to'][0] + 16 * col, e['to'][1] + 16 * row, e['to'][2]]
        a, b = [max(lo[0], 0), max(lo[1], 0), lo[2]], [min(hi[0], 16), min(hi[1], 16), hi[2]]
        if a[0] >= b[0] or a[1] >= b[1]: continue
        cut = {'west': lo[0] < 0, 'east': hi[0] > 16, 'down': lo[1] < 0, 'up': hi[1] > 16}
        faces = {}
        for f, v in e['faces'].items():
            if cut.get(f): continue
            w, h = (b[2] - a[2] if f in ('east', 'west') else b[0] - a[0]), (b[2] - a[2] if f in ('up', 'down') else b[1] - a[1])
            faces[f] = {'texture': v['texture'], 'uv': [0, 0, w, h]}
        out.append({k: v for k, v in e.items() if k == 'light_emission'} | {'from': a, 'to': b, 'faces': faces})
    return out

TEX = {k: f'hospimc:block/spoedbord_{k}' for k in ('case', 'glass')} | {'particle': 'hospimc:block/spoedbord_case'}
SMALL = {'false': screen(16, 16, 14.75, 16), 'true': screen(16, 12, 7.25, 9, (1.5, 12.5))}
BIG = {'false': screen(48, 32, 14.75, 16), 'true': screen(48, 28, 7.25, 9, (5, 41))}
PARTS = {f'{row}{side}': (col, r) for r, row in enumerate(('top', 'bottom')) for col, side in enumerate(('_left', '', '_right'))}

variants = {}
for standing in ('false', 'true'):
    for part in ('single', *PARTS):
        name = 'spoedbord' + ('' if part == 'single' else '_' + part) + ('_standing' if standing == 'true' else '')
        write(f'models/block/{name}.json', {'parent': 'minecraft:block/block', 'textures': TEX,
              'elements': SMALL[standing] if part == 'single' else piece(BIG[standing], *PARTS[part])})
        for f, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
            variants[f'facing={f},part={part},standing={standing}'] = {'model': f'hospimc:block/{name}'} | ({'y': r} if r else {})
write('blockstates/spoedbord.json', {'variants': variants})

mini = [box(1, 3.5, 14, 9, 7.25, 8.75, '#screen', 15, [0, 0, 14, 9])]
for x, y, a, b in ((0, 2.5, 16, 1), (0, 12.5, 16, 1), (0, 3.5, 1, 9), (15, 3.5, 1, 9)): mini.append(box(x, y, a, b, 6.75, 9, '#case'))
mini.append(box(1, 3.5, 14, 9, 8.75, 9, '#case'))
write('models/item/spoedbord.json', {'parent': 'minecraft:block/block', 'textures': TEX | {'screen': 'hospimc:block/spoedbord_item'}, 'elements': mini,
    'gui_light': 'front', 'display': {
    'gui': {'rotation': [0, 180, 0], 'scale': [.95, .95, .95]},
    'fixed': {'rotation': [0, 0, 0], 'scale': [1, 1, 1]},
    'ground': {'translation': [0, 3, 0], 'scale': [.4, .4, .4]},
    'thirdperson_righthand': {'rotation': [75, 225, 0], 'translation': [0, 2.5, 0], 'scale': [.375, .375, .375]},
    'firstperson_righthand': {'rotation': [0, 160, 0], 'translation': [0, 2, 0], 'scale': [.4, .4, .4]},
    'firstperson_lefthand': {'rotation': [0, 200, 0], 'translation': [0, 2, 0], 'scale': [.4, .4, .4]}}})
write('items/spoedbord.json', {'model': {'type': 'minecraft:model', 'model': 'hospimc:item/spoedbord'}})
