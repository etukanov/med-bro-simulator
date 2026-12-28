"""Paints the blocks that came with the Jessa Ziekenhuis bouwwerf and writes their models, blockstates, items, recipes, loot tables and names:
iron lung, ticket machine, number display, morgue drawer, waiting patients, generator, NEXT button and construction fence.
Run: python3 tools/bouwwerf_blocks.py (needs Pillow). --preview FILE.png also draws them. The boxes work as in room_furniture.py."""
import json, os, sys
from PIL import Image
import room_furniture as rf
from room_furniture import *

DATA = os.path.join(A, '..', '..', 'data', 'hospimc')
BONE, CREAMY, GOWN, BEARD = ((214, 212, 198), 'smooth'), ((226, 224, 206), 'metal'), ((176, 212, 214), 'cloth'), ((206, 206, 202), 'cloth')
MINE = []

def mine(particle):
    def make(draw):
        MINE.append(draw.__name__)
        return piece(particle)(draw)
    return make

def on_bench(p):
    """Copies the waiting bench into this piece, so somebody can sit on it."""
    bench = PIECES['waiting_bench']
    n = len(p.patches)
    p.patches += bench.patches
    p.elements += [(at, {s: (f[0] + n, *f[1:]) for s, f in faces.items()}, turn, glow) for at, faces, turn, glow in bench.elements]

@long_piece(CREAMY)
def iron_lung(p):
    for z in (3, 26):
        for x in (2, 12.5): p.box(x, 0, z, x + 1.5, 4, z + 2, GREY)
    p.box(2, 3, 1, 14, 4, 30, GREY)
    p.box(1.5, 4, 2, 14.5, 12, 25, CREAMY, left=['', '', '..kkkk....kkkk....kkkk', '..kccck...kccck...kcck', '..kkkk....kkkk....kkkk'], right=['', '', '..kkkk....kkkk....kkkk', '..kccck...kccck...kcck', '..kkkk....kkkk....kkkk'])
    p.box(3, 12, 2, 13, 14, 25, CREAMY, top=['', '', '...kkkk...', '...kcck...', '...kcck...', '...kkkk...', '', '', '...kkkk...', '...kcck...', '...kcck...', '...kkkk...', '', '', '...rrrr...', '...rwwr...', '...rrrr...'])
    for z in (6, 13, 20): p.box(1.2, 4, z, 14.8, 12.3, z + 1, CHROME); p.box(2.8, 12, z, 13.2, 14.3, z + 1, CHROME)      # the hoops
    p.box(3, 5, 0, 13, 13, 2, DARK, front=['', '..SSSSSS..', '..S....S..', '..S.ss.S..', '..S.ss.S..', '..S....S..', '..SSSSSS..', ''])     # the bellows at the foot end
    p.box(2.5, 4.5, 25, 13.5, 13.5, 26, CHROME)
    p.box(3, 5, 26, 13, 6, 32, STEEL); p.box(4, 6, 27, 12, 7.5, 32, SHEET)                                               # where the head comes out
    p.box(14.5, 8, 9, 15.5, 12, 13, DARK, left=['kkkk', 'kwrk', 'kwwk', 'kkkk'])                                          # pressure gauge
    p.box(7, 14, 24, 9, 15.5, 25, RED)

@mine(RED)
def ticket_machine(p):
    p.box(3, 0, 3, 13, 1.5, 13, DARK); p.box(6, 1.5, 6.5, 10, 9, 9.5, CHROME)
    p.box(3.5, 9, 4, 12.5, 15.5, 12, RED, front=['', '.wwwwwww.', '.wkwkwkw.', '.wwwwwww.', '..kkkkk..', ''], left=['', '..wwww..', '..w..w..', '..wwww..'], right=['', '..wwww..', '..w..w..', '..wwww..'])
    p.box(4, 15.5, 4.5, 12, 16, 11.5, RED)
    p.box(6, 7.5, 3, 10, 11, 3.2, PAPER, front=['.kk.', 'k..k', '.rr.'])                                                # the next ticket hangs out

@mine(DARK)
def number_display(p):
    p.box(0, 3, 13.5, 16, 13, 16, DARK)
    p.box(0, 12.25, 13, 16, 13, 13.5, STEEL); p.box(0, 3, 13, 16, 3.75, 13.5, STEEL); p.box(0, 3.75, 13, .75, 12.25, 13.5, STEEL); p.box(15.25, 3.75, 13, 16, 12.25, 13.5, STEEL)

def drawer(p, open):
    if open:
        p.box(0, 0, 1, 16, 16, 16, STEEL, front=['S' * 16] + ['S' + 'k' * 14 + 'S'] * 14 + ['S' * 16])
        p.box(1.5, 3, -15, 14.5, 4, 1, CHROME); p.box(3, 4, -14, 13, 5, 0, SHEET); p.box(4, 5, -4, 12, 6, 0, SHEET)
        p.box(1, 1, -16, 15, 15, -15, STEEL, front=DOOR)
    else:
        p.box(0, 0, 1, 16, 16, 16, STEEL); p.box(1, 1, 0, 15, 15, 1, STEEL, front=DOOR)
