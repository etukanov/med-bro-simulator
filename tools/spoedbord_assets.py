"""Paints the Spoedbord (a pinboard, on the wall or on legs) and writes its models and blockstates.
Run: python3 tools/spoedbord_assets.py (needs Pillow)"""
import json, os
from PIL import Image

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/hospimc')

def write(path, obj):
    json.dump(obj, open(os.path.join(A, path), 'w'), indent=2)

def shade(c, k): return tuple(max(0, min(255, round(v * k))) for v in c)

# ── textures ──
WOOD, CORK, RED, WHITE, INK = (122, 82, 46), (190, 142, 88), (200, 30, 32), (244, 244, 240), (52, 48, 60)
wood = Image.new('RGB', (16, 16))
for y in range(16):
    for x in range(16): wood.putpixel((x, y), shade(WOOD, (1.0, .92, 1.08, .96)[(y + (x // 5) * 3) % 4]))
wood.save(os.path.join(A, 'textures/block/spoedbord_wood.png'))

cork = Image.new('RGB', (16, 16))
for y in range(16):
    for x in range(16): cork.putpixel((x, y), shade(CORK, (1.0, .93, 1.05, 1.0, .88, 1.03, .97)[(x * 5 + y * 3 + x * y) % 7]))
for y in range(1, 4):                       # the red header with the white cross
    for x in range(1, 15): cork.putpixel((x, y), shade(RED, .82) if y == 3 else RED)
for x, y in ((7, 1), (8, 1), (6, 2), (7, 2), (8, 2), (9, 2), (7, 3), (8, 3)): cork.putpixel((x, y), WHITE)
cork.save(os.path.join(A, 'textures/block/spoedbord_cork.png'))

NOTES = {   # name: (u, v, paper, ink, rows); one note per triage colour
    'green': (0, 0, (84, 196, 84), (24, 92, 36), ['....', '#..#', '....', '.##.']),      # non-urgent: smiling
    'yellow': (4, 0, (246, 214, 62), (140, 108, 20), ['....', '###.', '....', '##..']),
    'orange': (8, 0, (242, 146, 40), (136, 66, 10), ['....', '.###', '....', '.##.']),
    'red': (0, 4, (226, 58, 54), WHITE, ['....', '.##.', '.##.', '....', '.##.']),        # !
    'black': (4, 4, INK, WHITE, ['.......', '.#####.', '.#.#.#.', '.#####.', '..#.#..', '.......']),   # Code Zwart: a skull
}
notes = Image.new('RGB', (16, 16), WHITE)
for u, v, paper, ink, rows in NOTES.values():
    for j, row in enumerate(rows):
        for i, c in enumerate(row): notes.putpixel((u + i, v + j), ink if c == '#' else paper)
PINS = {'white': (12, 0, WHITE), 'red': (13, 0, (214, 40, 40)), 'blue': (14, 0, (50, 104, 206))}
for u, v, c in PINS.values(): notes.putpixel((u, v), c)
notes.save(os.path.join(A, 'textures/block/spoedbord_notes.png'))

# ── models: seen from the front, x from the left and y from the top; the front looks north ──
def box(x, y, w, h, z0, z1, tex, uv=None, side=None, turn=0):
    """uv = the front (default: the same place on the texture); side = one spot for the other faces."""
    e = {'from': [16 - x - w, 16 - y - h, z0], 'to': [16 - x, 16 - y, z1], 'faces': {}}
    if turn: e['rotation'] = {'origin': [16 - x - w / 2, 16 - y, z1], 'axis': 'z', 'angle': turn}
    d = z1 - z0
    for f in ('north', 'south', 'east', 'west', 'up', 'down'):
        a, b = (w, h) if f in ('north', 'south') else (d, h) if f in ('east', 'west') else (w, d)
        e['faces'][f] = {'texture': tex, 'uv': uv if f == 'north' and uv else side or ([x, y, x + a, y + b] if f == 'north' else [0, 0, a, b])}
    return e

def note(name, x, y, z, turn, pin):
    u, v, _, _, rows = NOTES[name]
    w, h = len(rows[0]), len(rows)
    pu, pv, _ = PINS[pin]
    p, corner = [pu, pv, pu + 1, pv + 1], [u, v, u + 1, v + 1]
    return [box(x, y, w, h, z - .25, z, '#notes', [u, v, u + w, v + h], corner, turn),
            box(x + w / 2 - .5, y - .35, 1, 1, z - .9, z - .25, '#notes', p, p)]

def board(h, z, pinned):
    """A framed pinboard of h pixels high whose cork surface is at z."""
    out = [box(1, 1, 14, h - 2, z, z + 1, '#cork')]
    out += [box(0, 0, 16, 1, z - .75, z + 1, '#wood'), box(0, h - 1, 16, 1, z - .75, z + 1, '#wood')]
    out += [box(0, 1, 1, h - 2, z - .75, z + 1, '#wood'), box(15, 1, 1, h - 2, z - .75, z + 1, '#wood')]
    for i, (name, x, y, turn, pin) in enumerate(pinned): out += note(name, x, y, z - .02 * i, turn, pin)
    return out

TEX = {k: f'hospimc:block/spoedbord_{k}' for k in ('wood', 'cork', 'notes')} | {'particle': 'hospimc:block/spoedbord_wood'}
wall = board(16, 15, [('green', 1.6, 4.7, 4, 'red'), ('yellow', 6.1, 4.9, -3, 'blue'), ('orange', 10.5, 4.6, 5, 'white'),
                      ('red', 2.2, 9.5, -5, 'white'), ('black', 7.4, 8.9, 3, 'red')])
stand = board(12, 7.5, [('yellow', 3.2, 6.4, -6, 'blue'), ('orange', 9.3, 6.5, 7, 'white'), ('green', 1.5, 4.6, 4, 'red'),
                        ('red', 11, 5, -4, 'white'), ('black', 4.7, 4.8, 2, 'red')])
for x in (1.5, 13): stand += [box(x, 12, 1.5, 3, 7.25, 8.75, '#wood'), box(x, 15, 1.5, 1, 4, 12, '#wood')]

write('models/block/spoedbord.json', {'parent': 'minecraft:block/block', 'textures': TEX, 'elements': wall})
write('models/block/spoedbord_standing.json', {'parent': 'minecraft:block/block', 'textures': TEX, 'elements': stand})
write('models/item/spoedbord.json', {'parent': 'hospimc:block/spoedbord', 'gui_light': 'front', 'display': {
    'gui': {'rotation': [0, 180, 0], 'scale': [.95, .95, .95]},
    'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 7], 'scale': [1, 1, 1]},
    'ground': {'translation': [0, 3, 0], 'scale': [.4, .4, .4]},
    'thirdperson_righthand': {'rotation': [75, 225, 0], 'translation': [0, 2.5, 0], 'scale': [.375, .375, .375]},
    'firstperson_righthand': {'rotation': [0, 160, 0], 'translation': [0, 2, 0], 'scale': [.4, .4, .4]},
    'firstperson_lefthand': {'rotation': [0, 200, 0], 'translation': [0, 2, 0], 'scale': [.4, .4, .4]}}})
write('items/spoedbord.json', {'model': {'type': 'minecraft:model', 'model': 'hospimc:item/spoedbord'}})
write('blockstates/spoedbord.json', {'variants': {
    f'facing={f},standing={s}': {'model': 'hospimc:block/spoedbord' + ('_standing' if s == 'true' else '')} | ({'y': r} if r else {})
    for f, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270)) for s in ('false', 'true')}})
