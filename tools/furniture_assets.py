"""Paints the Kleedkast (locker), hospital bed and TL lamp, and writes their models, blockstates, recipes,
loot tables and names. Run: python3 tools/furniture_assets.py (needs Pillow)"""
import json, os
from PIL import Image, ImageDraw

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources')
A, D = os.path.join(R, 'assets/hospimc'), os.path.join(R, 'data/hospimc')
TURN = {'north': 0, 'east': 90, 'south': 180, 'west': 270}

def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: json.dump(obj, f, indent=2)

def shift(c, n): return tuple(max(0, min(255, v + n)) for v in c)

# ---------- textures ----------
STEEL, DOOR, DARK, WHITE = (176, 184, 190), (108, 158, 168), (58, 66, 74), (236, 240, 242)
SHEET, BLANKET, PANEL = (240, 243, 245), (126, 184, 200), (92, 148, 172)

def paint(name, base):
    im = Image.new('RGB', (16, 16), base)
    for y in range(16):       # a hint of brushed texture
        for x in range(16): im.putpixel((x, y), shift(base, ((x * 7 + y * 13 + x * y) % 5) - 2))
    return im, ImageDraw.Draw(im), f'{A}/textures/block/{name}.png'

def locker(name, base):       # cabinet panel: lighter top left, darker bottom right
    im, d, path = paint(name, base)
    d.line([0, 0, 0, 15], fill=shift(base, 14)); d.line([15, 0, 15, 15], fill=shift(base, -22))
    return im, d, path

im, d, path = locker('kleedkast_side', STEEL); im.save(path)
im, d, path = locker('kleedkast_top', STEEL); d.rectangle([0, 0, 15, 15], outline=shift(STEEL, -22)); im.save(path)
im, d, path = locker('kleedkast_door_upper', DOOR)
d.line([1, 0, 14, 0], fill=shift(DOOR, 22))
for y in (3, 5, 7):           # air slits, badly needed
    d.line([4, y, 11, y], fill=shift(DOOR, -62)); d.line([4, y + 1, 11, y + 1], fill=shift(DOOR, 20))
d.rectangle([5, 10, 10, 12], fill=WHITE); d.line([6, 11, 9, 11], fill=(110, 116, 122))    # name tag
im.save(path)
im, d, path = locker('kleedkast_door_lower', DOOR)
d.line([1, 15, 14, 15], fill=shift(DOOR, -34))
for y in (9, 11): d.line([4, y, 11, y], fill=shift(DOOR, -62)); d.line([4, y + 1, 11, y + 1], fill=shift(DOOR, 20))
im.save(path)