DOOR = ['', '.ssssssssssss.', '.s..........s.', '.s..wwwwww..s.', '.s..wkkkkw..s.', '.s..wwwwww..s.', '.s..........s.', '.s..kkkkkk..s.', '.s..kSSSSk..s.', '.s..........s.', '.s..........s.', '.ssssssssssss.']

@mine(STEEL)
def morgue_drawer(p): drawer(p, False)
@piece(STEEL)
def morgue_drawer_open(p): drawer(p, True)

RIBS = ['pppppp', '.SSSS.', 'pppppp', '.SSSS.', 'pppppp', '.SSSS.', '..pp..', '..pp..']

SKULL = ['', '', '.kk.kk.', '.kk.kk.', '...S...', '.S.S.S.', '']

@mine(BLUE)
def waiting_patient(p):
    on_bench(p)
    for x in (5, 9.25): p.box(x, 8, 2, x + 1.75, 9.75, 11, BONE); p.box(x, 1, 2, x + 1.75, 8, 3.75, BONE); p.box(x - .25, 0, .5, x + 2, 1, 3.75, BONE)
    p.box(4.5, 8, 9, 11.5, 10, 12, BONE)
    p.box(5, 10, 9.5, 11, 18, 11.5, GREY, front=RIBS, back=RIBS)
    p.box(4.5, 18.5, 7, 11.5, 25, 13, BONE, front=SKULL)
    for x in (3, 11.5): p.box(x, 11, 9.5, x + 1.5, 18, 11, BONE); p.box(x, 10, 4, x + 1.5, 11.5, 11, BONE)
    p.box(4.5, 9.9, 1.5, 11.5, 15, 2, PAPER, turn=('x', 22.5, (8, 10, 2)), front=['kkkkkkk', '', 'SSS.SSS', 'SSS.SSS', 'SSS.'], back=['SSS.SSS', 'SSS.SSS', '', 'SSS'])      # a magazine from 1974
    p.box(2, 9, 10, 2.5, 25, 10.5, GREY); p.box(2, 24, 10, 6, 24.25, 10.25, PAPER)                   # cobweb thread

@mine(BLUE)
def number_743(p):
    on_bench(p)
    for x in (4.75, 9): p.box(x, 8, 2, x + 2.25, 10.5, 11, GOWN); p.box(x + .25, 1, 2, x + 2, 8, 4, SKIN); p.box(x - .25, 0, 0, x + 2.5, 2, 4, TEAL)
    p.box(4, 8, 8.5, 12, 19, 12.5, GOWN, front=['', '..S...S.', '', '....S...', '.S......', '', '...S..S.'])
    for x in (2, 12): p.box(x, 11, 8.5, x + 2, 18.5, 11, GOWN); p.box(x + .25, 10, 3.5, x + 1.75, 11.75, 10, SKIN)
    p.box(4.5, 19, 6.5, 11.5, 26.5, 13, SKIN, front=['', '', '.wwwwww', '.wk.wk.', '...tt..', '.wwwwww', '.wwwwww', ''])
    p.box(4.25, 21, 9, 11.75, 25, 13.25, BEARD)                                                                            # hair around a bald head
    p.box(5, 9.5, 5.5, 11, 21, 6.5, BEARD); p.box(5.25, 9, .5, 10.75, 11, 6.5, BEARD); p.box(5.5, 0, -.5, 10.5, 10, .5, BEARD); p.box(5.5, 0, -8, 10.5, .75, 0, BEARD)
    p.box(1.5, 11.5, 2, 5, 16, 2.4, PAPER, front=['rrrr', '', 'k.kk', 'k.kk'])                                             # 743

@piece(BONE)
def queue_patient(p):
    """The people in Number 743's attack; the middle of the block is the middle of the patient."""
    for x in (5.25, 9): p.box(x, -6, 7, x + 1.75, 4, 9, BONE); p.box(x - .25, -6, 5.5, x + 2, -5, 9, TEAL)
    p.box(4.25, 2, 6.25, 11.75, 15, 9.75, GOWN, front=['', '..S...S', '', '....S..', '.S.....', '', '...S..S'])
    for x in (2.75, 11.75): p.box(x, 8, 6.75, x + 1.5, 14.5, 9, GOWN); p.box(x, 7.5, 2, x + 1.5, 9, 8, BONE)
    p.box(4.5, 15, 5, 11.5, 22, 11, BONE, front=SKULL)
    p.box(1.75, 8, 1.5, 4.75, 12, 1.9, PAPER, front=['rrr', '', 'k.k'])

