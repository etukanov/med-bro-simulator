"""Builds UHasselt, the structure of the Studentengeneeskunde call, and writes data/hospimc/structure/uhasselt.nbt.
Usage: python3 tools/uhasselt.py      (x = west-east, y = up, z = north-south, the front faces +z, the floors are at y 0, 5 and 10)

A small campus after the real one in Diepenbeek, without its logo: the glass hall, "de straat", the aula and the exam hall of the white Gebouw D
in the west, the brick Gebouw E with its agora in the east. world/UHasselt.java plays the raid. This also checks that a player can walk to
every step of it."""
import random
from site_file import Drawing, line, save, text
R = random.Random(1973)
W, D, Y0, Y1 = 83, 54, -4, 18
draw = Drawing(W, D, Y0, Y1)
B, s, g, fill = draw.B, draw.s, draw.g, draw.fill
E, SOUTH = 'light_gray_concrete', range(37, 45)

# ---- the ground: grass, with something solid under the walls
fill(0, W-1, -1, -1, 0, D-1, 'dirt'); fill(0, W-1, 0, 0, 0, D-1, 'grass_block')

# ---- outer walls, floors and roofs. (x0, z0, x1, z1): roof height, look
ZONES = [((3, 3, 25, 21), 10, 'hall'), ((25, 3, 47, 21), 10, 'hall'), ((3, 21, 51, 27), 5, 'D'), ((23, 27, 51, 38), 5, 'D'), ((3, 27, 23, 45), 10, 'glass'), ((51, 3, 80, 45), 15, 'E')]
def facade(k, y, corner, look):
    r = y % 5
    if look == 'glass': return 'gray_concrete' if corner else 'gray_stained_glass' if k % 4 == 3 or r == 0 else 'glass'
    if look == 'E': return 'mud_bricks' if corner or k % 8 in (0, 1, 5, 6, 7) else 'crimson_planks' if r in (0, 1, 4) else 'glass_pane'
    if look == 'hall': return 'white_concrete' if corner or y != 7 or k % 4 == 0 else 'gray_pane'
    return 'white_concrete' if corner or r not in (2, 3) else 'gray_concrete' if k % 7 == 0 else 'gray_pane'
FLOOR = {'glass': 'polished_andesite', 'hall': E, 'D': E, 'E': 'stone_bricks'}
def look_at(x, z): return [i for i, ((a, c, b, d), _, _) in enumerate(ZONES) if a <= x <= b and c <= z <= d]
for (x0, z0, x1, z1), top, look in ZONES:
    for x in range(x0, x1+1):
        for z in range(z0, z1+1):
            edge = x in (x0, x1) or z in (z0, z1)
            fill(x, x, Y0, -1, z, z, 'stone_bricks')
            s(x, 0, z, FLOOR[look] if not edge else 'mud_bricks' if look == 'E' else 'gray_concrete')
            for y in range(1, top):
                if not edge: s(x, y, z, None)
                elif not g(x, y, z) or look in ('E', 'glass'):
                    s(x, y, z, facade(x if z in (z0, z1) else z, y, x in (x0, x1) and z in (z0, z1), look))
            s(x, top, z, {'glass': 'gray_concrete' if edge or x % 5 == 3 else 'glass', 'E': 'mud_bricks' if edge else 'black_concrete'}.get(look, 'white_concrete' if edge else E))
            if edge: s(x, top+1, z, 'mud_bricks' if look == 'E' else 'deepslate_slab')
# where two parts touch there is a plain wall, no window
for x in range(4, 47):
    for y in range(1, 5): s(x, y, 21, 'white_concrete')
for x in range(4, 51):
    for y in range(1, 5): s(x, y, 27, 'white_concrete')
for z in range(4, 21): fill(25, 25, 1, 9, z, z, 'white_concrete')
for z in range(28, 38): fill(23, 23, 1, 4, z, z, 'white_concrete')
for z in range(21, 39): fill(51, 51, 1, 4, z, z, 'mud_bricks')
for x in range(8, 48, 6): fill(x, x+2, 5, 5, 23, 25, 'glass')                     # daylight in de straat

