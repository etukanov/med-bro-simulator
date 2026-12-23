"""Paints the SPOED, hospital and entrance doors and writes their models, blockstates, recipes, loot tables and tags.
Run: python3 tools/door_assets.py (needs Pillow)"""
import json, os
from PIL import Image, ImageDraw

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources')
A, D = os.path.join(R, 'assets/hospimc'), os.path.join(R, 'data')

def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w'), indent=2)

FONT = {'S': ['1111', '1000', '1111', '0001', '1111'], 'P': ['1111', '1001', '1111', '1000', '1000'],
        'O': ['1111', '1001', '1001', '1001', '1111'], 'E': ['1111', '1000', '1110', '1000', '1111'],
        'D': ['1110', '1001', '1001', '1001', '1110'], 'H': ['1001', '1001', '1111', '1001', '1001']}
STEEL, STEEL_D, STEEL_L = (168, 176, 182), (124, 132, 140), (206, 212, 216)
GLASS, SHINE = (176, 216, 230, 110), (232, 246, 250, 150)

def both(d, box, fill):
    """The same rectangle on both leaves, mirrored around the seam in the middle."""
    x0, y0, x1, y1 = box
    d.rectangle(box, fill=fill)
    d.rectangle([31 - x1, y0, 31 - x0, y1], fill=fill)

def text(im, s, x, y, c):
    for ch in s:
        for j, row in enumerate(FONT[ch]):
            for i, v in enumerate(row):
                if v == '1': im.putpixel((x + i, y + j), c + (255,))
        x += 6

def leaf(base, dark, light):
    """A closed pair of swing doors, 32x32, seen from the front."""
    im = Image.new('RGBA', (32, 32), base + (255,)); d = ImageDraw.Draw(im)
    both(d, [0, 0, 15, 0], dark); both(d, [0, 0, 0, 31], dark); both(d, [15, 0, 15, 31], dark)
    both(d, [1, 1, 14, 1], light); both(d, [1, 1, 1, 26], light)
    both(d, [1, 27, 14, 31], STEEL); both(d, [1, 27, 14, 27], STEEL_L); both(d, [0, 31, 15, 31], STEEL_D)   # kick plate
    return im, d

def window(d, box, frame):
    x0, y0, x1, y1 = box
    both(d, [x0 - 1, y0 - 1, x1 + 1, y1 + 1], frame)
    both(d, box, GLASS)
    for k in range(3): both(d, [x0 + k, y0 + 3 - k, x0 + k, y0 + 3 - k], SHINE)

def push_bar(d, y):
    both(d, [3, y, 13, y], STEEL_L); both(d, [3, y + 1, 13, y + 1], STEEL_D)

def spoed(pair):
    im, d = leaf((190, 36, 38), (126, 20, 24), (216, 66, 64))
    if pair: text(im, 'SPOED', 2, 3, (255, 255, 255))   # the O sits on the seam
    else: both(d, [7, 3, 8, 8], (255, 255, 255)); both(d, [5, 5, 10, 6], (255, 255, 255))
    window(d, [4, 11, 11, 17], (110, 18, 22))
    push_bar(d, 20)
    both(d, [1, 24, 14, 25], (255, 255, 255))
    return im

def hospital(pair):
    im, d = leaf((226, 232, 234), (164, 174, 180), (244, 248, 249))
    window(d, [9, 4, 12, 15], (136, 148, 156))
    both(d, [1, 18, 14, 18], (58, 158, 160)); both(d, [1, 23, 14, 24], (58, 158, 160))
    push_bar(d, 20)
    return im

