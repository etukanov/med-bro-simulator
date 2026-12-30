"""Builds De Mutualiteit, the structure of the Verzekeringsgeneeskunde call, and writes data/hospimc/structure/mutualiteit.nbt.
Usage: python3 tools/mutualiteit.py      (x = west-east, y = up, z = north-south, the front faces +z, the square in front is y 0)

A grey head office on a rock over the lava of the Nether, in a cave of its own. One loket on every floor, 1 on the ground floor and 4 at the
top: world/Mutualiteit.java tells them apart by their height. It also checks that a player can walk to every step of the raid."""
import math, random
from site_file import Drawing, line, save, text
R = random.Random(36)
W, D, Y0, Y1 = 53, 53, -14, 34
CX, CZ = 26, 26
draw = Drawing(W, D, Y0, Y1)
B, s, g, fill = draw.B, draw.s, draw.g, draw.fill

# ---- the rock it stands on: wide at the top, pointed below (RaidStructure lets five pillars grow down from it into the lava)
WOBBLE = [R.random()*6.28 for _ in range(6)]
def rim(a): return 23.3+1.3*math.sin(3*a+WOBBLE[0])+1.1*math.sin(5*a+WOBBLE[1])+.7*math.sin(9*a+WOBBLE[2])
def polar(x, z): return math.hypot(x-CX, z-CZ), math.atan2(z-CZ, x-CX)
for x in range(W):
    for z in range(D):
        d, a = polar(x, z)
        r = rim(a)
        for y in range(Y0, 1):
            if d <= r*(1-(-y/15)**1.6): s(x, y, z, R.choice(['blackstone']*4+['basalt']*3+['netherrack']*2) if y < 0 else R.choice(['polished_blackstone_bricks']*5+['cracked_polished_blackstone_bricks', 'blackstone']) if z > 33 and abs(x-CX) < 14 else R.choice(['blackstone']*4+['basalt', 'gravel']))
for x, z in ((26, 26), (14, 16), (38, 16), (14, 37), (38, 37)): fill(x-1, x+1, Y0, -1, z-1, z+1, 'polished_basalt')

# ---- the head office: four floors of the same grey
X0, X1, Z0, Z1 = 14, 38, 14, 33
def pane(x, y, z): return 'gray_pane' if R.random() < .93 else None
for fy in (0, 5, 10, 15):
    fill(X0, X1, fy, fy, Z0, Z1, 'gray_linoleum' if fy != 15 else 'white_linoleum')
    for x in range(X0, X1+1):
        for z in range(Z0, Z1+1):
            if x in (X0, X1) or z in (Z0, Z1):
                rib = (x-X0) % 4 == 0 if z in (Z0, Z1) else (z-Z0) % 4 == 0 or z == Z1
                for y in range(fy+1, fy+5): s(x, y, z, 'light_gray_concrete' if rib or y in (fy+1, fy+4) else pane(x, y, z))
                s(x, fy, z, 'gray_concrete')
            else:
                for y in range(fy+1, fy+5): s(x, y, z, None)
fill(X0, X1, 20, 20, Z0, Z1, 'gray_concrete')
for x in range(X0, X1+1):
    for z in (Z0, Z1): s(x, 21, z, 'light_gray_concrete')
for z in range(Z0, Z1+1):
    for x in (X0, X1): s(x, 21, z, 'light_gray_concrete')
fill(17, 35, 22, 25, 32, 32, 'gray_concrete'); fill(17, 17, 21, 21, 32, 32, 'gray_concrete'); fill(35, 35, 21, 21, 32, 32, 'gray_concrete')   # the sign on the roof
for x, z, h in ((18, 18, 2), (24, 20, 3), (33, 18, 2)): fill(x, x+2, 21, 20+h, z, z+2, 'light_gray_concrete'); s(x+1, 21+h, z+1, 'iron_bars')      # air conditioning, in the Nether
s(30, 21, 26, 'loot_barrel')

# ---- front door, with the steps nobody shovels
fill(24, 28, 1, 3, Z1, Z1, None); fill(23, 23, 1, 4, Z1, Z1+1, 'gray_concrete'); fill(29, 29, 1, 4, Z1, Z1+1, 'gray_concrete'); fill(23, 29, 4, 4, Z1, Z1+2, 'gray_concrete')

# ---- stairs: two switchback lanes at the back, one floor each
def flight(fy, lane, up):
    z0 = 15 if lane == 'A' else 17
    xs = range(24, 29) if up == 'e' else range(28, 23, -1)
    fill(24, 28, fy+5, fy+5, z0, z0+1, None)
    for i, x in enumerate(xs):
        for z in (z0, z0+1):
            s(x, fy+1+i, z, 'stairs_'+up)
            if i: s(x, fy+i, z, 'gray_concrete')
flight(0, 'A', 'e'); flight(5, 'B', 'w'); flight(10, 'A', 'e')
for fy, z in ((5, 17), (10, 19), (15, 17)):                # railings along the holes, but not through the next flight
    for x in range(24, 29):
        if not g(x, fy+1, z): s(x, fy+1, z, 'iron_bars')
