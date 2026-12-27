"""Builds the MS Norovirus, the structure of the Infectieziekten call, and writes data/hospimc/structure/ms_norovirus.nbt.
Usage: python3 tools/ms_norovirus.py      (x = stern-bow, y = up, z = port-starboard, the waterline is y 0)

It also checks that a player can walk to every step of the raid. The game finds the blocks that matter (hand gel, tape, buffets, cabins,
horn) back by their kind, see world/Ferry.java; the pool, the crate and the top of the stairs have a fixed spot there."""
import math, random
from site_file import Drawing, bed, line, save, text
R = random.Random(1602)
W, D, Y0, Y1 = 94, 41, -5, 27
C = 20                                                   # centre line
draw = Drawing(W, D, Y0, Y1)
B, s, g, fill = draw.B, draw.s, draw.g, draw.fill

# ---- hull: straight sides, round stern, flared bow
def hull(x, y, z):
    tip = 88-(5-y)*.9
    if x < 6 or x > tip: return False
    half = 8.3 if y > -4 else 7.3
    if x > 64: half *= max(0, 1-((x-64)/(tip-64+.6))**2.2)**.62
    if x < 9: half -= (9-x)*.7
    return abs(z-C) <= half
def shell(x, y, z): return hull(x, y, z) and not all(hull(x+a, y, z+b) for a, b in ((1,0),(-1,0),(0,1),(0,-1)))
for x in range(W):
    for z in range(D):
        for y in range(-5, 6):
            if not hull(x, y, z): continue
            if y == 5: s(x, y, z, 'white_concrete' if shell(x, y, z) else 'spruce_planks')
            elif shell(x, y, z): s(x, y, z, 'red_concrete' if y <= -1 else 'orange_concrete' if y == 4 else 'blue_concrete')
            elif y < 0: s(x, y, z, 'gray_concrete')
            elif y == 0: s(x, y, z, 'gray_linoleum')
        if shell(x, 5, z) and (x > 66 or x < 14): s(x, 6, z, 'iron_bars')
for x in range(12, 64, 4):                               # portholes, and what comes out of them
    for z in (C-8, C+8):
        s(x, 2, z, 'glass_pane')
        if R.random() < .45: s(x, 1, z, 'lime_concrete')
# stern ramp, down on the water
fill(5, 7, 1, 4, C-4, C+4, None); fill(1, 7, 0, 0, C-4, C+4, 'gray_concrete')
for x in range(2, 8, 2): s(x, 0, C, 'yellow_concrete')

# ---- superstructure
def block(x0, x1, y0, half, floor, wall='white_concrete'):
    """walls y0+1..y0+3 around a deck, with the next deck's floor on top at y0+4"""
    for x in range(x0, x1+1):
        for z in range(C-half, C+half+1):
            e = x in (x0, x1) or abs(z-C) == half
            corner = x in (x0, x1) and abs(z-C) == half
            s(x, y0, z, floor)
            for y in range(y0+1, y0+4):
                s(x, y, z, None if corner else ('glass_pane' if y == y0+2 and (x+z) % 4 else wall) if e else None)
            s(x, y0+4, z, 'white_concrete' if e else 'spruce_planks')
block(14, 65, 5, 7, 'white_linoleum')
block(15, 63, 9, 7, 'light_blue_linoleum')
fill(14, 65, 13, 13, C-8, C+8, 'spruce_planks')
for x in range(14, 66):
    for z in (C-8, C+8): s(x, 13, z, 'white_concrete'); s(x, 14, z, 'iron_bars')
for z in range(C-8, C+9): s(14, 14, z, 'iron_bars')
block(54, 64, 13, 5, 'gray_linoleum')
for z in range(C-4, C+5): s(64, 15, z, 'glass_pane'); s(64, 16, z, 'white_concrete')
for z in list(range(C-8, C-5))+list(range(C+6, C+9)):    # bridge wings
    for x in (61, 62, 63): s(x, 13, z, 'white_concrete')

