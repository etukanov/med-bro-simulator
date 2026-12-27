"""Paints the blocks that came with the Studentenkot, Rusthuis Avondrood and the Wachtzaal, and writes their models, blockstates, items,
recipes, loot tables and names.
Run: python3 tools/place_blocks.py (needs Pillow). --preview FILE.png also draws them. The boxes work as in room_furniture.py."""
import json, os, random, sys
from PIL import Image
import bouwwerf_blocks as bb
from bouwwerf_blocks import *

bb.MINE.clear()          # the bouwwerf's own blocks are painted by its own script
VELVET, VELVET_DARK, CARTON, PURPLE = ((126, 48, 44), 'cloth'), ((96, 34, 34), 'cloth'), ((186, 142, 92), 'smooth'), ((94, 48, 164), 'smooth')
RUBBER, CHEESE, GLOW, PORCELAIN = ((36, 36, 40), 'cloth'), ((238, 186, 74), 'cloth'), ((168, 92, 240), 'smooth'), ((238, 236, 226), 'smooth')

# ── furniture you can make yourself ──

@mine(STEEL)
def kot_bells(p):
    """Eight bells, two by four, each with a name nobody can read any more. The buttons are where world/Kot expects them."""
    p.box(3, 1, 15, 13, 15, 16, STEEL, front=['ssssssssss', *(['s........s', 's.r.ww.r.s', 's........s'] * 4), 'ssssssssss'])
    for i in range(4): p.box(4.5, 11.5 - 3 * i, 14.6, 6, 13 - 3 * i, 15, RED); p.box(10, 11.5 - 3 * i, 14.6, 11.5, 13 - 3 * i, 15, RED)

@mine(RED)
def beer_crate(p):
    # as high as a block, or a stack of them floats
    side = ['r' * 16, 'r.RRRRRRRRRRRR.r', '..............', '..............', '....yyyyyyyy....', '....ykkykkky....', '....ykkykkky....', '....yyyyyyyy....', '', '', '.RRRRRRRRRRRRRR.']
    for a in ((0, 0, 2, 16, 13, 3), (0, 0, 13, 16, 13, 14)): p.box(*a, RED, front=side, back=side)
    p.box(0, 0, 3, 1, 13, 13, RED); p.box(15, 0, 3, 16, 13, 13, RED); p.box(1, 0, 3, 15, 1, 13, RED)
    for i in range(5):
        for j in range(3):
            x, z = 1.6 + i * 2.7, 3.4 + j * 3.2
            if (i, j) in ((1, 0), (4, 2)): continue                                                  # two are already gone
            p.box(x, 1, z, x + 2, 12, z + 2, WALNUT); p.box(x + .5, 12, z + .5, x + 1.5, 16, z + 1.5, WALNUT, top=['y'])

@mine(CARTON)
def pizza_box(p):
    lid = ['', '..rrrrrrrrrr', '..r........r', '..r.rr.rr..r', '..r.r.rr.r.r', '..r........r', '..rrrrrrrrrr', '', '...kkkkkkkk', '', '....kkkkkk']
    p.box(1, 0, 1, 15, 2, 15, CARTON, top=lid)
    p.box(1.5, 2, .5, 15.5, 4, 14.5, CARTON, top=lid)
    p.box(1, 4, 1.5, 15, 4.75, 15.5, CARTON, top=['kkkkkkkkkkkkkk'])                                # the top one is open
    p.box(2.5, 4.75, 3, 13.5, 5.25, 14, CHEESE, top=['nnnnnnnnnnn', 'n..r....r.n', 'n.........n', 'n....g..r.n', 'n.r.......n', 'n....r..kkn', 'n.......kkn', 'n..g.r..kkn', 'nnnnnnnnkkn'])
    p.box(1, 4.75, 15, 15, 14.75, 15.5, CARTON, front=['', '..rrrrrrrrrr', '..r........r', '..rrrrrrrrrr'], turn=('x', -22.5, (8, 4.75, 15.25)))

def easy_chair(p):
    p.box(1, 1, 3, 15, 5, 15, VELVET, front=['', 'R' * 14])
    p.box(3, 5, 2, 13, 8, 12, VELVET, front=['RRRRRRRRRR'], top=['', '.R......R.', '', '...R..R...', '', '.R......R.'])
    p.box(2, 5, 12, 14, 19, 15.5, VELVET, front=['', '..R.....R..', '', '....R..R...', '', '..R.....R..', '', '....R..R...'])
    p.box(3.5, 14, 11.5, 12.5, 18.5, 12, SHEET, front=['', '.S.S.S.S.', '', 'S.S.S.S.S'])            # the doily
    for x in (0, 13): p.box(x, 1, 2, x + 3, 10, 14, VELVET); p.box(x, 10, 1.5, x + 3, 11, 13, WALNUT)
    for x in (1, 13.5):
        for z in (3.5, 13): p.box(x, 0, z, x + 1.5, 1, z + 1.5, WALNUT)

