"""Paints the decoration for the rooms (magazine table, privacy curtain, lightbox, microscope, medicine fridge, microwave, teaching skeleton,
organ scale, inkblot painting, hospital clock) and writes the models, blockstates, items, recipes, loot tables and names.
Run: python3 tools/room_decor.py (needs Pillow). --preview FILE.png also draws them. The boxes work as in room_furniture.py.

The piece with the name of the block is its icon (and its picture in the wiki). The clock's hands and the skeleton's bones are drawn by the
game (client/ClockRenderer, client/SkeletonRenderer), so the blocks themselves use the _face and _stand pieces."""
import json, os, sys
from PIL import Image
import bouwwerf_blocks as bb
from bouwwerf_blocks import *

bb.MINE.clear()          # the bouwwerf's own blocks are painted by its own script
CLOTH, FOLD, FILM, PANEL = ((128, 190, 206), 'cloth'), ((104, 166, 186), 'cloth'), ((22, 34, 50), 'smooth'), ((150, 160, 170), 'smooth')
MINT = ((168, 212, 200), 'smooth')

@mine(OAK)
def magazine_table(p):
    p.box(0, 7, 0, 16, 8.5, 16, OAK)
    for x in (1, 13.5):
        for z in (1, 13.5): p.box(x, 0, z, x + 1.5, 7, z + 1.5, WOOD)
    p.box(1.5, 2.5, 1.5, 14.5, 3.25, 14.5, WOOD)
    p.box(4, 3.25, 5, 10, 4.5, 12, PAPER)                                                                                   # the ones nobody reads any more
    p.box(1.5, 8.5, 2, 6.5, 9, 9, RED, top=['wwwww', '', '.ttt.', '.tkt.', '.bbb.', 'yy...', ''])
    p.box(8.5, 8.5, 1.5, 14.5, 9, 9.5, BLUE, turn=('y', 22.5, (11.5, 8, 5.5)), top=['yyyyyy', '', '.gggg.', '.gwwg.', '.gggg.', '', 'www...', ''])
    p.box(6, 8.5, 10, 11, 9, 15.5, PAPER, turn=('y', -22.5, (8.5, 8, 13)), top=['kkkkk', 'k.k.k', 'kk.kk', '.k.k.', 'SSS..'])         # the crossword
    p.box(1.5, 8.5, 10.5, 5.5, 9.5, 15, GREEN, mat_front=PAPER, top=['wwww', '', '.rr.', '.rr.'])

def curtain(p, top, open):
    h = 14 if top else 16
    if open:
        for i in range(5): p.box(i * .95, 0, 5.75 if i % 2 else 6.75, i * .95 + .95, h, 9.25 if i % 2 else 10.25, FOLD if i % 2 else CLOTH)
    else:
        mesh = ['w.w.', '.w.w', 'w.w.'] if top else []
        for i in range(8): p.box(i * 2, 0 if top else .75, 7 if i % 2 else 8, i * 2 + 2, h, 8 if i % 2 else 9, FOLD if i % 2 else CLOTH, front=[r[:2] for r in mesh], back=[r[:2] for r in mesh])
    if top:
        p.box(0, 14.75, 7.5, 16, 15.75, 8.5, CHROME)
        for x in ((.5, 2, 3.5) if open else (1, 5, 9, 13)): p.box(x, 14, 7.75, x + .5, 14.75, 8.25, STEEL)

for _name, _top, _open in (('privacy_curtain_lower', False, False), ('privacy_curtain_upper', True, False), ('privacy_curtain_lower_open', False, True), ('privacy_curtain_upper_open', True, True)):
    p = Piece(_name, CLOTH); curtain(p, _top, _open); PIECES[_name] = p

@mine(CLOTH)
def privacy_curtain(p):
    p.box(1, 15, 7.5, 15, 15.75, 8.5, CHROME)
    for i in range(7): p.box(1 + i * 2, 0, 7 if i % 2 else 8, 3 + i * 2, 14.5, 8 if i % 2 else 9, FOLD if i % 2 else CLOTH, front=['w.', '.w'])
    for x in (2, 6, 10, 13.5): p.box(x, 14.5, 7.75, x + .5, 15, 8.25, STEEL)