# ---- stairs, one lane per flight
def flight(fy, rise, zs, x0):
    for i in range(rise):
        for z in zs:
            s(x0+i, fy+rise, z, None)
            for y in range(fy+1, fy+rise+1): s(x0+i, y, z, None)
        for z in zs:
            s(x0+i, fy+1+i, z, 'stairs_e')
            for y in range(fy+1, fy+1+i): s(x0+i, y, z, 'white_concrete')
flight(0, 5, (C-4, C-3), 40); flight(5, 4, (C+3, C+4), 40); flight(9, 4, (C-4, C-3), 40)
for x in range(39, 44):
    for y, zs in ((6, (C-5, C-2)), (10, (C+2, C+5)), (14, (C-5, C-2))):
        for z in zs: s(x, y, z, 'iron_bars')

# ---- car deck: the 1602 to Dover, never unloaded
def car(x, z, c):
    fill(x, x+4, 1, 1, z, z+1, c); fill(x+1, x+3, 2, 2, z, z+1, 'glass_pane'); fill(x+1, x+3, 3, 3, z, z+1, c+'_roof')
cols = ['red_concrete', 'white_concrete', 'light_gray_concrete', 'yellow_concrete', 'blue_concrete', 'gray_concrete']
for x in (14, 21, 28, 47, 54, 61):
    for z in (C-6, C-2, C+2, C+5):
        if R.random() < .72 and hull(x+5, 1, z+2) and hull(x+5, 1, z-1): car(x, z, R.choice(cols))
fill(33, 39, 1, 3, C+1, C+3, 'white_concrete'); fill(33, 38, 2, 2, C+3, C+3, 'red_concrete'); fill(33, 38, 2, 2, C+1, C+1, 'red_concrete'); fill(38, 39, 2, 2, C+1, C+3, 'glass_pane'); s(39, 3, C+1, None); s(39, 3, C+2, None); s(39, 3, C+3, None); s(37, 4, C+2, 'soul_lantern')
for x, z in ((12, C-5), (45, C+6), (70, C)): s(x, 1, z, 'barrel')
s(62, 1, C-3, 'loot_barrel')
for x in (12, 24, 36, 48, 60, 70): s(x, 4, C, 'tl_lamp_on' if x in (12, 36, 48, 70) else 'tl_lamp_off')

# ---- deck 1 (y 5): lobby, galley, stairs, the buffet
def wallx(x, y0, half, doors):
    for z in range(C-half+1, C+half):
        for y in range(y0+1, y0+4): s(x, y, z, None if z in doors and y < y0+3 else 'mint_linoleum' if y == y0+1 else 'white_terracotta')
mid = (C-1, C, C+1)
wallx(55, 5, 7, mid); wallx(47, 5, 7, mid); wallx(38, 5, 7, (C-2, C-1, C, C+1, C+2))
for y in (6, 7):                                         # nobody gets to the food or the cabins with dirty hands
    for z in range(C-2, C+3): s(38, y, z, 'tape_w')
    for z in (C+3, C+4): s(39, y, z, 'tape_w')
fill(65, 65, 6, 7, C-1, C+1, None)                       # from the helideck into the lobby
for z in (C-5, C-4, C-3): s(60, 6, z, 'dark_oak_top_slab')
for z in (C-2, C+2): s(63, 6, z, 'hand_gel_e')
s(46, 6, C+3, 'hand_gel_w'); s(46, 6, C-3, 'hand_gel_w')
for z in (C+4, C+5): s(58, 6, z, 'chair_w'); s(61, 6, z, 'chair_e')
s(58, 6, C-5, 'passenger_s'); s(64, 6, C-6, 'potted_dead_bush'); s(64, 6, C+6, 'potted_dead_bush')
for x in (57, 61): s(x, 8, C, 'tl_lamp_on')
for x in range(48, 55):                                  # galley: along both walls, a corridor in between
    s(x, 6, C-6, 'furnace[facing=south]' if x % 2 else 'smoker[facing=south]'); s(x, 6, C+6, 'dark_oak_top_slab' if x % 3 else 'barrel')
