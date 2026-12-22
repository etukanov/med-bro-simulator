#!/usr/bin/env python3
"""Draws the Bob sleutelhanger: chunky yellow bubble letters, climbing to the right, on a silver split ring."""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).parent.parent / "src/main/resources/assets/hospimc/textures/item/reanimatie_annie.png"

B = ["YYYY.",
     "Y.YYY",
     "YYYY.",
     "Y..YY",
     "YYYYY",
     "YYYY."]
O = [".YYY.",
     "YYYYY",
     "YY.YY",
     "YY.YY",
     "YYYYY",
     ".YYY."]
RING = [".ss.",
        "s..d",
        "s..d",
        ".dd."]
LIGHT, YELLOW, SIDE = (255, 244, 92, 255), (255, 221, 0, 255), (196, 148, 0, 255)
SILVER = {"s": (214, 218, 224, 255), "d": (100, 106, 118, 255)}


def main():
    img = Image.new("RGBA", (16, 16))
    face = {}
    for glyph, gx, gy in ((B, 1, 8), (O, 6, 5), (B, 11, 2)):
        for y, row in enumerate(glyph):
            for x, c in enumerate(row):
                if c == "Y":
                    face[gx + x, gy + y] = gx
    # the thick side of the plastic, one pixel below the face
    for x, y in face:
        if y + 1 < 16 and (x, y + 1) not in face:
            img.putpixel((x, y + 1), SIDE)
    for (x, y), letter in face.items():
        # light from the top left; a darker seam where one letter touches the next
        edge = (x, y - 1) not in face
        seam = face.get((x + 1, y), letter) != letter
        img.putpixel((x, y), SIDE if seam else LIGHT if edge else YELLOW)
    for y, row in enumerate(RING):
        for x, c in enumerate(row):
            if c != ".":
                img.putpixel((x, 4 + y), SILVER[c])
    img.save(OUT)


if __name__ == "__main__":
    main()
