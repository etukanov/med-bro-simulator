"""Paints the blocks of the other Code Zwart buildings (MS Norovirus, De Mutualiteit, the hospital car park) and writes their models,
blockstates, items, recipes, loot tables and names, and the props of the bosses who live there.
Run: python3 tools/site_blocks.py (needs Pillow). --preview FILE.png also draws them. The boxes work as in room_furniture.py."""
import json, os, sys
from PIL import Image
import bouwwerf_blocks as bb
from bouwwerf_blocks import *

bb.MINE.clear()          # the bouwwerf's own blocks are painted by its own script
LINO, SLIME, TILE = ((222, 232, 228), 'smooth'), ((126, 158, 52), 'cloth'), ((210, 214, 218), 'smooth')
FORM, OFFICE = ((226, 214, 170), 'smooth'), ((150, 140, 122), 'smooth')

# ── furniture you can make yourself ──

@mine(WHITE)
def hand_gel(p):
    p.box(4, 0, 4, 12, 1, 12, DARK); p.box(7, 1, 7.5, 9, 9, 9, CHROME)
    p.box(5, 9, 6, 11, 16, 10, WHITE, front=['', '.bbbb.', '.bwwb.', '.bbbb.', '', '..kk..'])
    p.box(6.5, 8, 4.5, 9.5, 9, 7, CHROME); p.box(4.5, 5, 4.5, 11.5, 5.5, 10, CHROME)
    p.box(7.4, 5.5, 5.4, 8.6, 6.2, 6.6, GREEN)                                                    # the drop nobody wipes up

STOOLS = [['.NN.NN.NN.', '.NN.NN.NN.'], ['.NNnNNnNN.', '..NNNNNN..'], ['.nNnNnNnn.', '..nnnnnn..'], ['.nnnnnnnn.', '..nnnnnn..'],
          ['.nn..nn...', '...nn..nn.'], ['.n.nn.n.n.', 'n.nn.nn.n.'], ['nnnnnnnnnn', '.nnnnnnnn.']]

def chart(p, type):
    digit = {1: ['.r.', 'rr.', '.r.', 'rrr'], 2: ['rr.', '..r', '.r.', 'rrr'], 3: ['rrr', '.rr', '..r', 'rrr'], 4: ['r.r', 'r.r', 'rrr', '..r'],
             5: ['rrr', 'rr.', '..r', 'rr.'], 6: ['r..', 'rrr', 'r.r', 'rrr'], 7: ['rrr', '..r', '.r.', '.r.']}[type]
    a, b = STOOLS[type - 1]
    p.box(2, 1, 15, 14, 15, 16, PAPER, front=['kkkkkkkkkkkk', '', *['....' + d for d in digit], '', '.' + a, '.' + b, '', '.SSSSSSSSS', '', '.SSSSSS', 'kkkkkkkkkkkk'])
for _n in range(1, 8): bb.PIECES[f'bristol_chart_{_n}'] = piece(PAPER)(type('F', (), {'__name__': f'bristol_chart_{_n}', '__call__': lambda s, p, n=_n: chart(p, n)})())

# ── what the raids are about: nobody gets to keep these ──

@piece(TILE)
def cabin_door(p):
    p.box(0, 0, 7, 16, 16, 9, TILE, front=['SSSSSSSSSSSSSSSS'] + ['S..............S'] * 5 + ['S.kk...........S', 'S.kk...........S'] + ['S..............S'] * 7 + ['SSSSSSSSSSSSSSSS'],
          back=['SSSSSSSSSSSSSSSS'] + ['S..............S'] * 14 + ['SSSSSSSSSSSSSSSS'])

def tape(p):
    for y, a in ((2, 9), (9, -9)):
        p.box(-1, y, 7.6, 17, y + 2.6, 7.9, YELLOW, turn=('z', a, (8, y + 1.3, 7.7)), front=['kk...kk...kk...kk.', '.kk...kk...kk...kk', '..kk...kk...kk...k'], back=['kk...kk...kk...kk.', '.kk...kk...kk...kk', '..kk...kk...kk...k'])
@piece(YELLOW)
def quarantine_tape(p): tape(p)

def buffet_block(p, shut):
    p.box(0, 0, 1, 16, 11, 16, CHROME, front=['wwwwwwwwwwwwwwww', 'rrrrrrrrrrrrrrrr'])
    p.box(0, 11, 0, 16, 12, 16, STEEL)
    if shut: p.box(1, 12, 2, 15, 16, 15, CHROME, front=['', '.....rrrr', '....rrrrrr', '.....rrrr']); p.box(6.5, 16, 7.5, 9.5, 17, 9.5, DARK)
    else:
        p.box(1, 12, 2, 7.5, 12.8, 14, SLIME); p.box(8.5, 12, 2, 15, 12.6, 14, ORANGE)
        for x, z in ((2, 4), (5, 7), (3, 11)): p.box(x, 12.8, z, x + 1.6, 13.6, z + 1.8, DARK)       # mussels
        for x, z in ((10, 5), (12.5, 10)): p.box(x, 12.6, z, x + 1.5, 13.5, z + 1.5, GREEN)
        p.box(11, 12.5, 7, 11.6, 16, 7.6, CHROME)
