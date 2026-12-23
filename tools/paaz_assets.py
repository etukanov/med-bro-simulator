"""Paints the burnout effect icon. Run: python3 tools/paaz_assets.py"""
import os
from PIL import Image, ImageDraw
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/hospimc')

# Burnout: a burnt-out match with a wisp of smoke, 18x18 like the vanilla effect icons
im = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
d.line([4, 15, 9, 10], fill=(214, 176, 120), width=2)
d.line([9, 10, 11, 8], fill=(70, 50, 40), width=2)
d.rectangle([10, 6, 12, 8], fill=(36, 30, 34)); im.putpixel((11, 7), (200, 70, 40, 255))
for i, (x, y) in enumerate([(12, 5), (13, 4), (12, 3), (11, 2), (12, 1)]): im.putpixel((x, y), (170, 165, 178, 255 - i * 35))
im.save(A + '/textures/mob_effect/burnout.png')