@mine(VELVET)
def armchair(p): easy_chair(p)

@mine(VELVET)
def bingo_regular(p):
    """Has been one number away since 1997."""
    easy_chair(p)
    for x in (5, 9.25): p.box(x, 8, 2, x + 1.75, 9.75, 11, BONE); p.box(x, 1, .75, x + 1.75, 8, 2.5, BONE); p.box(x - .25, 0, -1, x + 2, 1, 2.5, TEAL)
    p.box(4.5, 8, 8, 11.5, 10, 11, BONE); p.box(5, 10, 8.5, 11, 18, 11, GREY, front=RIBS)
    p.box(4.5, 18.5, 6, 11.5, 25, 12, BONE, front=SKULL)
    p.box(4.25, 23, 5.75, 11.75, 26, 12.25, SHEET, front=['.S.S.S.', 'S.S.S.S']); p.box(6.5, 25.5, 10, 9.5, 28, 13, SHEET)     # permed, with a bun
    for x in (3, 11.5): p.box(x, 11, 8, x + 1.5, 18, 10, BONE); p.box(x, 10.5, 1.5, x + 1.5, 12, 9, BONE)
    p.box(4.5, 11, 0, 11.5, 11.4, 5, PAPER, top=['rkrkrkr', 'k.r.k.k', 'r.k.r.k', 'k.k.r.r'], turn=('x', -22.5, (8, 11, 2.5)))         # the card
    p.box(12.5, 9, 1, 14, 16, 2.5, RED, front=['ww'])                                               # the marker, ready

@mine(CHROME)
def rollator(p):
    for x in (2.5, 12.5):
        p.box(x, 2, 11, x + 1, 14, 12, CHROME); p.box(x, 2, 2, x + 1, 10, 3, CHROME); p.box(x, 9, 3, x + 1, 10, 11, CHROME); p.box(x, 13, 9, x + 1, 14.5, 14, DARK)
        for z in (1, 10.5): p.box(x - .25, 0, z, x + 1.25, 3, z + 3, RUBBER)
    p.box(3.5, 9, 3, 12.5, 10, 10, DARK); p.box(3.5, 12, 11, 12.5, 13, 12, CHROME)
    p.box(4, 4, 2, 12, 9, 6, BLUE, front=['', '.bbbbbb.', '', '...ww...'])                          # shopping
    p.box(5, 9, 3, 7, 11, 5, GREEN)
    p.box(13.4, 11.5, 12, 14.6, 13, 13.2, BRASS)                                                    # the bell

@mine(DARK)
def wheelchair(p):
    for x in (1, 14):
        p.box(x, 0, 6, x + 1, 1, 12, RUBBER); p.box(x, 1, 4.5, x + 1, 9, 13.5, GREY, left=['.kkkkkkk.', 'k.......k', 'k..kkk..k', 'k..k.k..k', 'k..kkk..k', 'k.......k', '.kkkkkkk.', '..kkkkk..'], right=['.kkkkkkk.', 'k.......k', 'k..kkk..k', 'k..k.k..k', 'k..kkk..k', 'k.......k', '.kkkkkkk.', '..kkkkk..'])
        p.box(x, 9, 6, x + 1, 10, 12, RUBBER)
    for x in (2.5, 12): p.box(x, 0, 1.5, x + 1.5, 3, 4.5, RUBBER); p.box(x, 11, 3, x + 1.5, 12, 11, DARK); p.box(x + .25, 3, 3, x + 1.25, 11, 4, CHROME)
    p.box(3, 7, 3, 13, 8, 13, NAVY); p.box(3, 8, 12.5, 13, 19, 13.5, NAVY, front=['', '..wwwwww..', '..w.ww.w..', '..wwwwww..'], back=['', '', '...wwww...', '...w..w...', '...wwww...'])
    for x in (3, 12): p.box(x, 17, 13.5, x + 1, 18, 16, DARK)
    p.box(4, 1, 0, 7.5, 1.6, 3, GREY); p.box(8.5, 1, 0, 12, 1.6, 3, GREY)