def generator(p, on):
    p.box(0, 0, 1, 16, 2, 16, DARK)
    p.box(1, 2, 2.5, 15, 12, 15, ORANGE, front=['', '.kkkkkk.......', '.kSSSSk.......', '.kkkkkk.......', '.kSSSSk.......', '.kkkkkk.......', '.kSSSSk.......', '.kkkkkk.......'],
          left=['', '.k.k.k.k.k.k', '.k.k.k.k.k.k', '.k.k.k.k.k.k'], right=['', '.k.k.k.k.k.k', '.k.k.k.k.k.k', '.k.k.k.k.k.k'])
    p.box(9.5, 4, 1.5, 14, 11, 2.5, STEEL, front=['', 'yyyy', 'kkkk', '', '.kk.', '.kk.'], glow=0)
    p.box(10, 12, 3, 14, 13, 6, GREEN if on else RED, glow=15 if on else 0)
    if on: p.box(11, 3, 0, 12.5, 7.5, 1.5, RED)
    else: p.box(11, 7.5, 0, 12.5, 12, 1.5, RED)                                                                            # the lever
    p.box(3, 12, 9, 5, 15, 11, GREY); p.box(6.5, 12, 6, 9.5, 12.75, 12, YELLOW)

@piece(ORANGE)
def emergency_generator(p): generator(p, False)
@piece(ORANGE)
def emergency_generator_on(p): generator(p, True)

def next_block(p, on):
    p.box(3, 0, 3, 13, 2.5, 13, STEEL, front=['', 'wwwwwwwwww'])
    p.box(4, 2.5, 4, 12, 3 if on else 4.5, 12, RED, glow=10 if on else 0, top=['', '.w..w...', '.ww.ww..', '.wwwwww.', '.ww.ww..', '.w..w...'])
    p.box(3, 2.5, 12, 13, 6, 13, WHITE, front=['', '.rr.rr.rr.', '.rr.rr.rr.'])

@piece(RED)
def next_button(p): next_block(p, False)
@piece(RED)
def next_button_pressed(p): next_block(p, True)

@piece(STEEL)
def bouwhek(p):
    p.box(0, 0, 7.25, 1, 16, 8.25, CHROME); p.box(15, 0, 7.25, 16, 16, 8.25, CHROME)
    p.box(1, 15, 7.25, 15, 15.75, 8, CHROME); p.box(1, .5, 7.25, 15, 1.25, 8, CHROME)
    for x in range(3, 15, 2): p.box(x, 1.25, 7.5, x + .5, 15, 7.75, STEEL)
    for y in (4, 7, 10, 13): p.box(1, y, 7.6, 15, y + .4, 7.8, STEEL)
    p.box(3, 5.5, 7, 13, 11, 7.4, YELLOW, front=['kkkkkkkkkk', 'k........k', 'k.rrrrrr.k', 'k........k', 'kkkkkkkkkk'])

@piece(STEEL)
def tl_lamp_dark(p):
    """The TL lamp of tools/furniture_assets.py without power."""
    p.box(4, 14.75, 0, 12, 16, 16, WHITE)
    for x in (5.25, 9): p.box(x, 13.25, .75, x + 1.75, 14.75, 15.25, GREY); [p.box(x - .15, 13.1, z, x + 1.9, 14.75, z + .75, STEEL) for z in (0, 15.25)]