def entrance(pair):
    im = Image.new('RGBA', (32, 32), GLASS); d = ImageDraw.Draw(im)
    for k in range(5):
        both(d, [3 + k, 9 - k, 3 + k, 9 - k], SHINE); both(d, [4 + k, 9 - k, 4 + k, 9 - k], SHINE)
        both(d, [8 + k, 27 - k, 8 + k, 27 - k], SHINE)
    both(d, [0, 0, 15, 1], STEEL); both(d, [0, 0, 15, 0], STEEL_L); both(d, [0, 29, 15, 31], STEEL); both(d, [0, 31, 15, 31], STEEL_D)
    both(d, [0, 0, 0, 31], STEEL); both(d, [15, 0, 15, 31], STEEL)
    for x in range(2, 14, 2): both(d, [x, 17, x, 17], (240, 248, 250, 230)); both(d, [x - 1, 19, x - 1, 19], (240, 248, 250, 230))   # so nobody walks into it
    if pair:   # the blue hospital sign, half on each leaf
        d.rectangle([11, 5, 20, 13], fill=(20, 84, 176))
        for x, y, w, h in ((13, 7, 2, 5), (17, 7, 2, 5), (13, 9, 6, 1)): d.rectangle([x, y, x + w - 1, y + h - 1], fill=(255, 255, 255))
    return im

def faces(**kw):
    return {f: {"uv": uv, "texture": t} for f, (uv, t) in kw.items()}

# Models are drawn for facing=east: you stand in the west, and north is on your left. A pair seen from the front has
# leaf l (hinge left) on the left; from the back the same leaf is on the right, so its back shows picture r.
def swing(hinge, opened):
    front, back = ('#l', '#r') if hinge == 'left' else ('#r', '#l')
    e = [0, 0, 1, 16]
    if not opened:
        a, b = [0, 0, 0], [3, 16, 16]
        f = faces(west=([0, 0, 16, 16], front), east=([0, 0, 16, 16], back), north=(e, '#l'), south=(e, '#l'), up=([0, 0, 1, 1], '#e'), down=([0, 0, 1, 1], '#e'))
        cull = {'west': 'west', 'north': 'north', 'south': 'south'}
    else:
        z = 0 if hinge == 'left' else 13
        a, b = [0, 0, z], [16, 16, z + 3]
        s, n = (front, back) if hinge == 'left' else (back, front)
        f = faces(south=([0, 0, 16, 16], s), north=([0, 0, 16, 16], n), west=(e, '#l'), east=(e, '#l'), up=([0, 0, 1, 1], '#e'), down=([0, 0, 1, 1], '#e'))
        cull = {'west': 'west', 'east': 'east', ('north' if hinge == 'left' else 'south'): 'north' if hinge == 'left' else 'south'}
    for k, v in cull.items(): f[k]['cullface'] = v
    return [{"from": a, "to": b, "faces": f}]

SHIFT = [0, 5, 10, 13]   # same as EntranceDoorBlock.SHIFT
def slide(hinge, step):
    front, back = ('#l', '#r') if hinge == 'left' else ('#r', '#l')
    m = -SHIFT[step] if hinge == 'left' else SHIFT[step]
    e = [0, 0, 1, 16]   # thinner than a wall or glass pane, so it disappears into either
    return [{"from": [7.25, 0, m], "to": [8.75, 16, 16 + m], "faces": faces(
        west=([0, 0, 16, 16], front), east=([0, 0, 16, 16], back), north=(e, '#l'), south=(e, '#l'), up=([0, 0, 1, 1], '#e'), down=([0, 0, 1, 1], '#e'))}]

ROT = {'east': 0, 'south': 90, 'west': 180, 'north': 270}

