#!/usr/bin/env python3
"""Generate the held models for weapons whose sprite points the wrong way.

Weapons are held at the normal vanilla size (minecraft:item/handheld). The syringe
and exam pencil sprites have their tip in the bottom-left corner, so for those two
this turns the sprite around in the hand, with the pointy end facing forward.

For every weapon in FLIPPED this writes:
  models/item/<name>_held.json  same sprite and size, turned 180 degrees in the hand
  items/<name>.json             picks that model when held, the normal one elsewhere

Run from the repo root:  python3 tools/held_weapons.py
"""
import json
import math
import os

ASSETS = "src/main/resources/assets/hospimc"

FLIPPED = ["syringe", "exam_pencil"]

# Vanilla minecraft:item/handheld right-hand transforms (pixels / degrees).
HANDHELD = {
    "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4.0, 0.5], "scale": 0.85},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": 0.68},
}

GRIP = 5.5 / 16  # grip point: 2.5 px in from the sprite's corner, in block units


def rot_matrix(deg):
    """JOML Quaternionf.rotationXYZ(x, y, z) as a 3x3 matrix (Rx * Ry * Rz)."""
    x, y, z = (math.radians(a) for a in deg)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mul(mul(rx, ry), rz)


def mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def apply(m, v):
    return [sum(m[i][k] * v[k] for k in range(3)) for i in range(3)]


def flip_transform(base):
    """Turn the sprite 180 degrees while keeping the hand on the other end of it."""
    rot0, scale = base["rotation"], base["scale"]
    rot1 = [rot0[0], rot0[1], rot0[2] + 180]
    # vanilla holds the bottom-left corner; flipped, that spot is the top-right corner
    p0 = apply(rot_matrix(rot0), [-GRIP * scale, -GRIP * scale, 0])
    p1 = apply(rot_matrix(rot1), [GRIP * scale, GRIP * scale, 0])
    t = [base["translation"][i] + (p0[i] - p1[i]) * 16 for i in range(3)]
    return {
        "rotation": rot1,
        "translation": [round(c, 2) + 0.0 for c in t],
        "scale": [scale] * 3,
    }


def left(right):
    # Same convention as vanilla handheld.json: mirror rotation Y/Z, keep translation.
    r = right["rotation"]
    return {"rotation": [r[0], -r[1], -r[2]], "translation": right["translation"], "scale": right["scale"]}


def write(path, data):
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def main():
    for name in FLIPPED:
        tp = flip_transform(HANDHELD["thirdperson_righthand"])
        fp = flip_transform(HANDHELD["firstperson_righthand"])
        write(f"{ASSETS}/models/item/{name}_held.json", {
            "parent": f"hospimc:item/{name}",
            "display": {
                "thirdperson_righthand": tp,
                "thirdperson_lefthand": left(tp),
                "firstperson_righthand": fp,
                "firstperson_lefthand": left(fp),
            },
        })
        write(f"{ASSETS}/items/{name}.json", {
            "model": {
                "type": "minecraft:select",
                "property": "minecraft:display_context",
                "cases": [{
                    "when": ["thirdperson_righthand", "thirdperson_lefthand",
                             "firstperson_righthand", "firstperson_lefthand"],
                    "model": {"type": "minecraft:model", "model": f"hospimc:item/{name}_held"},
                }],
                "fallback": {"type": "minecraft:model", "model": f"hospimc:item/{name}"},
            },
        })


if __name__ == "__main__":
    main()