@mine(BRASS)
def bingo_drum(p):
    for x in (1, 13): p.box(x, 0, 3, x + 2, 1, 13, WALNUT); p.box(x + .5, 1, 7, x + 1.5, 9, 9, WALNUT)
    p.box(3, 3, 3, 13, 4, 13, BRASS); p.box(3, 14, 3, 13, 15, 13, BRASS)
    for x in (3, 5.25, 7.5, 9.75, 12): p.box(x, 4, 2.5, x + 1, 14, 3.25, BRASS); p.box(x, 4, 12.75, x + 1, 14, 13.5, BRASS)
    for z in (5.5, 8, 10.5): p.box(3, 4, z, 3.75, 14, z + 1, BRASS); p.box(12.25, 4, z, 13, 14, z + 1, BRASS)
    for x, y, z, m in ((4, 4, 4, RED), (7, 4, 5, BLUE), (10, 4, 4, YELLOW), (5, 4, 8, GREEN), (9, 4, 9, WHITE), (4.5, 6, 6, WHITE), (7.5, 6, 7, RED), (9.5, 6, 5, GREEN)): p.box(x, y, z, x + 2, y + 2, z + 2, m, front=['ww', 'kk'])
    p.box(15, 8.5, 7.5, 16, 9.5, 8.5, CHROME); p.box(15.25, 4.5, 7.5, 16, 8.5, 8.5, CHROME); p.box(15, 4, 7, 16, 5.5, 9, RED)       # the crank

@mine(PURPLE)
def vending_machine(p):
    p.box(0, 0, 2, 16, 28, 16, PURPLE, front=[''] * 21 + ['..kkkkkkkkk', '..kSSSSSSSk', '..kkkkkkkkk'])
    p.box(1, 8, 1.5, 11.5, 26, 2, PALE, glow=9, front=['ccccccccccc', 'crr.yy.bb.c', 'crr.yy.bb.c', 'sssssssssss', 'c.gg.rr.y.c', 'c.gg.rr.y.c', 'sssssssssss', 'cbb.oo.gg.c', 'cbb.oo.gg.c', 'sssssssssss', 'c.........c', 'c....v....c', 'sssssssssss', 'cyy.gg.rr.c', 'cyy.gg.rr.c', 'sssssssssss'])
    p.box(12.5, 16, 1.5, 15, 24, 2, DARK, glow=6, front=['rr', 'kk', 'ss', 'ss', 'ss', '', 'y'])
    p.box(12.75, 11, 1.4, 14.75, 13.5, 2, PAPER, front=['rr', '.r'])                                 # "out of order", in small letters

# ── only in the places themselves ──

@piece(PORCELAIN)
def dirty_dishes(p):
    """Since the first week of October."""
    for x, y, z, w, m in ((1, 0, 2, 9, PORCELAIN), (1.5, 1, 2.5, 8, SHEET), (1, 2, 1.5, 9, PORCELAIN), (2, 3, 3, 7, PORCELAIN), (1.5, 4, 2, 8, SHEET), (2, 5, 2.5, 7.5, PORCELAIN), (2.5, 6, 3, 6.5, PORCELAIN)):
        p.box(x, y, z, x + w, y + .75, z + w, m, top=['', '..n.g', '.nnn.', '..gn'], front=['n.n..g.n.'[:int(w)]]); p.box(x + 1, y + .75, z + 1, x + w - 1, y + 1, z + w - 1, GREEN if y % 2 else WOOD)
    p.box(10.5, 0, 5, 15.5, 5, 10, DARK, top=['', '.ggg.', '.gGg.', '.ggg.']); p.box(12, 3.5, 1, 13, 4.5, 5, DARK)                                       # the pan
    p.box(11, 0, 11.5, 14, 4, 14.5, BLUE, top=['NNN', 'NgN', 'NNN']); p.box(4, 7, 5, 5, 11, 6, CHROME); p.box(6, 7, 4.5, 6.5, 12, 5.5, CHROME)

@piece(GREY)
def deposit_box(p):
    """The landlord's safe: eight deposits, minus wear and tear."""
    p.box(0, 0, 2, 16, 15, 16, GREY, front=['S' * 16] + ['S' + '.' * 14 + 'S'] * 13 + ['S' * 16])
    p.box(1.5, 1.5, 1.5, 14.5, 13.5, 2, STEEL, front=['', '', '...........kk', '...........kk', '...yyyyyy', '...ykkkky', '...yyyyyy', '', '...........kk', '...........kk'])
    p.box(9, 6, .5, 12, 9, 1.5, BRASS, front=['.k.', 'kkk', '.k.'])
    p.box(3, 15, 5, 10, 16, 12, PAPER, top=['', '.kkkkk', '', '.kkkk', '', '...rrr'])

