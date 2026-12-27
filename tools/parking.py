"""Builds the hospital car park, the structure of the Geriatrie call, and writes data/hospimc/structure/hospital_parking.nbt.
Usage: python3 tools/parking.py      (x = west-east, y = up, z = north-south, the ground is y 0, the way in is on the north side)

Five levels under the grass: the floor of level -n is at y -(1+5n). World/Parking.java tells the levels apart by their height and finds the cars
by their license plates. It also checks that a player can walk to every step of the raid."""
import random
from site_file import Drawing, line, save, text
R = random.Random(2009)
W, D, Y0, Y1 = 48, 40, -27, 8
draw = Drawing(W, D, Y0, Y1)
B, s, g, fill = draw.B, draw.s, draw.g, draw.fill
Z0 = 4                                                     # the levels are z 4..39; in front of that is only the way in
FLOOR = [None]+[-(1+5*n) for n in range(1, 6)]
COLOR = [None, 'lime', 'light_blue', 'yellow', 'orange', 'red']

fill(0, W-1, Y0, -1, Z0, D-1, 'gray_concrete')
for n in range(1, 6):
    f = FLOOR[n]
    fill(1, W-2, f+1, f+4, Z0+1, D-2, None)
    fill(1, W-2, f, f, Z0+1, D-2, lambda: 'gray_concrete' if R.random() < .93 else 'cracked_deepslate_tiles' if R.random() < .5 else 'gray_concrete')
    for x in range(W):                                     # a stripe in the colour of the level, so you can forget which one it was
        for z in (Z0, D-1): s(x, f+2, z, COLOR[n]+'_concrete')
    for z in range(Z0, D):
        for x in (0, W-1): s(x, f+2, z, COLOR[n]+'_concrete')
    for x in (12, 20, 28, 36):                             # pillars
        for z in (13, 21, 30):
            fill(x, x, f+1, f+4, z, z, 'light_gray_concrete'); s(x, f+1, z, 'yellow_concrete'); s(x, f+2, z, 'black_concrete')