for x in (50, 51, 52): s(x, 6, C-3, 'soup'); s(x, 6, C+3, 'dark_oak_top_slab')
s(49, 6, C+6, 'loot_barrel')
s(51, 8, C, 'tl_lamp_off'); s(43, 8, C, 'tl_lamp_on')
for x in (18, 24, 30):                                   # three buffets
    for z in range(C-2, C+3): s(x, 6, z, 'buffet_w'); s(x+1, 6, z, 'buffet_e')
for x in (17, 21, 27, 33, 36):
    for z in (C-5, C+5):
        s(x, 6, z, 'table'); s(x+1, 6, z, 'passenger_w' if R.random() < .75 else 'chair_e')
        if R.random() < .5: s(x-1, 6, z, 'chair_w')
for i in range(34):
    x, z = R.randint(15, 37), R.randint(C-6, C+6)
    if not g(x, 6, z): s(x, 6, z, 'lime_carpet')
for x in (17, 22, 28, 34): s(x, 8, C+3, 'tl_lamp_on' if R.random() < .7 else 'tl_lamp_off'); s(x, 8, C-3, 'tl_lamp_on')

# ---- deck 2 (y 9): fourteen cabins; the game picks Patient Zero's
CABINS = [(x0, side) for x0 in (16, 21, 26, 31, 48, 53, 58) for side in (-1, 1)]
for nr, (x0, side) in enumerate(CABINS, 1):
    wz, look = C+side*2, 'n' if side > 0 else 's'        # the corridor side
    for x in range(x0-1, x0+5):
        for y in (10, 11, 12): s(x, y, wz, 'white_terracotta' if y > 10 else 'mint_linoleum')
    for z in range(3, 7):
        for x in (x0-1, x0+4):
            for y in (10, 11, 12): s(x, y, C+side*z, 'white_terracotta')
    s(x0+1, 10, wz, 'cabin_door_'+look); s(x0+1, 11, wz, 'cabin_door_'+look)
    s(x0+2, 11, wz-side, f'chart_{look}')
    bed(x0+3, 10, C+side*6, 'south' if side > 0 else 'north', draw)
    s(x0, 10, C+side*6, 'toilet_'+('n' if side > 0 else 's'))
    if R.random() < .6: s(x0+1, 10, C+side*4, 'lime_carpet')
    s(x0+1, 12, C+side*5, 'tl_lamp_on' if nr % 3 else 'tl_lamp_off')
fill(15, 15, 10, 12, C-1, C+1, 'glass_pane')
for x in (18, 28, 43, 50, 60): s(x, 12, C, 'tl_lamp_on' if x != 28 else 'tl_lamp_off')
for x in range(16, 63):
    if x < 39 or x > 46: s(x, 10, C, 'red_carpet')

# ---- sun deck (y 13): pool, bar, funnel
for x in range(20, 32):
    for z in range(C-4, C+5):
        if x in (20, 31) or abs(z-C) == 4: s(x, 14, z, 'white_concrete')
        else: s(x, 14, z, 'water'); s(x, 13, z, 'lime_concrete')
for x in (19, 32):
    for z in (C-1, C, C+1): s(x, 14, z, 'stone_brick_slab')
for x in range(17, 38, 3):
    for z in (C-6, C+6): s(x, 14, z, 'deckchair_'+('s' if z < C else 'n'))
