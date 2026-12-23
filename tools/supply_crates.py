"""Paints the Rare and Legendary supply crates and writes their models, blockstates and loot tables.
The Common crate (supply_crate) is older and drawn by hand. Run: python3 tools/supply_crates.py (needs Pillow)"""
import json, os, random
from PIL import Image

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources')
A, D = os.path.join(R, 'assets/hospimc'), os.path.join(R, 'data/hospimc')

# frame, frame highlight, panel, corner, cross, cross highlight
LOOKS = {
    'rare_supply_crate': ((38, 92, 110), (62, 132, 152), (190, 200, 206), (92, 214, 232), (40, 176, 204), (150, 236, 246)),
    'legendary_supply_crate': ((206, 150, 30), (252, 214, 90), (44, 30, 52), (255, 244, 176), (246, 190, 48), (255, 240, 160)),
}

def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w'), indent=2)

def paint(look, top, rnd):
    frame, light, panel, corner, cross, shine = look
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            n = rnd.randint(-6, 6)
            c = tuple(max(0, min(255, v + n)) for v in panel)
            if not top and y in (5, 10): c = tuple(int(v * 0.8) for v in c)   # plank seams
            if x in (0, 15) or y in (0, 15): c = frame
            elif x == 1 or y == 1: c = light
            elif x == 14 or y == 14: c = tuple(int(v * 0.75) for v in frame)
            if (x < 3 or x > 12) and (y < 3 or y > 12): c = corner if (x in (1, 14) and y in (1, 14)) else frame
            im.putpixel((x, y), c + (255,))
    a, b = (3, 12) if top else (4, 11)
    for y in range(a, b + 1):
        for x in range(a, b + 1):
            if x in (6, 7, 8, 9) and top or y in (6, 7, 8, 9) and top or x in (7, 8) or y in (7, 8):
                im.putpixel((x, y), (shine if x + y < 13 else cross) + (255,))
    return im

for name, look in LOOKS.items():
    rnd = random.Random(name)
    for part in ('side', 'top'):
        paint(look, part == 'top', rnd).save(os.path.join(A, f'textures/block/{name}_{part}.png'))
    model = f'hospimc:block/{name}'
    write(os.path.join(A, f'models/block/{name}.json'), {'parent': 'minecraft:block/cube_column', 'textures': {'end': model + '_top', 'side': model + '_side'}})
    write(os.path.join(A, f'blockstates/{name}.json'), {'variants': {'': {'model': model}}})
    write(os.path.join(A, f'items/{name}.json'), {'model': {'type': 'minecraft:model', 'model': model}})
    write(os.path.join(D, f'loot_table/blocks/{name}.json'), {'type': 'minecraft:block', 'pools': [{
        'condition': {'type': 'minecraft:survives_explosion'}, 'entries': [{'type': 'minecraft:item', 'name': f'hospimc:{name}'}], 'rolls': 1}],
        'random_sequence': f'hospimc:blocks/{name}'})