for fy in (0, 5, 10, 15):                                  # the stairwell is behind a wall with a wide opening on each side
    for x in range(18, 35):
        for y in range(fy+1, fy+5): s(x, y, 20, None if x in (19, 20, 21, 31, 32, 33) and y < fy+4 else 'white_terracotta')
for x in (19, 20, 21, 31, 32, 33):                         # no form, no stairs
    for y in (1, 2, 3): s(x, y, 20, 'hek_s')
for x, side in ((18, -1), (34, 1)):
    for z in range(15, 20):
        for y in (1, 2, 3, 4): s(x, y, z, 'white_terracotta')
for fy in (5, 10, 15):                                     # upstairs you can also walk round it
    for x in (18, 34):
        s(x, fy+4, 20, 'white_terracotta')

# ---- the lokets: five counters in a row under one number, along the east or west wall
for n in (1, 2, 3, 4):
    fy = 5*(n-1)
    east = n % 2 == 1
    x = 34 if east else 18
    for z in range(24, 29): s(x, fy+1, z, 'loket_w' if east else 'loket_e')
    for z in (23, 29): fill(x, x, fy+1, fy+4, z, z, 'dark_oak_planks')
    for z in range(23, 30): s(x, fy+4, z, 'dark_oak_planks')
    for z in (23, 29):
        a, b = (x, 37) if east else (15, x)
        fill(a, b, fy+1, fy+4, z, z, 'white_terracotta')
        for y in (1, 2, 3): s(x+1 if east else x-1, fy+y, z, None)                                # the staff door, high enough for the staff
    s(36 if east else 16, fy+1, 26, 'chair_e' if east else 'chair_w')
    for z in (24, 28): s(37 if east else 15, fy+1, z, 'bookshelf'); s(37 if east else 15, fy+2, z, 'bookshelf')
s(36, 1, 24, 'loot_barrel'); s(16, 6, 28, 'loot_barrel'); s(36, 11, 28, 'loot_barrel')

# ---- ground floor: the form machine and a queue that goes on for a while
s(23, 1, 31, 'ticket_machine_e')
for z in (22, 24, 26, 28):
    for x in range(22, 31):
        if x not in ((22, 23) if z in (22, 26) else (29, 30)): s(x, 1, z, 'chain_x')
    for x in (22, 26, 30): s(x, 1, z, 'stone_brick_wall') if x not in ((22,) if z in (22, 26) else (30,)) else None
for x, z in ((25, 23), (27, 25), (24, 27)): s(x, 1, z, 'patient_n')
for x in (31, 32): s(x, 1, 31, 'chair_s')
for z in range(24, 29): s(15, 1, z, 'patient_e' if z % 2 == 0 else 'bench_e')
for x, z in ((30, 32), (22, 32), (15, 32), (37, 21)): s(x, 1, z, 'potted_dead_bush')
# ---- first floor: waiting room of loket 2, and desks where nobody sits
def desk(x, y, z): s(x, y, z, 'dark_oak_top_slab'); s(x+1, y, z, 'dark_oak_top_slab'); s(x, y+1, z, 'paper'); s(x, y, z+1, 'chair_s')
for z in (22, 25, 28):
    for x in (29, 33): desk(x, 6, z)
for x in range(22, 27): s(x, 6, 31, 'patient_n' if x % 2 else 'bench_n')
# ---- second floor: the archive of forms that were almost complete
for z in (22, 25, 28, 31):
    for x in range(16, 27):
        if x != 21:
            for y in (11, 12, 13): s(x, y, z, 'bookshelf' if R.random() < .7 else 'barrel')
for x in range(28, 32): s(x, 11, 31, 'patient_n' if x % 2 else 'bench_n')
# ---- top floor: the clerk's, with carpet and room for an argument
for x in range(20, 37):
    for z in range(22, 32):
        if 23 <= x <= 34 and 23 <= z <= 30 and not g(x, 16, z): s(x, 16, z, 'red_carpet' if x in (23, 34) or z in (23, 30) else None)
for x, z in ((22, 22), (36, 22), (22, 31), (36, 31)): s(x, 16, z, 'potted_dead_bush')
for x in (26, 31): fill(x, x, 16, 19, 27, 27, 'light_gray_concrete')
for fy in (0, 5, 10, 15):
    for x in (20, 26, 32):
        for z in (17, 22, 26, 30):
            if not g(x, fy+4, z):
                lamp = 'tl_lamp_on' if R.random() < .75 else 'tl_lamp_off'
                if g(x, fy+5, z): s(x, fy+4, z, lamp)      # not in the stairwell, where there is no ceiling to hang it on
    for x in (16, 36): s(x, fy+4, 26, 'tl_lamp_on')

