"""Paints the hospital furniture (desks, tables, machines, the therapy couch) and writes its models, blockstates and items.
Run: python3 tools/room_furniture.py (needs Pillow). With --preview FILE.png it also draws every block from the front and the back.

A piece is a list of boxes, seen by someone standing in front of it: x from the left, y from the floor, z from the front.
Every face gets its own patch on the piece's texture, one pixel per 1/16 block. Collision boxes are in ModBlocks.java."""
import json, math, os, random, sys
from PIL import Image

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/hospimc')
SIDES = ('front', 'back', 'left', 'right', 'top', 'bottom')
FACE = {'front': 'north', 'back': 'south', 'left': 'east', 'right': 'west', 'top': 'up', 'bottom': 'down'}

def write(path, obj):
    path = os.path.join(A, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w'), indent=1)

def shade(c, k): return tuple(max(0, min(255, round(v * k))) for v in c)

# ── materials: (colour, pattern) ──
WHITE, PLASTIC, STEEL, DARK = ((236, 238, 242), 'smooth'), ((206, 210, 220), 'smooth'), ((166, 174, 184), 'metal'), ((44, 46, 54), 'smooth')
CHROME, GREY, WOOD, OAK = ((196, 203, 212), 'metal'), ((112, 118, 128), 'metal'), ((122, 82, 46), 'wood'), ((168, 124, 74), 'wood')
WALNUT, BLUE, RED, TEAL = ((88, 58, 36), 'wood'), ((62, 128, 190), 'smooth'), ((200, 32, 34), 'smooth'), ((56, 146, 132), 'cloth')
SHEET, LEATHER, PAPER, GREEN = ((232, 236, 238), 'cloth'), ((132, 64, 42), 'cloth'), ((240, 234, 214), 'smooth'), ((44, 166, 84), 'smooth')
YELLOW, ORANGE, SKIN, GOLD = ((236, 198, 48), 'smooth'), ((236, 116, 36), 'cloth'), ((214, 180, 160), 'smooth'), ((230, 184, 60), 'metal')
ASPHALT, NAVY, PALE, BRASS = ((58, 60, 66), 'cloth'), ((38, 52, 92), 'smooth'), ((196, 222, 236), 'smooth'), ((206, 166, 78), 'metal')
CREAM = ((226, 216, 196), 'cloth')
INK = {'w': (246, 247, 250), 'k': (30, 32, 38), 'r': (206, 36, 38), 'R': (140, 20, 24), 'g': (52, 178, 92), 'G': (28, 110, 56), 'b': (52, 112, 196), 'B': (32, 66, 130),
       'y': (244, 206, 56), 'Y': (180, 142, 32), 'o': (238, 130, 40), 's': (160, 168, 178), 'S': (104, 110, 122), 'c': (120, 218, 236), 'p': (240, 234, 214), 'P': (196, 186, 160),
       'n': (110, 70, 40), 'N': (70, 44, 26), 'l': (130, 246, 150), 'd': (16, 38, 26), 'v': (150, 96, 190), 't': (214, 180, 160)}

def material(mat, w, h, side, rnd):
    colour, kind = mat
    im = Image.new('RGBA', (w, h))
    if kind in ('slate', 'beam'):                                          # smooth and wood without darker edges, for blocks that join into one surface
        for y in range(h):
            for x in range(w):
                k = rnd.choice((1, 1, 1, .985, 1.01)) if kind == 'slate' else (1.0, .92, 1.07, .96)[(y + (x // 5) * 3) % 4] * rnd.choice((1, .98))
                im.putpixel((x, y), shade(colour, k) + (255,))
        return im
    for y in range(h):
        for x in range(w):
            k = {'smooth': rnd.choice((1, 1, 1, .985, 1.01)), 'cloth': rnd.choice((1, .95, 1.04, .98)),
                 'metal': (1.03, .985, 1.0, .965)[(y if side != 'top' else x) % 4] * rnd.choice((1, .99, 1.01)),
                 'wood': (1.0, .92, 1.07, .96)[(y + (x // 5) * 3) % 4] * rnd.choice((1, .98))}[kind]
            if side != 'top' and h >= 4: k *= 1.07 if y == 0 else .86 if y == h - 1 else 1
            if w >= 5 and h >= 4 and x in (0, w - 1): k *= .92
            if side == 'top' and w >= 5 and h >= 5 and y in (0, h - 1): k *= .92
            im.putpixel((x, y), shade(colour, k) + (255,))
    return im

class Piece:
    """The boxes of one block, and the texture their faces are painted on."""
    def __init__(self, name, particle):
        self.name, self.elements, self.patches, self.rnd = name, [], [], random.Random(name)
        self.particle = material(particle, 16, 16, 'front', self.rnd)

    def patch(self, im):
        for i, p in enumerate(self.patches):
            if p.size == im.size and p.tobytes() == im.tobytes(): return i
        self.patches.append(im)
        return len(self.patches) - 1

    def box(self, x0, y0, z0, x1, y1, z1, mat, turn=None, glow=0, screen=None, skip=(), **art):
        """art: rows of INK letters per side ('.' = the material); mat_<side> = another material for that side.
        turn = (axis, angle, (x, y, z)); screen = the side that shows the animated screen texture; skip = sides nobody sees."""
        faces = {}
        for side in SIDES:
            w, h = {'front': (x1 - x0, y1 - y0), 'left': (z1 - z0, y1 - y0), 'top': (x1 - x0, z1 - z0)}[
                {'back': 'front', 'right': 'left', 'bottom': 'top'}.get(side, side)]
            if w <= 0 or h <= 0 or side in skip: continue
            if side == screen:
                faces[side] = ('screen', w, h)
                continue
            im = material(art.get('mat_' + side, mat), math.ceil(w), math.ceil(h), side, self.rnd)
            rows = art.get(side)
            if rows:
                assert len(rows) <= im.height and all(len(r) <= im.width for r in rows), (self.name, side, im.size, [len(r) for r in rows])
                for y, row in enumerate(rows):
                    for x, c in enumerate(row):
                        if c not in '. ': im.putpixel((x, y), INK[c] + (255,))
            faces[side] = (self.patch(im), w, h)
        self.elements.append(((x0, y0, z0, x1, y1, z1), faces, turn, glow))

    def pack(self):
        """Puts the patches on the smallest square that holds them, each with a border of its own colour against bleeding."""
        order = sorted(range(len(self.patches)), key=lambda i: (-self.patches[i].height, -self.patches[i].width))
        for size in (32, 64, 128, 256):
            at, x, y, row = {}, 0, 0, 0
            for i in order:
                w, h = self.patches[i].width + 2, self.patches[i].height + 2
                if x + w > size: x, y, row = 0, y + row, 0
                at[i], x, row = (x + 1, y + 1), x + w, max(row, h)
            if y + row <= size: break
        else: raise SystemExit(self.name + ' does not fit')
        tex = Image.new('RGBA', (size, size), self.particle.getpixel((8, 8)))
        for i, (x, y) in at.items():
            p = self.patches[i]
            tex.paste(p.resize((p.width + 2, p.height + 2), 0), (x - 1, y - 1))
            tex.paste(p, (x, y))
        return tex, at

    def model(self, dz=0):
        """The elements in the game's own coordinates: the front looks north, dz moves them back."""
        tex, at = self.pack()
        k, out = 16 / tex.width, []
        for (x0, y0, z0, x1, y1, z1), faces, turn, glow in self.elements:
            e = {'from': [16 - x1, y0, z0 + dz], 'to': [16 - x0, y1, z1 + dz], 'faces': {}}
            if turn:
                axis, angle, (ox, oy, oz) = turn
                e['rotation'] = {'origin': [16 - ox, oy, oz + dz], 'axis': axis, 'angle': angle}
            if glow: e['light_emission'] = glow
            edge = {'front': z0 == 0, 'back': z1 == 16, 'left': x0 == 0, 'right': x1 == 16, 'top': y1 == 16, 'bottom': y0 == 0}
            for side, (p, w, h) in faces.items():
                if p == 'screen': f = {'texture': '#screen', 'uv': [0, 0, 16, 16]}
                else:
                    u, v = at[p]
                    uv = [round(n * k, 4) for n in (u, v, u + w, v + h)]
                    # looking down, the game puts the back row first and mirrors left and right; we paint what you see from the front
                    if side == 'top': uv = [uv[2], uv[3], uv[0], uv[1]]
                    f = {'texture': '#t', 'uv': uv}
                if edge[side] and not turn and not dz: f['cullface'] = FACE[side]
                e['faces'][FACE[side]] = f
            out.append(e)
        return tex, out

    def textures(self):
        t = {'t': f'hospimc:block/{self.name}', 'particle': f'hospimc:block/{self.name}_particle'}
        if any(f[0] == 'screen' for _, faces, _, _ in self.elements for f in faces.values()): t['screen'] = f'hospimc:block/{self.name}_screen'
        return t

    def save(self):
        tex, elements = self.model()
        tex.save(os.path.join(A, f'textures/block/{self.name}.png'))
        self.particle.save(os.path.join(A, f'textures/block/{self.name}_particle.png'))
        write(f'models/block/{self.name}.json', {'parent': 'minecraft:block/block', 'textures': self.textures(), 'elements': elements})

PIECES = {}
def piece(particle):
    def make(draw):
        p = Piece(draw.__name__, particle)
        draw(p)
        PIECES[p.name] = p
        return p
    return make

# ── the ones you see most ──
@piece(WHITE)
def reception_desk(p):
    p.box(0, 0, 1, 16, 12, 5, WHITE, front=['', '', '.......rr.......', '.......rr.......', '.....rrrrrr.....', '.....rrrrrr.....', '.......rr.......', '.......rr.......', '',
                                            'bbbbbbbbbbbbbbbb', 'SSSSSSSSSSSSSSSS', 'SSSSSSSSSSSSSSSS'])
    p.box(0, 12, 0, 16, 13, 6, OAK)                                         # the ledge for visitors
    p.box(0, 0, 5, 1, 9, 15, WHITE); p.box(15, 0, 5, 16, 9, 15, WHITE)
    p.box(0, 9, 5, 16, 10, 16, OAK)                                         # the receptionist's side
    p.box(10, 0, 6, 15, 9, 15, PLASTIC, back=['', '.sss.', '', 'SSSSS', '.sss.', '', 'SSSSS', '.sss.', ''])
    p.box(6, 10, 8, 10, 10.5, 10, DARK); p.box(7.5, 10.5, 8.5, 8.5, 12, 9.5, DARK)
    p.box(4, 11.5, 8, 12, 16.5, 9, DARK, glow=4, back=['kkkkkkkk', 'kbbbwwbk', 'kbwwwwbk', 'kbbbbbbk', 'kkkkkkkk'])
    p.box(5, 10, 11.5, 11, 10.5, 13.5, PLASTIC, top=['sSsSsS', 'SsSsSs'])
    p.box(12.5, 10, 11, 14.5, 10.25, 14, PAPER, top=['SS', '..', 'SS'])
    p.box(2, 13, 2, 5, 13.5, 5, WALNUT); p.box(2.5, 13.5, 2.5, 4.5, 14.75, 4.5, GOLD); p.box(3.25, 14.75, 3.25, 3.75, 15.25, 3.75, DARK)   # ding
    p.box(10.5, 13, 1.5, 14, 13.25, 4.5, PAPER, top=['bbbb', '....', 'SSS.'])

@piece(OAK)
def study_desk(p):
    p.box(0, 11, 0, 16, 12.5, 16, OAK)
    p.box(1, 0, 1, 3, 11, 3, WOOD); p.box(1, 0, 13, 3, 11, 15, WOOD)
    p.box(9, 1, 1, 15, 11, 15, OAK, front=['nnnnnn', 'n....n', 'n.yy.n', 'nnnnnn', 'n....n', 'n.yy.n', 'nnnnnn', 'n....n', 'n.yy.n', 'nnnnnn'])
    p.box(3, 4, 14, 9, 11, 15, WOOD)
    p.box(9.5, 0, 1.5, 14.5, 1, 14.5, WALNUT)
    p.box(3, 12.5, 2, 7, 13, 7, PAPER, top=['....', 'SSS.', 'rrr.', 'SS..', '....'])        # the open course book
    p.box(7, 12.5, 2, 11, 13, 7, PAPER, top=['yyy.', 'yyy.', '....', 'SSSS', '....'])
    p.box(10, 12.5, 9.5, 15, 14, 13.5, RED, mat_front=PAPER, mat_left=RED)                     # and the ones you'll never open
    p.box(10.5, 14, 9.5, 15, 15.25, 13, BLUE, mat_front=PAPER)
    p.box(10, 15.25, 10, 14.5, 16.25, 13.5, GREEN, mat_front=PAPER)
    p.box(1.5, 12.5, 11, 4.5, 13, 14, DARK); p.box(2.5, 13, 12, 3.5, 18, 13, GREY)             # desk lamp
    p.box(1.5, 17, 8.5, 4.5, 19, 13, GREEN, glow=0, mat_bottom=YELLOW)
    p.box(12.5, 12.5, 4, 14.5, 14.5, 6, WHITE, top=['NN', 'NN'], front=['rr', '..'])          # coffee, obviously

@piece(BLUE)
def waiting_bench(p):
    for x in (2, 13): p.box(x, 0, 3, x + 1, 6, 4, CHROME); p.box(x, 0, 11, x + 1, 6, 12, CHROME); p.box(x, 1.5, 4, x + 1, 2.5, 11, CHROME)
    p.box(0, 5, 6, 16, 6, 9, CHROME)                                                         # the beam that joins a row
    p.box(1, 6, 1, 15, 8, 13, BLUE, front=['cccccccccccccc'])
    p.box(1, 8, 12, 15, 16, 13.5, BLUE, front=['', '.bbbbbbbbbbbb.', '.bbbbbbbbbbbb.', '', '.bbbbbbbbbbbb.', '.bbbbbbbbbbbb.', ''])
    for x in (0, 15.25): p.box(x, 5.5, 5, x + .75, 11, 6, CHROME); p.box(x, 11, 2.5, x + .75, 12, 12, DARK)

@piece(DARK)
def coffee_machine(p):
    p.box(1, 0, 2, 15, 5, 15, WOOD, front=['nnnnnnnnnnnnnn', 'n.....nn.....n', 'n....ynny....n', 'n.....nn.....n', 'nnnnnnnnnnnnnn'])
    p.box(0, 5, 1, 16, 6, 16, PLASTIC)
    p.box(2, 6, 8, 14, 16, 15, DARK)
    p.box(2, 6, 3, 14, 7, 8, CHROME, top=['', '.k.k.kk.k.k.', '.k.k.kk.k.k.', '.k.k.kk.k.k.', ''])
    p.box(2, 11.5, 2.5, 14, 16, 8, DARK, front=['', '.dddddd.r.g.', '.dlldld.....', '.dddddd.y.b.', ''])
    p.box(2, 7, 7, 3, 11.5, 8, CHROME); p.box(13, 7, 7, 14, 11.5, 8, CHROME)
    p.box(6.5, 10.5, 4.5, 7.5, 11.5, 5.5, CHROME); p.box(8.5, 10.5, 4.5, 9.5, 11.5, 5.5, CHROME)
    p.box(6.5, 7, 3.5, 9.5, 9.5, 6.5, WHITE, top=['www', 'wNw', 'www'], front=['', 'rrr', ''])
    p.box(3.5, 16, 9, 12.5, 17.5, 14, WALNUT, top=['nNnNnNnNn', 'NnNnNnNnN', 'nNnNnNnNn', 'NnNnNnNnN', 'nNnNnNnNn'])   # beans
    p.box(14, 6, 10, 15.5, 9.5, 12, WHITE); p.box(14, 9.5, 10, 15.5, 10, 12, RED)        # spare cups

# ── the ones that looked the most wrong as a cube ──
class Long:
    """Two pieces drawn as one, 32 long: z = 0 is the foot end, where you stand when you place it. Boxes are cut at z = 16."""
    def __init__(self, foot, head): self.foot, self.head = foot, head

    def box(self, x0, y0, z0, x1, y1, z1, mat, turn=None, **art):
        for p, dz in ((self.foot, 0), (self.head, 16)):
            if turn:                                            # a tilted box stays whole, in the half where it starts
                if dz == (16 if z0 >= 16 else 0):
                    axis, angle, (ox, oy, oz) = turn
                    p.box(x0, y0, z0 - dz, x1, y1, z1 - dz, mat, (axis, angle, (ox, oy, oz - dz)), **art)
                continue
            a, b = max(z0, dz), min(z1, dz + 16)
            if a >= b: continue
            n, part = math.ceil(z1 - z0), dict(art)
            back, front = round(z1 - b), n - round(z1 - a)      # rows cut off at the back and at the front
            if 'top' in art: part['top'] = (art['top'] + [''] * n)[:n][back:n - front]
            for side in ('left', 'right'):
                if side in art: part[side] = [r.ljust(n)[back:n - front] if side == 'left' else r.ljust(n)[front:n - back] for r in art[side]]
            p.box(x0, y0, a - dz, x1, y1, b - dz, mat, skip=[f for f, cut in (('front', a != z0), ('back', b != z1)) if cut], **part)

LONG = []
BIG = {}                                                                    # pieces of several blocks, see big_furniture.py: name -> how large its picture is
FULL_SIZE = ('mri_scanner', 'lab_bench', 'icu_monitor')                     # these three have a full-size version there; the ones drawn here are what already stood in old hospitals
def long_piece(particle):
    def make(draw):
        halves = [Piece(f'{draw.__name__}_{h}', particle) for h in ('foot', 'head')]
        draw(Long(*halves))
        for p in halves: PIECES[p.name] = p
        LONG.append(draw.__name__)
        return halves
    return make

@long_piece(TEAL)
def operating_table(p):
    p.box(4, 0, 8, 12, 1.5, 24, STEEL); p.box(6, 1.5, 12, 10, 8, 20, CHROME)
    p.box(2, 8, 0, 14, 9, 32, STEEL)
    p.box(1.25, 8.25, 3, 2, 9, 29, CHROME); p.box(14, 8.25, 3, 14.75, 9, 29, CHROME)
    p.box(2.5, 9, 1, 13.5, 11, 23, TEAL, top=['', '', '', '..wwwwwww..', '..wtttttw..', '..wttrttw..', '..wtttrtw..', '..wttrttw..', '..wttrttw..', '..wtrtttw..', '..wtttttw..', '..wwwwwww..'])
    p.box(1.75, 5, 2, 2.5, 11, 22, TEAL); p.box(13.5, 5, 2, 14.25, 11, 22, TEAL)             # the drape hangs over the sides
    p.box(3, 9, 23, 13, 10.5, 32, DARK); p.box(4.5, 10.5, 25, 11.5, 12, 30, SHEET)
    p.box(14, 9, 19, 15, 13, 20, CHROME)                                                    # instrument tray
    p.box(11.75, 13, 17, 16, 13.5, 24, STEEL, top=['s.ww', 'swrw', 's.ww', '....', 'S.S.', 'S.S.', 'S.S.'])

@long_piece(STEEL)
def autopsy_table(p):
    for x in (2, 12.5):
        for z in (2, 28): p.box(x, 0, z, x + 1.5, 8, z + 1.5, GREY)
    p.box(2, 2.5, 3, 14, 3.25, 29, STEEL)
    p.box(3, 3.25, 6, 7, 6.5, 10, WHITE, front=['.rr.', '.rr.', ''], top=['ssss', 'ssss', 'ssss', 'ssss'])     # for the leftovers
    p.box(8, 3.25, 19, 13, 5, 24, ORANGE)
    p.box(1, 8, 0, 15, 9, 32, STEEL)
    p.box(1, 9, 0, 2, 10, 32, CHROME); p.box(14, 9, 0, 15, 10, 32, CHROME); p.box(2, 9, 0, 14, 10, 1, CHROME); p.box(2, 9, 31, 14, 10, 32, CHROME)
    p.box(4, 9, 6, 12, 11.5, 15, SHEET, top=['', '..s..s..', '...s..s.', '', '..s.....', '...s.s..'])       # legs, belly, head
    p.box(3.5, 9, 15, 12.5, 12.5, 24, SHEET, top=['', '..s......', '...s..s..', '', '.s....s..', '..s......'])
    p.box(4.5, 12.5, 16, 11.5, 13.5, 21, SHEET)
    p.box(5, 9, 24, 11, 13, 29, SHEET, top=['', '.s..s.', '', '..ss..'])
    for x in (4.5, 9): p.box(x, 9, 3.5, x + 2.5, 12.5, 6, SKIN, front=['.t.', '', ''])
    p.box(4.75, 9.5, 3, 6.75, 11.5, 3.5, YELLOW, front=['kk', '..'])                          # the toe tag
    p.box(13, 10, 29, 14, 16, 30, CHROME); p.box(13, 15, 26, 14, 16, 29, CHROME)              # tap

@long_piece(RED)
def trauma_bay(p):
    for x in (2, 12.5):
        for z in (2, 28): p.box(x, 0, z, x + 1.5, 2, z + 2, DARK, left=['.s'], right=['s.'])
        p.box(x + .25, 2, 3, x + 1.25, 3, 29, GREY)
    for z in (7, 23): p.box(3, 2.5, z, 13, 7, z + 2, GREY)
    p.box(4, 3, 4, 7, 6, 20, GREEN, front=['wGw', 'GwG', 'wGw'])                                # oxygen
    p.box(8.5, 3, 10, 12.5, 5.5, 20, ORANGE, left=['', '..wwwwww..'], right=['', '..wwwwww..'])   # the bag nobody restocked
    p.box(1.5, 7, 0, 14.5, 8, 32, STEEL)
    p.box(2, 8, 1, 14, 10, 20, RED, top=['', '', '', '....wwww....', '....wwww....', '....wwww....', '.wwwwwwwwww.', '.wwwwwwwwww.', '.wwwwwwwwww.', '.wwwwwwwwww.', '....wwww....', '....wwww....', '....wwww....'])
    p.box(2, 8.25, 19.5, 14, 10.25, 32, RED, turn=('x', -22.5, (8, 8.25, 19.5)))                # the raised back
    p.box(4, 10.25, 25.5, 12, 11.5, 31, SHEET, turn=('x', -22.5, (8, 8.25, 19.5)))
    for x in (1, 14.25):
        p.box(x, 11, 5, x + .75, 12, 18, CHROME)
        for z in (6, 11, 16): p.box(x, 7.5, z, x + .75, 11, z + 1, CHROME)

@piece(WHITE)
def mri_scanner(p):
    band = ['', 'bbbbbbbbbbbbbbbb', '']
    p.box(0, 0, 5, 16, 3, 15, WHITE, front=['', 'bbbbbbbbbbbbbbbb'], back=['', 'bbbbbbbbbbbbbbbb'])
    p.box(0, 3, 5, 3, 13, 15, WHITE, mat_right=PALE); p.box(13, 3, 5, 16, 13, 15, WHITE, mat_left=PALE)
    p.box(1, 13, 5, 15, 16, 15, WHITE, mat_bottom=PALE, front=['', '.....kkkk.....', '.....klrk.....'])
    p.box(0, 13, 5.5, 1, 15, 14.5, PLASTIC); p.box(15, 13, 5.5, 16, 15, 14.5, PLASTIC)
    for x0, x1 in ((3, 5), (11, 13)): p.box(x0, 3, 5, x1, 5, 15, WHITE); p.box(x0, 11, 5, x1, 13, 15, WHITE)      # rounds the tunnel off
    for z in (7.5, 12):                                                                              # light rings inside
        p.box(3, 5, z, 3.25, 11, z + .75, PALE, glow=12); p.box(12.75, 5, z, 13, 11, z + .75, PALE, glow=12); p.box(5, 12.75, z, 11, 13, z + .75, PALE, glow=12)
    for y0, x0, w in ((3, 5, 6), (12.25, 5, 6)): p.box(x0, y0 if y0 > 5 else 2.9, 4.6, x0 + w, (y0 if y0 > 5 else 2.9) + .75, 5, BLUE)
    p.box(5, 0, .5, 11, 4, 5, PLASTIC, front=['', '..bb..', ''])
    p.box(4.5, 4, 0, 11.5, 5, 16, PLASTIC)                                                           # the bed slides through
    p.box(5, 5, .5, 11, 6, 15.5, NAVY); p.box(6, 6, 11, 10, 7, 14, SHEET)
    p.box(13.5, 6, 4.5, 15, 10, 5, DARK, front=['cc', 'cc', 'gr', ''])

@piece(ASPHALT)
def helipad_beacon(p):
    p.box(3, 0, 3, 13, 1.5, 13, ASPHALT); p.box(4.5, 1.5, 4.5, 11.5, 3, 11.5, GREY)
    for i, m in enumerate((RED, WHITE, RED)): p.box(6.25, 3 + i * 2, 6.25, 9.75, 5 + i * 2, 9.75, m)      # a striped mast
    p.box(4.5, 9, 4.5, 11.5, 10, 11.5, DARK)
    p.box(5.25, 10, 5.25, 10.75, 14.5, 10.75, RED, glow=15, **{side: ['', '.ww', '.w'] for side in ('front', 'back', 'left', 'right')})
    for x in (4.5, 10.75):
        for z in (4.5, 10.75): p.box(x, 10, z, x + .75, 14.5, z + .75, DARK)                      # the cage around the lamp
    p.box(4.5, 14.5, 4.5, 11.5, 15.25, 11.5, DARK); p.box(7, 15.25, 7, 9, 16, 9, CHROME)

# ── the rest ──
@piece(DARK)
def icu_monitor(p):
    p.box(2, 1, 7, 14, 2, 9.5, GREY); p.box(6.75, 1, 3, 9.25, 2, 14, GREY)
    for x, z in ((2, 7.5), (12.5, 7.5), (7.25, 3), (7.25, 12.5)): p.box(x, 0, z, x + 1.5, 1, z + 1.5, DARK)
    p.box(7.25, 2, 7.5, 8.75, 8, 9, CHROME)
    p.box(4.5, 3.5, 5.5, 11.5, 6.5, 8, WHITE, front=['.dddd..', '.dlld.g', '......r'])                 # infusion pump
    p.box(1, 7.5, 6, 15, 17, 10, PLASTIC, back=['', '', '..SSSSSSSSSS..', '', '..SSSSSSSSSS..', '', '..SSSSSSSSSS..'])
    p.box(1.5, 9.25, 5.75, 14.5, 16.5, 6, DARK, glow=15, screen='front')
    p.box(2.5, 8, 5.75, 13.5, 8.75, 6, PLASTIC, front=['g.r.s.s.s.y'])
    p.box(6, 17, 7, 10, 18, 8.5, GREY)                                                            # carrying handle
    p.box(15, 5, 7, 15.5, 12, 7.5, RED); p.box(15.5, 4, 8, 16, 11, 8.5, BLUE)

@piece(PLASTIC)
def lab_bench(p):
    p.box(0, 1, 1, 16, 10, 16, WHITE, front=['SSSSSSSSSSSSSSSS', 'S......SS......S', 'S..ss..SS..ss..S', 'SSSSSSSSS......S', 'S......SS......S', 'S..ss..SS......S', 'SSSSSSSSS......S', 'S......SS......S', 'SSSSSSSSSSSSSSSS'])
    p.box(0, 0, 2, 16, 1, 16, GREY); p.box(0, 10, 0, 16, 11, 16, GREY)
    p.box(1.5, 11, 6, 6.5, 12, 11, DARK); p.box(3, 12, 9.5, 5, 17, 11, WHITE)                    # microscope
    p.box(2.5, 13, 6.5, 5.5, 13.5, 9.5, DARK); p.box(3.25, 14, 7, 4.75, 17.5, 8.5, WHITE); p.box(3.5, 17.5, 7.25, 4.5, 18.5, 8.25, DARK)
    p.box(3, 16, 8.5, 5, 17, 9.5, WHITE); p.box(3.5, 13.5, 7.25, 4.5, 14, 8.25, DARK)
    p.box(8, 11, 10, 15, 11.5, 13, OAK); p.box(8, 13, 10, 15, 13.5, 13, OAK); p.box(8, 11.5, 10, 8.5, 13, 13, OAK); p.box(14.5, 11.5, 10, 15, 13, 13, OAK)
    for i, m in enumerate((GREEN, RED, BLUE, YELLOW)): p.box(9 + i * 1.4, 11.5, 11, 10 + i * 1.4, 14.5, 12, m); p.box(9 + i * 1.4, 14.5, 11, 10 + i * 1.4, 15.5, 12, WHITE)
    p.box(9, 11, 3, 12, 13, 6, GREEN); p.box(10, 13, 4, 11, 15, 5, PALE)                               # something bubbling
    p.box(12.75, 11, 2.5, 15, 11.25, 5.5, PAPER, top=['SS', '..', 'rr'])

@piece(WHITE)
def medicine_cabinet(p):
    p.box(0, 0, 4, 16, 1.5, 16, PLASTIC); p.box(0, 1.5, 14, 16, 12.5, 16, WHITE)
    p.box(0, 1.5, 4, 1, 12.5, 14, WHITE); p.box(15, 1.5, 4, 16, 12.5, 14, WHITE)
    p.box(1, 6.5, 5, 15, 7, 14, PLASTIC)
    p.box(0, 12.5, 3.5, 16, 16, 16, WHITE)
    p.box(5, 11.5, 2.75, 11, 17, 3.5, GREEN, glow=12, front=['..gg..', '..gg..', 'gggggg', 'gggggg', '..gg..', '..gg..'], mat_front=WHITE)   # the pharmacy's green cross
    for x, w, h, m, cap in ((1.5, 2.5, 3.5, ORANGE, WHITE), (4.5, 2, 2.5, WHITE, BLUE), (7, 3, 3, BLUE, WHITE), (10.5, 1.5, 4, GREEN, DARK), (12.5, 2, 3, ORANGE, WHITE)):
        p.box(x, 1.5, 6, x + w, 1.5 + h, 6 + w, m, front=['', 'www'[:math.ceil(w)]]); p.box(x + .25, 1.5 + h, 6.25, x + w - .25, 2.25 + h, 5.75 + w, cap)
    p.box(1.5, 7, 6, 5.5, 9, 11, RED, front=['.ww.', '.ww.']); p.box(1.5, 9, 6, 5, 10.5, 11, BLUE, front=['ww..'])
    p.box(6.5, 7, 6.5, 8.5, 10, 8.5, WHITE, front=['', 'rr']); p.box(6.75, 10, 6.75, 8.25, 10.75, 8.25, RED)
    p.box(9.5, 7, 6.5, 11, 10.5, 8, ((150, 96, 190), 'smooth')); p.box(12, 7, 6, 14.5, 9.5, 10, YELLOW, front=['', 'kkk'])

@piece(GREY)
def archiefkast(p):
    label = lambda c: ['ssssssssssssss', 's............s'.replace('.', ' '), 's...pppppp...s'.replace('.', ' '), 's...p' + c + 'p...s', 's....kkkk....s']
    p.box(0, 0, 3, 16, 16, 16, GREY)
    p.box(1, .75, 2.25, 15, 5.25, 3, GREY, front=label('kkkk')); p.box(1, 10.75, 2.25, 15, 15.25, 3, GREY, front=label('rrrr'))
    p.box(1, 5.75, 0, 15, 10.25, .75, GREY, front=label('bbbb'))                                          # this one never closes
    p.box(1, 5.75, .75, 1.5, 8.5, 3, GREY); p.box(14.5, 5.75, .75, 15, 8.5, 3, GREY); p.box(1.5, 5.75, .75, 14.5, 6.25, 3, GREY)
    for i, m in enumerate((PAPER, ORANGE, PAPER, BLUE, PAPER, GREEN, PAPER)): p.box(1.75 + i * 1.8, 6.25, 1, 3 + i * 1.8, 10.5 + (i * 5 % 3) * .5, 2.9, m)

@piece(WOOD)
def billing_counter(p):
    p.box(0, 0, 1, 16, 10, 15, WOOD, front=['NNNNNNNNNNNNNNNN', 'N..............N', 'N.....yyyy.....N', 'N....yy........N', 'N...yyyyy......N', 'N....yy........N', 'N...yyyyy......N', 'N....yy........N', 'N.....yyyy.....N', 'NNNNNNNNNNNNNNNN'])
    p.box(0, 10, 0, 16, 11, 16, PAPER, front=['P' * 16])
    p.box(7, 11, 5, 15, 13.5, 13, DARK, front=['SSSSSSSS', 'S..yy..S', 'SSSSSSSS'], back=['', '', ''])                      # the till
    p.box(7, 13.5, 8, 15, 15.5, 13, DARK, front=['.s.s.s.r', '.s.s.s.g'])
    p.box(8, 15.5, 10, 14, 18, 11, DARK, glow=8, front=['kkkkkk', 'kllldk', 'kkkkkk'], back=['kkkkkk', 'kllldk', 'kkkkkk'])
    p.box(12, 11, -.25, 14, 11.25, 5, PAPER, top=['S.', '.S', 'S.', '.S', 'S.', '.S'])                                     # the bill runs to the floor
    p.box(12, .25, -.25, 14, 11, 0, PAPER, front=['S.', 'SS', '..', 'S.', 'SS', '..', 'SS', 'S.', '..', 'rr', '..'])
    for x, z, h in ((1.5, 3, 2), (3.5, 4, 1), (2, 6, 3)): p.box(x, 11, z, x + 1.75, 11 + h, z + 1.75, GOLD, front=['YY', 'yy', 'YY'][:h])
    p.box(3, 11, 9, 5.5, 12, 13, BLUE, top=['kkk', 'www', 'www', 'www'])                                                    # Bancontact

@piece(WHITE)
def nurses_station(p):
    p.box(0, 0, 1, 16, 10, 15, WHITE, front=['', '', '.bbbbbbbbbbbbbb.', '', '......rrrr......'[1:], '......rrrr......'[1:], '', '.bbbbbbbbbbbbbb.'])
    p.box(0, 10, 0, 16, 11, 16, OAK)
    p.box(6, 11, 8, 14, 12, 11, DARK); p.box(9, 12, 9, 11, 13, 10, DARK)                                                   # who called? every bed did
    p.box(5.5, 13, 8, 14.5, 18, 9.5, DARK, glow=8, front=['kkkkkkkkk', 'klkllkrrk', 'kllklkrrk', 'klkllkyyk', 'kkkkkkkkk'])
    p.box(2, 11, 3, 6, 11.5, 8, PAPER, top=['SSS.', '....', 'SSSS', 'SS..', 'rrr.'])                                       # the round, on paper of course
    p.box(1.5, 11, 10, 4, 13.5, 12.5, RED, front=['.w', 'ww']); p.box(1.75, 13.25, 10.25, 3.75, 13.6, 12.25, WOOD)          # cold coffee
    p.box(11, 11, 2.5, 14, 11.75, 5.5, CHROME); p.box(12, 11.75, 3.5, 13, 12.5, 4.5, GOLD)                                  # ring the bell, see who comes

@piece(WALNUT)
def lecture_podium(p):
    crest = ['', '...yyyy...', '..ywwwwy..', '..ywrrwy..', '..yrrrry..', '..ywrrwy..', '...ywwy...', '....yy....', '']
    p.box(2, 0, 3, 14, 1.5, 14, WALNUT); p.box(3, 1.5, 5, 13, 11, 13, WOOD, front=crest, back=crest)
    p.box(1.5, 11, 3, 14.5, 12.5, 14, WALNUT, turn=('x', -22.5, (8, 11, 8.5)))
    p.box(1.5, 12.5, 3, 14.5, 13.5, 3.75, WALNUT, turn=('x', -22.5, (8, 11, 8.5)))
    p.box(3, 12.5, 4.5, 7.5, 12.75, 11, PAPER, turn=('x', -22.5, (8, 11, 8.5)), top=['SSSS.', '', 'SSSSS', 'SSS..', '', 'SSSS.'])
    p.box(8, 12.5, 4.5, 12.5, 12.75, 11, PAPER, turn=('x', -22.5, (8, 11, 8.5)), top=['rrr..', '', 'bb.gg', 'bb.gg', '', 'SSS..'])
    p.box(2, 14, 12.5, 2.75, 19, 13.25, DARK); p.box(1.75, 18.5, 10.5, 3, 19.75, 13, GREY)                              # is this thing on?

# ── the therapy couch: two blocks, seen from its head end (z = 0). Its front in the blockstate is where your head goes ──
def couch(p, head):
    z0, z1 = (0, 16) if head else (-1, 15)
    a, b = (1, 16) if head else (0, 15)
    p.box(1, 3, a, 15, 5, b, WALNUT, left=['yN' * 7], right=['yN' * 7])
    for x in (1.5, 12.5): p.box(x, 0, 2 if head else 12, x + 2, 3, 4 if head else 14, WALNUT)
    seams = ['N' * 15 if y % 5 == 0 else '.' * 15 if y % 5 != 2 else '..n....n....n..' for y in range(16)]
    p.box(.5, 5, a, 15.5, 9, b, LEATHER, top=(seams[1:16] if head else seams[:15]), left=['', '', 'N' * 15], right=['', '', 'N' * 15])
    if head:
        p.box(.5, 9, .5, 15.5, 13, 3.5, LEATHER, front=['', '..n....n....n..', '', ''], back=['', '..n....n....n..', '', '']); p.box(0, 11.5, 0, 16, 14, 2.5, LEATHER)
        p.box(3, 9, 3.75, 13, 10.5, 8.5, CREAM)
    else:
        p.box(.25, 6, 9, 15.75, 9.25, 14, BLUE, top=['w.' * 8, '', '', '', 'w.' * 8])                                    # a blanket, for the shivers
        p.box(0, 3, 9, .5, 9.25, 14, BLUE, left=['', '', '', '', 'wwwww']); p.box(15.5, 3, 9, 16, 9.25, 14, BLUE, right=['', '', '', '', 'wwwww'])

@piece(LEATHER)
def paaz_couch_head(p): couch(p, True)
@piece(LEATHER)
def paaz_couch_foot(p): couch(p, False)

# ── the ICU's screen: a heartbeat that runs over it ──
def ecg():
    n, trace = 32, [12] * 6 + [11, 10, 11] + [12] * 3 + [14, 4, 1, 9, 19, 15] + [12] * 4 + [10, 9, 9, 10] + [12] * 6
    frames = Image.new('RGBA', (n, n * n), (10, 22, 18, 255))
    for f in range(n):
        for x in range(n):
            age = (f - x) % n
            if age >= n - 4: continue                                                                 # the gap in front of the pen
            y0, y1 = trace[x - 1] if x else 12, trace[x]
            for y in range(min(y0, y1) + (y0 != y1), max(y0, y1) + 1): frames.putpixel((x, n * f + y), shade((90, 250, 130), 1 - age * .022) + (255,))
            frames.putpixel((x, n * f + 27 - round(3 * max(0, math.sin(x * math.pi / 8)))), shade((90, 200, 246), 1 - age * .022) + (255,))   # the pulse oximeter
    path = os.path.join(A, 'textures/block/icu_monitor_screen.png')
    frames.save(path)
    json.dump({'animation': {'frametime': 1}}, open(path + '.mcmeta', 'w'))

TURNS = (('north', 0), ('east', 90), ('south', 180), ('west', 270))
turned = lambda model, r: {'model': model} | ({'y': r} if r else {})

def save_all():
    ecg()
    for name, p in PIECES.items():
        p.save()
        if name.endswith(('_head', '_foot')) or name in FULL_SIZE: continue                                # big_furniture.py writes theirs
        write(f'blockstates/{name}.json', {'variants': {f'facing={f}': turned(f'hospimc:block/{name}', r) for f, r in TURNS}})
        write(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'hospimc:block/{name}'}})
    # facing = where the head end goes. The couch is drawn from its head end, the tables from their foot end.
    for name in ['paaz_couch'] + LONG:
        couch = name == 'paaz_couch'
        write(f'blockstates/{name}.json', {'variants': {f'facing={f},part={h}': turned(f'hospimc:block/{name}_{h}', r if couch else (r + 180) % 360) for f, r in TURNS for h in ('head', 'foot')}})
        long_item(name, 45 if couch else 225, ('head', 'foot') if couch else ('foot', 'head'))

def long_item(name, turn, halves):
    """In your hand and in the inventory: both halves."""
    elements = []
    for half, dz in zip(halves, (-8, 8)):
        for e in PIECES[f'{name}_{half}'].model(dz)[1]:
            for f in e['faces'].values(): f['texture'] = '#' + half
            elements.append(e)
    write(f'models/item/{name}.json', {'parent': 'minecraft:block/block', 'elements': elements,
          'textures': {'head': f'hospimc:block/{name}_head', 'foot': f'hospimc:block/{name}_foot', 'particle': f'hospimc:block/{name}_head_particle'},
          'display': {'gui': {'rotation': [30, turn, 0], 'translation': [0, 1.5, 0], 'scale': [.45, .45, .45]}, 'ground': {'translation': [0, 3, 0], 'scale': [.2, .2, .2]},
                      'fixed': {'rotation': [0, 90, 0], 'scale': [.4, .4, .4]}, 'thirdperson_righthand': {'rotation': [75, turn, 0], 'translation': [0, 2.5, 0], 'scale': [.3, .3, .3]},
                      'firstperson_righthand': {'rotation': [0, turn, 0], 'scale': [.3, .3, .3]}}})
    write(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'hospimc:item/{name}'}})

# ── drawing a model without the game: for --preview and for the wiki's icons ──
def draw(model, size=160, rotation=(30, 225), zoom=.6):
    """A model file (such as 'block/study_desk') as the inventory shows it."""
    import numpy as np
    spec = json.load(open(os.path.join(A, f'models/{model}.json')))
    tex = {}
    for k, v in spec['textures'].items():
        im = Image.open(os.path.join(A, 'textures', v.split(':')[1] + '.png')).convert('RGBA')
        tex[k] = np.asarray(im.crop((0, 0, im.width, im.width)))
    rx, ry = (math.radians(a) for a in rotation)
    turn = np.array([[1, 0, 0], [0, math.cos(rx), -math.sin(rx)], [0, math.sin(rx), math.cos(rx)]]) @ np.array([[math.cos(ry), 0, math.sin(ry)], [0, 1, 0], [-math.sin(ry), 0, math.cos(ry)]])
    out, depth = np.zeros((size, size, 4), np.uint8), np.full((size, size), -1e9)
    ys, xs = np.mgrid[0:size, 0:size]
    px, py, k = (xs + .5 - size / 2), (size / 2 - ys - .5), size / 16 * zoom
    for e in spec['elements']:
        (x0, y0, z0), (x1, y1, z1) = e['from'], e['to']
        # corner at uv (0, 0), then the ends of u and v
        quads = {'north': ((x1, y1, z0), (x0, y1, z0), (x1, y0, z0), .8), 'south': ((x0, y1, z1), (x1, y1, z1), (x0, y0, z1), .8), 'east': ((x1, y1, z1), (x1, y1, z0), (x1, y0, z1), .62),
                 'west': ((x0, y1, z0), (x0, y1, z1), (x0, y0, z0), .62), 'up': ((x0, y1, z0), (x1, y1, z0), (x0, y1, z1), 1), 'down': ((x0, y0, z1), (x1, y0, z1), (x0, y0, z0), .5)}
        for face, f in e['faces'].items():
            *pts, light = quads[face]
            pts = [np.array(q, float) for q in pts]
            if 'rotation' in e:
                r = e['rotation']; o = np.array(r['origin'], float); a = math.radians(r['angle']); i = 'xyz'.index(r['axis']); j, l = (i + 1) % 3, (i + 2) % 3
                m = np.eye(3); m[j, j] = m[l, l] = math.cos(a); m[j, l], m[l, j] = -math.sin(a), math.sin(a)
                pts = [m @ (q - o) + o for q in pts]
            o, u, v = (turn @ (q - 8) * k for q in pts)
            u, v = u - o, v - o
            det = u[0] * v[1] - u[1] * v[0]
            if det >= -1e-6: continue                                                                   # looks away
            s, t = ((px - o[0]) * v[1] - (py - o[1]) * v[0]) / det, ((py - o[1]) * u[0] - (px - o[0]) * u[1]) / det
            d = o[2] + s * u[2] + t * v[2]
            hit = (s >= 0) & (s < 1) & (t >= 0) & (t < 1) & (d > depth)
            im = tex[f['texture'][1:]]; n = im.shape[0]; a, b, c, g = f['uv']
            col = np.clip(((a + s * (c - a)) * n / 16).astype(int), 0, n - 1); row = np.clip(((b + t * (g - b)) * n / 16).astype(int), 0, n - 1)
            hit &= im[row, col, 3] > 0
            depth[hit] = d[hit]
            out[hit] = np.concatenate([im[row, col, :3] * (1 if e.get('light_emission') else light), im[row, col, 3:]], 2)[hit]
    return Image.fromarray(out)

def picture(name, size, behind=False):
    """A piece of furniture as its inventory icon, or seen from behind."""
    if name == 'paaz_couch': return draw('item/' + name, size, (30, 225 if behind else 45), .42)
    if name in BIG: return draw('item/' + name, size, (30, 45 if behind else 225), BIG[name])
    return draw(('item/' if name in LONG else 'block/') + name, size, (30, 45 if behind else 225), .42 if name in LONG else .6)

if __name__ == '__main__':
    save_all()
    if '--preview' in sys.argv:
        names, s = [n for n in PIECES if not n.endswith(('_head', '_foot'))] + LONG + ['paaz_couch'], 300
        sheet = Image.new('RGBA', (s * 6, s * 6), (92, 100, 112, 255))
        for i, n in enumerate(names):
            for j in (0, 1): sheet.alpha_composite(picture(n, s, j), ((i % 3 * 2 + j) * s, i // 3 * s))
        sheet.convert('RGB').save(sys.argv[sys.argv.index('--preview') + 1])
