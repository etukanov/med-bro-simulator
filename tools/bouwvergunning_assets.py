"""Paints the Bouwvergunning (the yellow building-permit poster) and writes its model, blockstate, loot table and name.
Run: python3 tools/bouwvergunning_assets.py (needs Pillow)"""
import json, os
from PIL import Image, ImageDraw

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources')
A, D = os.path.join(R, 'assets/hospimc'), os.path.join(R, 'data/hospimc')
NAME = 'bouwvergunning'
YELLOW, LIGHT, SHADE, INK, RED, WHITE, WOOD, GRAIN = (250, 214, 42), (255, 232, 104), (214, 172, 24), (44, 40, 34), (204, 38, 40), (246, 247, 250), (150, 108, 64), (124, 86, 48)

def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: json.dump(obj, f, indent=2)

# One 32x32 sheet: the poster's front (28x22) at the top, below it the wood of the poles and the plain yellow of the sides.
im = Image.new('RGB', (32, 32), YELLOW); d = ImageDraw.Draw(im)
d.rectangle([0, 0, 27, 21], fill=YELLOW, outline=SHADE); d.line([1, 1, 26, 1], fill=LIGHT)
d.rectangle([2, 3, 8, 9], fill=WHITE, outline=SHADE)              # the hospital's logo
d.rectangle([5, 4, 5, 8], fill=RED); d.rectangle([3, 6, 7, 6], fill=RED)
d.rectangle([11, 3, 25, 5], fill=INK); d.rectangle([11, 7, 20, 8], fill=INK)    # BEKENDMAKING
for y, w in ((12, 23), (14, 21), (16, 24)):                       # small print nobody reads
    for x in range(3, 3 + w):
        if (x * 5 + y * 3) % 7 not in (0, 1): im.putpixel((x, y), (112, 94, 34))
d.rectangle([18, 17, 24, 19], outline=RED); d.point([(20, 18), (22, 18)], fill=RED)   # the stamp
d.rectangle([0, 23, 7, 31], fill=WOOD)
for x in (1, 4, 6): d.line([x, 23, x, 31], fill=GRAIN)
d.rectangle([9, 23, 16, 31], fill=YELLOW); d.rectangle([9, 23, 16, 24], fill=LIGHT); d.rectangle([9, 30, 16, 31], fill=SHADE)
im.save(f'{A}/textures/block/{NAME}.png')

def face(x0, y0, x1, y1): return {'texture': '#t', 'uv': [x0 / 2, y0 / 2, x1 / 2, y1 / 2]}
def pole(x):
    e = {'from': [x, 0, 7.5], 'to': [x + 2, 16, 9.5], 'faces': {s: face(0, 23, 4, 32) for s in ('north', 'south', 'east', 'west')}}
    e['faces'].update(up=face(0, 23, 4, 27), down=face(0, 23, 4, 27))
    return e
edge = face(9, 25, 16, 29)
board = {'from': [1, 5, 6.5], 'to': [15, 16, 7.5], 'faces': {'north': face(0, 0, 28, 22), 'south': edge, 'east': edge, 'west': edge, 'up': edge, 'down': edge}}
write(f'{A}/models/block/{NAME}.json', {'parent': 'minecraft:block/block', 'textures': {'t': f'hospimc:block/{NAME}', 'particle': f'hospimc:block/{NAME}'},
      'elements': [pole(2), pole(12), board],
      'display': {'gui': {'rotation': [20, 160, 0], 'scale': [.85, .85, .85]}, 'fixed': {'rotation': [0, 180, 0]},
                  'firstperson_righthand': {'rotation': [0, 170, 0], 'translation': [0, 3, 0], 'scale': [.45, .45, .45]},
                  'firstperson_lefthand': {'rotation': [0, 170, 0], 'translation': [0, 3, 0], 'scale': [.45, .45, .45]}}})
write(f'{A}/items/{NAME}.json', {'model': {'type': 'minecraft:model', 'model': f'hospimc:block/{NAME}'}})
write(f'{A}/blockstates/{NAME}.json', {'variants': {f'facing={f}': {'model': f'hospimc:block/{NAME}', **({'y': y} if y else {})}
      for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
write(f'{D}/loot_table/blocks/{NAME}.json', {'type': 'minecraft:block', 'pools': [{'condition': {'type': 'minecraft:survives_explosion'},
      'entries': [{'type': 'minecraft:item', 'name': f'hospimc:{NAME}'}], 'rolls': 1}], 'random_sequence': f'hospimc:blocks/{NAME}'})
p = f'{A}/lang/en_us.json'
lang = json.load(open(p, encoding='utf-8'))
lang[f'block.hospimc.{NAME}'] = 'Bouwvergunning'
with open(p, 'w', encoding='utf-8') as f: json.dump(lang, f, indent=2, ensure_ascii=False)