# ---- the front: big letters, steps, bicycles
fill(8, 18, 0, 0, 46, D-1, 'polished_andesite'); fill(12, 14, 1, 3, 45, 45, None)
for x in (11, 15): fill(x, x, 1, 4, 45, 45, 'gray_concrete')
fill(11, 15, 4, 4, 45, 47, 'gray_concrete')
for i in range(3): fill(27, 47, 1, 1+i, 42-i, 42-i, E); fill(27, 47, 1+i, 1+i, 42-i, 42-i, 'steps_n')      # the big stone steps where nobody studies
fill(27, 47, 0, 0, 39, 46, 'polished_andesite')
for x in range(20, 26, 1): s(x, 1, 48, 'iron_bars')
for x, z in ((5, 49), (29, 49), (40, 50), (58, 49), (70, 50)):
    fill(x, x, 1, 3, z, z, 'polished_blackstone_wall'); s(x, 4, z, 'lantern')

# ---- the glass hall: info desk, winter garden, the gates to de straat
for z in range(32, 39): s(18, 1, z, 'info_desk_w' if z in (34, 35, 36) else 'spruce_planks')
fill(19, 22, 1, 1, 31, 31, 'spruce_planks'); fill(19, 21, 1, 1, 39, 39, 'spruce_planks')
fill(18, 18, 4, 4, 31, 39, 'orange_concrete')
for z in (31, 39): fill(18, 18, 1, 3, z, z, 'white_concrete')
s(20, 1, 35, 'chair_w'); s(22, 1, 33, 'loot_barrel')
fill(5, 9, 0, 0, 31, 42, 'moss_block')
for x in range(5, 10):
    for z in (31, 42): s(x, 1, z, 'spruce_planks')
for z in range(31, 43): s(9, 1, z, 'spruce_planks') if z not in (36, 37) else None
for x, z in ((6, 33), (7, 40), (6, 37)): fill(x, x, 1, 3, z, z, 'oak_log'); fill(x-1, x+1, 4, 5, z-1, z+1, 'leaves'); s(x, 6, z, 'leaves')
for x, z in ((8, 34), (5, 35), (7, 36), (5, 39), (8, 41)): s(x, 1, z, R.choice(['fern', 'azure_bluet', 'cornflower']))
for z in (41, 43): s(20, 1, z, 'seat_s'); s(21, 1, z, 'seat_s')
for x in range(9, 18):                                          # only with a student card
    for y in (1, 2, 3): s(x, y, 27, 'gate_s' if x % 4 != 1 else 'gray_concrete')

# ---- de straat, from the hall to Gebouw E
for y in (1, 2, 3): fill(51, 51, y, y, 22, 26, None)
for n, (x, c) in enumerate(((19, 'blue_concrete'), (29, 'magenta_concrete'), (41, 'orange_concrete'))): fill(x, x, 1, 4, 27, 27, c)
for x in (6, 21, 31, 43): s(x, 1, 26, 'seat_s'); s(x+1, 1, 26, 'seat_s')
for x, n in ((28, 1), (31, 3), (42, 2)): s(x, 2, 22, f'blackboard_{n}_s')
s(49, 1, 22, 'composter'); s(4, 1, 24, 'potted_azalea_bush'); s(49, 1, 26, 'syllabus_n')
for x in range(5, 51, 5): s(x, 4, 24, 'tl_lamp_x_on' if x != 35 else 'tl_lamp_x_off')