FILMS = [None,
    # chest
    ['.....SwwS.....', '..SSS.ww.SSS..', '.S.sss..sss.S.', '...S..ww..S...', '..S.ssswss.S..', '..S...ww...S..', '..S.ssswwwsS..', '..S...wwwwwS..', '..S.sssww..S..', '......ww......', '.....swws.....'],
    # hand with a ring
    ['....s.s.s.....', '....w.w.w.s...', '..s.s.s.s.w...', '..w.w.w.w.s...', '..s.s.syy.w...', '..w.w.w.w.s...', '...sw.w.ws....', '....swwww.....', '.....sws......', '.....w.w......', '.....w.w......'],
    # skull
    ['....wwwwww....', '...wsssssswS..', '..wssrsssssw..', '..wssssssssw..', '..wskkskksw...', '..wskkskksw...', '...wsskssw....', '....wwwww.....', '....wkwkw.....', '....sssss.....', '......s.......'],
    # foot, with a crack
    ['......ww......', '......ww......', '......ws......', '.....sws......', '....wwwws.....', '....wwwwwws...', '.....swwwkws..', '.......swwkww.', '.........wswsw', '..............', '..............'],
    # spine, a question mark
    ['.....wwwww....', '....ws...ww...', '....w.....w...', '..........w...', '.........ww...', '.......wws....', '......ww......', '......ww......', '..............', '......ww......', '......ww......'],
    # belly with a key
    ['.....SwwS.....', '...SS.ww.SS...', '......ww......', '...yyy........', '..yy.yyyyyyy..', '..y...y..y.y..', '...yyy...y.y..', '......ww......', '..SwwwwwwwwS..', '..www....www..', '...ww....ww...']]

def lightbox(p, film):
    p.box(0, 1, 15, 16, 15, 16, STEEL)
    p.box(0, 1, 14, 16, 2, 15, PLASTIC); p.box(0, 14, 14, 16, 15, 15, PLASTIC); p.box(0, 2, 14, 1, 14, 15, PLASTIC); p.box(15, 2, 14, 16, 14, 15, PLASTIC)
    p.box(1, 2, 14.5, 15, 14, 15, FILM if film else PANEL, glow=13 if film else 0, front=FILMS[film] if film else ['', '', '', '', '', '.....SSSS.....'])
    if film:
        p.box(0.75, 2, 14.4, 1.75, 14, 14.5, WHITE, glow=15); p.box(14.25, 2, 14.4, 15.25, 14, 14.5, WHITE, glow=15)            # light past the edge of the film
    for x in (4, 11): p.box(x, 13.25, 13.75, x + 1, 14.25, 14.5, DARK)                                                        # clips
    p.box(13.5, 1.25, 13.75, 14.5, 1.75, 14, GREEN if film else RED)

for _i in range(7):
    p = Piece(f'lightbox_{_i}', PLASTIC); lightbox(p, _i); PIECES[p.name] = p

@mine(PLASTIC)
def lightbox_icon(p): lightbox(p, 6)
PIECES['lightbox'] = PIECES.pop('lightbox_icon'); PIECES['lightbox'].name = 'lightbox'; bb.MINE[-1] = 'lightbox'

