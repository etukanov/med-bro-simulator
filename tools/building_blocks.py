"""Paints the linoleum and checkered tiles, and writes their models, blockstates, recipes,
loot tables, names and tags. Run: python3 tools/building_blocks.py (needs Pillow)"""
import json, os, random
from PIL import Image, ImageDraw

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources')
A, D = os.path.join(R, 'assets/hospimc'), os.path.join(R, 'data')
LINOLEUM = {'white': ('White', (226, 229, 228), 'white'), 'mint': ('Mint Green', (174, 214, 192), 'green'),
            'light_blue': ('Light Blue', (166, 200, 222), 'light_blue')}   # name, color, dye
FLOORS = [f'{c}_linoleum' for c in LINOLEUM] + ['lab_tiles', 'operating_room_tiles']

def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: json.dump(obj, f, indent=2)

def save(im, path):
    os.makedirs(os.path.dirname(f'{A}/textures/{path}'), exist_ok=True)
    im.save(f'{A}/textures/{path}.png')

def shift(c, n): return tuple(max(0, min(255, v + n)) for v in c)

# ---------- textures ----------
def linoleum(base, seed):
    """Speckled vinyl: small flecks spread evenly, so a big floor shows no repeating blobs."""
    rnd = random.Random(seed); im = Image.new('RGB', (16, 16), base)
    for cy in range(4):
        for cx in range(4):
            for tone in rnd.sample([-22, -13, -13, 9, 14], 3):
                im.putpixel((cx * 4 + rnd.randrange(4), cy * 4 + rnd.randrange(4)), shift(base, tone))
    return im

def checkered(a, b):
    im = Image.new('RGB', (16, 16)); d = ImageDraw.Draw(im)
    for i, (x, y) in enumerate([(0, 0), (8, 0), (0, 8), (8, 8)]):
        c = a if i in (0, 3) else b
        d.rectangle([x, y, x + 7, y + 7], fill=c)
        d.line([x, y + 7, x + 7, y + 7], fill=shift(c, -16)); d.line([x + 7, y, x + 7, y + 7], fill=shift(c, -16))
        d.line([x + 1, y + 1, x + 2, y + 1], fill=shift(c, 18)); d.point([x + 1, y + 2], fill=shift(c, 18))
    return im

# ---------- models and data ----------
def item(name, model): write(f'{A}/items/{name}.json', {"model": {"type": "minecraft:model", "model": f'hospimc:{model}'}})
def cube(name): write(f'{A}/models/block/{name}.json', {"parent": "minecraft:block/cube_all", "textures": {"all": f'hospimc:block/{name}'}})

def drop(name):
    survives = {"type": "minecraft:survives_explosion"}
    entry = {"type": "minecraft:item", "name": f'hospimc:{name}'}
    if name.endswith('_slab'):
        entry["modifier"] = [{"type": "minecraft:set_count", "count": 2, "condition": {
            "type": "minecraft:match_block", "blocks": f'hospimc:{name}', "state": {"type": "double"}}}, {"type": "minecraft:explosion_decay"}]
        pools = [{"entries": [entry], "rolls": 1}]
    else: pools = [{"condition": survives, "entries": [entry], "rolls": 1}]
    write(f'{D}/hospimc/loot_table/blocks/{name}.json', {"type": "minecraft:block", "pools": pools, "random_sequence": f'hospimc:blocks/{name}'})

def shaped(file, result, count, pattern, key):
    write(f'{D}/hospimc/recipe/{file}.json', {"type": "minecraft:crafting_shaped", "category": "building", "key": key,
                                              "pattern": pattern, "result": {"id": f'hospimc:{result}', "count": count}})
def ring(result, around, middle, file=None): shaped(file or result, result, 8, ['###', '#X#', '###'], {"#": around, "X": middle})
def cut(result, count, source):
    write(f'{D}/hospimc/recipe/{result}_stonecutting.json', {"type": "minecraft:stonecutting", "ingredient": f'hospimc:{source}',
                                                             "result": {"id": f'hospimc:{result}', "count": count}})

def floor_state(name):
    base = {"model": f'hospimc:block/{name}'}
    # linoleum is laid in four random directions, so the flecks don't line up
    v = [dict(base, y=y) if y else base for y in (0, 90, 180, 270)] if 'linoleum' in name else base
    write(f'{A}/blockstates/{name}.json', {"variants": {"": v}})