@piece(WALNUT)
def prize_table(p):
    p.box(0, 0, 2, 16, 10, 16, RED, front=['y' * 16, '.y..y..y..y..y..', '', '', '..wwwwwwwwwwww', '..w..........w', '..wwwwwwwwwwww']); p.box(0, 10, 1, 16, 11, 16, WHITE)
    p.box(1, 11, 5, 6, 16, 10, BLUE, front=['..y..', 'yyyyy', '..y..', '..y..', '..y..'], top=['..y..', '..y..', 'yyyyy', '..y..', '..y..'])                              # a present
    p.box(8, 11, 9, 10, 12, 13, BRASS); p.box(8.5, 12, 10, 9.5, 14, 11, BRASS); p.box(7.5, 14, 9, 10.5, 18, 12, BRASS)                                        # the cup
    p.box(11, 11, 3, 15, 13, 8, ((224, 150, 160), 'cloth')); p.box(11.5, 13, 9, 14.5, 15, 13, GREEN); p.box(7, 11, 3, 10, 11.5, 7, PAPER, top=['rrr', '', 'kkk'])  # meat, of course

@piece(STEEL)
def roller_shutter(p):
    rows = ['ssssssssssssssss', 'SSSSSSSSSSSSSSSS', '', '']
    p.box(0, 0, 7, 16, 16, 9, STEEL, front=rows * 4, back=rows * 4)

@piece(GREY)
def counter_door(p):
    p.box(0, 0, 7, 16, 16, 9, GREY, front=['SSSSSSSSSSSSSSSS'] + ['S..............S'] * 14 + ['SSSSSSSSSSSSSSSS'], back=['SSSSSSSSSSSSSSSS'] + ['S..............S'] * 14 + ['SSSSSSSSSSSSSSSS'])
    for x in (2, 13):
        for y in (2, 13): p.box(x, y, 6.6, x + 1, y + 1, 9.4, CHROME)

@piece(GLOW)
def purple_door(p):
    """You go in at one end of the hall and come out at the other."""
    swirl = ['.v...v..', '..v...v.', 'v...v..v', '.vv...v.', '...v.v..', 'v.v...vv', '..v.v...', '.v...v.v']
    rows = [r + r[::-1] for r in swirl + swirl[::-1]]
    p.box(0, 0, 7.5, 16, 16, 8.5, GLOW, glow=12, front=rows, back=rows)

@piece(ORANGE)
def bingo_light(p):
    p.box(0, 0, 0, 16, 16, 16, ((255, 150, 40), 'smooth'), glow=12, top=['yyyyyyyyyyyyyyyy'] + ['y' + '.' * 14 + 'y'] * 14 + ['yyyyyyyyyyyyyyyy'])

FACE = ['....kkkkkk....', '..kkwwkkwwkk..', '.kwwwwkkwwwwk.', '.kwwwwwwwwwwk.', 'kwwwwwwwwwwwwk', 'kwwwwwwkwwwwwk', 'kkwwwwwkwwwwkk', 'kkwwwwwkwwwwkk', 'kwwwwwwkkkkwwk', 'kwwwwwwwwwwwwk', '.kwwwwwwwwwwk.', '.kwwwwkkwwwwk.', '..kkwwkkwwkk..', '....kkkkkk....']
@piece(DARK)
def wall_clock(p): p.box(1, 1, 14.5, 15, 15, 16, DARK, front=FACE)
@piece(DARK)
def wall_clock_backwards(p): p.box(1, 1, 14.5, 15, 15, 16, DARK, front=[r[::-1].replace('k', 'r', 0) for r in FACE][::1])

def enderman_gown():
    """The endermen of the Wachtzaal: all black, in a gown that is too short for everybody. Arms and legs share their pixels, so the sleeves are its hem too."""
    rnd = random.Random(98214)
    im = Image.new('RGBA', (64, 32))
    shade = lambda c, d: tuple(max(0, min(255, v + rnd.randint(-d, d))) for v in c) + (255,)
    for y in range(32):
        for x in range(64): im.putpixel((x, y), shade((20, 18, 24), 4))
    def cloth(x0, y0, w, h):
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w): im.putpixel((x, y), shade((128, 176, 206) if (x + y) % 4 == 0 and y % 2 == 0 else (190, 220, 232), 5))
    cloth(36, 16, 16, 4); cloth(32, 20, 24, 12); cloth(56, 0, 8, 8)
    for y in range(20, 32): im.putpixel((51, y), (20, 18, 24, 255)); im.putpixel((52, y), (20, 18, 24, 255)) if y % 5 else None          # open at the back
    for x in range(40, 44): im.putpixel((x, 23), (250, 250, 246, 255)); im.putpixel((x, 24), (194, 32, 44, 255) if x % 2 else (250, 250, 246, 255))  # the number
    path = os.path.join(A, 'textures/entity/enderman_gown.png')
    im.save(path)