@mine(WHITE)
def microscope(p):
    p.box(1.5, 0, 2.5, 14.5, 1, 14.5, DARK)
    p.box(1, 1, 2, 15, 9, 15, WHITE, front=['', '.ssssssssssss.', '.s....SS....s.', '.ssssssssssss.', '.ssssssssssss.', '.s....SS....s.', '.ssssssssssss.'])
    p.box(.5, 9, 1.5, 15.5, 10, 15.5, PALE)
    p.box(4.5, 10, 4, 11.5, 11.25, 12.5, DARK)                                                                               # foot
    p.box(7, 11.25, 10, 9, 18, 12, PLASTIC)                                                                                 # arm
    p.box(5.25, 13, 5, 10.75, 13.75, 11, DARK, top=['', '.wccw.', '.wccw.'])                                                # table with the slide
    p.box(7.25, 11.25, 6.5, 8.75, 12, 8, YELLOW, glow=10)                                                                   # lamp
    p.box(6.75, 16.5, 5.75, 9.25, 19, 11, PLASTIC)
    p.box(7.25, 14.5, 6.25, 8.75, 16.5, 7.75, CHROME)                                                                       # objective
    p.box(7, 19, 8.5, 9, 22.5, 10.5, DARK, turn=('x', -22.5, (8, 19, 9.5)))                                                  # eyepiece, to whoever is in front
    for x in (6, 9.25): p.box(x, 12, 10.25, x + .75, 13.5, 11.75, STEEL)                                                    # focus wheels
    p.box(12, 10, 4, 14, 10.5, 9, PALE, top=['rr', '', 'rr', '', 'rr'])                                                       # more slides
    p.box(2, 10, 9, 3.5, 12, 10.5, RED); p.box(2, 12, 9, 3.5, 12.5, 10.5, WHITE)                                            # a sample

def fridge(p, open, filled):
    stock = ['r', 'w', 'g', 'y', 'b', 'o', 'w', 'v', 'r', 'w']
    glass = ['.kkkkkkkk.'] + ['.k' + 'B' * 8 + 'k.'] * 11 + ['.kkkkkkkk.']
    if not open:
        p.box(1, 0, 2.5, 15, 16, 16, WHITE)
        def shelf(a, b): return ['kk' + (r if filled else 'BBBBBBBBBB') + 'kk' for r in (a, b)] + ['kkssssssssskk'.replace('kks', 'kkss')]
        p.box(1, 1.5, 1, 15, 16, 2.5, WHITE, glow=0, front=['', '..kkkkkkkkkk..'] + ['.' + r[1:-1] + '.' for r in shelf('BBrrBBwwBB', 'gBrrBywwBv') + shelf('BwwBBBooBB', 'BwwBbboocB') + shelf('rrBBwwwBBB', 'rrBgwrwByy')] + ['..kkkkkkkkkk..', '', '...ll..SSSS...', ''])
        p.box(13, 6, .25, 13.75, 12, 1, CHROME)
    else:
        p.box(1, 0, 15, 15, 16, 16, WHITE); p.box(1, 0, 2.5, 2.5, 16, 15, WHITE); p.box(13.5, 0, 2.5, 15, 16, 15, WHITE)
        p.box(2.5, 0, 2.5, 13.5, 3, 15, WHITE); p.box(2.5, 14.5, 2.5, 13.5, 16, 15, WHITE, mat_bottom=PALE)
        for y in (6.5, 10.5): p.box(2.5, y, 3.5, 13.5, y + .5, 15, CHROME)
        p.box(2.5, 14.25, 8, 13.5, 14.5, 9, PALE, glow=14)
        p.box(0, 1.5, -11.5, 1.5, 16, 2.5, WHITE, right=['', '.kkkkkkkkkkk.'] + ['.kccccccccck.'] * 9 + ['.kkkkkkkkkkk.'], left=['', '.kkkkkkkkkkk.'] + ['.kccccccccck.'] * 9 + ['.kkkkkkkkkkk.'])     # the door
        if filled:
            for x, y, w, h, m in ((3, 3, 3, 2.5, RED), (7, 3, 2, 3, WHITE), (10, 3, 3, 2, GREEN), (3.5, 7, 2, 2.5, WHITE), (6.5, 7, 3, 2, YELLOW), (10.5, 7, 2, 3, BLUE), (3, 11, 4, 2, PALE), (8, 11, 2, 2.5, ORANGE), (11, 11, 2, 2, RED)):
                p.box(x, y, 5, x + w, y + h, 9, m, front=['', 'ww'] if h >= 2 and m is not WHITE else ['', 'rr'])
    p.box(3, 16, 5, 7, 17, 9, DARK, front=['.gg.'])                                                                          # thermometer: 5 degrees, promise

for _n, _o, _f in (('medicine_fridge_open', True, False), ('medicine_fridge_open_filled', True, True), ('medicine_fridge_filled', False, True), ('medicine_fridge_empty', False, False)):
    p = Piece(_n, WHITE); fridge(p, _o, _f); PIECES[_n] = p
