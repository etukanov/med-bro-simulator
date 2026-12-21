# Paints the 16x16 medication item textures and writes their item/model json.
# Run from the repo root: python3 tools/medication_art.py   (needs Pillow)
import json, os
from PIL import Image

A = 'src/main/resources/assets/hospimc'
OUT = (30, 30, 40, 255)
WHITE = (240, 240, 236, 255)
SHADE = (200, 200, 196, 255)

def rgb(c, a=255): return ((c >> 16) & 255, (c >> 8) & 255, c & 255, a)
def dark(c, f=0.6): return tuple(int(v * f) for v in c[:3]) + (255,)

def rect(px, x0, y0, x1, y1, col):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1): px[x, y] = col

def outline(px, x0, y0, x1, y1, col=OUT):
    for x in range(x0, x1 + 1): px[x, y0] = col; px[x, y1] = col
    for y in range(y0, y1 + 1): px[x0, y] = col; px[x1, y] = col

def box(px, c, stained=False):           # pill box with a coloured stripe and a label
    rect(px, 2, 4, 13, 12, WHITE); outline(px, 2, 4, 13, 12)
    rect(px, 3, 5, 12, 6, c)
    rect(px, 4, 8, 10, 8, SHADE); rect(px, 4, 10, 8, 10, SHADE)
    rect(px, 3, 3, 12, 3, dark(WHITE, 0.8))
    if stained: px[5, 9] = px[6, 9] = px[11, 11] = px[10, 10] = (120, 90, 40, 255)

def blister(px, c):                      # foil blister strip with pills
    rect(px, 2, 3, 13, 12, (200, 205, 215, 255)); outline(px, 2, 3, 13, 12)
    for (x, y) in [(4, 5), (8, 5), (4, 9), (8, 9)]:
        rect(px, x, y, x + 2, y + 1, c); px[x, y] = dark(c, 1.0)
    rect(px, 12, 4, 12, 11, (170, 175, 185, 255))

def bag(px, c):                          # IV bag with a tube
    rect(px, 4, 2, 11, 10, rgb(0xE8F4FF)); outline(px, 4, 2, 11, 10)
    rect(px, 5, 5, 10, 9, c)
    rect(px, 7, 3, 8, 3, SHADE)
    for y in range(11, 15): px[8, y] = (150, 170, 190, 255)

def puffer(px, c):                       # inhaler
    rect(px, 6, 1, 10, 9, c); outline(px, 6, 1, 10, 9)
    rect(px, 3, 9, 10, 13, dark(c, 0.8)); outline(px, 3, 9, 10, 13)
    rect(px, 7, 2, 7, 7, dark(c, 1.0) if False else WHITE)

def dropper(px, c):                      # eye-drop bottle
    rect(px, 7, 1, 8, 3, WHITE); outline(px, 6, 1, 9, 4)
    rect(px, 4, 5, 11, 13, c); outline(px, 4, 5, 11, 13)
    rect(px, 5, 8, 10, 10, WHITE)

def bulb(px, c):                         # enema bulb
    rect(px, 7, 1, 8, 5, (230, 230, 230, 255)); outline(px, 6, 0, 9, 5)
    for y in range(6, 15):
        w = [2, 4, 5, 5, 5, 5, 4, 3, 2][y - 6]
        rect(px, 8 - w, y, 7 + w, y, c)
        px[8 - w, y] = OUT; px[7 + w, y] = OUT
    rect(px, 5, 8, 6, 9, WHITE)

def jar(px, c):                          # grandma's jar
    rect(px, 4, 2, 11, 3, (150, 100, 60, 255)); outline(px, 4, 2, 11, 3)
    rect(px, 3, 4, 12, 13, c); outline(px, 3, 4, 12, 13)
    rect(px, 5, 7, 10, 10, (240, 230, 200, 255))

def bedpan(px, c):                       # bedpan, seen from above
    rect(px, 1, 4, 14, 12, (235, 235, 235, 255)); outline(px, 1, 4, 14, 12)
    rect(px, 4, 6, 11, 10, c)
    rect(px, 14, 7, 15, 9, (220, 220, 220, 255)); px[15, 7] = px[15, 9] = OUT

STYLE = {
    'dafalgan': (box, 0xE04848), 'rilatine': (blister, 0xF0C030), 'testosteron': (box, 0x8040C0),
    'imodium': (box, 0x40A060), 'placebo': (blister, 0xF0F0F0), 'cafeine': (blister, 0x704020),
    'valium': (blister, 0xA0C0F0), 'perfusie': (bag, 0xB8DCF8), 'ventolin': (puffer, 0x4080E0),
    'oogdruppels': (dropper, 0x60D0D0), 'xanax': (box, 0x8090A0), 'statines': (blister, 0xC0A060),
    'vervallen_dafalgan': (box, 0x608030), 'lavement': (bulb, 0xC06040), 'huismiddeltje': (jar, 0x80A040),
    'volle_bedpan': (bedpan, 0xC0B040),
}

for name, (fn, c) in STYLE.items():
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = im.load()
    if name == 'vervallen_dafalgan': box(px, rgb(c), stained=True)
    else: fn(px, rgb(c))
    im.save(f'{A}/textures/item/{name}.png')
    with open(f'{A}/items/{name}.json', 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": f"hospimc:item/{name}"}}, f, indent=2)
    with open(f'{A}/models/item/{name}.json', 'w') as f:
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"hospimc:item/{name}"}}, f, indent=2)
print(len(STYLE), 'medication textures written')