def stair_state(name):
    v, turn = {}, {'east': 0, 'south': 90, 'west': 180, 'north': 270}
    for facing, y0 in turn.items():
        for half in ('bottom', 'top'):
            for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
                y = y0
                if half == 'bottom' and shape.endswith('left'): y -= 90
                if half == 'top' and shape.endswith('right'): y += 90
                m = {"model": f'hospimc:block/{name}' + ('' if shape == 'straight' else '_' + shape.split('_')[0])}
                if half == 'top': m['x'] = 180
                if y % 360: m['y'] = y % 360
                if len(m) > 1: m['uvlock'] = True
                v[f'facing={facing},half={half},shape={shape}'] = m
    write(f'{A}/blockstates/{name}.json', {"variants": v})

if __name__ == '__main__':
    lang = {}
    for i, (c, (label, rgb, dye)) in enumerate(LINOLEUM.items()):
        n = f'{c}_linoleum'; stairs, slab = n + '_stairs', n + '_slab'; t = f'hospimc:block/{n}'
        save(linoleum(rgb, 11 + i), f'block/{n}')
        ring(n, 'minecraft:stone', f'minecraft:{dye}_dye')
        ring(n, '#hospimc:linoleum', f'minecraft:{dye}_dye', n + '_from_linoleum')
        tex = {"bottom": t, "side": t, "top": t}
        for suffix, parent in (('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')):
            write(f'{A}/models/block/{stairs}{suffix}.json', {"parent": f'minecraft:block/{parent}', "textures": tex})
        write(f'{A}/models/block/{slab}.json', {"parent": "minecraft:block/slab", "textures": tex})
        write(f'{A}/models/block/{slab}_top.json', {"parent": "minecraft:block/slab_top", "textures": tex})
        write(f'{A}/blockstates/{slab}.json', {"variants": {"type=bottom": {"model": f'hospimc:block/{slab}'},
              "type=top": {"model": f'hospimc:block/{slab}_top'}, "type=double": {"model": t}}})
        stair_state(stairs)
        shaped(stairs, stairs, 4, ['#  ', '## ', '###'], {"#": f'hospimc:{n}'}); shaped(slab, slab, 6, ['###'], {"#": f'hospimc:{n}'})
        cut(stairs, 1, n); cut(slab, 2, n)
        for b, s in ((stairs, ' Stairs'), (slab, ' Slab')):
            item(b, f'block/{b}'); drop(b); lang[f'block.hospimc.{b}'] = f'{label} Linoleum{s}'
        lang[f'block.hospimc.{n}'] = f'{label} Linoleum'

    save(checkered((232, 234, 234), (74, 80, 88)), 'block/lab_tiles'); lang['block.hospimc.lab_tiles'] = 'Checkered Lab Tiles'
    save(checkered((226, 236, 232), (92, 168, 154)), 'block/operating_room_tiles'); lang['block.hospimc.operating_room_tiles'] = 'Checkered Operating Room Tiles'
    ring('lab_tiles', 'hospimc:white_linoleum', 'minecraft:black_dye')
    shaped('operating_room_tiles', 'operating_room_tiles', 4, ['WM', 'MW'], {"W": "hospimc:white_linoleum", "M": "hospimc:mint_linoleum"})
    for n in FLOORS: cube(n); floor_state(n); item(n, f'block/{n}'); drop(n)

    lin = [f'hospimc:{c}_linoleum' for c in LINOLEUM]; stairs, slabs = [n + '_stairs' for n in lin], [n + '_slab' for n in lin]
    write(f'{D}/hospimc/tags/item/linoleum.json', {"values": lin})
    write(f'{D}/hospimc/tags/block/building_blocks.json', {"values": [f'hospimc:{n}' for n in FLOORS] + stairs + slabs})
    for kind in ('block', 'item'):
        write(f'{D}/minecraft/tags/{kind}/stairs.json', {"values": stairs}); write(f'{D}/minecraft/tags/{kind}/slabs.json', {"values": slabs})
    path = f'{A}/lang/en_us.json'
    with open(path, encoding='utf-8') as f: old = json.load(f)
    old.update(lang)
    with open(path, 'w', encoding='utf-8') as f: json.dump(old, f, indent=2, ensure_ascii=False)
