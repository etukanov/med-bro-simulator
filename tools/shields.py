#!/usr/bin/env python3
"""Paints the 16x16 icons for the tiered shields and writes their item models.
Run from the repo root: python3 tools/shields.py"""
import json
from PIL import Image

A = "src/main/resources/assets/hospimc"
PAL = {
    '.': None,
    'k': (40, 40, 46), 'w': (238, 240, 244), 'W': (205, 210, 218), 'g': (150, 155, 165), 'G': (110, 114, 124),
    's': (190, 195, 205), 'r': (200, 40, 40), 'R': (140, 20, 20), 'y': (240, 205, 70), 'Y': (190, 150, 40),
    'b': (60, 110, 200), 'B': (35, 70, 150), 'p': (245, 240, 220), 'P': (215, 205, 175), 'c': (70, 170, 80),
    'C': (40, 120, 55), 'o': (255, 235, 140),
}
ICONS = {
# Rare: a steel bedpan
'bedpan': """
................
................
.....GGGGGG.....
...GGssssssGG...
..GsswwwwwwssG..
..GswWWWWWWwsG..
.GswWgggggggWsG.
.GswWgGGGGGgWsG.
.GswWgGGGGGgWsG.
.GswWgggggggWsG.
..GswWWWWWWwsGG.
..GsswwwwwwssGGG
...GGssssssGG.GG
.....GGGGGG.....
................
................""",
# Epic: the emergency department's swing door
'spoed_door': """
................
...GGGGGGGGGG...
...GssssssssG...
...GsbbbbbbsG...
...GsbwwwwbsG...
...GsbwwwwbsG...
...GsbbbbbbsG...
...GsrrrrrrsG...
...GswRwwRwsG...
...GsrrrrrrsG...
...GssssssssG...
...Gsss.kksgG...
...GssssssssG...
...GssssssssG...
...GGGGGGGGGG...
................""",
# Legendary: the insurance policy, with a gold seal and a klevertje clip
'full_coverage': """
................
....cc..........
...cCCppppppp...
...ccPpppppppY..
....PpkkkkkppPY.
....PppppppppPY.
....PpkkkkkkpPY.
....PppppppppPY.
....PpkkkkpppPY.
....PppppppppPY.
....PpkkkyyypPY.
....PppppyoyYPY.
....PppppyyyPPY.
....PPPPPPYPPPY.
.....YYYYYYYYYY.
................""",
}

for name, grid in ICONS.items():
    rows = grid.strip("\n").split("\n")
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = im.load()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row[:16]):
            c = PAL[ch]
            if c: px[x, y] = c + (255,)
    im.save(f"{A}/textures/item/{name}.png")
    with open(f"{A}/models/item/{name}.json", "w") as f:
        json.dump({"parent": "minecraft:item/handheld", "textures": {"layer0": f"hospimc:item/{name}"}}, f, indent=2); f.write("\n")
    with open(f"{A}/items/{name}.json", "w") as f:
        json.dump({"model": {"type": "minecraft:model", "model": f"hospimc:item/{name}"}}, f, indent=2); f.write("\n")
    print(name)