# ---- ramps: half a block down per step; odd levels go down in the east, even ones in the west
RAMPS = {1: (41, 45, 12, 1), 2: (2, 6, 34, -1), 3: (41, 45, 12, 1), 4: (2, 6, 34, -1)}   # from level: x0, x1, first z, direction
def ramp(f, x0, x1, z0, dz, length, skip=0):
    for x in range(x0, x1+1):
        for i in range(length):
            z, half = z0+dz*i, i % 2 == 0
            top = f-(i+1)//2                                # the block you stand on, or in if it is half
            for y in range(top+1, f+1): s(x, y, z, None)
            s(x, top, z, 'ramp_slab' if half else None)
            if not half: s(x, top, z, 'smooth_stone')
            for y in range(f-length//2+1, top): s(x, y, z, 'gray_concrete')
for n, (x0, x1, z0, dz) in RAMPS.items():
    f = FLOOR[n]
    ramp(f, x0, x1, z0, dz, 10)
    ends = [z0+dz*i for i in range(10)]
    for z in ends:                                         # a kerb along the hole
        for x in (x0-1, x1+1):
            if 0 < x < W-1: s(x, f+1, z, 'kerb')
    for x in range(x0-1, x1+2):
        if 0 < x < W-1: s(x, f+1, ends[-1]+dz, 'kerb')
    fill((x0+x1)//2, (x0+x1)//2, f, f, z0-dz*3, z0-dz, 'white_concrete') if dz < 0 else fill((x0+x1)//2, (x0+x1)//2, f, f, z0-3, z0-1, 'white_concrete')

# ---- the way in: a ramp from the street, a ticket machine, and the barrier
fill(1, 9, 0, 0, 0, 3, 'smooth_stone')
fill(2, 8, -1, 0, Z0, 17, 'gray_concrete')
ramp(0, 3, 7, Z0, 1, 12)                                   # 0 -> -6
for z in range(Z0, 16):
    for x in range(3, 8):
        for y in range(1, 4): s(x, y, z, None)
    for x in (2, 8): s(x, 0, z, 'gray_concrete'); s(x, 1, z, 'iron_bars')
for x in range(2, 9): s(x, 1, 16, 'iron_bars'); s(x, 0, 16, 'gray_concrete')
f = FLOOR[1]
for z in range(Z0+1, 20):                                  # its own lane on level -1
    fill(9, 9, f+1, f+4, z, z, 'gray_concrete')
    fill(1, 2, f+1, f+4, z, z, 'gray_concrete')
fill(8, 8, f+1, f+4, Z0+1, 15, 'gray_concrete')
fill(3, 7, f+1, f+4, 16, 19, None); fill(1, 9, f+3, f+4, 19, 19, 'gray_concrete')
for x in range(3, 8):
    s(x, f+1, 19, 'slagboom_n'); s(x, f+2, 19, 'slagboom_n'); s(x, f+3, 19, 'yellow_concrete' if x % 2 else 'black_concrete')
s(8, f+1, 19, 'gray_concrete'); s(8, f+2, 19, 'gray_concrete'); s(8, f+1, 16, 'gray_concrete')
fill(8, 8, f+1, f+4, 16, 18, None)
s(8, f+1, 17, 'ticket_machine_w')
fill(11, 11, 1, 4, 2, 2, 'light_gray_concrete'); fill(10, 12, 5, 7, 2, 2, 'blue_concrete')          # the big P
for x in (2, 8): s(x, 1, 3, 'light_gray_concrete'); s(x, 2, 3, 'lantern')

# ---- cars, most of them since 2009
CARS = ['red', 'white', 'light_gray', 'blue', 'gray', 'green', 'cyan', 'white', 'brown']
def car(x, y, z, front, c):
    """front n or s: where the nose is; 2 wide, 4 long, z is the most northern block."""
    for a in (0, 1):
        for i in range(4): s(x+a, y, z+i, c+'_concrete')
        nose = z if front == 'n' else z+3
        s(x+a, y+1, z+1, 'glass'); s(x+a, y+1, z+2, 'glass')
        s(x+a, y+2, z+1, c+'_roof'); s(x+a, y+2, z+2, c+'_roof')
    s(x+R.randint(0, 1), y, nose+(-1 if front == 'n' else 1), 'plate_'+front)
spots = []
for n in range(1, 6):
    y = FLOOR[n]+1
    rows = [(6, 's'), (24, 'n'), (33, 'n')] if n % 2 else [(6, 's'), (15, 's'), (33, 'n')]
    for z, front in rows:
        for x in range(11, 40, 3):
            area = [(a, b, c) for a in range(x-1, x+3) for b in (y, y+1, y+2) for c in range(z-1, z+5)]
            if any(g(*p) for p in area if p[1] > y-1): continue
            for i in range(4): s(x+2, y-1, z+i, 'white_concrete')
            if R.random() < .62: car(x, y, z, front, R.choice(CARS))
            elif R.random() < .25: s(x, y, z+1, 'trolley')
            spots.append((n, x, z))

# ---- what else you find down there
f = FLOOR[5]
fill(44, 46, f+1, f+3, 6, 8, None)
s(24, f+1, 38, 'pay_machine_n'); fill(22, 26, f+4, f+4, 38, 38, 'blue_concrete'); s(22, f+1, 38, 'gray_concrete'); s(26, f+1, 38, 'gray_concrete')
s(46, f+1, 38, 'loot_barrel'); s(1, f+1, 6, 'loot_barrel'); s(46, FLOOR[3]+1, 37, 'loot_barrel'); s(1, FLOOR[2]+1, 6, 'loot_barrel')
for n, x, z in ((1, 46, 6), (2, 46, 24), (3, 1, 20), (4, 46, 20), (4, 46, 22), (5, 10, 21), (2, 46, 25)): s(x, FLOOR[n]+1, z, 'patient_w' if x > 24 else 'patient_e')
for n in range(1, 6):
    y = FLOOR[n]+1
    for i in range(3):
        x, z = R.randint(10, 39), R.randint(18, 28)
        if not g(x, y, z) and g(x, y-1, z): s(x, y, z, R.choice(['cone', 'trolley', 'potted_dead_bush']))
    for x in (8, 16, 24, 32, 40):
        for z in (11, 20, 28, 37):
            if not g(x, y+3, z): s(x, y+3, z, 'tl_lamp_on' if R.random() < .8 else 'tl_lamp_off')
    for i in range(26):
        x, z = R.randint(1, 46), R.randint(5, 38)
        if not g(x, y+3, z) and any(g(x+a, y+3, z+b) for a, b in ((1,0),(-1,0),(0,1),(0,-1))) and n > 2: s(x, y+3, z, 'cobweb')

# ---- names here -> blocks in the game (nothing worth demolishing the place for)
SIDE = {'n': 'north', 's': 'south', 'w': 'west', 'e': 'east'}
STATES = {
    'ramp_slab': 'smooth_stone_slab', 'kerb': 'andesite_wall', 'cone': 'orange_candle[candles=1]', 'trolley': 'composter',
    'tl_lamp_on': 'hospimc:tl_lamp[axis=x,lit=true]', 'tl_lamp_off': 'hospimc:tl_lamp[axis=x,lit=false]', 'loot_barrel': 'barrel[facing=up]',
    'red_roof': 'mangrove_slab', 'white_roof': 'diorite_slab', 'light_gray_roof': 'andesite_slab', 'blue_roof': 'warped_slab', 'gray_roof': 'deepslate_tile_slab',
    'green_roof': 'mossy_cobblestone_slab', 'cyan_roof': 'warped_slab', 'brown_roof': 'spruce_slab',
}
for k, v in SIDE.items():
    STATES |= {f'plate_{k}': f'hospimc:license_plate[facing={v}]', f'slagboom_{k}': f'hospimc:slagboom[facing={v},open=true]', f'ticket_machine_{k}': f'hospimc:ticket_machine[facing={v}]',
               f'pay_machine_{k}': f'hospimc:pay_machine[facing={v}]', f'patient_{k}': f'hospimc:waiting_patient[facing={v}]'}
SOFT = {'tl_lamp_on', 'tl_lamp_off', 'cobweb', 'cone'} | {k for k in STATES if k.startswith(('slagboom_', 'plate_'))}
JOINS = {'iron_bars'}
THIN = JOINS | SOFT | {'ramp_slab', 'kerb', 'lantern'}
def state(x, y, z):
    b = B[x, y, z]
    return b + draw.joined(x, y, z, JOINS, THIN) if b in JOINS else STATES.get(b, b)

def is_air(x, y, z): return y < 0 and z >= Z0 or 2 <= x <= 8 and y < 5 and z < 17

P = lambda z, yaw: text(11.5, 5.35, z, 7., [line('P', '#ffffff', bold=True)], Y0, yaw=yaw)
ENTITIES = [P(3.08, 0.), P(1.92, 180.), text(5.5, FLOOR[1]+3.25, 18.92, 1., [line('MAX 2,00 m', '#111111', bold=True)], Y0, background=-1, yaw=180.),
            text(24.5, FLOOR[5]+4.2, 37.92, 1.6, [line('KASSA', '#ffffff', bold=True)], Y0, yaw=180.),
            text(24.5, FLOOR[5]+3.2, 38.92, .8, [line('Coins only. No change. No mercy.', '#222222')], Y0, background=-1, yaw=180.)]
for n in range(1, 6):
    ENTITIES.append(text(28.5, FLOOR[n]+1.9, 38.92, 5., [line(f'-{n}', '#ffffff', bold=True)], Y0, yaw=180.))
    ENTITIES.append(text(28.5, FLOOR[n]+1.9, 5.08, 5., [line(f'-{n}', '#ffffff', bold=True)], Y0))

if __name__ == '__main__':
    places = {'ticket machine': (7, FLOOR[1]+1, 17), 'pay machine': (24, FLOOR[5]+1, 37), 'boss': (12, FLOOR[1]+1, 24), 'crate': (45, FLOOR[5]+1, 7)}
    plates = [p for p, b in B.items() if b.startswith('plate_')]
    print('cars per level', [sum(1 for p in plates if p[1] == FLOOR[n]+1) for n in range(1, 6)])
    places |= {f'car at {p}': p for p in plates}
    draw.check((5, 1, 1), SOFT, places)
    save('hospital_parking', draw.size, B, state, is_air, ENTITIES)