@mine(WHITE)
def medicine_fridge(p): fridge(p, False, True)

def oven(p, on):
    p.box(0, 0, 2.5, 16, 7, 16, MINT, front=['', '.wwwwww..wwwwww.', '.w....w..w....w.', '.w...Sw..wS...w.', '.w....w..w....w.', '.wwwwww..wwwwww.', ''])
    p.box(0, 7, 1.5, 16, 8, 16, OAK)
    window = 'yyyyyyyy' if on else 'kkkkkkkk'
    plate = 'yyoooyyy' if on else 'kkSSSSkk'
    p.box(1, 8.5, 4, 15, 16, 15, PLASTIC, glow=0, front=['', '.' + window + '.kkkk', '.' + window + ('.kllk' if on else '.kSSk'), '.' + window + '.kkkk', '.' + plate + '.s.s.'[:5], '.' + window + '.s.s.', ''])
    if on: p.box(2, 9.5, 3.8, 10, 15, 4, YELLOW, glow=13, front=['', '....oo..', '...onno.', '..oooooo'])
    for x in (2, 12.5): p.box(x, 8, 5, x + 1.5, 8.5, 14, DARK)
    p.box(10.25, 9.5, 3.4, 10.75, 15, 4, CHROME)
    p.box(3, 16, 7, 7, 16.2, 12, YELLOW, top=['kkkk', '', 'kk.k', '.kk.'])                                                    # the note about the fish

@mine(PLASTIC)
def microwave(p): oven(p, False)
@piece(PLASTIC)
def microwave_on(p): oven(p, True)

def stand(p):
    p.box(3, 0, 4, 13, .75, 13, DARK); p.box(5, .75, 6, 11, 1.5, 12, DARK)
    for x in (3, 12):
        for z in (4, 12): p.box(x, 0, z, x + 1, 1, z + 1, GREY)
    p.box(7.5, 1.5, 11, 8.5, 16, 12, CHROME)
@piece(BONE)
def teaching_skeleton_stand(p): stand(p)
@piece(BONE)
def teaching_skeleton_top(p):
    p.box(7.5, 0, 11, 8.5, 8, 12, CHROME); p.box(7.5, 7, 9.5, 8.5, 8, 11, CHROME)

@mine(BONE)
def teaching_skeleton(p):
    p.box(5, 0, 5, 11, .75, 12, DARK); p.box(7.6, .75, 9.5, 8.4, 11, 10.25, CHROME)
    for x in (6.3, 8.7): p.box(x, 1, 7.4, x + 1, 6.2, 8.4, BONE)
    p.box(6, 6, 7.2, 10, 7, 8.8, BONE)
    p.box(7.5, 7, 7.6, 8.5, 11.5, 8.4, BONE)
    for y in (8, 9.25, 10.5): p.box(6, y, 7, 10, y + .75, 9, BONE)
    for x in (4.8, 10.2): p.box(x, 6, 7.5, x + 1, 11.5, 8.5, BONE)
    p.box(6, 11.75, 6, 10, 15.75, 10, BONE, front=['', 'k..k', '.SS.', 'SkkS'])

@mine(CHROME)
def organ_scale(p):
    p.box(3, 0, 6, 13, 1, 15, STEEL); p.box(4, 1, 7, 12, 1.5, 14, GREY)
    p.box(7.25, 1.5, 12, 8.75, 20, 13.5, CHROME); p.box(7.25, 18.5, 6, 8.75, 20, 12, CHROME)
    p.box(4.5, 11.5, 5.5, 11.5, 18.5, 7.5, STEEL, front=['.wwwww.', 'wwkwkww', 'wkwwrkw', 'wwwrwww', 'wkwkwkw', 'wwwwwww', '.wwwww.'], back=['.sssss.'])        # dial
    p.box(7.75, 9.75, 6.25, 8.25, 11.5, 6.75, DARK)
    for x in (4, 11.5): p.box(x, 7.5, 6.25, x + .5, 10, 6.75, DARK)
    p.box(4, 9.5, 6.25, 12, 10, 6.75, DARK)
    p.box(3.5, 6, 2, 12.5, 6.5, 11, CHROME)
    p.box(3.5, 6.5, 2, 12.5, 7.75, 2.5, CHROME); p.box(3.5, 6.5, 10.5, 12.5, 7.75, 11, CHROME); p.box(3.5, 6.5, 2.5, 4, 7.75, 10.5, CHROME); p.box(12, 6.5, 2.5, 12.5, 7.75, 10.5, CHROME)
    p.box(5.5, 6.5, 4, 10.5, 7.5, 8.5, RED, top=['.RRR.', 'R...R', '.....', '.R.R.']); p.box(9, 6.5, 6, 11, 7.25, 9, RED)                              # somebody's lunch, hopefully