def door(name, paint, slides=False, signs=True):
    imgs = {'': paint(True)}
    if signs: imgs['_single'] = paint(False)
    variants = {}
    for sfx, im in imgs.items():
        for side, x in (('l', 0), ('r', 16)):
            for half, y in (('top', 0), ('bottom', 16)):
                im.crop((x, y, x + 16, y + 16)).save(f'{A}/textures/block/{name}{sfx}_{half}_{side}.png')
        for half, h in (('top', 'upper'), ('bottom', 'lower')):
            t = f'hospimc:block/{name}{sfx}_{half}_'
            tex = {'l': {"sprite": t + 'l', "force_translucent": True}, 'r': {"sprite": t + 'r', "force_translucent": True},
                   'e': f'hospimc:block/{name}_edge', 'particle': f'hospimc:block/{name}_edge'}
            for hinge in ('left', 'right'):
                for st in range(4 if slides else 2):
                    m = f'{name}{sfx}_{half}_{hinge}' + (f'_{st}' if slides else '_open' if st else '')
                    write(f'{A}/models/block/{m}.json', {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": tex,
                                                         "elements": slide(hinge, st) if slides else swing(hinge, st == 1)})
                    for facing, y in ROT.items():
                        key = f'facing={facing},half={h},hinge={hinge},' + (f'slide={st}' if slides else f'open={str(st == 1).lower()}')
                        if signs: key += f',paired={str(sfx == "").lower()}'
                        variants[key] = {"model": f'hospimc:block/{m}', **({"y": y} if y else {})}
    write(f'{A}/blockstates/{name}.json', {"variants": variants})
    pair = imgs['']
    Image.new('RGBA', (16, 16), pair.getpixel((0, 5))).save(f'{A}/textures/block/{name}_edge.png')
    # Icon: the pair at half size, with a sign that still reads at that size
    small = imgs.get('_single', pair)
    icon = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for x in range(16):
        for y in range(16):
            icon.putpixel((x, y), small.getpixel((x * 2 + (x > 7), y * 2 + (y > 7))))
    d = ImageDraw.Draw(icon); white = (255, 255, 255)
    if name == 'spoed_door':
        d.rectangle([1, 1, 14, 4], fill=pair.getpixel((3, 9))); d.rectangle([7, 1, 8, 4], fill=white); d.rectangle([6, 2, 9, 3], fill=white)
    elif name == 'entrance_door':
        d.rectangle([5, 2, 10, 7], fill=(20, 84, 176)); d.rectangle([6, 3, 6, 6], fill=white); d.rectangle([9, 3, 9, 6], fill=white); d.rectangle([7, 4, 8, 5], fill=white)
    icon.save(f'{A}/textures/item/{name}.png')
    write(f'{A}/models/item/{name}.json', {"parent": "minecraft:item/generated", "textures": {"layer0": f'hospimc:item/{name}'}})
    write(f'{A}/items/{name}.json', {"model": {"type": "minecraft:model", "model": f'hospimc:item/{name}'}})
    write(f'{D}/hospimc/loot_table/blocks/{name}.json', {"type": "minecraft:block", "pools": [{
        "condition": {"type": "minecraft:survives_explosion"},
        "entries": [{"type": "minecraft:item", "condition": {"type": "minecraft:match_block", "blocks": f'hospimc:{name}', "state": {"half": "lower"}}, "name": f'hospimc:{name}'}],
        "rolls": 1}], "random_sequence": f'hospimc:blocks/{name}'})
    return pair

def recipe(name, pattern, key):
    write(f'{D}/hospimc/recipe/{name}.json', {"type": "minecraft:crafting_shaped", "category": "building", "key": key, "pattern": pattern,
                                              "result": {"id": f'hospimc:{name}', "count": 2}})

if __name__ == '__main__':
    door('spoed_door', spoed)
    door('hospital_door', hospital, signs=False)
    door('entrance_door', entrance, slides=True)
    I, G = "minecraft:iron_ingot", "minecraft:glass_pane"
    recipe('hospital_door', ['GG', 'II', 'II'], {"G": G, "I": I})
    recipe('entrance_door', ['IRI', 'GGG', 'GGG'], {"G": G, "I": I, "R": "minecraft:redstone"})
    write(f'{D}/hospimc/recipe/spoed_door.json', {"type": "minecraft:crafting_shapeless", "category": "building",
          "ingredients": ["hospimc:hospital_door", "hospimc:hospital_door", "minecraft:red_dye"], "result": {"id": "hospimc:spoed_door", "count": 2}})
    names = ['hospimc:spoed_door', 'hospimc:hospital_door', 'hospimc:entrance_door']
    for t in ('block/doors', 'block/mineable/pickaxe', 'item/doors'):
        write(f'{D}/minecraft/tags/{t}.json', {"values": names + (['#hospimc:building_blocks'] if t.endswith('pickaxe') else [])})