@piece(CHROME)
def buffet(p): buffet_block(p, False)
@piece(CHROME)
def buffet_closed(p): buffet_block(p, True)

def horn(p, on):
    p.box(1, 0, 3, 15, 10, 16, GREY, front=['', '.yyyyyyyyyyyy.', '.k.k.k.k.k.k.', '', '.kkkkkkkkkkkk'])
    p.box(0, 10, 1, 16, 11, 16, STEEL)
    p.box(7, 11, 8, 9, 13 if on else 16, 10, CHROME); p.box(6, 13 if on else 15.5, 7, 10, 15 if on else 18, 11, RED, glow=10 if on else 0)
    p.box(2, 11, 6, 5, 12, 12, BRASS); p.box(11, 11, 6, 14, 12.5, 9, GREEN, glow=6)
@piece(GREY)
def ship_horn(p): horn(p, False)
@piece(GREY)
def ship_horn_pulled(p): horn(p, True)

def counter(p, open):
    p.box(0, 0, 2, 16, 10, 16, OFFICE, front=['', '.NNNNNNNNNNNNNN.', '.N............N.', '.N............N.', '.N............N.', '.N............N.', '.N............N.', '.NNNNNNNNNNNNNN.'])
    p.box(0, 10, 0, 16, 11, 16, OAK)
    if open:
        p.box(11, 11, 5, 14, 12, 8, RED); p.box(12, 12, 6, 13, 15, 7, WALNUT)                      # the stamp
        p.box(3, 11, 4, 9, 11.4, 11, FORM, top=['', '.kkkk', '', '.kkkk', '.kk', '', '...rr'])
        p.box(1.5, 11, 12, 2.5, 13, 13, BRASS)
    else:
        p.box(0, 11, 8, 16, 16, 9, STEEL, front=['SSSSSSSSSSSSSSSS', '', 'SSSSSSSSSSSSSSSS', '', 'SSSSSSSSSSSSSSSS'])
        p.box(3, 11, 4, 9, 13.5, 4.4, PAPER, front=['kkkkkk', '.rrrr'])
        p.box(11.5, 11, 3.5, 14.5, 12.5, 6.5, BRASS)                                               # the bell nobody hears
@piece(OAK)
def loket(p): counter(p, False)
@piece(OAK)
def loket_open(p): counter(p, True)

def machine(p, on):
    p.box(1, 0, 3, 15, 16, 15, YELLOW, front=['bbbbbbbbbbbbbb', 'bbbbwwwwwbbbbb', 'bbbbwbbbwbbbbb', 'bbbbwwwwwbbbbb', 'bbbbwbbbbbbbbb', 'bbbbwbbbbbbbbb', '', '..kkkkkkk.....', '..kggggGk..kk.' if on else '..krrrrRk..kk.', '..kkkkkkk..kk.', '', '..SSSSSSSSSS..', '..SkkkkkkkkS..', '..SSSSSSSSSS..'])
    p.box(4, 3.2, 2.2, 10, 4, 3, PAPER)
@piece(YELLOW)
def pay_machine(p): machine(p, False)
@piece(YELLOW)
def pay_machine_paid(p): machine(p, True)

@piece(WHITE)
def slagboom(p):
    for x in range(0, 16, 4): p.box(x, 9, 7, x + 4, 12, 9, RED if x // 4 % 2 else WHITE)
    for x in (2, 8, 14): p.box(x - .4, 2, 7.8, x + .4, 9, 8.2, CHROME)
    p.box(0, 1.5, 7.6, 16, 2.4, 8.4, CHROME)

def plate(p, on):
    p.box(1, 4, 15, 15, 9, 16, WHITE, front=['', '.r.rrr.r.r.rr.', '.r.r.r.r.r..r.', '.r.rrr.rrr.r..', ''])   # Belgian plates are red on white
    for x in (0, 13): p.box(x, 11, 15, x + 3, 14, 16, YELLOW if on else PALE, glow=15 if on else 0)
@piece(WHITE)
def license_plate(p): plate(p, False)
@piece(WHITE)
def license_plate_honking(p): plate(p, True)

# ── what the bosses throw at you ──

@piece(SLIME)
def soup_wave(p):
    """One block of the Ship's Cook's soup, on its way over the deck."""
    p.box(0, 0, 3, 16, 8, 14, SLIME); p.box(0, 8, 2, 16, 12, 9, SLIME); p.box(0, 11, 0, 16, 14, 5, ((168, 196, 84), 'cloth'))
    for x, y, z in ((2, 13, 1), (10, 12.5, 2), (6, 7.5, 1.5)): p.box(x, y, z, x + 2.5, y + 1.6, z + 2.5, DARK)

@piece(RED)
def refused_stamp(p):
    """The clerk's stamp, bottom at y 0."""
    p.box(0, 0, 0, 16, 2, 16, RED, bottom=['r' * 16, 'r..............r'] + ['r.r.r.rr.rr.r..r'] * 10 + ['r..............r', 'r' * 16]); p.box(1, 2, 1, 15, 5, 15, WALNUT)
    p.box(6, 5, 6, 10, 12, 10, WALNUT); p.box(5, 12, 5, 11, 16, 11, WALNUT)

@piece(WHITE)
def barrier_arm(p):
    """One block of the Barrier's arm, the middle of the block is the middle of the arm."""
    p.box(0, 6.5, 6.5, 8, 9.5, 9.5, RED); p.box(8, 6.5, 6.5, 16, 9.5, 9.5, WHITE)

def boxes(name):
    write(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'hospimc:block/{name}'}})