HALF = [['kkk..k', 'kkkk.k', 'kkkkkk', '.kkkkk', '....kk', '.kkkkk', 'kkkkkk', 'kkrk.k', '.kk..k', '......'],                 # butterfly
        ['...k..', '..kkk.', '...k..', '.kkk.k', 'k.kkkk', '..kkk.', '..kk..', '.kk.r.', '.k....', 'kk....'],                 # two people
        ['......', '.....k', 'k....k', 'kkk.kk', 'kkkkkk', '.kkkkk', '.k.kkk', '....kk', '.....r', '......'],                 # bat
        ['.kk..k', 'kkkk.k', '.kkkkk', '....kk', '.....k', '...kkk', '..kkkk', '..kkkk', '...krk', '....kk']]                 # vase
def painting(p, i):
    p.box(1, 0, 15, 15, 16, 16, WALNUT)
    for a in ((1, 0, 15, 1.25), (1, 14.75, 15, 16), (1, 1.25, 2.25, 14.75), (13.75, 1.25, 15, 14.75)): p.box(a[0], a[1], 14.5, a[2], a[3], 15, WALNUT)
    p.box(2, 1, 14.75, 14, 15, 15, PAPER, front=['', ''] + [r + r[::-1] for r in HALF[i - 1]])
for _i in range(1, 5):
    p = Piece(f'inkblot_painting_{_i}', WALNUT); painting(p, _i); PIECES[p.name] = p
@mine(WALNUT)
def inkblot_painting(p): painting(p, 1)

DIAL = ['..............', '......kk......', '...k..kk..k...', '..............', '..k........k..', '..............', '.kk........kk.', '.kk........kk.', '..............', '..k...rr...k..', '.....rrrr.....', '...k..rr..k...', '......kk......', '..............']
def clock(p, hands):
    art = [list(r) for r in DIAL]
    if hands:                                                                                                              # ten to two, like every clock in a shop
        for x, y in ((7, 6), (6, 6), (5, 5), (4, 4), (7, 7), (6, 7), (8, 6), (9, 5), (10, 4), (11, 3)): art[y][x] = 'k'
    p.box(2, 1, 15, 14, 15, 16, TEAL); p.box(1, 2, 15, 15, 14, 16, TEAL)
    p.box(2, 1, 14.25, 14, 2, 15, TEAL); p.box(2, 14, 14.25, 14, 15, 15, TEAL); p.box(1, 2, 14.25, 2, 14, 15, TEAL); p.box(14, 2, 14.25, 15, 14, 15, TEAL)
    p.box(2, 2, 14.5, 14, 14, 15, WHITE, front=[''.join(r)[1:-1] for r in art][1:-1])
@piece(TEAL)
def hospital_clock_face(p): clock(p, False)
@mine(TEAL)
def hospital_clock(p): clock(p, True)

NAMES = {'magazine_table': 'Magazine Table', 'privacy_curtain': 'Privacy Curtain', 'lightbox': 'Lightbox', 'microscope': 'Microscope', 'medicine_fridge': 'Medicine Fridge', 'microwave': 'Microwave',
         'teaching_skeleton': 'Skeleton on a Stand', 'organ_scale': 'Organ Scale', 'inkblot_painting': 'Inkblot Painting', 'hospital_clock': 'Hospital Clock'}

