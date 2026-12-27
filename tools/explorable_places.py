"""Builds the three explorable places: the Studentenkot, Rusthuis Avondrood and the Wachtzaal in the End.
Usage: python3 tools/explorable_places.py      (x = west-east, y = up, z = north-south, the front faces +z, the ground is y 0)

Writes data/hospimc/: structure/<name>.nbt, loot_table/chests/<name>*.json, worldgen/{structure,structure_set}/ and the biome tags.
worldgen/PlaceStructure.java puts them in the world; world/Kot, Rusthuis and Wachtzaal.java know the coordinates of this drawing. A name can
end in @n, @e or @w: which way its front looks (without: south). What the short names stand for is in STATES at the bottom.

Not too much to mine, as in small_structures.py: no blocks that are worth something, and no hospital rooms (those are bought)."""
import json, math, os, random, sys
from site_file import F32, line, save, text
from small_structures import DATA, JOIN, NOT_SOLID, SIDES, write

# (x, y, z) of every student, in the order of the doorbells
STUDENTS = ((11, 5, 16), (15, 1, 11), (12, 5, 15), (11, 1, 14), (10, 9, 11), (16, 9, 16), (11, 13, 11), (10, 5, 9))
NAMES = ('Lode, 2nd Year Since 2011', 'Jonas, Forgot His Key', 'DJ Hepatitis', 'Who Ate My Yoghurt', 'Emma, Has Had It For Weeks', 'Pieter, Night Owl', 'The Eternal Student', 'Lore, Learns the 206 Bones')

class Model:
    def __init__(s, id, W, D, Y0, Y1):
        s.id, s.W, s.D, s.Y0, s.Y1, s.B, s.R, s.data, s.entities = id, W, D, Y0, Y1, {}, random.Random(id), {}, []
    def set(s, x, y, z, b):
        if isinstance(b, list): b = s.R.choice(b)
        assert 0 <= x < s.W and 0 <= z < s.D and s.Y0 <= y <= s.Y1, (s.id, x, y, z, b)
        s.data.pop((x, y, z), None)
        if b: s.B[x, y, z] = b
        else: s.B.pop((x, y, z), None)
    def g(s, x, y, z): return s.B.get((x, y, z))
    def fill(s, x0, x1, y0, y1, z0, z1, b):
        for x in range(x0, x1+1):
            for y in range(y0, y1+1):
                for z in range(z0, z1+1): s.set(x, y, z, b)
    def walls(s, x0, x1, y0, y1, z0, z1, b):
        s.fill(x0, x1, y0, y1, z0, z0, b); s.fill(x0, x1, y0, y1, z1, z1, b); s.fill(x0, x0, y0, y1, z0, z1, b); s.fill(x1, x1, y0, y1, z0, z1, b)
    def bed(s, x, y, z, k='bed_red', d='n'):
        """x, y, z = the head; d = where the head points."""
        a, c = dict(n=(0, 1), s=(0, -1))[d]
        block = {'bed_red': 'red_bed', 'bed_white': 'white_bed', 'hospital_bed': 'hospimc:hospital_bed'}[k]
        for part, x1, z1 in (('head', x, z), ('foot', x+a, z+c)): s.set(x1, y, z1, f'{block}[facing={FACING[d]},part={part}]')
    def sign(s, x, y, z, d, *lines):
        assert all(len(l) < 18 for l in lines), lines
        s.set(x, y, z, f'spruce_wall_sign[facing={FACING[d]}]')
        s.data[x, y, z] = {'id': 'minecraft:sign', 'is_waxed': True, 'front_text': {'messages': [*lines, '', '', ''][:4], 'color': 'white', 'has_glowing_text': False}}
    def text(s, x, y, z, size, t, color): s.entities.append(text(x, y, z, float(size), [line(t, color, bold=True)], s.Y0))
    def mob(s, x, y, z, kind, name, tags, **worn):
        """Stays until somebody comes."""
        e = {'id': 'minecraft:' + kind, 'PersistenceRequired': True, 'CustomName': name, 'Tags': ['hospimc_rolled', *tags]}
        if worn: e |= {'equipment': {k: {'id': v, 'count': 1} for k, v in worn.items()}, 'drop_chances': {k: F32(0.) for k in worn}}
        s.entities.append({'pos': [x+.5, float(y-s.Y0), z+.5], 'blockPos': [x, y-s.Y0, z], 'nbt': e})
    def student(s, n, x, y, z):
        s.mob(x, y, z, 'zombie', NAMES[n-1], ['hospimc_kot', f'hospimc_kot_{n}'], head='minecraft:leather_helmet', chest='hospimc:hoodie', legs='hospimc:jeans')
    def wanderer(s, x, y, z, nurse=False):
        s.mob(x, y, z, 'zombie', 'Night Nurse, Alone Since 1997' if nurse else s.R.choice(('Resident of Room 4', 'Looking for the Toilet', 'Waiting for Visitors', 'Escaped Again')),
              ['hospimc_rusthuis'], head='hospimc:slaapmasker', chest='hospimc:scrub_top' if nurse else 'hospimc:patient_gown')
    def enderman(s, n, x, y, z): s.mob(x, y, z, 'enderman', f'Nr. 98,2{n:02}', ['hospimc_wachtzaal'])

    def check(s, start, soft, goals):
        """Stops when somebody on foot can't get to one of the goals."""
        free = lambda x, y, z: soft(s.g(x, y, z))
        def stand(x, y, z): return free(x, y, z) and free(x, y+1, z) and not free(x, y-1, z)
        assert stand(*start), (s.id, 'start', start)
        seen, todo = {start}, [start]
        for x, y, z in todo:
            for a, b in SIDES.values():
                for c in (1, 0, -1, -2, -3):
                    q = (x+a, y+c, z+b)
                    if not (0 <= q[0] < s.W and 0 <= q[2] < s.D) or q in seen or not stand(*q): continue
                    if c == 1 and not free(x, y+2, z): continue
                    if c < 0 and not all(free(x+a, k, z+b) for k in range(y+c, y+2)): continue
                    seen.add(q); todo.append(q)
        lost = [n for n, (x, y, z) in goals.items() if not any((x+a, y+d, z+b) in seen for a in (-1, 0, 1) for b in (-1, 0, 1) for d in (0, 1))]
        assert not lost, (s.id, 'not reached', lost)

    def state(s, x, y, z):
        b = s.B[x, y, z]
        name, _, d = b.partition('@')
        if name in ('door_red', 'door_kot', 'door_glass'):
            half = 'upper' if (s.g(x, y-1, z) or '').startswith('door_') else 'lower'
            return f"{dict(door_red='mangrove', door_kot='oak', door_glass='birch')[name]}_door[facing={FACING[d]},half={half},hinge=left,open={str(name == 'door_glass').lower()}]"
        if name == 'bookshelf' and (x * 7 + y * 13 + z * 5) % 4: return 'chiseled_bookshelf[facing=south]'    # three in four were emptied long ago
        out = STATES.get(name, name)
        if callable(out): out = out(d)
        if out.startswith('chorus_plant'):
            on = [k for k, (a, h, c) in {'up': (0, 1, 0), 'down': (0, -1, 0), **{k: (a, 0, c) for k, (a, c) in SIDES.items()}}.items() if (n := s.g(x+a, y+h, z+c)) and (n.startswith('chorus') or k == 'down')]
            return 'chorus_plant[' + ','.join(f'{k}=true' for k in on) + ']'
        if out.endswith(JOIN):
            def joins(n):
                n = n and (STATES.get(n.partition('@')[0], n) if not callable(STATES.get(n.partition('@')[0])) else 'stairs')
                return n and (n.endswith(JOIN) or not any(k in n for k in (*NOT_SOLID, 'hospimc:')))
            on = [k for k, (a, c) in SIDES.items() if joins(s.g(x+a, y, z+c))]
            if on: out += '[' + ','.join(f'{k}=true' for k in on) + ']'
        return out