for z in range(C-2, C+3): s(38, 14, z, 'dark_oak_planks')   # the pool bar, now the soup counter
s(38, 15, C-1, 'soup')
fill(46, 51, 14, 25, C-3, C+3, 'orange_concrete'); fill(47, 50, 14, 25, C-2, C+2, None); fill(46, 51, 23, 25, C-3, C+3, 'gray_concrete'); fill(47, 50, 25, 25, C-2, C+2, 'black_concrete')
s(48, 26, C, 'campfire'); s(49, 26, C, 'campfire')
VIRUS = ['.#...#', '..###.', '#####.', '.#####', '.###..', '#...#.']
for r, row in enumerate(VIRUS):
    for c, ch in enumerate(row):
        if ch == '#':
            for z in (C-3, C+3): s(46+c, 22-r, z, 'lime_concrete')
# bridge
fill(54, 54, 14, 15, C-1, C+1, None)
for z in range(C-3, C+4): s(63, 14, z, 'smooth_stone')
s(63, 14, C, 'ship_horn_w'); s(61, 14, C+2, 'chair_w'); s(59, 16, C, 'tl_lamp_on')
s(56, 14, C-4, 'loot_barrel'); s(57, 14, C-4, 'bookshelf')
fill(58, 58, 18, 26, C, C, 'iron_bars')
for y in range(22, 26):                                  # quarantine flag: quarters of yellow and black
    for x in range(52, 58): s(x, y, C, 'yellow_concrete' if (y > 23) == (x < 55) else 'black_concrete')
for x in (56, 62): s(x, 18, C-4, 'lantern'); s(x, 18, C+4, 'lantern')
# lifeboats along both sides
for x0 in (18, 27, 48, 57):
    for sd in (-1, 1):
        for x in range(x0, x0+6):
            s(x, 10, C+sd*9, 'orange_concrete'); s(x, 11, C+sd*9, 'orange_concrete' if 0 < x-x0 < 5 else None)
            if 0 < x-x0 < 5: s(x, 10, C+sd*8, 'orange_concrete')
        for x in (x0+1, x0+4): s(x, 12, C+sd*9, 'iron_bars'); s(x, 12, C+sd*8, 'iron_bars')
# helideck on the bow
for x in range(66, 79):
    for z in range(C-6, C+7):
        d = math.hypot(x-72, z-C)
        if d <= 6.3 and hull(x, 5, z) and not shell(x, 5, z): s(x, 5, z, 'yellow_concrete' if d > 5.1 else 'green_concrete')
for x in (70, 71, 72, 73, 74): s(x, 5, C-2, 'white_concrete'); s(x, 5, C+2, 'white_concrete')
for z in (C-1, C, C+1): s(72, 5, z, 'white_concrete')
fill(84, 84, 6, 11, C, C, 'iron_bars'); s(84, 12, C, 'lantern'); s(82, 6, C, 'barrel')
for x in (67, 77): s(x, 6, C-5 if x == 67 else C-4, 'soul_lantern'); s(x, 6, C+5 if x == 67 else C+4, 'soul_lantern')
# green trails down the white walls
for i in range(34):
    x, y, sd = R.randint(16, 64), R.choice([7, 8, 11]), R.choice([-1, 1])
    if g(x, y, C+sd*7) == 'white_concrete': s(x, y, C+sd*7, 'lime_concrete')

