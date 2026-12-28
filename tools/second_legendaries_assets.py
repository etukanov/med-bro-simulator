#!/usr/bin/env python3
"""Icons, item models and item definitions for the second Legendary of every final class.
Run from the repo root: python3 tools/second_legendaries_assets.py [--preview FILE.png]"""
import json
import sys
from PIL import Image

A = "src/main/resources/assets/hospimc"
PAL = {'.': None, 'k': (38, 38, 44), 'w': (238, 240, 244), 'l': (205, 212, 222), 'q': (150, 155, 165), 'Q': (100, 104, 114),
       'n': (90, 200, 255), 'N': (40, 120, 200), 'b': (214, 48, 49), 'B': (150, 24, 28), 'y': (250, 215, 80), 'o': (240, 150, 40),
       'c': (128, 82, 44), 'C': (88, 54, 28), 'd': (62, 38, 20), 'g': (120, 235, 110), 'G': (46, 160, 70), 'e': (20, 92, 46),
       'a': (226, 214, 184), 'x': (184, 170, 136), 'X': (142, 130, 102), 'v': (30, 70, 200)}
ICONS = {
    # a jointed white arm with a claw
    'da_vinci_arm': """
...........k..k.
..........kq.kq.
..........kqkqk.
..........kqqk..
.........kNnk...
........kwlk....
.......kwlk.....
......kwlk......
.....kNnk.......
....kwlkk.......
...kwlk.........
..kNnk..........
.kQQk...........
kQQk............
kQk.............
.k..............""",
    # red drawers, a monitor on top, one wheel that points the wrong way
    'crash_cart': """
.kkkkkkk........
.kgkggnk........
.knggknk......kk
.kkkkkkk.....kq.
...kQk......kq..
kkkkkkkkkkkkkq..
kbbbbbbbbbbbk...
kbbbbqqqbbbbk...
kBBBBBBBBBBBk...
kbbbbqqqbbbbk...
kBBBBBBBBBBBk...
kbbbbqqqbbbbk...
kkkkkkkkkkkkk...
.kQk.....kkQk...
.kkk......kk....
................""",
    # a sample jar with a clean label and unclean contents
    'fecal_transplant': """
................
....kkkkkkkk....
...kyyyyyyyok...
...kyoyoyoyok...
....kkkkkkkk....
...kl......lk...
..klccccccccqk..
..kcCccccCcCqk..
..kwwwwwwwwwqk..
..kwbwwkkkkwqk..
..kwwwwwwwwwqk..
..kCcccCccdcqk..
..kcCdccccCCqk..
..kdcCCcdCCdqk..
...kkkkkkkkkk...
................""",
    # a glowing green blade out of a white emitter
    'gamma_knife': """
.............eee
............eGge
...........eGgwe
..........eGgwge
.........eGgwge.
........eGgwge..
.......eGgwge...
......eGgwge....
..kk.eGgwge.....
..kqkkGgge......
...kwqkge.......
...kwwqkk.......
..kNnkwqqk......
.kNnk.kkkk......
kNnk............
kkk.............""",
    # a beige monitor with a blue screen, on top of its case
    'praktijk_pc': """
................
..kkkkkkkkkkkk..
..kaaaaaaaaaak..
..kavvvvvvvvxk..
..kavwwwvvvvxk..
..kavvvvvvvvxk..
..kavwwwwwwvxk..
..kavwwwwvvvxk..
..kavvvvvvvvxk..
..kaaaaaaaagxk..
..kkkkkkkkkkkk..
.kkkkkkkkkkkkkk.
.kaaaaaaaaaaaxk.
.kagxakkkkkkaxk.
.kxxxxxxxxxxxxk.
.kkkkkkkkkkkkkk.""",
    # what it throws
    'floppy_disk': """
................
................
..kkkkkkkkkkk...
..kNqqqqqqNNkk..
..kNqkkqqqNNNk..
..kNqkkqqqNNNk..
..kNqqqqqqNNNk..
..kNNNNNNNNNNk..
..kNwwwwwwwwNk..
..kNwbbbbbbwNk..
..kNwwwwwwwwNk..
..kNwqqqqqwwNk..
..kNwwwwwwwwNk..
..kkkkkkkkkkkk..
................
................""",
}
images = []
for name, g in ICONS.items():
    rows = g.strip('\n').split('\n')
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (name, [len(r) for r in rows])
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if PAL[ch]: im.putpixel((x, y), PAL[ch] + (255,))
    images.append(im)
    im.save(f'{A}/textures/item/{name}.png')
    with open(f'{A}/models/item/{name}.json', 'w') as f:
        json.dump({"parent": "minecraft:item/handheld", "textures": {"layer0": f"hospimc:item/{name}"}}, f, indent=2); f.write('\n')
    with open(f'{A}/items/{name}.json', 'w') as f:
        json.dump({"model": {"type": "minecraft:model", "model": f"hospimc:item/{name}"}}, f, indent=2); f.write('\n')