def ground(m, deep=3): m.fill(0, m.W-1, -deep, -1, 0, m.D-1, 'dirt'); m.fill(0, m.W-1, 0, 0, 0, m.D-1, 'grass_block')

def tree(m, x, z, h=6, leaf='birch_leaves', log='birch_log'):
    for y in range(h-3, h+2):
        r = 2.3 if y < h else 1.3
        for a in range(-2, 3):
            for b in range(-2, 3):
                if a*a+b*b <= r*r+m.R.random() and 0 <= x+a < m.W and 0 <= z+b < m.D: m.set(x+a, y, z+b, leaf)
    m.fill(x, x, 1, h-1, z, z, log)

# ================================================================ 1. Studentenkot
def kot():
    m = Model('studentenkot', 31, 29, -6, 22); s, f, R = m.set, m.fill, m.R
    ground(m, deep=6)
    f(0, 30, 0, 0, 20, 22, 'light_gray_concrete'); f(0, 30, 0, 0, 23, 28, 'asphalt')
    for x in range(1, 31, 5): f(x, min(x+2, 30), 0, 0, 26, 26, 'white_concrete')
    X0, X1, Z0, Z1 = 7, 21, 6, 19                                   # outside walls
    brick = ['bricks']*7+['dark_bricks']
    # cellar
    m.walls(X0, X1, -5, 0, Z0, Z1, ['stone_bricks', 'stone_bricks', 'mossy_stone_bricks', 'cracked_stone_bricks']); f(X0+1, X1-1, -5, -5, Z0+1, Z1-1, ['cobblestone', 'stone_bricks']); f(X0+1, X1-1, -4, -1, Z0+1, Z1-1, None)
    # shell and floors
    m.walls(X0, X1, 1, 12, Z0, Z1, brick)
    floors = {0: 'checker', 4: 'spruce_planks', 8: 'spruce_planks', 12: 'spruce_planks'}
    for y, b in floors.items():
        for x in range(X0+1, X1):
            for z in range(Z0+1, Z1): s(x, y, z, b if b != 'checker' else 'white_linoleum' if (x+z) % 2 else 'red_concrete')
    # roof: ridge west-east?  no: ridge north-south, so the stepped gable looks at the street
    mid = (X0+X1)//2
    for i in range(8):
        y = 12+i
        for x in {X0+i, X1-i}:
            f(x, x, y, y+(i < 7), Z0+1, Z1-1, 'roof_dark')
            f(x, x, y, y+2, Z1, Z1, brick); f(x, x, y, y+1, Z0, Z0, brick); s(x, y+2, Z1, 'polished_diorite')
        f(X0+i, X1-i, y, y, Z1, Z1, brick); f(X0+i, X1-i, y, y, Z0, Z0, brick)
    for z in range(Z0+1, Z1): s(X0, 12, z, 'roof_dark'); s(X1, 12, z, 'roof_dark')
    # the rest of the street is gone: its wallpaper is still on the side walls
    papers = {1: ['wallpaper_pink', 'white_terracotta', 'mint_concrete'], 5: ['light_blue_concrete', 'wallpaper_yellow', 'white_terracotta'], 9: ['wallpaper_yellow', 'mint_concrete', 'wallpaper_pink']}
    for side in (X0, X1):
        for y0, cols in papers.items():
            for k, c in enumerate(cols):
                z0 = Z0+1+k*4
                for y in range(y0, y0+3):
                    for z in range(z0, min(z0+4, Z1)):
                        if R.random() < .93: s(side, y, z, c)
        for z in range(Z0+1, Z1):
            if R.random() < .75: s(side, 4, z, 'spruce_planks'); s(side, 8, z, 'spruce_planks')
    for x in (X0-1, X0-2, X0-3, X1+1, X1+2, X1+3):                    # stumps of the neighbours
        for z in range(Z0, Z1+1):
            if z in (Z0, Z1) and R.random() < .85: f(x, x, 1, max(1, 4-min(abs(x-X0), abs(x-X1))+R.randint(-1, 1)), z, z, brick)
            elif R.random() < .16: s(x, 1, z, ['bricks', 'cobblestone', 'fern'])
    s(X0-1, 2, 9, 'fireplace@w'); s(X1+1, 6, 10, 'toilet@e'); s(X1+1, 5, 10, 'spruce_planks')   # a toilet still hangs there
    # stairwell and corridor
    for y in (0, 4, 8, 12):
        if y: 
            for z in (10, 11, 12, 13): f(18, 20, y, y, z, z, None)
        lo = y
    def flight(y0):
        for i in range(4): f(18, 20, y0+1+i, y0+1+i, 13-i, 13-i, 'stairs_kot')
    for y0 in (0, 4, 8): flight(y0)
    f(18, 20, 0, 0, 7, 10, None); f(18, 20, 0, 0, 7, 9, 'spruce_planks')            # down to the cellar, behind the stairs
    for y0 in (1, 5, 9):
        f(14, 14, y0, y0+2, 7, 18, 'white_terracotta'); f(8, 13, y0, y0+2, 12, 12, 'white_terracotta')
        for z in (10, 15): f(14, 14, y0, y0+1, z, z, None); s(14, y0, z, 'door_kot@e'); s(14, y0+1, z, 'door_kot@e')
    for y in (4, 8):
        for z in (14,): f(17, 17, y+1, y+1, 10, 13, 'banister@e')
    f(17, 17, 13, 13, 10, 13, 'banister@e')
    f(18, 20, 0, 0, 7, 9, 'spruce_planks')
    # cellar stairs: a hatch in the kitchen floor
    f(8, 8, 0, 0, 8, 11, None)
    for i in range(4): s(8, -i, 11-i, 'stairs_kot@n')
    s(8, 0, 11, 'stairs_kot@n'); f(9, 9, 1, 1, 8, 10, 'spruce_fence')
    for i in range(1, 4): f(8, 8, 1-i, 0, 11-i, 11-i, None); s(8, -i, 11-i, 'stairs_kot@n')
    s(8, -4, 7, None); f(8, 8, -4, 0, 7, 7, None); s(8, 0, 7, 'white_linoleum')
    # front: door, bells, windows
    f(16, 16, 1, 2, Z1, Z1, None); s(16, 1, Z1, 'door_red'); s(16, 2, Z1, 'door_red'); s(16, 3, Z1, 'polished_diorite'); s(18, 2, Z1+1, 'wall_bells'); s(16, 1, Z1+1, 'red_carpet')
    for y0 in (1, 5, 9):
        for x in ((9, 12) if y0 == 1 else (9, 12, 16, 19)): f(x, x+(x < 13 and y0 == 1), y0+1, y0+1+(y0 > 1), Z1, Z1, 'glass_pane'); s(x, y0, Z1, 'polished_diorite'); 
        for x in (10, 16): f(x, x+1, y0+1, y0+1, Z0, Z0, 'glass_pane')
    f(13, 15, 14, 15, Z1, Z1, 'glass_pane'); s(14, 17, Z1, 'glass_pane')
    f(6, 8, 6, 6, Z1+1, Z1+1, None); s(9, 9, Z1+1, 'wall_towel'); s(19, 9, Z1+1, 'wall_towel')
    # ground floor back: the shared kitchen
    for x in range(10, 14): s(x, 1, 7, 'counter' if x != 12 else 'stove_s'); 
    for x in (10, 11, 13): s(x, 2, 7, 'dirty_dishes')
    s(13, 1, 8, 'fridge@w'); s(13, 2, 8, 'fridge_top@w'); s(11, 1, 10, 'kot_table'); s(12, 1, 10, 'chair@w'); s(10, 1, 11, 'pizza'); s(13, 3, 11, 'cobweb'); s(12, 1, 9, 'puddle')
    s(10, 3, 9, 'tl_lamp_on')
    # ground floor front: common room
    for x in (8, 9, 10): s(x, 1, 18, 'sofa@n')
    s(9, 1, 16, 'crate_beer'); s(8, 1, 13, 'crate_beer'); s(8, 2, 13, 'crate_beer'); s(9, 1, 13, 'crate_beer'); s(12, 1, 13, 'tv'); s(11, 3, 15, 'mirrorball'); s(12, 1, 17, 'pizza'); s(13, 1, 18, 'barrel'); s(11, 1, 15, 'papers')
    s(15, 1, 18, 'bike@e'); s(15, 1, 8, 'crate_beer'); s(16, 3, 16, 'tl_lamp_on'); s(20, 1, 17, 'bike@n'); s(19, 1, 17, 'bike@n'); m.sign(15, 2, 13, 'e', 'House meeting:', 'everybody sorry,', 'nobody did it')
    # first floor: the anatomist (back), the party (front)
    m.bed(8, 5, 7, 'bed_red'); s(10, 5, 7, 'wood_slab'); s(11, 5, 7, 'wood_slab'); s(10, 5, 8, 'chair@n'); s(13, 5, 7, 'bookshelf'); s(13, 6, 7, 'bookshelf'); s(12, 5, 7, 'waiting_patient'); s(8, 5, 11, 'loot_barrel'); s(9, 5, 10, 'papers'); s(11, 5, 10, 'papers'); s(10, 7, 10, 'tl_lamp_on')
    m.bed(8, 5, 18, 'bed_red', 's'); s(13, 5, 18, 'crate_beer'); s(13, 6, 18, 'crate_beer'); s(13, 5, 17, 'crate_beer'); s(10, 5, 13, 'crate_beer'); s(11, 5, 13, 'crate_beer'); s(10, 7, 15, 'mirrorball'); s(9, 5, 15, 'puddle'); s(11, 5, 18, 'speaker@n'); s(12, 5, 13, 'pizza')
    # second floor: the sick one, the pizza wall
    m.bed(8, 9, 7, 'bed_red')
    for x, z in ((9, 9), (10, 8), (11, 10), (10, 10), (12, 8), (9, 11)): s(x, 9, z, 'papers')
    s(12, 9, 7, 'wood_slab'); s(13, 9, 7, 'bookshelf'); s(10, 11, 9, 'tl_lamp_off'); s(13, 9, 11, 'loot_barrel')
    for x in range(8, 14):
        for z in (13, 14, 17, 18):
            if (z in (13, 18) or x < 10) and R.random() < .85: s(x, 9, z, 'pizza_block'); s(x, 10, z, 'pizza' if R.random() < .5 else None)
    s(13, 9, 14, None); s(13, 10, 14, None); s(11, 9, 15, 'puddle'); s(10, 11, 15, 'tl_lamp_on')
    # attic: the eternal student, bath next to the bed
    m.bed(11, 13, 7, 'bed_red'); s(13, 13, 7, 'wood_slab'); s(14, 13, 7, 'wood_slab'); s(14, 13, 8, 'chair@n'); s(16, 13, 7, 'bookshelf'); s(16, 14, 7, 'bookshelf'); s(17, 13, 7, 'bookshelf')
    s(11, 13, 14, 'bath_a'); s(11, 13, 15, 'bath_b'); s(12, 13, 17, 'stove_s@n'); s(15, 13, 17, None); s(14, 18, 12, 'tl_lamp_on'); s(17, 13, 16, 'barrel')
    for x, z in ((13, 10), (15, 11), (13, 15), (15, 15)): s(x, 13, z, 'papers')
    s(12, 13, 12, 'pile_books'); s(16, 13, 9, 'pile_books')
    # cellar: the landlord
    for z in range(9, 17, 2): s(20, -4, z, 'money_shelf@w'); s(20, -3, z, 'money_shelf@w')
    s(16, -4, 9, 'wood_slab'); s(17, -4, 9, 'wood_slab'); s(14, -4, 18, 'files'); s(15, -4, 18, 'files'); s(14, -3, 18, 'files'); s(18, -4, 18, 'deposit_box@n'); s(17, -4, 18, 'loot_barrel'); s(12, -1, 12, 'tl_lamp_on'); s(17, -1, 14, 'tl_lamp_on')
    for x in (12,): f(x, x, -4, -1, 10, 10, 'stone_bricks'); f(x, x, -4, -1, 15, 15, 'stone_bricks')
    s(9, -4, 17, 'mattress'); s(9, -4, 15, 'mattress'); s(9, -4, 13, 'mattress'); m.sign(8, -3, 14, 'e', 'KOT 9', 'Cosy, dry-ish.', '€650, no windows', 'Students only')
    # street
    for x, z, d in ((9, 20, ''), (12, 20, ''), (20, 20, ''), (22, 21, '@e')): s(x, 1, z, 'bike'+d)
    for x in (2, 3): s(x, 1, 21, 'sofa')
    s(5, 1, 21, 'tv'); s(24, 1, 20, 'trash'); s(25, 1, 20, 'trash'); s(25, 1, 21, 'trash'); s(24, 2, 20, 'trash'); s(27, 1, 21, 'crate_beer')
    f(29, 29, 1, 5, 22, 22, 'iron_bars'); s(29, 6, 22, 'lantern'); m.sign(15, 2, 20, '', 'Bell broken?', 'Knock. Nobody', 'answers either.')
    for n, (x, y, z) in enumerate(STUDENTS): m.student(n + 1, x, y, z)
    for i in range(90):
        x, z = R.randrange(31), R.randrange(20)
        if not m.g(x, 1, z) and m.g(x, 0, z) == 'grass_block': s(x, 1, z, ['short_grass', 'short_grass', 'fern'])
    tree(m, 27, 6, 7); tree(m, 3, 3, 6)
    m.text(14.5, 4.2, 20.08, 1.7, 'KOTEN TE HUUR', '#f2e6c8')
    m.check((16, 1, 22), SOFT, {'kitchen': (11, 1, 9), 'common room': (10, 1, 15), 'anatomist': (10, 5, 9), 'party': (10, 5, 16), 'sick': (11, 9, 9), 'pizza': (11, 9, 16), 'attic crate': (15, 13, 16), 'cellar chest': (18, -4, 17), 'landlord': (15, -4, 13)})
    return m