# ---- names here -> blocks in the game (nothing worth demolishing the ship for)
SIDE = {'n': 'north', 's': 'south', 'w': 'west', 'e': 'east'}
STATES = {
    'tl_lamp_on': 'hospimc:tl_lamp[axis=x,lit=true]', 'tl_lamp_off': 'hospimc:tl_lamp[axis=x,lit=false]', 'dark_oak_top_slab': 'dark_oak_slab[type=top]', 'table': 'birch_slab[type=top]',
    'barrel': 'barrel[facing=up]', 'loot_barrel': 'barrel[facing=up]', 'campfire': 'campfire[lit=true]', 'soup': 'lime_terracotta', 'stairs_e': 'hospimc:white_linoleum_stairs[facing=east]',
    'red_concrete_roof': 'mangrove_slab', 'white_concrete_roof': 'diorite_slab', 'light_gray_concrete_roof': 'andesite_slab', 'yellow_concrete_roof': 'bamboo_slab',
    'blue_concrete_roof': 'warped_slab', 'gray_concrete_roof': 'deepslate_tile_slab', 'bookshelf': 'chiseled_bookshelf[facing=south]',
}
for c in ('white', 'mint', 'light_blue', 'gray'): STATES[c + '_linoleum'] = f'hospimc:{c}_linoleum'
OPP = {'n': 's', 's': 'n', 'w': 'e', 'e': 'w'}
for k, v in SIDE.items():
    STATES |= {f'tape_{k}': f'hospimc:quarantine_tape[facing={v},open=true]', f'hand_gel_{k}': f'hospimc:hand_gel[facing={v}]', f'buffet_{k}': f'hospimc:buffet[facing={v}]',
               f'cabin_door_{k}': f'hospimc:cabin_door[facing={v},open=false]', f'chart_{k}': f'hospimc:bristol_chart[facing={v},type=4]', f'passenger_{k}': f'hospimc:waiting_patient[facing={v}]',
               f'ship_horn_{k}': f'hospimc:ship_horn[facing={v}]', f'chair_{k}': f'birch_stairs[facing={v}]', f'deckchair_{k}': f'oak_stairs[facing={v}]', f'toilet_{k}': f'diorite_stairs[facing={SIDE[OPP[k]]}]'}
SOFT = {'red_carpet', 'lime_carpet', 'tl_lamp_on', 'tl_lamp_off', 'water'} | {k for k in STATES if k.startswith(('tape_', 'cabin_door_', 'chart_'))}
JOINS = {'iron_bars', 'glass_pane'}
THIN = JOINS | SOFT | {k for k, v in STATES.items() if v.startswith('hospimc:') and 'linoleum' not in v or '_stairs' in v or '_slab' in v} | {'lantern', 'soul_lantern', 'campfire', 'potted_dead_bush', 'stone_brick_slab'}
def state(x, y, z):
    b = B[x, y, z]
    return b + draw.joined(x, y, z, JOINS, THIN) if b in JOINS else STATES.get(b, b)

# The rooms and the air over the decks are written as air: no iceberg on the dance floor.
def is_air(x, y, z): return y > 0 and hull(x, min(y, 5), z) or y > 0 and 1 <= x <= 7 and abs(z-C) <= 4 and y < 5

SHIP = [line('MS NOROVIRUS', '#ffffff', bold=True)]
ENTITIES = [text(42, 2.2, C+9.08, 5., SHIP, Y0), text(42, 2.2, C-8.08, 5., SHIP, Y0, yaw=180.),
            text(66.08, 8.1, C+4.5, 1.1, [line('QUARANTINE\n', '#111111', bold=True), line('Day 14 of 14\n', '#333333'), line('(since 2015)', '#b02020')], Y0, background=-1525698, yaw=270.),
            text(56.08, 7.6, C+4, .9, [line('WASH YOUR HANDS\n', '#1b5fa8', bold=True), line('All of you. The captain is watching.', '#444444')], Y0, background=-1, yaw=270.),
            text(38.92+.16, 8.35, C, .8, [line('BUFFET\n', '#1f8a3b', bold=True), line('all you can eat, some of it twice', '#444444')], Y0, background=-1, yaw=270.)]

if __name__ == '__main__':
    places = {'hand gel': (62, 6, 18), 'gel by the stairs': (45, 6, 23), 'buffets': (22, 6, C), 'pool bar': (36, 14, C), 'horn': (62, 14, C), 'crate': (57, 14, 24), 'car deck': (30, 1, C), 'top of the stairs': (45, 14, C-3)}
    places |= {f'cabin {i}': (x0+1, 10, C+side*4) for i, (x0, side) in enumerate(CABINS, 1)}
    for start in ((72, 6, C), (3, 1, C)): draw.check(start, SOFT, places)
    save('ms_norovirus', draw.size, B, state, is_air, ENTITIES)
