#!/usr/bin/env python3
"""The Kerstwacht's items: the Santa hat (a model, so it sits on a head like a carved pumpkin does) and De Kerstman's present.

Run: python3 tools/kerst_assets.py
"""
import json
import os
import random
from PIL import Image

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/hospimc')


def write(path, data):
    path = os.path.join(ASSETS, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: json.dump(data, f, indent=2); f.write('\n')


def texture(name, colors):
    """16x16 with one 8x8 patch of woolly noise per colour."""
    rnd, im = random.Random(name), Image.new('RGBA', (16, 16))
    for i, c in enumerate(colors):
        rgb = [int(c[k:k + 2], 16) for k in (0, 2, 4)]
        for x in range(8):
            for y in range(8):
                n = rnd.randint(-9, 9)
                im.putpixel((i % 2 * 8 + x, i // 2 * 8 + y), tuple(max(0, min(255, v + n)) for v in rgb) + (255,))
    im.save(os.path.join(ASSETS, 'textures/item', name + '.png'))


def box(a, b, patch, angle=None):
    """patch: which quarter of the texture."""
    u, v = patch % 2 * 8, patch // 2 * 8
    e = {'from': a, 'to': b, 'faces': {}}
    for side, (w, h) in {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}.items():
        e['faces'][side] = {'uv': [u, v, u + min(8, b[w] - a[w]), v + min(8, b[h] - a[h])], 'texture': '#t'}
    if angle: e['rotation'] = {'origin': angle[0], 'axis': 'z', 'angle': angle[1]}
    return e


def model(name, elements, display):
    write(f'models/item/{name}.json', {'textures': {'t': f'hospimc:item/{name}', 'particle': f'hospimc:item/{name}'}, 'gui_light': 'side',
                                       'elements': elements, 'display': display})
    write(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'hospimc:item/{name}'}})


def shown(scale, y):
    hand = {'rotation': [20, 45, 0], 'translation': [0, y + 2, 0], 'scale': [scale * .6] * 3}
    return {'gui': {'rotation': [20, 200, 0], 'translation': [0, y, 0], 'scale': [scale] * 3}, 'ground': {'translation': [0, 2, 0], 'scale': [scale * .5] * 3},
            'fixed': {'translation': [0, y, 0], 'scale': [scale] * 3}, 'thirdperson_righthand': hand, 'firstperson_righthand': hand}


# On a head, 1.6 to 14.4 of the model is the head itself: the brim goes around its upper edge, the rest on top.
texture('kerstmuts', ['c8202a', 'f6f4ee', 'a01820', 'f6f4ee'])
model('kerstmuts', [
    box([.6, 11.6, .6], [15.4, 15, 15.4], 1),
    box([1.6, 15, 1.6], [14.4, 19, 14.4], 0),
    box([3.6, 18.6, 3.2], [13.6, 22.4, 12.8], 0, ([8, 19, 8], -8)),
    box([6.4, 21.6, 4.6], [14, 25, 11.4], 0, ([10, 22, 8], -22.5)),
    box([10.6, 22.4, 5.8], [18.2, 25.2, 10.2], 2, ([12, 24, 8], -45)),
    box([15.6, 15.4, 5.9], [19.8, 19.6, 10.1], 1),
], shown(.62, -5.5))
texture('kerstcadeau', ['c8202a', 'f2c83a', '2f8a45', 'f2c83a'])
model('kerstcadeau', [
    box([2, 0, 2], [14, 11, 14], 0), box([1.4, 9, 1.4], [14.6, 12.4, 14.6], 2),
    box([6.6, -.1, 1.2], [9.4, 12.6, 14.8], 1), box([1.2, -.1, 6.6], [14.8, 12.6, 9.4], 1),
    box([3.6, 12.6, 6.8], [7.6, 15.4, 9.2], 1, ([8, 12.6, 8], 22.5)), box([8.4, 12.6, 6.8], [12.4, 15.4, 9.2], 1, ([8, 12.6, 8], -22.5)),
], shown(.62, 0))