# ================================================================ 2. Verlaten rusthuis
def rusthuis():
    m = Model('rusthuis', 57, 47, -3, 17); s, f, R = m.set, m.fill, m.R
    ground(m)
    wall = ['bricks_yellow']*14+['bricks_yellow_dark']
    def wing(x0, x1, z0, z1, fl):
        f(x0, x1, 0, 0, z0, z1, fl); m.walls(x0, x1, 1, 4, z0, z1, wall); f(x0+1, x1-1, 5, 5, z0+1, z1-1, 'white_concrete')
    HX0, HX1, HZ0, HZ1 = 19, 37, 4, 22                              # the bingo hall
    wing(HX0, HX1, HZ0, HZ1, 'spruce_planks'); wing(8, 19, 9, 38, 'mint_linoleum'); wing(37, 48, 9, 38, 'mint_linoleum')
    f(HX0, HX0, 1, 4, 9, HZ1, wall); f(HX1, HX1, 1, 4, 9, HZ1, wall)
    # tiled roofs with holes
    def tile(x, y, z, up):
        if R.random() < .94: s(x, y, z, ('mangrove_stairs' if R.random() < .85 else 'red_nether_brick_stairs')+f'[facing={up}]')
    for i in range(8):                                              # wings, ridge north-south
        for x0, x1 in ((7, 20), (36, 49)):
            if x0+i > x1-i: continue
            for z in range(8, 40):
                for x, up in ((x0+i, 'east'), (x1-i, 'west')): tile(x, 5+i, z, up)
            for z in (9, 38): 
                if x0+i+1 <= x1-i-1: f(x0+i+1, x1-i-1, 5+i, 5+i, z, z, 'bricks_yellow')
    for i in range(11):                                             # hall, ridge west-east
        z0, z1 = HZ0-1+i, HZ1+1-i
        for x in range(HX0-1, HX1+2):
            for z, up in ((z0, 'south'), (z1, 'north')):
                if z0 <= z1: tile(x, 5+i, z, up)
        for x in (HX0, HX1):
            if z0+1 <= z1-1: 
                for z in range(z0+1, z1): 
                    if not m.g(x, 5+i, z): s(x, 5+i, z, 'bricks_yellow')
    f(28, 28, 15, 17, 12, 12, 'bricks')
    for x0 in (10, 15, 39, 44): f(x0, x0+2, 2, 3, 38, 38, 'glass_pane')
    for x0 in (13, 42): f(x0, x0+1, 7, 8, 38, 38, 'glass_pane')
    # hall: stage, bingo card, tables along the sides
    f(20, 36, 1, 1, 5, 8, 'dark_oak_planks'); f(26, 30, 1, 1, 9, 9, 'spruce_stairs')
    for x in range(20, 37): s(x, 2, 5, 'curtain'); s(x, 3, 5, 'curtain'); s(x, 4, 5, 'curtain')
    f(25, 31, 3, 3, 5, 5, 'bingo_board'); s(26, 2, 7, 'bingo_drum'); s(30, 2, 7, 'microphone'); s(22, 2, 7, 'organ'); s(34, 2, 6, 'prize_table')
    f(22, 34, 0, 0, 10, 21, 'black_concrete')
    for a in range(5):
        for b in range(5):
            c = 'yellow_concrete' if (a, b) == (2, 2) else 'red_concrete' if (a+b) % 2 else 'white_concrete'
            f(23+a*2, 24+a*2, 0, 0, 11+b*2, 12+b*2, c)
    f(33, 34, 0, 0, 10, 21, 'spruce_planks'); f(22, 22, 0, 0, 10, 21, 'spruce_planks'); f(22, 34, 0, 0, 10, 10, 'spruce_planks'); f(22, 34, 0, 0, 21, 21, 'spruce_planks')
    for z in (11, 14, 17, 20):
        for x, d in ((20, 'e'), (35, 'w')):
            s(x, 1, z, 'bingo_regular@'+d); s(x+(1 if d == 'e' else 1), 1, z, 'bingo_table' if d == 'e' else 'bingo_regular@w')
            if d == 'w': s(34, 1, z, 'bingo_table'); s(36, 1, z, None); 
    for x, z in ((24, 13), (32, 13), (24, 18), (32, 18)): s(x, 4, z, 'tl_lamp_on' if x+z != 42 else 'tl_lamp_off')
    # entrance, garden doors
    f(27, 29, 1, 3, HZ1, HZ1, None); f(27, 29, 1, 3, HZ1, HZ1, 'shutter_open')
    for x in (21, 22, 24, 25, 31, 32, 34, 35): f(x, x, 2, 3, HZ1, HZ1, 'glass_pane')
    for x in (19, 37): f(x, x, 1, 3, 19, 20, 'shutter_open@e')
    # wings: corridor on the garden side, five rooms each
    parts = (15, 21, 27, 33)
    for cx, rx0, rx1, wx, d in ((16, 9, 14, 15, 'e'), (40, 42, 47, 41, 'w')):
        f(wx, wx, 1, 4, 10, 37, 'white_terracotta'); f(wx, wx, 1, 1, 10, 37, 'mint_concrete')
        for p in parts: f(rx0, rx1, 1, 4, p, p, 'white_terracotta')
        for z in (12, 18, 24, 30, 35):
            f(wx, wx, 1, 2, z, z, None); s(wx, 1, z, 'door_kot@'+d); s(wx, 2, z, 'door_kot@'+d)
            out = 8 if d == 'e' else 48
            f(out, out, 2, 3, z-1, z, 'glass_pane'); s(cx+1, 4, z, 'tl_lamp_on' if R.random() < .65 else 'tl_lamp_off')
            s((rx0+rx1)//2, 4, z, 'tl_lamp_off' if R.random() < .4 else 'tl_lamp_on')
        for z in (13, 25, 28, 31, 34): f(19 if d == 'e' else 37, 19 if d == 'e' else 37, 2, 3, z, z+1, 'glass_pane') if z > 23 else None
        f(19 if d == 'e' else 37, 19 if d == 'e' else 37, 1, 2, 36, 36, None); s(19 if d == 'e' else 37, 1, 36, 'door_glass@e'); s(19 if d == 'e' else 37, 2, 36, 'door_glass@e')
        for z in range(10, 38): s(17 if d == 'e' else 39, 1, z, 'red_carpet')
    # west: residents
    for k, z in enumerate((10, 16, 22, 28, 34)):
        m.bed(9, 1, z, 'hospital_bed' if k == 2 else 'bed_white'); s(11, 1, z, 'nightstand'); s(13, 1, z, 'bingo_regular' if k in (1, 3) else 'armchair'); s(14, 1, z, 'files' if k == 2 else 'closet@w')
        if k % 2: s(12, 1, z+3, 'walker')
        if k in (0, 2): s(10, 1, z, 'iv_pole')
        s(9, 1, z+3, 'loot_barrel' if k == 0 else 'barrel' if k == 3 else 'potted_dead_bush')
    m.wanderer(11, 1, 24); m.wanderer(12, 1, 36); s(12, 4, 14, 'cobweb'); s(9, 4, 26, 'cobweb'); s(10, 1, 31, 'puddle')
    # east: kitchen, hair salon, pills, television, director
    for z in range(10, 15): s(47, 1, z, 'counter@w' if z != 12 else 'soup')
    for x in (43, 44): s(x, 1, 10, 'stove_s')
    s(43, 1, 14, 'loot_barrel'); s(44, 1, 12, 'trolley')
    for z in (17, 19): s(46, 1, z, 'hairdryer@w')
    s(47, 1, 17, 'mirror@w'); s(47, 1, 19, 'mirror@w'); s(43, 1, 16, 'counter'); s(46, 1, 20, 'bingo_regular@w')
    for z in range(22, 27): s(47, 1, z, 'medicine_cabinet'); s(47, 2, z, 'medicine_cabinet')
    s(43, 1, 22, 'counter'); s(44, 1, 22, 'pillbox'); s(45, 1, 22, 'counter'); s(43, 1, 26, 'loot_barrel')
    s(47, 1, 30, 'tv@w'); 
    for z in (29, 30, 31): s(44, 1, z, 'bingo_regular@e' if z != 30 else 'armchair@e')
    s(44, 1, 35, 'wood_slab'); s(43, 1, 36, None); s(46, 1, 35, 'red_wool_chair'); s(47, 1, 37, 'files'); s(46, 1, 37, 'files'); s(47, 1, 34, None)
    s(17, 1, 27, 'walker'); s(18, 1, 33, 'wheelchair'); s(38, 1, 29, 'wheelchair@w'); m.wanderer(39, 1, 23); s(38, 1, 14, 'trolley'); m.wanderer(16, 1, 21); m.wanderer(39, 1, 34, True)
    # garden: jeu de boules, benches, a fountain with dentures
    f(27, 29, 0, 0, 23, 46, 'gravel'); f(20, 36, 0, 0, 36, 36, 'gravel')
    for x in range(25, 32):
        for z in range(27, 34):
            q = math.hypot(x-28, z-30)
            if q < 3.4: s(x, 0, z, 'water'); s(x, 1, z, 'pale_slab' if q > 2.3 else None)
            elif q < 4.5: s(x, 0, z, 'gravel')
    f(24, 32, 0, 0, 25, 26, 'gravel'); f(24, 24, 0, 0, 26, 34, 'gravel'); f(32, 32, 0, 0, 26, 34, 'gravel'); f(24, 32, 0, 0, 34, 34, 'gravel')
    s(28, 0, 30, 'polished_diorite'); s(28, 1, 30, 'dentures')
    s(21, 1, 26, 'waiting_room_bench'); s(22, 1, 26, 'waiting_patient'); s(34, 1, 26, 'waiting_patient'); s(35, 1, 26, 'waiting_room_bench')
    f(20, 22, 0, 0, 29, 34, 'sand'); s(21, 1, 30, 'boules'); s(21, 1, 33, 'boules'); s(22, 1, 32, 'armchair@w'); s(34, 1, 31, 'walker'); s(35, 1, 33, 'dead_bush'); m.sign(24, 2, 43, '', 'AVONDROOD', 'Visiting hours:', '14:00 to 14:05'); m.sign(30, 2, 23, '', 'BINGO', 'every Thursday', 'since Thursday')
    f(24, 24, 1, 3, 42, 42, 'dark_oak_log'); f(32, 32, 1, 3, 42, 42, 'dark_oak_log'); f(24, 32, 4, 5, 42, 42, 'dark_oak_planks')
    for x in list(range(2, 24))+list(range(33, 55)):
        if R.random() < .88: s(x, 1, 42, 'hedge'); 
    for i in range(330):
        x, z = R.randrange(57), R.randrange(47)
        if not m.g(x, 1, z) and m.g(x, 0, z) == 'grass_block': s(x, 1, z, ['short_grass']*5+['fern', 'poppy'])
    for x, z, h in ((3, 6, 7), (53, 12, 8), (3, 28, 6), (53, 33, 7), (12, 3, 7), (46, 3, 6), (10, 44, 6)): tree(m, x, z, h, *(('spruce_leaves', 'spruce_log') if (x+z) % 2 else ()))
    m.text(28.5, 4.6, 43.08, 3, 'AVONDROOD', '#ffd9a0'); m.text(28.5, 3.25, 6.08, 2.4, 'B  I  N  G  O', '#ffd24a')
    m.check((28, 1, 44), SOFT, {'hall': (28, 1, 15), 'stage': (28, 2, 7), 'west room 1': (12, 1, 12), 'west room 3': (12, 1, 24), 'west room 5': (12, 1, 36), 'kitchen': (45, 1, 12), 'salon': (44, 1, 18), 'pills': (45, 1, 24), 'tv': (45, 1, 30), 'director crate': (46, 1, 34), 'garden bench': (21, 1, 27)})
    return m

# ================================================================ 3. Wachtzaal in the End
def wachtzaal():
    m = Model('wachtzaal', 67, 41, -16, 11); s, f, R = m.set, m.fill, m.R
    CX, CZ = 33, 19
    for x in range(m.W):
        for z in range(m.D):
            q = math.hypot((x-CX)/31, (z-CZ)/18)+.05*math.sin(x*.7)*math.cos(z*.9)
            if q > 1: continue
            depth = int((1-q*q)*13+1.5*math.sin(x*.5+z*.3)+R.random()*1.3)
            for y in range(max(m.Y0, -depth), 1): s(x, y, z, 'end_stone')
    X0, X1, Z0, Z1 = 8, 58, 9, 25
    f(X0-1, X1+1, 0, 0, Z0-1, Z1+3, 'polished_diorite')
    f(X0, X1, 0, 0, Z0, Z1, 'end_floor'); m.walls(X0, X1, 1, 6, Z0, Z1, 'white_concrete'); f(X0-1, X1+1, 7, 7, Z0-1, Z1+1, 'light_gray_concrete'); m.walls(X0-1, X1+1, 8, 8, Z0-1, Z1+1, 'purpur')
    f(X0, X0, 1, 5, 14, 25, 'white_concrete')
    for x in range(X0+2, X1-1):                                     # glass front with purple posts
        if (x-X0) % 5: f(x, x, 1, 5, Z1, Z1, 'glass_pane')
        else: f(x, x, 1, 6, Z1, Z1, 'purpur')
    for x in range(X0+4, X1-2, 6): f(x, x+2, 6, 6, 15, 15, 'tl_lamp_on'); f(x, x+2, 6, 6, 20, 20, 'tl_lamp_on')
    # main door in the front
    f(32, 34, 1, 3, Z1, Z1, None); f(32, 34, 4, 5, Z1, Z1, 'glass_pane'); s(32, 1, Z1, 'door_glass'); s(32, 2, Z1, 'door_glass'); s(34, 1, Z1, 'door_glass'); s(34, 2, Z1, 'door_glass')
    # the two ends: doors that lead back to each other
    for x, b in ((X0, X0-1), (X1, X1+1)): f(x, x, 1, 5, 16, 21, 'purpur'); f(b, b, 1, 5, 16, 21, 'purpur'); f(x, x, 1, 4, 17, 20, 'purple_door@e')
    # counters along the back wall, z 9..13
    f(X0+1, X1-1, 1, 5, 13, 13, 'white_terracotta'); f(X0+1, X1-1, 6, 6, 13, 13, 'purpur')
    for k, x in enumerate((14, 22, 33, 43, 51)):
        f(x-1, x+1, 1, 1, 13, 13, 'counter_block'); f(x-1, x+1, 2, 3, 13, 13, 'shutter' if k != 2 else None)
        if k == 2: f(x-1, x+1, 3, 3, 13, 13, 'glass_pane')
        k % 2 or s(x+2, 3, 14, 'wall_clock')
    f(29, 29, 1, 5, 10, 12, 'white_terracotta'); f(37, 37, 1, 5, 10, 12, 'white_terracotta')
    f(36, 36, 1, 2, 13, 13, None); s(36, 1, 13, 'counter_door'); s(36, 2, 13, 'counter_door')
    s(33, 1, 11, 'red_wool_chair'); s(34, 1, 12, 'coffee_cold'); s(30, 1, 10, 'files'); s(32, 1, 10, 'files'); s(30, 2, 10, 'files'); s(33, 6, 11, 'tl_lamp_on')
    for x in (11, 17, 25, 41, 47, 54): f(x, x, 1, R.randint(1, 3), 11, 11, 'files')
    # benches: rows with an aisle, everybody has a ticket
    for x in range(12, 56, 3):
        if 29 <= x <= 37: continue
        for z in (17, 18, 21, 22):
            r = R.random(); s(x, 1, z, ('waiting_patient' if r < .3 else 'waiting_room_bench')+'@e')
    s(31, 1, 23, 'ticket_machine'); s(35, 1, 23, 'ticket_machine')
    for x, z in ((26, 16), (27, 16), (28, 16), (29, 16), (38, 16), (39, 16), (40, 16)): s(x, 1, z, 'queue_post')
    f(31, 35, 5, 5, 16, 16, 'black_concrete')
    for x in (10, 56): s(x, 1, 23, 'vending_machine@n'); s(x, 1, 15, 'potted_dead_bush')
    s(20, 1, 24, 'magazine'); s(45, 1, 24, 'magazine'); s(24, 1, 15, 'papers'); s(48, 1, 19, 'papers'); s(33, 1, 19, 'papers'); s(53, 1, 24, 'suitcase')
    for n, x, z in ((3, 20, 19), (7, 44, 16), (9, 29, 20), (13, 52, 19)): m.enderman(n, x, 1, z)
    # outside: bus stop that has been waiting too, chorus trees, a cut-off footpath
    for z in range(27, 37): 
        for x in (32, 33, 34): 
            if m.g(x, 0, z): s(x, 0, z, 'polished_diorite')
    for z in range(37, 41, 2): s(33, 0, z, 'polished_diorite')
    f(42, 46, 3, 3, 30, 31, 'glass_pane'); f(42, 46, 1, 2, 30, 30, 'glass_pane'); s(43, 1, 31, 'waiting_room_bench'); s(44, 1, 31, 'waiting_patient'); s(45, 1, 31, 'waiting_room_bench'); s(48, 1, 31, 'bus_sign'); s(48, 2, 31, 'bus_sign_top')
    def chorus(x, z, h):
        if not m.g(x, 0, z): return
        f(x, x, 1, h, z, z, 'chorus'); s(x, h+1, z, 'chorus_flower')
        for y, a, b in ((h-1, 1, 0), (h-2, 0, -1), (h-1, -1, 0)):
            if y > 1: s(x+a, y, z+b, 'chorus'); s(x+a, y+1, z+b, 'chorus'); s(x+a, y+2, z+b, 'chorus_flower')
    for x, z, h in ((20, 31, 6), (24, 33, 4), (53, 29, 7), (14, 29, 5), (28, 5, 5), (45, 5, 6), (4, 17, 5), (62, 20, 6)): chorus(x, z, h)
    m.text(33.5, 5.9, 26.08, 2.6, 'WACHTZAAL', '#5a2f8a')
    m.check((33, 1, 28), SOFT, {'hall west': (13, 1, 19), 'hall east': (54, 1, 19), 'west door': (9, 1, 18), 'east door': (57, 1, 18), 'ticket': (31, 1, 22), 'back office': (35, 1, 11), 'crate': (32, 1, 11), 'bus stop': (44, 1, 32)})
    return m

FACING = {'': 'south', 's': 'south', 'n': 'north', 'e': 'east', 'w': 'west'}
OPPOSITE = {'': 'north', 'n': 'south', 'e': 'west', 'w': 'east'}
front = lambda block, more='': lambda d: f'{block}[facing={FACING[d]}{more}]'            # d: where its front looks
stairs = lambda block: lambda d: f'{block}[facing={OPPOSITE[d]}]'                        # d: the side you sit on or walk up from
STATES = {
    'asphalt': 'gray_concrete', 'banister': 'spruce_fence', 'barrel': 'barrel[facing=up]', 'loot_barrel': 'barrel[facing=up]', 'bath_a': 'polished_diorite_stairs[facing=north]', 'bath_b': 'polished_diorite_stairs[facing=south]',
    'bike': lambda d: f'grindstone[face=floor,facing={FACING[d]}]', 'bingo_board': 'black_concrete', 'bingo_table': 'birch_slab[type=top]', 'birch_leaves': 'birch_leaves[persistent=true]', 'boules': 'stone_button[face=floor]',
    'bricks_yellow': 'end_stone_bricks', 'bricks_yellow_dark': 'sandstone', 'bus_sign': 'spruce_fence', 'bus_sign_top': 'yellow_concrete', 'chair': stairs('spruce_stairs'), 'chorus': 'chorus_plant', 'chorus_flower': 'chorus_flower[age=5]',
    'closet': front('birch_shelf'), 'coffee_cold': 'flower_pot', 'counter': 'polished_andesite', 'counter_block': 'polished_andesite', 'crate_beer': front('hospimc:beer_crate'), 'curtain': 'red_wool', 'dark_bricks': 'terracotta',
    'dentures': 'pointed_dripstone[vertical_direction=up,thickness=tip]', 'end_floor': 'hospimc:white_linoleum', 'files': front('chiseled_bookshelf'), 'fireplace': front('furnace', ',lit=false'),
    'fridge': 'white_concrete', 'fridge_top': 'white_concrete', 'hairdryer': front('hospimc:armchair'), 'hedge': 'oak_leaves[persistent=true]', 'iv_pole': 'hospimc:iv_pole[half=lower]', 'iv_pole_top': 'hospimc:iv_pole[half=upper]',
    'kot_table': 'oak_slab[type=top]', 'lantern_h': 'lantern[hanging=true]', 'magazine': 'white_carpet', 'mattress': 'light_gray_carpet', 'medicine_cabinet': 'birch_shelf[facing=west]', 'microphone': 'spruce_fence', 'mint_concrete': 'warped_planks',
    'mint_linoleum': 'hospimc:mint_linoleum', 'mirror': 'light_blue_stained_glass', 'mirrorball': 'lantern[hanging=true]', 'money_shelf': front('spruce_shelf'), 'nightstand': 'birch_slab[type=top]', 'organ': 'note_block',
    'pale_slab': 'polished_diorite_slab', 'papers': 'white_carpet', 'pile_books': 'chiseled_bookshelf[facing=south]', 'pillbox': 'flower_pot', 'pizza': front('hospimc:pizza_box'), 'pizza_block': 'stripped_oak_wood', 'puddle': 'light_blue_carpet',
    'purpur': 'purpur_block', 'queue_post': 'spruce_fence', 'red_wool_chair': front('hospimc:armchair'), 'roof_dark': 'deepslate_tiles', 'shutter': front('hospimc:roller_shutter', ',open=false'),
    'shutter_open': front('hospimc:roller_shutter', ',open=true'), 'sofa': stairs('mangrove_stairs'), 'soup': 'decorated_pot', 'speaker': 'note_block', 'spruce_leaves': 'spruce_leaves[persistent=true]', 'spruce_stairs': 'spruce_stairs[facing=north]',
    'stairs_kot': stairs('spruce_stairs'), 'stove_s': front('smoker', ',lit=false'), 'suitcase': 'brown_glazed_terracotta', 'tl_lamp_on': 'hospimc:tl_lamp[axis=x,lit=true]', 'tl_lamp_off': 'hospimc:tl_lamp[axis=x,lit=false]', 'toilet': stairs('polished_diorite_stairs'),
    'trash': 'black_wool', 'trolley': 'smooth_stone_slab[type=top]', 'tv': front('black_glazed_terracotta'), 'waiting_room_bench': front('hospimc:old_bench'), 'walker': front('hospimc:rollator'), 'wall_bells': front('hospimc:kot_bells'),
    'wall_towel': 'light_blue_wall_banner[facing=south]', 'wallpaper_pink': 'pink_terracotta', 'wallpaper_yellow': 'yellow_terracotta', 'white_linoleum': 'hospimc:white_linoleum', 'wood_slab': 'spruce_slab[type=top]',
    'counter_door': front('hospimc:counter_door', ',open=false'), 'wall_clock': front('hospimc:wall_clock', ',inverted=false'),
    **{n: front('hospimc:' + n) for n in ('armchair', 'bingo_drum', 'bingo_regular', 'deposit_box', 'dirty_dishes', 'prize_table', 'purple_door', 'ticket_machine', 'vending_machine', 'waiting_patient', 'wheelchair')},
}
THROUGH = ('red_carpet', 'puddle', 'tl_lamp', 'papers', 'magazine', 'door_', 'short_grass', 'fern', 'dead_bush', 'cobweb', 'mirrorball', 'wall_', 'spruce_wall_sign', 'purple_door', 'poppy', 'lantern', 'shutter_open', 'counter_door', 'mattress')
SOFT = lambda b: b is None or b.startswith(THROUGH)

# ---- loot: below a call's building, and LootHooks adds a bit of medical loot to every chest
FOOD = {'bread': (8, 1, 3), 'baked_potato': (8, 1, 4), 'hospimc:coffee': (10, 1, 3)}
LOOT = {   # item: (weight, fewest, most); rolls
    'studentenkot': (FOOD | {'cooked_beef': (4, 1, 2), 'rotten_flesh': (8, 1, 4), 'glass_bottle': (8, 1, 6), 'hospimc:ects': (6, 1, 2), 'hospimc:dafalgan': (6, 1, 2), 'hospimc:klikpen': (1, 1, 1), 'iron_ingot': (3, 1, 2)}, (2, 4)),
    'studentenkot_deposit': (FOOD | {'emerald': (6, 1, 3), 'gold_ingot': (4, 1, 3), 'iron_ingot': (6, 1, 4), 'hospimc:ects': (8, 1, 3), 'hospimc:textbook': (5, 1, 1), 'hospimc:koffiekaart': (2, 1, 1), 'hospimc:festival_wellies': (2, 1, 1), 'hospimc:fietspomp': (1, 1, 1)}, (4, 6)),
    'rusthuis': ({'hospimc:dafalgan': (8, 1, 3), 'hospimc:statines': (8, 1, 2), 'hospimc:valium': (4, 1, 1), 'hospimc:oogdruppels': (6, 1, 2), 'hospimc:lavement': (5, 1, 1), 'mushroom_stew': (4, 1, 1), 'cookie': (8, 2, 6), 'hospimc:coffee': (6, 1, 2), 'hospimc:steunkousen': (1, 1, 1), 'iron_ingot': (3, 1, 2)}, (2, 4)),
    'rusthuis_prizes': ({'hospimc:steunkousen': (4, 1, 1), 'hospimc:heupbeschermer': (3, 1, 1), 'hospimc:badeendje': (3, 1, 1), 'hospimc:statines': (8, 1, 3), 'hospimc:pill_strip': (8, 1, 3), 'hospimc:textbook': (6, 1, 2), 'emerald': (6, 1, 4), 'gold_ingot': (6, 1, 4), 'golden_apple': (2, 1, 1), 'cake': (3, 1, 1), 'cooked_porkchop': (8, 2, 5)}, (4, 7)),
    'wachtzaal': ({'hospimc:ects': (8, 1, 4), 'hospimc:textbook': (6, 1, 2), 'hospimc:coffee': (8, 1, 3), 'hospimc:xanax': (5, 1, 1), 'ender_pearl': (8, 1, 4), 'gold_ingot': (6, 2, 5), 'diamond': (2, 1, 2), 'hospimc:patient_file': (3, 1, 1), 'paper': (8, 4, 16)}, (5, 7)),
}
BIOMES = {'studentenkot': ['plains', 'sunflower_plains', 'forest', 'flower_forest', 'dappled_forest', 'savanna', 'savanna_plateau'],
          'rusthuis': ['#minecraft:is_taiga', 'birch_forest', 'old_growth_birch_forest', 'meadow', 'cherry_grove'], 'wachtzaal': ['small_end_islands', 'end_barrens', 'end_midlands']}

if __name__ == '__main__':
    mc = lambda i: i if ':' in i else 'minecraft:' + i
    for make in (kot, rusthuis, wachtzaal):
        m = make()
        for (x, y, z), b in list(m.B.items()):
            if b == 'iv_pole': m.B[x, y+1, z] = 'iv_pole_top'
        air = lambda x, y, z: m.id != 'wachtzaal' and (y > 0 or m.id == 'studentenkot' and 8 <= x <= 20 and 7 <= z <= 18)
        save(m.id, (m.W, m.D, m.Y0, m.Y1), m.B, m.state, air, m.entities, m.data)
        write(f'tags/worldgen/biome/has_structure/{m.id}', {'values': [b if b[0] == '#' else mc(b) for b in BIOMES[m.id]]})
        write(f'worldgen/structure/{m.id}', {'type': 'hospimc:place', 'biomes': f'#hospimc:has_structure/{m.id}', 'place': m.id, 'spawn_overrides': {'monster': {'bounding_box': 'full', 'spawns': []}},
            'step': 'surface_structures', 'terrain_adaptation': 'none' if m.id == 'wachtzaal' else 'beard_thin'})
    for name, (items, (lo, hi)) in LOOT.items():
        entries = [{'type': 'minecraft:item', 'name': mc(i), 'weight': w} | ({'modifier': {'type': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': a, 'max': b}}} if b > 1 else {}) for i, (w, a, b) in items.items()]
        write(f'loot_table/chests/{name}', {'type': 'minecraft:chest', 'pools': [{'rolls': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}, 'entries': entries}], 'random_sequence': f'hospimc:chests/{name}'})
    # how often: PlaceStructure also stays away from everything else of the mod and from villages
    spread = lambda salt, spacing, separation, *names: {'placement': {'type': 'minecraft:random_spread', 'salt': salt, 'spacing': spacing, 'separation': separation}, 'structures': [{'structure': f'hospimc:{n}', 'weight': 1} for n in names]}
    write('worldgen/structure_set/explorable', spread(27122026, 22, 9, 'studentenkot', 'rusthuis'))
    write('worldgen/structure_set/wachtzaal', spread(98214, 24, 8, 'wachtzaal'))
