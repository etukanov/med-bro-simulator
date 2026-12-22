# Paints the mod icon that launchers and mod lists show: a med-bro with shades and a stethoscope.
# Drawn on a 32x32 grid and scaled up so the pixels stay sharp.
# Run from the repo root: python3 tools/mod_icon.py   (needs Pillow)
from PIL import Image

OUT = 'src/main/resources/assets/hospimc/icon.png'
N, SCALE = 32, 16

def rgb(c): return ((c >> 16) & 255, (c >> 8) & 255, c & 255, 255)

INK = 0x14202B
img = Image.new('RGBA', (N, N), (0, 0, 0, 0))
px = img.load()

def rect(x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1): px[x, y] = rgb(c)

def dots(c, *points):
    for x, y in points: px[x, y] = rgb(c)

# badge: gold frame with clipped corners, teal inside with a lighter ring behind the head
rect(0, 0, 31, 31, INK)
rect(1, 1, 30, 30, 0xF2B632)
rect(1, 1, 30, 1, 0xFFE07A); rect(1, 1, 1, 30, 0xFFE07A)
rect(1, 30, 30, 30, 0xB87A18); rect(30, 1, 30, 30, 0xB87A18)
rect(2, 2, 29, 29, INK)
for y in range(3, 29):
    for x in range(3, 29):
        d = (x - 15.5) ** 2 + (y - 13.5) ** 2
        px[x, y] = rgb(0x2FC4B2 if d < 110 else 0x1E9C95 if d < 190 else 0x14747A)

# heartbeat running behind him
beat = {3: 17, 4: 17, 5: 15, 6: 12, 7: 18, 24: 18, 25: 11, 26: 15, 27: 17, 28: 17}
last = None
for x, y in beat.items():
    a, b = (y, y) if last is None or x == 24 else sorted((last, y))
    rect(x, a, x, b, 0xEFFFFB)
    last = y

# white coat, scrubs in the neckline
rect(5, 24, 26, 28, INK); rect(7, 23, 24, 23, INK)
rect(6, 25, 25, 28, 0xF4F6F8); rect(8, 24, 23, 24, 0xF4F6F8)
rect(6, 27, 7, 28, 0xC9D3DC); rect(24, 27, 25, 28, 0xC9D3DC)
rect(12, 24, 19, 28, 0x2E7BD6)
rect(13, 24, 18, 24, 0xC98B62); rect(14, 25, 17, 25, 0xC98B62)
dots(0xC9D3DC, (11, 25), (11, 26), (12, 27), (12, 28), (20, 25), (20, 26), (19, 27), (19, 28))

# blocky head
rect(8, 6, 23, 23, INK)
rect(9, 7, 22, 22, 0xE8AE84)
rect(9, 21, 22, 22, 0xC98B62); rect(22, 12, 22, 22, 0xC98B62)
# quiff
rect(8, 4, 21, 5, INK); rect(20, 5, 23, 6, INK)
rect(9, 5, 20, 7, 0x6B3F22); rect(9, 7, 22, 9, 0x6B3F22)
rect(9, 10, 10, 13, 0x6B3F22); rect(22, 10, 22, 12, 0x6B3F22)
rect(11, 5, 16, 5, 0x9A6236); rect(10, 6, 13, 6, 0x9A6236)
dots(0x6B3F22, (13, 10), (14, 10), (19, 10))
# shades
rect(8, 12, 23, 13, 0x0B0F14)
rect(10, 13, 14, 16, 0x0B0F14); rect(17, 13, 21, 16, 0x0B0F14)
dots(0xFFFFFF, (11, 13), (12, 13), (11, 14), (18, 13), (19, 13), (18, 14))
dots(0x4A6A86, (13, 15), (12, 16), (20, 15), (19, 16))
# nose and a smug grin
rect(15, 16, 16, 17, 0xC98B62)
rect(12, 19, 18, 19, 0x7A2E2A); dots(0x7A2E2A, (19, 18))
rect(14, 19, 17, 19, 0xFFFFFF)

# stethoscope round the neck
for x, y in [(9, 24), (9, 25), (10, 26), (10, 27), (22, 24), (22, 25), (21, 26)]:
    dots(0x26323D, (x, y))
rect(20, 26, 22, 28, 0x26323D); dots(0xFFE07A, (21, 27))

for x, y in [(0, 0), (31, 0), (0, 31), (31, 31)]: px[x, y] = (0, 0, 0, 0)

img.resize((N * SCALE, N * SCALE), Image.NEAREST).save(OUT)