# ---- the square: lamp posts, dead trees, a bike rack for people who gave up
for x in (20, 32):
    for z in (37, 42): fill(x, x, 1, 3, z, z, 'polished_blackstone_wall'); s(x, 4, z, 'soul_lantern')
for x, z in ((12, 38), (40, 39)):
    fill(x, x, 1, 5, z, z, 'crimson_stem'); s(x-1, 4, z, 'crimson_stem[axis=x]'); s(x+1, 5, z, 'crimson_stem[axis=x]')
for x in (36, 37, 38): s(x, 1, 43, 'iron_bars')
for x in range(24, 29): s(x, 1, 36, None)

# ---- names here -> blocks in the game (nothing worth demolishing the office for)
SIDE = {'n': 'north', 's': 'south', 'w': 'west', 'e': 'east'}
STATES = {
    'gray_pane': 'gray_stained_glass_pane', 'tl_lamp_on': 'hospimc:tl_lamp[axis=z,lit=true]', 'tl_lamp_off': 'hospimc:tl_lamp[axis=z,lit=false]', 'dark_oak_top_slab': 'dark_oak_slab[type=top]',
    'barrel': 'barrel[facing=up]', 'loot_barrel': 'barrel[facing=up]', 'chain_x': 'iron_chain[axis=x]', 'paper': 'white_carpet', 'bookshelf': 'chiseled_bookshelf[facing=south]',
    'gray_linoleum': 'hospimc:gray_linoleum', 'white_linoleum': 'hospimc:white_linoleum',
}
for k, v in SIDE.items():
    STATES |= {f'loket_{k}': f'hospimc:loket[facing={v}]', f'ticket_machine_{k}': f'hospimc:ticket_machine[facing={v}]', f'patient_{k}': f'hospimc:waiting_patient[facing={v}]', f'bench_{k}': f'spruce_stairs[facing={SIDE[{"n": "s", "s": "n", "w": "e", "e": "w"}[k]]}]',
               f'chair_{k}': f'dark_oak_stairs[facing={v}]', f'hek_{k}': f'hospimc:bouwhek[facing={v},open=true]', f'stairs_{k}': f'hospimc:gray_linoleum_stairs[facing={v}]'}
SOFT = {'red_carpet', 'paper', 'tl_lamp_on', 'tl_lamp_off'} | {k for k in STATES if k.startswith('hek_')}
JOINS = {'iron_bars', 'gray_pane'}
THIN = JOINS | SOFT | {k for k, v in STATES.items() if v.startswith('hospimc:') and v not in ('hospimc:gray_linoleum', 'hospimc:white_linoleum') or '_stairs' in v or '_slab' in v} | {'chain_x', 'soul_lantern', 'potted_dead_bush', 'stone_brick_wall', 'polished_blackstone_wall'}
def state(x, y, z):
    b = B[x, y, z]
    return STATES.get(b, b) + draw.joined(x, y, z, JOINS, THIN) if b in JOINS else STATES.get(b, b)

# Its own cave: a ragged bubble of air over the rock, and a bit beside it.
def is_air(x, y, z):
    d, a = polar(x, z)
    if y < 0: return d <= rim(a)+1.5 and y > -5
    return (d/(rim(a)+2))**2+(y/(31.5+1.5*math.sin(4*a+WOBBLE[3])))**2 <= 1

SIGN = [line('DE ', '#d8d8d8', bold=True), line('MUTUALITEIT', '#ff8a1e', bold=True)]
ENTITIES = [text(26.5, 23.1, 33.08, 5., SIGN, Y0),
            text(26.5, 4.2, 36.08, 1.2, [line('Open 9:00 - 9:15, except on days', '#e8e8e8')], Y0),
            text(24.5, 3.1, 32.92, .8, [line('FORMS HERE', '#b02020', bold=True)], Y0, background=-1, yaw=180.)]
for n in range(1, 5):
    x, yaw = (33.92, 90.) if n % 2 else (19.08, 270.)
    ENTITIES.append(text(x, 5*(n-1)+4.1, 26.5, 2.2, [line(f'LOKET {n}', '#ffd24a', bold=True)], Y0, yaw=yaw))
ENTITIES.append(text(19.12, 18.2, 26.5, 1., [line('Back in 5 minutes', '#b02020', bold=True)], Y0, background=-1, yaw=270.))

if __name__ == '__main__':
    steps = {q: b for q, b in B.items() if b in ('stairs_e', 'stairs_w')}
    assert len(steps) == 3*5*2 and not [q for (x, y, z) in steps for q in ((x, y+1, z), (x, y+2, z)) if g(*q)], 'something in the stairs'
    draw.check((26, 1, 44), SOFT, {'form machine': (24, 1, 31), 'loket 1': (33, 1, 26), 'loket 2': (19, 6, 26), 'loket 3': (33, 11, 26), 'loket 4': (19, 16, 26), 'boss': (28, 16, 25), 'behind loket 4': (16, 16, 27), 'crate': (35, 16, 16)})
    save('mutualiteit', draw.size, B, state, is_air, ENTITIES)