def dump(path, obj):
    path = os.path.join(DATA, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w'), indent=2)

def states(name, model=lambda **s: None, **props):
    combos = [{}]
    for k, values in props.items(): combos = [{**c, k: v} for c in combos for v in values]
    write(f'blockstates/{name}.json', {'variants': {','.join(f'{k}={v}' for k, v in sorted({'facing': f, **c}.items())): turned('hospimc:block/' + (model(**c) or name), r)
                                                    for f, r in TURNS for c in combos}})

def drop(name, item=None, count=None, **state):
    entry = {'type': 'minecraft:item', 'name': item or f'hospimc:{name}'}
    if state: entry = {'type': 'minecraft:item', 'condition': {'type': 'minecraft:match_block', 'blocks': f'hospimc:{name}', 'state': state}, 'name': f'hospimc:{name}'}
    if count: entry['modifier'] = {'type': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': count[0], 'max': count[1]}}
    dump(f'loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{'condition': {'type': 'minecraft:survives_explosion'}, 'entries': [entry], 'rolls': 1}], 'random_sequence': f'hospimc:blocks/{name}'})

def shaped(name, pattern, key, count=1):
    dump(f'recipe/{name}.json', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'key': key, 'pattern': pattern, 'result': {'id': f'hospimc:{name}', **({'count': count} if count > 1 else {})}})

NAMES = {'iron_lung': 'Iron Lung', 'ticket_machine': 'Ticket Machine', 'number_display': 'Number Display', 'morgue_drawer': 'Morgue Drawer', 'waiting_patient': 'Waiting Patient',
         'number_743': 'Number 743', 'emergency_generator': 'Emergency Generator', 'next_button': 'NEXT Button', 'bouwhek': 'Bouwhek'}

if __name__ == '__main__':
    for name in ['iron_lung_foot', 'iron_lung_head', 'morgue_drawer_open', 'queue_patient', 'emergency_generator', 'emergency_generator_on', 'next_button', 'next_button_pressed', 'bouwhek', 'tl_lamp_dark'] + MINE:
        PIECES[name].save()
    for name in MINE: write(f'items/{name}.json', {'model': {'type': 'minecraft:model', 'model': f'hospimc:block/{name}'}})
    write('items/queue_patient.json', {'model': {'type': 'minecraft:model', 'model': 'hospimc:block/queue_patient'}})
    write('blockstates/iron_lung.json', {'variants': {f'facing={f},part={h}': turned(f'hospimc:block/iron_lung_{h}', (r + 180) % 360) for f, r in TURNS for h in ('head', 'foot')}})
    long_item('iron_lung', 225, ('foot', 'head'))
    for name in ('ticket_machine', 'number_display', 'waiting_patient', 'number_743'): states(name)
    states('morgue_drawer', lambda open: 'morgue_drawer_open' if open == 'true' else None, open=('false', 'true'))
    states('emergency_generator', lambda lit: 'emergency_generator_on' if lit == 'true' else None, lit=('false', 'true'))
    states('next_button', lambda lit: 'next_button_pressed' if lit == 'true' else None, lit=('false', 'true'))
    states('bouwhek', open=('false', 'true'))
    write('blockstates/tl_lamp.json', {'variants': {f'axis={a},lit={l}': turned('hospimc:block/tl_lamp' + ('' if l == 'true' else '_dark'), 90 if a == 'x' else 0) for a in 'xz' for l in ('false', 'true')}})

    drop('iron_lung', part='head')
    for name in ('ticket_machine', 'number_display', 'morgue_drawer'): drop(name)
    drop('waiting_patient'); drop('bouwhek', 'minecraft:iron_nugget')
    I, N, P, R, G = 'minecraft:iron_ingot', 'minecraft:iron_nugget', 'minecraft:paper', 'minecraft:redstone', 'minecraft:glass_pane'
    shaped('iron_lung', ['III', 'GBP', 'III'], {'I': I, 'G': G, 'B': 'hospimc:hospital_bed', 'P': 'minecraft:piston'})
    shaped('ticket_machine', ['DPD', ' I ', ' I '], {'D': 'minecraft:red_dye', 'P': P, 'I': I})
    shaped('number_display', ['NGN', 'RRR', 'NIN'], {'N': N, 'G': G, 'R': R, 'I': I})
    shaped('waiting_bench', ['W  ', 'WWW', 'I I'], {'W': '#minecraft:wool', 'I': I}, 4)
    count = lambda a, b: {'type': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': a, 'max': b}}
    dump('loot_table/chests/jessa_bouwwerf.json', {'type': 'minecraft:chest', 'pools': [{'rolls': {'type': 'minecraft:uniform', 'min': 3, 'max': 6}, 'entries': [
        {'type': 'minecraft:item', 'name': f'minecraft:{n}', 'weight': w, 'modifier': count(a, b)} for n, w, a, b in
        (('bread', 10, 1, 3), ('iron_ingot', 10, 1, 5), ('brick', 8, 2, 8), ('paper', 8, 1, 6), ('gold_ingot', 5, 1, 4), ('emerald', 4, 1, 3), ('diamond', 1, 1, 1))]}],
        'random_sequence': 'hospimc:chests/jessa_bouwwerf'})
    path = os.path.join(A, 'lang/en_us.json')
    lang = json.load(open(path, encoding='utf-8'))
    lang.update({f'block.hospimc.{k}': v for k, v in NAMES.items()})
    with open(path, 'w', encoding='utf-8') as f: json.dump(lang, f, indent=2, ensure_ascii=False)

    if '--preview' in sys.argv:
        names, s = MINE + ['morgue_drawer_open', 'queue_patient', 'emergency_generator', 'emergency_generator_on', 'next_button', 'bouwhek'], 260
        sheet = Image.new('RGBA', (s * 5, s * 3), (92, 100, 112, 255))
        for i, n in enumerate(names + ['iron_lung']):
            im = draw('item/iron_lung', s, (30, 225), .42) if n == 'iron_lung' else draw('block/' + n, s, (25, 205), .45)
            sheet.alpha_composite(im, (i % 5 * s, i // 5 * s))
        sheet.convert('RGB').save(sys.argv[sys.argv.index('--preview') + 1])
