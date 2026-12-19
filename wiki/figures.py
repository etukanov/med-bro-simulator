"""Pixel figures for the HospiMC wiki, drawn from the mod's own textures."""
import base64, io, os
from PIL import Image

def uri(img, scale=1):
    if scale != 1: img = img.resize((img.width * scale, img.height * scale), Image.NEAREST)
    b = io.BytesIO(); img.save(b, 'PNG')
    return 'data:image/png;base64,' + base64.b64encode(b.getvalue()).decode()

def icon(path): return uri(Image.open(path).convert('RGBA'))

def _paste(dst, src, box, at, mirror=False):
    part = src.crop(box)
    if mirror: part = part.transpose(Image.FLIP_LEFT_RIGHT)
    dst.alpha_composite(part, at)

def humanoid(eq_dir, name, skin=(198, 160, 130, 255), cloth=(120, 128, 136, 255), legs=(70, 80, 110, 255)):
    """Front view, 16x32, of a mannequin wearing an equipment set."""
    c = Image.new('RGBA', (16, 32), (0, 0, 0, 0))
    def rect(x, y, w, h, col): c.paste(Image.new('RGBA', (w, h), col), (x, y))
    rect(4, 0, 8, 8, skin); rect(4, 8, 8, 12, cloth); rect(0, 8, 4, 12, cloth); rect(12, 8, 4, 12, cloth)
    rect(0, 18, 4, 2, skin); rect(12, 18, 4, 2, skin); rect(4, 20, 8, 12, legs)
    rect(5, 3, 2, 2, (40, 40, 60, 255)); rect(9, 3, 2, 2, (40, 40, 60, 255))
    lp = os.path.join(eq_dir, 'humanoid_leggings', name + '.png')
    hp = os.path.join(eq_dir, 'humanoid', name + '.png')
    if os.path.exists(lp):
        L = Image.open(lp).convert('RGBA')
        _paste(c, L, (20, 20, 28, 32), (4, 8)); _paste(c, L, (4, 20, 8, 32), (4, 20)); _paste(c, L, (4, 20, 8, 32), (8, 20), True)
    if os.path.exists(hp):
        H = Image.open(hp).convert('RGBA')
        _paste(c, H, (8, 8, 16, 16), (4, 0)); _paste(c, H, (40, 8, 48, 16), (4, 0))
        _paste(c, H, (20, 20, 28, 32), (4, 8))
        _paste(c, H, (44, 20, 48, 32), (0, 8)); _paste(c, H, (44, 20, 48, 32), (12, 8), True)
        _paste(c, H, (4, 20, 8, 32), (4, 20)); _paste(c, H, (4, 20, 8, 32), (8, 20), True)
    return c

def creeper(path):
    T = Image.open(path).convert('RGBA'); c = Image.new('RGBA', (16, 26), (0, 0, 0, 0))
    _paste(c, T, (8, 8, 16, 16), (4, 0)); _paste(c, T, (20, 20, 28, 32), (4, 8))
    _paste(c, T, (4, 20, 8, 26), (0, 20)); _paste(c, T, (4, 20, 8, 26), (4, 20))
    _paste(c, T, (4, 20, 8, 26), (8, 20)); _paste(c, T, (4, 20, 8, 26), (12, 20))
    return c

def face(path, box):
    return Image.open(path).convert('RGBA').crop(box)

def witch(path):
    T = Image.open(path).convert('RGBA'); c = Image.new('RGBA', (12, 34), (0, 0, 0, 0))
    _paste(c, T, (7, 83, 14, 87), (2, 0)); _paste(c, T, (10, 74, 20, 76), (1, 4))
    _paste(c, T, (8, 8, 16, 18), (2, 6)); _paste(c, T, (26, 2, 28, 6), (5, 11))
    _paste(c, T, (6, 44, 14, 62), (2, 16))
    return c