# ---- the aula: the seats climb to the back, the way in is next to them
fill(4, 6, 1, 3, 21, 21, None); fill(4, 24, 1, 2, 3, 3, 'white_concrete')
fill(8, 20, 3, 8, 4, 4, 'white_wool'); fill(8, 20, 0, 0, 5, 7, 'spruce_planks')
s(14, 1, 7, 'projector_s'); s(17, 1, 6, 'lectern[facing=south]'); s(11, 1, 6, 'syllabus_s')
for i in range(5):
    for z in (10+2*i, 11+2*i):
        for x in range(8, 25):
            if i: fill(x, x, 1, i, z, z, 'spruce_planks')
            if x in (15, 16, 17):
                if i and z % 2 == 0: s(x, i, z, 'steps_s')
            elif z % 2: s(x, i+1, z, 'seat_s_red')
            elif x % 7: s(x, i+1, z, 'birch_top_slab')
for z in range(10, 21): fill(7, 7, 1, 1+min((z-10)//2, 4), z, z, 'spruce_planks')
fill(8, 24, 5, 5, 20, 20, None)
for x in (6, 11, 16, 21):
    for z in (6, 10, 14, 18): s(x, 9, z, 'tl_lamp_x_on')
s(23, 1, 5, 'loot_barrel')

# ---- the exam hall: single tables, far enough apart, and four boxes under the board
fill(35, 37, 1, 3, 21, 21, None); fill(28, 44, 4, 8, 4, 4, 'black_concrete')
BOXES = (30, 34, 38, 42)
for x in BOXES: s(x, 1, 5, 'answer_box_s'); fill(x, x, 2, 3, 4, 4, 'orange_concrete')
for x in range(28, 46, 3):
    for z in (10, 13, 16, 19):
        if 34 < x < 38: continue
        s(x, 1, z, 'birch_top_slab'); s(x, 1, z+1, 'seat_s_red' if z < 19 else None)
        if R.random() < .5: s(x, 2, z, 'paper')
for x in (28, 32, 36, 40, 44):
    for z in (6, 10, 14, 18): s(x, 9, z, 'tl_lamp_x_on' if (x, z) != (44, 18) else 'tl_lamp_x_off')
s(45, 1, 19, 'potted_dead_bush')

# ---- lab and cafeteria
fill(37, 37, 1, 4, 28, 37, 'white_concrete')
for x in (26, 27, 43, 44): fill(x, x, 1, 3, 27, 27, None)
for z in (31, 34):
    for x in range(28, 35): s(x, 1, z, 'iron_top_slab'); s(x, 2, z, R.choice([None, None, 'brewing_stand', 'potted_red_mushroom', 'paper']))
for x in range(25, 36, 2): s(x, 1, 37, 'cauldron' if x == 29 else 'chiseled_bookshelf[facing=north]')
s(36, 1, 37, 'loot_barrel'); s(36, 2, 34, 'blackboard_4_w')
for x in range(40, 50): s(x, 1, 35, 'orange_terracotta'); s(x, 2, 35, 'cake' if x == 43 else 'paper' if x % 3 == 0 else None)
for x in (40, 42, 44, 46): s(x, 1, 37, 'smoker[facing=north]')
fill(39, 39, 1, 1, 35, 35, None); s(50, 1, 37, 'loot_barrel')
for x, z in ((40, 30), (47, 29), (47, 32), (40, 33)): s(x, 1, z, 'birch_top_slab'); s(x-1, 1, z, 'seat_w'); s(x+1, 1, z, 'seat_e')
for x in (26, 32, 40, 47):
    for z in (30, 35): s(x, 4, z, 'tl_lamp_x_on')

# ---- Gebouw E: three floors round the agora
VOID = {(x, z) for x in range(55, 72) for z in range(16, 33)}
LANDING = {5: {(x, z) for x in (69, 70, 71) for z in range(21, 25)} | {(x, z) for x in (55, 56, 57) for z in range(30, 33)}, 10: {(x, z) for x in (55, 56, 57) for z in range(21, 25)}}
for fy in (5, 10):
    for x in range(52, 80):
        for z in range(4, 45):
            hole = lambda a, b: (a, b) in VOID and (a, b) not in LANDING[fy]
            if hole(x, z): continue
            s(x, fy, z, 'stone_bricks' if 13 <= z <= 35 and x < 75 else 'white_linoleum')
            if any(hole(x+a, z+b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): s(x, fy+1, z, 'iron_bars')
for fy in (0, 5, 10):
    for z in (12, 36): fill(52, 79, fy+1, fy+4, z, z, 'white_terracotta')
    fill(75, 75, fy+1, fy+4, 12, 36, 'white_terracotta')
    for z in (20, 28): fill(76, 79, fy+1, fy+4, z, z, 'white_terracotta')
    for z in (16, 24, 32): fill(75, 75, fy+1, fy+3, z-1, z, None); fill(75, 75, fy+4, fy+4, z-1, z, 'crimson_planks')      # offices
    for x in (62, 63, 64): fill(x, x, fy+1, fy+3, 12, 12, None) if fy else None; fill(x, x, fy+1, fy+3, 36, 36, None)
    for z in (16, 24, 32):
        s(78, fy+1, z, 'crimson_top_slab'); s(78, fy+1, z+1, 'crimson_top_slab'); s(79, fy+1, z, 'seat_e'); s(78, fy+2, z, 'paper'); s(77, fy+4, z, 'tl_lamp_on')
    for x in (53, 73):
        for z in (18, 24, 30): s(x, fy+4, z, 'tl_lamp_on')
    for z in (14, 34):
        for x in (58, 63, 68): s(x, fy+4, z, 'tl_lamp_x_on')
    for z in (8, 40):
        for x in range(55, 80, 6): s(x, fy+4, z, 'tl_lamp_x_on')
for x in (54, 55): fill(x, x, 1, 3, 12, 12, None)
def flight(fy, x0):
    for i in range(5):
        fill(x0, x0+2, fy+1+i, fy+1+i, 29-i, 29-i, 'steps_n')
        if i: fill(x0, x0+2, fy+i, fy+i, 29-i, 29-i, 'stone_bricks')
        for x in (x0-1, x0+3):
            if (x, 29-i) in VOID: s(x, fy+2+i, 29-i, None)
flight(0, 69); flight(5, 55)
for x in (55, 56, 57): s(x, 6, 30, None); s(x, 11, 24, None)                       # no railing where the stairs begin and end
for x in (69, 70, 71): s(x, 6, 24, None)
for x, z in ((58, 16), (68, 16), (58, 32), (68, 32)): fill(x, x, 1, 14, z, z, E)
# the agora: the orange square, and steps to sit on
for x in range(59, 68):
    for z in range(18, 31): s(x, 0, z, 'orange_concrete' if x in (59, 67) or z in (18, 30) else 'polished_andesite')
for x in range(59, 68):
    for i, z in enumerate((15, 14, 13)): fill(x, x, 1, i+1, z, z, 'stone_bricks'); s(x, i+1, z, 'steps_n')
for x in range(57, 71, 6):
    for z in (20, 26): s(x, 14, z, 'iron_chain'); s(x, 13, z, 'lantern_hanging')
for x in (60, 61, 65, 66):
    for z in (19, 20, 27, 28): s(x, 15, z, 'glass')
s(53, 1, 14, 'potted_azalea_bush'); s(74, 1, 34, 'potted_azalea_bush'); s(53, 1, 34, 'syllabus_e'); s(52, 2, 30, 'blackboard_1_e')
# ground floor: two classrooms, one with somebody's course notes
for x in range(57, 78, 3):
    for z in (7, 10): s(x, 1, z, 'birch_top_slab'); s(x, 1, z+1, 'seat_s_red') if z < 10 else None
fill(60, 72, 2, 3, 4, 4, 'black_concrete')
for x in range(54, 78, 3):
    for z in (39, 42):
        if x not in (63,): s(x, 1, z, 'birch_top_slab'); s(x, 1, z+1, 'seat_s_red')
s(79, 1, 43, 'loot_barrel')
# first floor: the library, silent since the exams began
for z in (6, 9):
    for x in range(54, 79):
        if x not in (62, 63, 64, 70): fill(x, x, 6, 8, z, z, 'chiseled_bookshelf[facing=south]')
for x in range(54, 78, 4):
    for z in (40, 42):
        if x != 62: s(x, 6, z, 'birch_top_slab'); s(x+1, 6, z, 'birch_top_slab'); s(x, 6, z+1, 'seat_s'); s(x, 7, z, 'syllabus_n' if z == 40 else 'paper')
s(53, 6, 5, 'loot_barrel')
# second floor: the student club in the south, the dean in the north
for x in range(66, 78): s(x, 11, 41, 'spruce_planks')
for x in (68, 70, 72, 74): s(x, 11, 43, 'barrel')
for x in range(54, 62, 3): s(x, 11, 40, 'jukebox' if x == 57 else 'note_block')
fill(54, 62, 10, 10, 38, 43, 'magenta_concrete')
fill(56, 71, 10, 10, 5, 10, 'crimson_planks')
for x in range(61, 66): s(x, 11, 7, 'hand_in_s' if x == 63 else 'dark_oak_top_slab')
s(62, 12, 7, 'paper'); s(65, 12, 7, 'syllabus_s'); s(63, 11, 5, 'chair_s')
for x in (*range(53, 60), *range(67, 74)): fill(x, x, 11, 13, 4, 4, 'chiseled_bookshelf[facing=south]')
for x in (53, 77): s(x, 11, 11, 'potted_azalea_bush')
s(79, 11, 7, 'loot_barrel')

# ---- names here -> blocks in the game (nothing worth demolishing a university for)
SIDE = {'n': 'north', 's': 'south', 'w': 'west', 'e': 'east'}
BACK = {'n': 'south', 's': 'north', 'w': 'east', 'e': 'west'}
STATES = {
    'gray_pane': 'gray_stained_glass_pane', 'deepslate_slab': 'polished_deepslate_slab', 'leaves': 'azalea_leaves[persistent=true]', 'paper': 'white_carpet', 'barrel': 'barrel[facing=up]', 'loot_barrel': 'barrel[facing=up]',
    'lantern_hanging': 'lantern[hanging=true]', 'birch_top_slab': 'birch_slab[type=top]', 'crimson_top_slab': 'crimson_slab[type=top]', 'dark_oak_top_slab': 'dark_oak_slab[type=top]', 'iron_top_slab': 'smooth_stone_slab[type=top]',
    'white_linoleum': 'hospimc:white_linoleum',
    'tl_lamp_on': 'hospimc:tl_lamp[axis=z,lit=true]', 'tl_lamp_x_on': 'hospimc:tl_lamp[axis=x,lit=true]', 'tl_lamp_x_off': 'hospimc:tl_lamp[axis=x,lit=false]',
}
for k, v in SIDE.items():      # seats: named after the side their back is on
    STATES |= {f'info_desk_{k}': f'hospimc:info_desk[facing={v}]', f'projector_{k}': f'hospimc:projector[facing={v}]', f'answer_box_{k}': f'hospimc:answer_box[facing={v}]', f'hand_in_{k}': f'hospimc:hand_in_tray[facing={v}]',
               f'syllabus_{k}': f'hospimc:syllabus[facing={v}]', f'gate_{k}': f'hospimc:entry_gate[facing={v},open=true]', f'steps_{k}': f'stone_brick_stairs[facing={v}]', f'chair_{k}': f'dark_oak_stairs[facing={v}]',
               f'seat_{k}': f'birch_stairs[facing={v}]', f'seat_{k}_red': f'crimson_stairs[facing={v}]'}
    STATES |= {f'blackboard_{n}_{k}': f'hospimc:blackboard[facing={v},type={n}]' for n in range(1, 5)}
SOFT = {'paper', 'fern', 'azure_bluet', 'cornflower', 'tl_lamp_on', 'tl_lamp_x_on', 'tl_lamp_x_off', 'lantern_hanging', 'iron_chain'} | {k for k in STATES if k.startswith(('gate_', 'blackboard_'))}
JOINS = {'iron_bars', 'gray_pane', 'glass_pane'}
THIN = JOINS | SOFT | {k for k, v in STATES.items() if v.startswith('hospimc:') and 'linoleum' not in v or '_stairs' in v or '_slab' in v} | {'lantern', 'lectern[facing=south]', 'potted_dead_bush', 'potted_azalea_bush', 'potted_red_mushroom', 'polished_blackstone_wall', 'leaves', 'cake', 'brewing_stand', 'composter', 'cauldron'}
def state(x, y, z):
    b = B[x, y, z]
    return STATES.get(b, b) + draw.joined(x, y, z, JOINS, THIN) if b in JOINS else STATES.get(b, b)

def is_air(x, y, z): return 0 < y

def sign(x, y, z, size, t, color, yaw=0., bg=0): return text(x, y, z, size, [line(t, color, bold=True)], Y0, background=bg, yaw=yaw)
ENTITIES = [sign(13.5, 8.1, 46.08, 6., 'UHASSELT', '#1c2c4c', bg=-1), text(13.5, 4.3, 48.08, 1.2, [line('Results in six weeks', '#f0f0f0')], Y0),
            sign(63.5, 10.6, 46.08, 9., 'E', '#ffffff'),
            sign(17.92, 4.1, 35.5, 2.4, 'INFO DESK', '#ffffff', 90.), sign(13.5, 4.1, 28.08, 1.4, 'STUDENTS ONLY, WITH CARD', '#b02020'),
            sign(7.9, 2.6, 22.08, 1.6, '< AULA H1', '#26323a'), sign(33.2, 2.6, 22.08, 1.2, 'EXAM HALL', '#26323a'), sign(39.6, 2.6, 22.08, 1.2, 'SILENCE!', '#b02020'),
            sign(25., 2.6, 26.92, 1., 'LAB', '#26323a', 180.), sign(45.9, 2.6, 26.92, 1., 'CAFETERIA', '#26323a', 180.), sign(50.92, 4.1, 24.5, 1.5, 'GEBOUW E', '#ffffff', 90.),
            text(14.5, 4.6, 5.08, 3.2, [line('Slide 143 of 142\n', '#1c2c4c', bold=True), line('"This one won\'t be on the exam."', '#3a3f46')], Y0),
            text(66.5, 2.2, 5.08, 1.2, [line('Exam moved to: yesterday', '#e8e8e8')], Y0),
            sign(63.5, 14.1, 13.08, 2, "DEAN'S OFFICE", '#26323a'), sign(63.5, 9.1, 13.08, 2, 'LIBRARY', '#26323a'), sign(63.5, 14.1, 35.92, 1.2, 'STUDENT CLUB (closed: exams)', '#26323a', 180.)]
ENTITIES += [sign(x+.5, 2.3, 5.08, 3.4, 'ABCD'[i], '#ffffff') for i, x in enumerate(BOXES)]

if __name__ == '__main__':
    draw.check((13, 1, 49), SOFT, {'info desk': (17, 1, 35), 'projector': (14, 1, 8), 'back row': (12, 5, 18), **{f'box {i}': (x, 1, 6) for i, x in enumerate(BOXES)}, 'lab': (30, 1, 36), 'cafeteria': (43, 1, 32), 'boss': (63, 1, 24),
                                   'library': (63, 6, 8), 'hand in': (63, 11, 8), 'club': (60, 11, 41), 'classroom': (60, 1, 9), 'behind the bar': (76, 11, 43), 'crate': (78, 11, 10), 'behind the counter': (40, 1, 36), 'first landing': (70, 6, 22)})
    save('uhasselt', draw.size, B, state, is_air, ENTITIES)