im = Image.new('RGB', (16, 16), DARK); d = ImageDraw.Draw(im)   # flat colors for the small parts, 4x4 each
SWATCH = {n: (i % 4 * 4, i // 4 * 4) for i, n in enumerate(('dark', 'free', 'taken', 'steel', 'white', 'rubber', 'cap', 'panel', 'paper', 'light'))}
COLORS = {'dark': DARK, 'free': (72, 196, 92), 'taken': (214, 52, 48), 'steel': (196, 202, 206), 'white': WHITE, 'rubber': (44, 46, 52),
          'cap': (150, 156, 162), 'panel': PANEL, 'paper': (250, 250, 244), 'light': (255, 255, 250)}
for n, (x, y) in SWATCH.items(): d.rectangle([x, y, x + 3, y + 3], fill=COLORS[n])
im.save(f'{A}/textures/block/furniture_parts.png')

im, d, path = paint('hospital_bed_sheet', SHEET)
d.line([2, 11, 6, 12], fill=shift(SHEET, -14)); d.line([9, 13, 13, 12], fill=shift(SHEET, -14)); im.save(path)
im, d, path = paint('hospital_bed_blanket', BLANKET)
for y in range(0, 16, 4): d.line([0, y, 15, y], fill=shift(BLANKET, -14))
for x in (3, 12): d.line([x, 0, x, 15], fill=shift(BLANKET, 22))
im.save(path)
im, d, path = paint('hospital_bed_pillow', (250, 251, 252)); d.rectangle([0, 0, 15, 15], outline=(214, 222, 228)); im.save(path)
im, d, path = paint('hospital_bed_board', PANEL)   # head and foot end
d.rectangle([0, 0, 15, 15], outline=(206, 212, 216)); d.rectangle([1, 1, 14, 14], outline=shift(PANEL, -20)); im.save(path)

# ---------- models: the front looks north ----------
FACES = ('north', 'south', 'east', 'west', 'up', 'down')

def box(a, b, tex=None, part=None, **faces):
    """tex = texture stretched to the place it covers; part = one flat color; faces = other textures, whole."""
    e = {'from': a, 'to': b, 'faces': {}}
    for f in FACES:
        if part: x, y = SWATCH[part]; e['faces'][f] = {'texture': '#parts', 'uv': [x + 1, y + 1, x + 3, y + 3]}; continue
        w0, w1 = (a[0], b[0]) if f in ('north', 'south', 'up', 'down') else (a[2], b[2])
        h0, h1 = (a[2], b[2]) if f in ('up', 'down') else (16 - (b[1] - a[1]), 16)
        w0, w1 = w0 % 16, (w1 - 1e-6) % 16 + 1e-6
        h0, h1 = h0 % 16, (h1 - 1e-6) % 16 + 1e-6
        e['faces'][f] = {'texture': '#' + tex, 'uv': [round(v, 3) for v in (w0, h0, w1, h1)]}
    for f, t in faces.items(): e['faces'][f] = {'texture': '#' + t, 'uv': [0, 0, 16, 16]}
    return e

def up(elements, dy=0, dz=0):
    out = json.loads(json.dumps(elements))
    for e in out:
        for k in ('from', 'to'): e[k][1] += dy; e[k][2] += dz
    return out

def model(name, textures, elements, kind='block', **extra):
    t = {k: f'hospimc:block/{v}' for k, v in textures.items()}
    t['particle'] = next(iter(t.values()))
    write(f'{A}/models/{kind}/{name}.json', {'parent': 'minecraft:block/block', 'textures': t, 'elements': elements, **extra})

def item(name, model): write(f'{A}/items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'hospimc:{model}'}})

# Kleedkast
LOCKER = {'side': 'kleedkast_side', 'top': 'kleedkast_top', 'upper': 'kleedkast_door_upper', 'lower': 'kleedkast_door_lower', 'parts': 'furniture_parts'}
def locker_half(top, taken):
    side = {f: 'side' for f in ('north', 'south', 'east', 'west')}
    b = [box([0, 0, 1], [16, 16, 16], 'side', up='top', down='top', **side)]
    if top:
        b += [box([1, 0, .25], [15, 15, 1], 'upper', north='upper')]
        b += [box([2, 1, -.35], [3, 5, .25], part='steel'), box([1.75, 6, 0], [4.25, 7.5, .25], part='taken' if taken else 'free')]
    else: b += [box([1, 1, .25], [15, 16, 1], 'lower', north='lower')]
    return b
for top in (False, True):
    for taken in (False, True):
        if top or not taken: model('kleedkast_' + ('upper' if top else 'lower') + ('_taken' if taken else ''), LOCKER, locker_half(top, taken))
write(f'{A}/blockstates/kleedkast.json', {'variants': {
    f'facing={f},half={h},taken={t}': {'model': f'hospimc:block/kleedkast_{h}' + ('_taken' if h == 'upper' and t == 'true' else ''), **({'y': y} if y else {})}
    for f, y in TURN.items() for h in ('lower', 'upper') for t in ('false', 'true')}})
model('kleedkast', LOCKER, up(locker_half(False, False), -8) + up(locker_half(True, False), 8), 'item', display={
    'gui': {'rotation': [30, 225, 0], 'scale': [.45, .45, .45]}, 'ground': {'translation': [0, 4, 0], 'scale': [.25, .25, .25]},
    'fixed': {'rotation': [0, 180, 0], 'scale': [.5, .5, .5]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [.3, .3, .3]},
    'firstperson_righthand': {'rotation': [0, 160, 0], 'translation': [0, 2, 0], 'scale': [.3, .3, .3]},
    'firstperson_lefthand': {'rotation': [0, 200, 0], 'translation': [0, 2, 0], 'scale': [.3, .3, .3]}})
item('kleedkast', 'item/kleedkast')

# Hospital bed: you lie at 9 pixels, like in every bed
BED = {'sheet': 'hospital_bed_sheet', 'blanket': 'hospital_bed_blanket', 'pillow': 'hospital_bed_pillow', 'board': 'hospital_bed_board', 'parts': 'furniture_parts'}
def wheels(z):
    out = []
    for x in (1, 13.5):
        out += [box([x, 0, z], [x + 1.5, 2, z + 2], part='rubber'), box([x + .35, .65, z - .1], [x + 1.15, 1.35, z + 2.1], part='steel'), box([x + .4, 2, z + .6], [x + 1.1, 4, z + 1.4], part='steel')]
    return out
def rail(z0, z1):             # the fold-down side rails
    out = []
    for x in (.1, 15.4):
        out += [box([x, 11.5, z0], [x + .5, 12.25, z1], part='steel'), box([x, 9.9, z0], [x + .5, 10.4, z1], part='steel')]
        out += [box([x, 5, z], [x + .5, 11.5, z + .6], part='steel') for z in (z0, (z0 + z1) / 2 - .3, z1 - .6)]
    return out
head = wheels(2) + [box([1, 4, 1], [15, 5.5, 16], part='white'), box([.75, 5.5, 1], [15.25, 9, 16], 'sheet'),
                    box([3, 9, 1.75], [13, 10.5, 7], 'pillow', up='pillow'), box([.5, 3, 0], [15.5, 15, 1], 'board', north='board', south='board')] + rail(7, 15)
head += [box([.6, 6, 11], [15.4, 9.2, 13], 'sheet'), box([.5, 6, 13], [15.5, 9.25, 16], 'blanket')]     # the folded edge of the sheet
foot = wheels(12) + [box([1, 4, 0], [15, 5.5, 15], part='white'), box([.75, 5.5, 0], [15.25, 6, 15], 'sheet'), box([.5, 6, 0], [15.5, 9.25, 15], 'blanket'),
                     box([.5, 3, 15], [15.5, 12, 16], 'board', north='board', south='board'),
                     box([5.5, 5, 16], [10.5, 11, 16.3], part='dark'), box([6, 5.4, 16.3], [10, 10.4, 16.4], part='paper'), box([7, 10.4, 16.3], [9, 11.2, 16.6], part='steel')]   # the chart
foot += [box([6.6, y, 16.4], [6.6 + w, y + .35, 16.42], part='cap') for y, w in ((9.2, 2.6), (8.2, 2), (7.2, 2.8), (6.2, 1.4))]
model('hospital_bed_head', BED, head); model('hospital_bed_foot', BED, foot)
write(f'{A}/blockstates/hospital_bed.json', {'variants': {
    f'facing={f},part={p}': {'model': f'hospimc:block/hospital_bed_{p}', **({'y': y} if y else {})} for f, y in TURN.items() for p in ('foot', 'head')}})
model('hospital_bed', BED, up(head, 0, -8) + up(foot, 0, 8), 'item', display={
    'gui': {'rotation': [30, 200, 0], 'translation': [0, 1.5, 0], 'scale': [.48, .48, .48]}, 'ground': {'translation': [0, 3, 0], 'scale': [.25, .25, .25]},
    'fixed': {'rotation': [270, 180, 0], 'translation': [0, 0, -2], 'scale': [.5, .5, .5]},
    'thirdperson_righthand': {'rotation': [30, 160, 0], 'translation': [0, 3, -2], 'scale': [.23, .23, .23]},
    'firstperson_righthand': {'rotation': [30, 160, 0], 'translation': [0, 3, 0], 'scale': [.3, .3, .3]},
    'firstperson_lefthand': {'rotation': [30, 160, 0], 'translation': [0, 3, 0], 'scale': [.3, .3, .3]}})
item('hospital_bed', 'item/hospital_bed')

# TL lamp: under the ceiling, tubes along z, full length so that lamps in a row join up
def glow(e): return {**e, 'shade_direction_override': 'up', 'light_emission': 15}
lamp = [box([4, 14.75, 0], [12, 16, 16], part='white')]
for x in (5.25, 9): lamp += [glow(box([x, 13.25, .75], [x + 1.75, 14.75, 15.25], part='light'))] + [box([x - .15, 13.1, z], [x + 1.9, 14.75, z + .75], part='cap') for z in (0, 15.25)]
model('tl_lamp', {'parts': 'furniture_parts'}, lamp, ambientocclusion=False)
write(f'{A}/blockstates/tl_lamp.json', {'variants': {'axis=z': {'model': 'hospimc:block/tl_lamp'}, 'axis=x': {'model': 'hospimc:block/tl_lamp', 'y': 90}}})
model('tl_lamp', {'parts': 'furniture_parts'}, up(lamp, -6), 'item', display={
    'gui': {'rotation': [-30, 45, 0], 'scale': [.72, .72, .72]}, 'ground': {'translation': [0, 3, 0], 'scale': [.3, .3, .3]},
    'fixed': {'rotation': [90, 0, 0], 'scale': [.6, .6, .6]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [.375, .375, .375]},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 3, 0], 'scale': [.4, .4, .4]},
    'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 3, 0], 'scale': [.4, .4, .4]}})
item('tl_lamp', 'item/tl_lamp')

# ---------- loot, recipes, names ----------
def drop(name, **state):
    entry = {'type': 'minecraft:item', 'name': f'hospimc:{name}'}
    if state: entry = {'type': 'minecraft:item', 'condition': {'type': 'minecraft:match_block', 'blocks': f'hospimc:{name}', 'state': state}, 'name': f'hospimc:{name}'}
    write(f'{D}/loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{'condition': {'type': 'minecraft:survives_explosion'}, 'entries': [entry], 'rolls': 1}],
                                                 'random_sequence': f'hospimc:blocks/{name}'})
drop('kleedkast', half='lower'); drop('hospital_bed', part='head'); drop('tl_lamp')

def shaped(name, count, pattern, key):
    write(f'{D}/recipe/{name}.json', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'key': key, 'pattern': pattern,
                                      'result': {'id': f'hospimc:{name}', **({'count': count} if count > 1 else {})}})
shaped('kleedkast', 1, ['IFI', 'ICI', 'IFI'], {'I': 'minecraft:iron_ingot', 'F': 'hospimc:medical_fabric', 'C': 'minecraft:chest'})
shaped('hospital_bed', 1, ['WWW', 'III', 'N N'], {'W': '#minecraft:wool', 'I': 'minecraft:iron_ingot', 'N': 'minecraft:iron_nugget'})
shaped('tl_lamp', 4, ['III', 'GRG'], {'I': 'minecraft:iron_ingot', 'G': 'minecraft:glass_pane', 'R': 'minecraft:redstone_torch'})

path = f'{A}/lang/en_us.json'
with open(path, encoding='utf-8') as f: lang = json.load(f)
lang.update({'block.hospimc.kleedkast': 'Kleedkast', 'block.hospimc.hospital_bed': 'Hospital Bed', 'block.hospimc.tl_lamp': 'TL Lamp'})
with open(path, 'w', encoding='utf-8') as f: json.dump(lang, f, indent=2, ensure_ascii=False)
