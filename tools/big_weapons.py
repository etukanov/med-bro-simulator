#!/usr/bin/env python3
"""Generate the oversized "held" models for the class instruments.

Each weapon keeps its normal 16x16 sprite in the inventory, on the ground and in
item frames, but in your hands it becomes comically large (scalpel = spear,
amputation saw = greatsword, reflex hammer = warhammer ...).

For every weapon in WEAPONS this writes:
  models/item/<name>_large.json  same sprite, bigger first/third-person transforms
  items/<name>.json              picks the large model when held, the normal one elsewhere

The transforms are computed so the grip (a point near one corner of the sprite)
stays in the hand while the rest of the sprite grows away from it.

Run from the repo root:  python3 tools/big_weapons.py
"""
import json
import math
import os

ASSETS = "src/main/resources/assets/hospimc"

# name: (third-person scale multiplier, first-person scale multiplier, flip)
# flip=True turns the sprite around so the pointy end faces forward
# (the pencil and syringe sprites have their tip in the bottom-left corner).
WEAPONS = {
    "scalpel":          (3.0, 1.7, False),  # surgical spear
    "amputation_saw":   (3.0, 1.7, False),  # greatsword
    "bone_saw":         (2.5, 1.6, False),
    "syringe":          (3.0, 1.7, True),   # jousting lance
    "exam_pencil":      (2.5, 1.6, True),   # the 2B pencil of destiny
    "reflex_hammer":    (2.5, 1.6, False),  # warhammer
    "tongue_depressor": (2.5, 1.6, False),  # say "aaah"
    "suture_needle":    (2.5, 1.6, False),  # rapier
    "prescription_pen": (2.5, 1.6, False),
}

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


def big_transform(base, mult, flip):
    """Scale the sprite by mult while keeping its grip where vanilla puts it."""
    rot0 = base["rotation"]
    rot1 = [rot0[0], rot0[1], rot0[2] + (180 if flip else 0)]
    s0, s1 = base["scale"], base["scale"] * mult
    g0 = [-GRIP, -GRIP, 0]
    g1 = [GRIP, GRIP, 0] if flip else g0  # flipped: hold the top-right corner instead
    p0 = apply(rot_matrix(rot0), [c * s0 for c in g0])
    p1 = apply(rot_matrix(rot1), [c * s1 for c in g1])
    t = [base["translation"][i] + (p0[i] - p1[i]) * 16 for i in range(3)]
    return {
        "rotation": [round(r, 2) for r in rot1],
        "translation": [round(c, 2) + 0.0 for c in t],
        "scale": [round(s1, 3)] * 3,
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
    for name, (third, first, flip) in WEAPONS.items():
        tp = big_transform(HANDHELD["thirdperson_righthand"], third, flip)
        fp = big_transform(HANDHELD["firstperson_righthand"], first, flip)
        write(f"{ASSETS}/models/item/{name}_large.json", {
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
                    "model": {"type": "minecraft:model", "model": f"hospimc:item/{name}_large"},
                }],
                "fallback": {"type": "minecraft:model", "model": f"hospimc:item/{name}"},
            },
        })
        print(f"{name}: third-person {tp['scale'][0]}x, first-person {fp['scale'][0]}x")


if __name__ == "__main__":
    main()
