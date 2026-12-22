"""Paints the PAAZ couch textures, its model and the burnout effect icon. Run: python3 tools/paaz_assets.py"""
import json, os, random
from PIL import Image, ImageDraw
random.seed(7)
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/hospimc')
D = os.path.join(A, '..', '..', 'data', 'hospimc')

def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w'), indent=2)

def leather(base):
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            n = random.randint(-6, 6)
            im.putpixel((x, y), tuple(max(0, min(255, v + n)) for v in base) + (255,))
    return im

LEATHER, SEAM, SHINE, WOOD = (126, 62, 40), (84, 38, 24), (158, 86, 58), (72, 46, 28)
top = leather(LEATHER)
d = ImageDraw.Draw(top)
d.rectangle([0, 0, 15, 15], outline=SEAM)
for y in (4, 8, 12):   # buttoned like Freud's: seams with buttons in between
    d.line([1, y, 14, y], fill=SEAM)
for y in (2, 6, 10, 14):
    for x in (4, 11):
        top.putpixel((x, y), SHINE + (255,)); top.putpixel((x, min(15, y + 1)), SEAM + (255,))
top.save(A + '/textures/block/paaz_couch_top.png')

side = leather(LEATHER)
d = ImageDraw.Draw(side)
d.line([0, 7, 15, 7], fill=SHINE)
d.line([0, 12, 15, 12], fill=SEAM)
for x in range(1, 16, 3): side.putpixel((x, 11), (212, 170, 80, 255))   # brass nails
d.rectangle([0, 13, 15, 15], fill=WOOD)
side.save(A + '/textures/block/paaz_couch_side.png')

pillow = Image.new('RGBA', (16, 16))
for y in range(16):
    for x in range(16):
        n = random.randint(-5, 5); pillow.putpixel((x, y), (228 + n, 222 + n, 208 + n, 255))
ImageDraw.Draw(pillow).rectangle([0, 0, 15, 15], outline=(186, 176, 158))
pillow.save(A + '/textures/block/paaz_couch_pillow.png')

# Burnout: a burnt-out match with a wisp of smoke, 18x18 like the vanilla effect icons
im = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
d.line([4, 15, 9, 10], fill=(214, 176, 120), width=2)
d.line([9, 10, 11, 8], fill=(70, 50, 40), width=2)
d.rectangle([10, 6, 12, 8], fill=(36, 30, 34)); im.putpixel((11, 7), (200, 70, 40, 255))
for i, (x, y) in enumerate([(12, 5), (13, 4), (12, 3), (11, 2), (12, 1)]): im.putpixel((x, y), (170, 165, 178, 255 - i * 35))
im.save(A + '/textures/mob_effect/burnout.png')

def box(a, b, up, side_tex='#side'):
    faces = {f: {"texture": side_tex, "uv": [0, 16 - b[1], 16, 16 - a[1]]} for f in ('north', 'south', 'east', 'west')}
    faces['up'] = {"texture": up}; faces['down'] = {"texture": '#side'}
    return {"from": a, "to": b, "faces": faces}

write(A + '/models/block/paaz_couch.json', {
    "parent": "minecraft:block/block",
    "textures": {"top": "hospimc:block/paaz_couch_top", "side": "hospimc:block/paaz_couch_side", "pillow": "hospimc:block/paaz_couch_pillow", "particle": "hospimc:block/paaz_couch_side"},
    "elements": [box([0, 0, 0], [16, 9, 16], '#top'), box([0, 9, 0], [16, 13, 2], '#top'), box([3, 9, 2], [13, 10, 7], '#pillow', '#pillow')]})
write(A + '/blockstates/paaz_couch.json', {"variants": {
    f"facing={f}": {"model": "hospimc:block/paaz_couch", **({"y": r} if r else {})} for f, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
write(A + '/items/paaz_couch.json', {"model": {"type": "minecraft:model", "model": "hospimc:block/paaz_couch"}})
write(D + '/loot_table/blocks/paaz_couch.json', {"type": "minecraft:block", "pools": [{"condition": {"type": "minecraft:survives_explosion"},
    "entries": [{"type": "minecraft:item", "name": "hospimc:paaz_couch"}], "rolls": 1}], "random_sequence": "hospimc:blocks/paaz_couch"})
print('ok')