def pc():
    """The computer as a 3D model in the hand and on the ground; the icon stays a flat sprite."""
    im = Image.new('RGBA', (32, 32), PAL['a'] + (255,))

    def fill(x0, y0, x1, y1, c):
        for y in range(y0, y1):
            for x in range(x0, x1): im.putpixel((x, y), PAL[c] + (255,))
    fill(0, 0, 16, 13, 'k'); fill(1, 1, 15, 12, 'v')                             # 0-16, 0-13: the blue screen
    for y, x1 in ((2, 8), (4, 13), (6, 12), (7, 13), (9, 10)): fill(2, y, x1, y + 1, 'w')
    fill(16, 0, 32, 8, 'a'); fill(18, 2, 26, 3, 'k'); fill(18, 5, 26, 6, 'X'); fill(28, 2, 30, 4, 'g'); fill(28, 5, 30, 6, 'b')  # front of the case
    fill(16, 8, 32, 16, 'x')                                                      # sides and back, with air vents
    for x in range(18, 31, 2): fill(x, 10, x + 1, 14, 'X')
    fill(0, 16, 16, 32, 'a'); fill(0, 16, 16, 17, 'x'); fill(0, 31, 16, 32, 'x')  # tops and the edge of the screen
    fill(16, 16, 32, 32, 'x')
    im.save(f'{A}/textures/item/praktijk_pc_3d.png')
    screen, front, vents, plain, dark = [0, 0, 8, 6.5], [8, 0, 16, 4], [8, 4, 16, 8], [0, 8, 8, 16], [8, 8, 16, 16]
    parts = []

    def part(a, b, north, sides=vents, top=plain):
        uv = {"north": north, "south": sides, "east": sides, "west": sides, "up": top, "down": dark}
        parts.append({"from": a, "to": b, "faces": {d: {"uv": u, "texture": "#t"} for d, u in uv.items()}})
    part([1, 0, 2], [15, 4, 15], front)                                           # the case
    part([5.5, 4, 5.5], [10.5, 5, 11.5], dark, dark)                              # the foot
    part([2, 5, 4], [14, 15, 9], plain, plain)                                    # the monitor, with the screen on its front
    part([3, 6, 3.9], [13, 14, 4], screen, dark)
    part([3.5, 6, 9], [12.5, 14, 14], vents)                                      # the tube sticks out at the back
    third, first = {"rotation": [75, 0, 0], "translation": [0, 3, 1], "scale": [.62] * 3}, {"rotation": [0, 200, 0], "translation": [0, 3.5, 0], "scale": [.4] * 3}
    model = {"textures": {"t": "hospimc:item/praktijk_pc_3d", "particle": "hospimc:item/praktijk_pc_3d"}, "display": {
        "thirdperson_righthand": third, "thirdperson_lefthand": third, "firstperson_righthand": first, "firstperson_lefthand": first,
        "ground": {"translation": [0, 3, 0], "scale": [.5] * 3}}, "elements": parts}
    with open(f'{A}/models/item/praktijk_pc_held.json', 'w') as f: json.dump(model, f, indent=1); f.write('\n')
    flat, solid = ({"type": "minecraft:model", "model": f"hospimc:item/praktijk_pc{s}"} for s in ('', '_held'))
    with open(f'{A}/items/praktijk_pc.json', 'w') as f:
        json.dump({"model": {"type": "minecraft:select", "property": "minecraft:display_context", "cases": [
            {"when": ["gui", "fixed"], "model": flat}], "fallback": solid}}, f, indent=2); f.write('\n')


pc()
if '--preview' in sys.argv:
    sheet = Image.new('RGBA', (len(images) * 180, 180), (139, 139, 139, 255))
    for i, im in enumerate(images): sheet.alpha_composite(im.resize((160, 160), Image.NEAREST), (i * 180 + 10, 10))
    sheet.save(sys.argv[sys.argv.index('--preview') + 1])