LOOT = {
    'ms_norovirus': (('cod', 10, 2, 6), ('iron_ingot', 10, 1, 5), ('kelp', 8, 3, 9), ('bucket', 5, 1, 1), ('gold_ingot', 5, 1, 4), ('nautilus_shell', 3, 1, 1), ('diamond', 1, 1, 1)),
    'mutualiteit': (('paper', 10, 3, 9), ('ink_sac', 8, 1, 4), ('gold_nugget', 10, 4, 14), ('gold_ingot', 6, 1, 5), ('iron_ingot', 6, 1, 4), ('quartz', 5, 2, 6), ('diamond', 1, 1, 1)),
    'hospital_parking': (('gold_nugget', 10, 3, 12), ('iron_ingot', 10, 1, 5), ('coal', 8, 2, 7), ('bread', 8, 1, 3), ('minecart', 4, 1, 1), ('gold_ingot', 5, 1, 4), ('diamond', 1, 1, 1))}

NAMES = {'hand_gel': 'Hand Gel Dispenser', 'bristol_chart': 'Bristol Stool Chart', 'cabin_door': 'Cabin Door', 'quarantine_tape': 'Quarantine Tape', 'buffet': 'Seafood Buffet',
         'ship_horn': "Ship's Horn", 'loket': 'Loket', 'pay_machine': 'Parking Pay Machine', 'slagboom': 'Barrier', 'license_plate': "Somebody's Car"}

if __name__ == '__main__':
    lit = {'buffet': 'buffet_closed', 'ship_horn': 'ship_horn_pulled', 'loket': 'loket_open', 'pay_machine': 'pay_machine_paid', 'license_plate': 'license_plate_honking'}
    names = ['hand_gel', *(f'bristol_chart_{n}' for n in range(1, 8)), 'cabin_door', 'quarantine_tape', 'slagboom', *lit, *lit.values(), 'soup_wave', 'refused_stamp', 'barrier_arm']
    for n in names: PIECES[n].save()
    states('hand_gel'); boxes('hand_gel')
    states('bristol_chart', lambda type: f'bristol_chart_{type}', type=tuple('1234567'))
    write('items/bristol_chart.json', {'model': {'type': 'minecraft:model', 'model': 'hospimc:block/bristol_chart_4'}})
    for n in ('cabin_door', 'quarantine_tape', 'slagboom'): states(n, open=('false', 'true'))
    for n, on in lit.items(): states(n, lambda lit, on=on: on if lit == 'true' else None, lit=('false', 'true'))
    for n in ('soup_wave', 'refused_stamp', 'barrier_arm'): boxes(n)
    drop('hand_gel'); drop('bristol_chart')
    shaped('hand_gel', [' N ', 'NBN', ' I '], {'N': 'minecraft:iron_nugget', 'B': 'minecraft:glass_bottle', 'I': 'minecraft:iron_ingot'})
    shaped('bristol_chart', ['PPP', 'PCP', 'PPP'], {'P': 'minecraft:paper', 'C': 'minecraft:cocoa_beans'})
    # Loot of the barrels: what you'd expect there, worth about as much as the bouwwerf's.
    count = lambda a, b: {'type': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': a, 'max': b}}
    for name, items in LOOT.items():
        dump(f'loot_table/chests/{name}.json', {'type': 'minecraft:chest', 'pools': [{'rolls': {'type': 'minecraft:uniform', 'min': 3, 'max': 6}, 'entries': [
            {'type': 'minecraft:item', 'name': f'minecraft:{n}', 'weight': w, 'modifier': count(a, b)} for n, w, a, b in items]}], 'random_sequence': f'hospimc:chests/{name}'})
    path = os.path.join(A, 'lang/en_us.json')
    lang = json.load(open(path, encoding='utf-8'))
    lang.update({f'block.hospimc.{k}': v for k, v in NAMES.items()})
    with open(path, 'w', encoding='utf-8') as f: json.dump(lang, f, indent=2, ensure_ascii=False)

    if '--preview' in sys.argv:
        s = 200
        sheet = Image.new('RGBA', (s * 7, s * 4), (92, 100, 112, 255))
        for i, n in enumerate(names): sheet.alpha_composite(draw('block/' + n, s, (25, 205), .45), (i % 7 * s, i // 7 * s))
        sheet.convert('RGB').save(sys.argv[sys.argv.index('--preview') + 1])