NAMES = {'kot_bells': 'Doorbells', 'beer_crate': 'Bak Bier', 'pizza_box': 'Pizza Boxes', 'armchair': 'Armchair', 'bingo_regular': 'Bingo Regular', 'rollator': 'Rollator', 'wheelchair': 'Wheelchair',
         'bingo_drum': 'Bingo Drum', 'vending_machine': 'Vending Machine', 'dirty_dishes': 'The Dishes', 'deposit_box': "The Landlord's Safe", 'prize_table': 'Prize Table', 'roller_shutter': 'Roller Shutter',
         'counter_door': 'Steel Door', 'purple_door': 'Purple Door', 'bingo_light': 'Bingo Square', 'wall_clock': 'Waiting Room Clock', 'old_bench': 'Old Waiting Bench'}

if __name__ == '__main__':
    HERE = ['dirty_dishes', 'deposit_box', 'prize_table', 'roller_shutter', 'counter_door', 'purple_door', 'bingo_light', 'wall_clock', 'wall_clock_backwards']
    for n in MINE + HERE: PIECES[n].save()
    enderman_gown()
    for n in MINE:
        states(n); drop(n)
        write(f'items/{n}.json', {'model': {'type': 'minecraft:model', 'model': f'hospimc:block/{n}'}})
    for n in ('dirty_dishes', 'deposit_box', 'prize_table', 'purple_door'): states(n)
    states('old_bench', lambda: 'waiting_bench')
    for n in ('roller_shutter', 'counter_door'): states(n, open=('false', 'true'))
    states('wall_clock', lambda inverted: 'wall_clock_backwards' if inverted == 'true' else None, inverted=('false', 'true'))
    write('blockstates/bingo_light.json', {'variants': {'': {'model': 'hospimc:block/bingo_light'}}})
    m = lambda n: 'minecraft:' + n
    shaped('kot_bells', ['BBB', 'BIB', 'BBB'], {'B': m('stone_button'), 'I': m('copper_ingot')})
    shaped('beer_crate', ['BBB', 'PRP', 'PPP'], {'B': m('glass_bottle'), 'P': '#minecraft:planks', 'R': m('red_dye')})
    shaped('pizza_box', ['PPP', 'WBW', 'PPP'], {'P': m('paper'), 'W': m('wheat'), 'B': m('beetroot')})
    shaped('armchair', ['W  ', 'WWW', 'S S'], {'W': m('red_wool'), 'S': m('stick')})
    shaped('rollator', ['N N', 'NLN', 'I I'], {'N': m('iron_nugget'), 'L': m('leather'), 'I': m('iron_ingot')})
    shaped('wheelchair', ['I  ', 'ILI', 'N N'], {'I': m('iron_ingot'), 'L': m('blue_wool'), 'N': m('iron_nugget')})
    shaped('bingo_drum', ['BBB', 'BPB', 'S S'], {'B': m('iron_bars'), 'P': m('paper'), 'S': m('stick')})
    shaped('vending_machine', ['IGI', 'IGR', 'IGI'], {'I': m('iron_ingot'), 'G': m('glass_pane'), 'R': m('redstone')})
    path = os.path.join(A, 'lang/en_us.json')
    lang = json.load(open(path, encoding='utf-8'))
    lang.update({f'block.hospimc.{k}': v for k, v in NAMES.items()})
    with open(path, 'w', encoding='utf-8') as f: json.dump(lang, f, indent=2, ensure_ascii=False)

    if '--preview' in sys.argv:
        s = 260
        sheet = Image.new('RGBA', (s * 6, s * 3), (92, 100, 112, 255))
        for i, n in enumerate(MINE + HERE): sheet.alpha_composite(draw('block/' + n, s, (25, 205), .42), (i % 6 * s, i // 6 * s))
        sheet.convert('RGB').save(sys.argv[sys.argv.index('--preview') + 1])