if __name__ == '__main__':
    assert set(MINE) == set(NAMES), MINE
    MINE_ONLY = [n for n in PIECES if n.split('_open')[0].rsplit('_', 1)[0] in NAMES or n in NAMES or n.startswith(tuple(NAMES))]
    for n in MINE_ONLY: PIECES[n].save()
    for n in NAMES: write(f'items/{n}.json', {'model': {'type': 'minecraft:model', 'model': f'hospimc:block/{n}'}})
    TF = ('false', 'true')
    for n in ('magazine_table', 'microscope', 'organ_scale'): states(n)
    states('privacy_curtain', lambda half, open: f'privacy_curtain_{half}' + ('_open' if open == 'true' else ''), half=('lower', 'upper'), open=TF)
    states('lightbox', lambda film: f'lightbox_{film}', film=[str(i) for i in range(7)])
    states('medicine_fridge', lambda filled, open: 'medicine_fridge' + ('_open' if open == 'true' else '') + ('_filled' if filled == 'true' else '' if open == 'true' else '_empty'), filled=TF, open=TF)
    states('microwave', lambda lit: 'microwave_on' if lit == 'true' else None, lit=TF)
    states('teaching_skeleton', lambda half: 'teaching_skeleton_' + ('stand' if half == 'lower' else 'top'), half=('lower', 'upper'))
    states('inkblot_painting', lambda blot: f'inkblot_painting_{blot}', blot=[str(i) for i in range(1, 5)])
    states('hospital_clock', lambda: 'hospital_clock_face')
    for n in NAMES: drop(n, **({'half': 'lower'} if n in ('privacy_curtain', 'teaching_skeleton') else {}))
    m = lambda n: 'minecraft:' + n
    I, N, P, G = m('iron_ingot'), m('iron_nugget'), m('paper'), m('glass_pane')
    shaped('magazine_table', ['PPP', 'WWW', 'S S'], {'P': P, 'W': '#minecraft:planks', 'S': m('stick')})
    shaped('privacy_curtain', ['NNN', 'WWW', 'WWW'], {'N': N, 'W': '#minecraft:wool'}, 3)
    shaped('lightbox', ['NGN', 'NTN', 'NGN'], {'N': N, 'G': G, 'T': 'hospimc:tl_lamp'})
    shaped('microscope', ['GN ', ' I ', 'III'], {'G': G, 'N': N, 'I': I})
    shaped('medicine_fridge', ['ISI', 'GCG', 'III'], {'I': I, 'S': m('copper_ingot'), 'G': G, 'C': m('chest')})
    shaped('microwave', ['III', 'GFR', 'III'], {'I': I, 'G': G, 'F': m('furnace'), 'R': m('redstone')})
    shaped('teaching_skeleton', [' K ', 'BBB', 'BIB'], {'K': m('bone_block'), 'B': m('bone'), 'I': I})
    shaped('organ_scale', [' I ', 'NRN', 'IBI'], {'I': I, 'N': N, 'R': m('redstone'), 'B': m('bowl')})
    shaped('inkblot_painting', ['SPS', 'PKP', 'SPS'], {'S': m('stick'), 'P': P, 'K': m('ink_sac')})
    shaped('hospital_clock', [' N ', 'NCN', ' N '], {'N': N, 'C': m('clock')})
    path = os.path.join(A, 'lang/en_us.json')
    lang = json.load(open(path, encoding='utf-8'))
    lang.update({f'block.hospimc.{k}': v for k, v in NAMES.items()})
    with open(path, 'w', encoding='utf-8') as f: json.dump(lang, f, indent=2, ensure_ascii=False)
    if '--preview' in sys.argv:
        s, cols = 300, 7
        sheet = Image.new('RGBA', (s * cols, s * -(-len(MINE_ONLY) // cols)), (92, 100, 112, 255))
        for i, n in enumerate(MINE_ONLY): sheet.alpha_composite(draw('block/' + n, s, (20, 205), .55), (i % cols * s, i // cols * s))
        sheet.convert('RGB').save(sys.argv[sys.argv.index('--preview') + 1])
