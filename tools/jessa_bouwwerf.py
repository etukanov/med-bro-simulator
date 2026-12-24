"""Builds "Jessa Ziekenhuis bouwwerf", the structure of the Longziekten call, and writes data/hospimc/structure/jessa_bouwwerf.nbt.
Usage: python3 tools/jessa_bouwwerf.py      (x = west-east, y = up, z = north-south, the front faces +z, the ground is y 0)

It also checks that a player can walk to every step of the raid. The game finds the blocks that matter (lever, drawers, lungs,
benches...) back by their kind, see world/Bouwwerf.java: only the roof crate has a fixed spot there. Y0 is GROUND there."""
import gzip, math, os, random, struct
R = random.Random(743)
W, D, Y0, Y1 = 63, 49, -8, 45
B = {}
def s(x, y, z, b):
    if 0 <= x < W and 0 <= z < D and Y0 <= y <= Y1:
        if b: B[x, y, z] = b
        else: B.pop((x, y, z), None)
def g(x, y, z): return B.get((x, y, z))
def fill(x0, x1, y0, y1, z0, z1, b):
    for x in range(x0, x1+1):
        for y in range(y0, y1+1):
            for z in range(z0, z1+1): s(x, y, z, b() if callable(b) else b)
def hyp(x, z, cx, r): return (x-cx)**2 + (z-17)**2 <= r*r
def body(x, z): return (15 <= x <= 47 and 10 <= z <= 24) or hyp(x, z, 15, 7.4) or hyp(x, z, 47, 7.4)
def edge(f, x, z): return f(x, z) and not all(f(x+a, z+b) for a, b in ((1,0),(-1,0),(0,1),(0,-1)))
def balc(x, z):
    if body(x, z): return False
    return (15 <= x <= 47 and 25 <= z <= 28) or (z >= 17 and (hyp(x, z, 15, 11.4) and x < 15 or hyp(x, z, 47, 11.4) and x > 47))
def tower(x, z): return 25 <= x <= 37 and 5 <= z <= 29
def wall():
    r = R.random()
    return 'white_concrete' if r < .8 else 'calcite' if r < .93 else 'light_gray_concrete'

# ---- ground
for x in range(W):
    for z in range(D):
        for y in range(Y0, 0): s(x, y, z, 'dirt' if y > -4 else None)
        # mud and gravel in front, where the builders park; the grass is behind it
        s(x, 0, z, R.choice(['gravel']*4+['coarse_dirt']*3+['packed_mud']*2) if z > 29 and 12 < x < 60 else 'grass_block' if R.random() < .95 else 'podzol')

# ---- basement
fill(14, 48, -7, -1, 9, 25, 'stone_bricks'); fill(24, 38, -7, -1, 4, 25, 'stone_bricks')
fill(15, 47, -6, -1, 10, 24, None); fill(25, 37, -6, -1, 5, 24, None)
fill(15, 47, -6, -6, 10, 24, 'gray_linoleum'); fill(25, 37, -6, -6, 5, 24, 'gray_linoleum')
for x0 in (24, 38): fill(x0, x0, -5, -1, 10, 24, lambda: R.choice(['stone_bricks']*3+['mossy_stone_bricks'])); fill(x0, x0, -5, -3, 16, 18, None)

# ---- floors and outer walls
LINO = {0: 'white_linoleum', 5: 'mint_linoleum', 10: 'light_blue_linoleum', 15: 'gray_concrete'}
for fy in (0, 5, 10, 15):
    for x in range(W):
        for z in range(D):
            if body(x, z) or tower(x, z):
                s(x, fy, z, LINO[fy])
                e = edge(body, x, z) if not tower(x, z) else False
                if e: s(x, fy, z, 'smooth_quartz')
                if e and fy < 15:
                    for y in range(fy+1, fy+5):
                        win = y in (fy+2, fy+3) and (x % 4 != 0 or z not in (10, 24))
                        if win: s(x, y, z, 'glass_pane' if R.random() < .72 else None)
                        else: s(x, y, z, wall())
                if e and fy == 15: s(x, 16, z, 'smooth_quartz')
            elif balc(x, z) and fy:
                if fy < 15 or z < 27 and 15 <= x <= 47:
                    s(x, fy, z, 'smooth_quartz' if R.random() < .93 else 'smooth_quartz_slab')
                    if fy < 15 and not balc(x, z+1) and not tower(x, z+1): s(x, fy+1, z, 'iron_bars' if R.random() < .85 else None)
                    elif fy < 15 and (x < 25 or x > 37) and (not (balc(x-1, z) or body(x-1, z)) or not (balc(x+1, z) or body(x+1, z))): s(x, fy+1, z, 'iron_bars')
            elif balc(x, z): s(x, 0, z, R.choice(['stone_bricks', 'mossy_stone_bricks', 'cracked_stone_bricks']))
for x in (8, 12, 18, 23, 39, 44, 50, 54):
    zz = max(z for z in range(D) if balc(x, z))
    for y in list(range(1, 5))+list(range(6, 10)): s(x, y, zz, 'white_concrete')
# terrace doors
for fy in (0, 5, 10):
    for x in (19, 20, 42, 43): fill(x, x, fy+1, fy+3, 24, 24, None)

# ---- tower
for x in range(25, 38):
    for z in range(5, 30):
        if edge(tower, x, z):
            for y in range(1, 29): s(x, y, z, wall() if y > 1 else 'light_gray_concrete')
        else:
            for y in range(1, 28):
                if y not in (5, 10, 15): s(x, y, z, None)
        s(x, 28, z, 'gray_concrete')
        if edge(tower, x, z): s(x, 29, z, 'smooth_quartz')
fill(26, 36, 20, 20, 6, 28, 'spruce_planks')
for fy in (0, 5, 10):                                   # openings to the wings
    for x in (25, 37): fill(x, x, fy+1, fy+3, 11, 13, None); fill(x, x, fy+1, fy+3, 17, 20, None)
fill(30, 32, 1, 3, 29, 29, None); fill(29, 29, 1, 4, 29, 29, 'smooth_quartz'); fill(33, 33, 1, 4, 29, 29, 'smooth_quartz'); fill(29, 33, 4, 4, 29, 30, 'smooth_quartz')
for x in range(29, 34):
    for y in range(7, 14):
        if y != 10: s(x, y, 29, 'glass_pane' if R.random() < .85 else None)
for x in (25, 37):
    for z in (22, 24, 26):
        for y in (17, 18, 22, 23, 24): s(x, y, z, 'glass_pane')
LUNGS = ['.....T.....', '.....T.....', '..PP.T.PP..', '.PPP.T.PPP.', '.PPPTTTPPP.', 'PPPPT.TPPPP', 'PPPP...PPPP', 'PPPP...PPBP', 'PPPP...PBBB', 'PPP.....BBB', 'PP.......BB']
for r, row in enumerate(LUNGS):
    for c, ch in enumerate(row):
        b = {'P': 'pink_stained_glass', 'T': 'red_stained_glass', 'B': 'black_stained_glass'}.get(ch)
        if b:
            s(26+c, 26-r, 29, b)
            if ch != 'B': s(26+c, 26-r, 28, 'sea_lantern')

# ---- stairs: two switchback lanes in the back of the tower
def flight(fy, lane, up):
    z0 = 6 if lane == 'A' else 8
    xs = range(29, 34) if up == 'e' else range(33, 28, -1)
    fill(29, 33, fy+5, fy+5, z0, z0+1, None)
    for i, x in enumerate(xs):
        for z in (z0, z0+1):
            s(x, fy+1+i, z, 'quartz_stairs_'+up)
            if i: s(x, fy+i, z, 'smooth_quartz')
flight(-6+0, 'A', 'e')                                   # basement is 6 deep: one extra step
for z in (6, 7): s(34, 0, z, None); s(34, 0, z, 'quartz_stairs_e'); s(34, -1, z, 'smooth_quartz'); s(33, -1, z, 'quartz_stairs_e')
fill(29, 33, 0, 0, 6, 7, None)
flight(0, 'B', 'w'); flight(5, 'A', 'e'); flight(10, 'B', 'w')
for fy, z in ((0, 7), (5, 9), (10, 7), (15, 9)):
    for x in range(29, 34):
        if not g(x, fy+1, z+1 if z == 7 else z+1): s(x, fy+1, z+1, 'iron_bars')
# roof doors
fill(25, 25, 16, 18, 14, 16, None); fill(37, 37, 16, 18, 14, 16, None)

# ---- inner walls of the wings
def part(x0, x1, fy, z, doors):
    for x in range(x0, x1+1):
        if body(x, z) and not edge(body, x, z):
            for y in range(fy+1, fy+5): s(x, y, z, None if x in doors and y < fy+4 else 'white_terracotta' if y > fy+2 else 'mint_concrete')
part(8, 24, 0, 14, (19, 20)); part(8, 24, 5, 14, (12, 20, 21)); part(8, 24, 10, 14, (18, 19))
part(38, 54, 5, 14, (42, 43)); part(38, 54, 10, 14, (41, 42))
for y in range(11, 15):
    for z in range(15, 24): s(46, y, z, None if z in (18, 19) and y < 14 else 'spruce_planks')

# ---- lamps: working ones, broken ones
def lamp(x, y, z, on=True): s(x, y, z, 'tl_lamp_on' if on else 'tl_lamp_off')
for fy in (4, 9, 14):
    for x in (12, 18, 22, 40, 46, 51):
        lamp(x, fy, 12, R.random() < .45)
        for z in (17, 21): lamp(x, fy, z, R.random() < .5)
    for z in (12, 18, 24): lamp(31, fy, z, z != 18)
for x in (18, 22, 28, 34, 41, 45):
    for z in (13, 21): lamp(x, -1, z, x in (18, 34, 45))

# ---- ground floor west: admissions and archive maze
for x in range(9, 24, 1):
    for z in (16, 18, 20, 22):
        if body(x, z) and not edge(body, x, z) and x not in ({16: (12, 21), 18: (17, 10), 20: (13, 22), 22: (18, 11)}[z]):
            for y in (1, 2, 3): s(x, y, z, 'archiefkast' if (x, y, z) in ((9, 1, 18), (23, 2, 20)) else 'loot_barrel' if (x, y, z) in ((15, 1, 16), (20, 1, 18), (11, 1, 20)) else 'bookshelf' if R.random() < .8 else 'barrel')
for x in range(27, 30): s(x, 1, 22, 'smooth_quartz')
s(27, 1, 23, 'smooth_quartz'); s(28, 1, 19, 'waiting_patient'); s(35, 1, 26, 'potted_dead_bush'); s(27, 1, 27, 'potted_dead_bush')
# ---- ground floor east: the waiting hall and Number 743
for z in (12, 15, 18, 21):
    for x in list(range(40, 45))+list(range(47, 52)):
        s(x, 1, z, 'waiting_bench')
        if R.random() < .2: s(x, 1, z, 'waiting_patient')
for x, z in ((49, 18),): s(x, 1, z, 'number_743')
beard = [(49, 19), (49, 20), (48, 20), (47, 20), (46, 20), (45, 20), (45, 19), (45, 18), (45, 17), (45, 16), (46, 16), (46, 15), (46, 14), (46, 13), (45, 13), (44, 13), (43, 13), (42, 13), (41, 13), (40, 13), (39, 13), (39, 14), (39, 15), (39, 16), (39, 17), (39, 18), (38, 18), (37, 18), (36, 18), (35, 18), (34, 18), (34, 19), (34, 20)]
for x, z in beard:
    if not g(x, 1, z): s(x, 1, z, 'beard')
s(39, 1, 22, 'ticket_machine'); s(45, 3, 23, 'number_display_n'); s(36, 3, 23, 'number_display_w')
for y in (1, 2, 3):                                       # the stairs are fenced off until you have a ticket
    for z in (6, 7, 8, 9): s(35, y, z, 'bouwhek_open_w')
    s(34, y, 10, 'bouwhek_open_s')
s(27, 11, 20, 'loot_barrel'); s(46, -5, 23, 'loot_barrel'); s(52, 1, 14, 'potted_dead_bush')
# ---- first floor west: the ward, east: iron lungs
for x in (10, 13, 16, 19, 22):
    for z in (16, 21):
        if body(x, z+1) and not edge(body, x, z+1): s(x, 6, z, 'hospital_bed_head'); s(x, 6, z+1, 'hospital_bed_foot'); s(x+1, 6, z, 'iv_pole' if R.random() < .7 else None)
for x in (39, 42, 45, 48, 51):
    for z in (16, 20): s(x, 6, z, 'iron_lung_head'); s(x, 6, z+1, 'iron_lung_foot')
# ---- second floor west: operating theatre, east: director
s(16, 11, 19, 'operating_table_head'); s(17, 11, 19, 'operating_table_foot'); s(18, 11, 18, 'icu_monitor'); s(15, 11, 21, 'iv_pole')
for x, z in ((15, 19), (17, 19), (16, 18), (16, 20)): s(x, 14, z, 'sea_lantern')
for x in (10, 11, 12): s(x, 11, 21, 'lab_bench')
for z in (16, 17, 18): s(22, 11, z, 'medicine_cabinet')
for i in range(18): s(R.randint(12, 21), 11, R.randint(16, 22), None) if False else None
for x, z in ((50, 18), (50, 19), (50, 20)): s(x, 11, z, 'dark_oak_top_slab')
s(50, 12, 19, 'next_button'); s(51, 11, 19, 'dark_oak_stairs_e')
for z in range(15, 23):
    for x in range(47, 53):
        if body(x, z) and not edge(body, x, z) and not g(x, 11, z): s(x, 11, z, 'red_carpet')
for x in (47, 48, 49, 50): 
    for y in (11, 12, 13): s(x, y, 15, 'bookshelf')
for x in (39, 40, 41, 42, 43, 44): s(x, 11, 23, 'bookshelf') if x not in (42, 43) else None
# collapsed roof with a birch through it
for x in range(38, 47):
    for z in range(15, 23):
        if (x-42)**2+(z-19)**2 < 13+R.random()*5:
            s(x, 15, z, None); s(x, 14, z, None)
            if R.random() < .45: s(x, 11, z, R.choice(['gray_concrete', 'cobblestone', 'moss_block', 'smooth_quartz_slab']))
fill(42, 42, 11, 20, 19, 19, 'birch_log')
for x in range(38, 47):
    for z in range(15, 24):
        for y in range(18, 24):
            if (x-42)**2+(z-19)**2+((y-20.5)*1.3)**2 < 13+R.random()*5 and not g(x, y, z): s(x, y, z, 'birch_leaves')
# ---- roof: solarium deck and the crate
for x in (12, 15, 18, 21):
    s(x, 16, 19, 'birch_stairs_e'); 
s(51, 16, 14, 'bricks'); fill(51, 51, 17, 20, 14, 14, 'bricks'); fill(50, 52, 16, 16, 13, 15, 'bricks'); s(51, 21, 14, 'campfire')
# ---- basement west: morgue, east: boiler room
for z in range(10, 25):
    for y in (-5, -4, -3): s(15, y, z, 'morgue_drawer')
for x, z in ((18, 14), (18, 19), (21, 14), (21, 19)): s(x, -5, z, 'autopsy_table_head'); s(x, -5, z+1, 'autopsy_table_foot')
for z in (11, 14, 20): 
    fill(45, 47, -5, -3, z, z+1, 'waxed_copper_block'); s(44, -5, z, 'furnace_w'); s(46, -2, z, 'iron_bars'); s(46, -1, z, 'iron_bars')
fill(40, 42, -5, -3, 11, 11, 'iron_block'); s(41, -4, 11, 'waxed_copper_block'); s(41, -5, 12, 'emergency_generator')
for i in range(26):
    x, z = R.randint(39, 43), R.randint(14, 23)
    if not g(x, -5, z) and (x, z) != (41, 14) and R.random() < .35: s(x, -5, z, 'coal_block')
# ---- the middle halls: cover for the fights
for x in range(29, 34):                                  # first floor: nurse post
    s(x, 6, 17, 'smooth_quartz'); s(x, 6, 20, 'smooth_quartz')
for z in (18, 19): s(29, 6, z, 'smooth_quartz')
s(31, 7, 17, 'potted_dead_bush'); s(33, 7, 20, 'icu_monitor')
for x, z in ((27, 15), (35, 23), (28, 25)): s(x, 6, z, 'hospital_bed_head'); s(x, 6, z+1, 'hospital_bed_foot')
for z in (22, 23, 24): s(26, 6, z, 'medicine_cabinet'); s(26, 7, z, 'medicine_cabinet')
for x in (28, 29, 30, 33, 34): s(x, 11, 16, 'waiting_bench'); s(x, 11, 23, 'waiting_bench')   # second floor
s(29, 11, 16, 'waiting_patient'); s(34, 11, 23, 'waiting_patient')
for z in (17, 18, 19, 20, 21): s(31, 11, z, 'red_carpet')
for x in (27, 35): s(x, 11, 14, 'potted_dead_bush'); s(x, 11, 26, 'potted_dead_bush')
for z in (13, 16, 19, 22):                               # basement: storage racks
    for x in list(range(26, 30))+list(range(33, 37)):
        if R.random() < .85: s(x, -5, z, R.choice(['spruce_planks', 'spruce_planks', 'barrel']))
        if g(x, -5, z) and R.random() < .55: s(x, -4, z, R.choice(['barrel', 'spruce_planks']))
# ---- cobwebs, vines
def inside(x, z): return (body(x, z) and not edge(body, x, z)) or 26 <= x <= 36 and 6 <= z <= 28
for fy in (0, 5, 10, -6):
    for i in range(26):
        x, z = R.randint(9, 53), R.randint(11, 23)
        y = fy+(4 if fy >= 0 else 5)
        if (inside(x, z) if fy >= 0 else 16 <= x <= 46) and not g(x, y, z) and any(g(x+a, y, z+b) for a, b in ((1,0),(-1,0),(0,1),(0,-1))): s(x, y, z, 'cobweb')
def vine(x, y, z, d, n):
    for i in range(n):
        if g(x, y-i, z) or y-i < 1: break
        s(x, y-i, z, 'vine_'+d)
for i in range(9): vine(R.choice([25, 37]), R.randint(8, 27), 30, 'n', R.randint(3, 9))
for x in (26, 27, 35, 36): vine(x, R.randint(10, 14), 30, 'n', R.randint(2, 4))
for i in range(26):
    x = R.randint(9, 53); zz = [z for z in range(D) if balc(x, z)]
    if zz and not 24 <= x <= 38: vine(x, R.choice([5, 10]), max(zz)+1, 'n', R.randint(2, 5))
for i in range(30): vine(R.randint(15, 47), R.randint(6, 16), 9, 's', R.randint(3, 9))
for i in range(8): vine(38, R.randint(18, 28), R.randint(6, 28), 'w', R.randint(4, 9)); vine(24, R.randint(18, 28), R.randint(6, 28), 'e', R.randint(4, 9))

for x in range(24, 39):                                  # nothing grows over the name
    for y in (13, 14, 15):
        if str(g(x, y, 30)).startswith('vine'): s(x, y, 30, None)
# ---- garden
for z in range(30, D):
    for x in range(29, 34):
        if R.random() < .85: s(x, 0, z, R.choice(['gravel', 'stone_bricks', 'mossy_stone_bricks', 'cracked_stone_bricks']))
for x in range(W):
    if not 29 <= x <= 33:
        for y in (1, 2): s(x, y, 47, 'bouwhek_shut_s')
for x in (28, 34): fill(x, x, 1, 5, 47, 47, 'bricks')
fill(28, 34, 6, 6, 47, 47, 'bricks'); fill(29, 33, 5, 5, 47, 47, 'dark_oak_planks')
s(28, 7, 47, 'lantern'); s(34, 7, 47, 'lantern')
for a in range(360):                                    # dry fountain
    x, z = round(17+3.4*math.cos(a*math.pi/180)), round(38+3.4*math.sin(a*math.pi/180)); s(x, 1, z, 'stone_brick_slab')
for x in range(14, 21):
    for z in range(35, 42):
        if (x-17)**2+(z-38)**2 < 9: s(x, 0, z, 'moss_block')
fill(17, 17, 1, 3, 38, 38, 'stone_bricks'); s(17, 4, 38, 'skull')
# the ambulance that never left
fill(43, 50, 2, 4, 36, 39, 'white_concrete'); fill(44, 50, 4, 4, 36, 39, 'white_concrete'); fill(44, 49, 2, 3, 37, 38, None)
fill(43, 50, 2, 2, 36, 36, 'red_concrete'); fill(43, 50, 2, 2, 39, 39, 'red_concrete')
fill(41, 42, 2, 2, 36, 39, 'white_concrete'); fill(43, 43, 3, 3, 36, 39, 'glass_pane'); s(43, 4, 36, None); s(43, 4, 37, None); s(43, 4, 38, None); s(43, 4, 39, None)
for x in (42, 48):
    for z in (36, 39): s(x, 1, z, 'coal_block')
s(45, 5, 37, 'blue_lamp'); s(45, 5, 38, 'blue_lamp'); fill(50, 50, 2, 3, 37, 38, None); s(46, 5, 36, 'moss_carpet'); s(47, 5, 38, 'moss_carpet')
def spruce(x, z, h):
    fill(x, x, 1, h, z, z, 'spruce_log')
    for y in range(3, h+2):
        r = (h+2-y)*.36+(.7 if y % 2 else 0)
        for a in range(-4, 5):
            for b in range(-4, 5):
                if a*a+b*b <= r*r and not g(x+a, y, z+b): s(x+a, y, z+b, 'spruce_leaves')
for x, z, h in ((5, 41, 11), (10, 43, 9), (4, 32, 9), (5, 6, 11), (12, 4, 9), (19, 4, 10), (45, 4, 10), (53, 5, 10), (57, 9, 11)): spruce(x, z, h)
# ---- the building site around it: "nearly finished" since 1953
for x in (54, 56):                                       # tower crane
    for z in (42, 44): fill(x, x, 1, 40, z, z, 'yellow_concrete')
for y in range(1, 41):
    a, b = ((55, 42), (55, 44)) if y % 2 else ((54, 43), (56, 43))
    s(*(a[0], y, a[1]), 'iron_bars'); s(*(b[0], y, b[1]), 'iron_bars')
fill(53, 57, 0, 0, 41, 45, 'smooth_stone'); fill(54, 56, 41, 41, 42, 44, 'yellow_concrete'); fill(54, 56, 42, 43, 42, 44, 'glass'); fill(55, 55, 42, 43, 43, 43, None); fill(54, 56, 44, 44, 42, 44, 'yellow_concrete')
for x in range(20, 63):                                  # the jib, over the garden and the front of the tower
    if not 54 <= x <= 56: s(x, 41, 43, 'yellow_concrete' if x % 3 else 'black_concrete')
for x in range(21, 54):
    if x % 2: s(x, 42, 43, 'iron_bars')
fill(59, 61, 39, 40, 43, 43, 'gray_concrete')
for y in range(33, 41): s(38, y, 43, 'iron_chain')
fill(36, 40, 31, 31, 43, 43, 'spruce_planks'); s(38, 32, 43, 'iron_chain'); s(37, 32, 43, 'iron_lung_head_e'); s(36, 32, 43, 'iron_lung_foot_e')
for x0, x1, h in ((22, 24, 19), (38, 40, 14)):           # scaffolding against the tower
    for x in range(x0, x1+1):
        for z in (29, 30):
            for y in range(1, h-(x-x0)*2 if x0 > 30 else h-(x1-x)*2):
                if not g(x, y, z) or g(x, y, z).startswith('vine'): s(x, y, z, 'scaffolding')
for x, z, b in ((36, 34, 'bricks'), (39, 34, 'white_concrete'), (24, 33, 'bricks'), (52, 34, 'light_blue_linoleum')):   # pallets
    for a in (0, 1):
        for c in (0, 1): s(x+a, 1, z+c, 'spruce_slab'); s(x+a, 2, z+c, b); s(x+a, 3, z+c, b if a or c else None)
for x, z, r, b in ((23, 42, 3, 'sand'), (13, 33, 2.4, 'gravel')):                                 # heaps
    for a in range(-4, 5):
        for c in range(-4, 5):
            for y in range(1, 4):
                if math.hypot(a, c) <= r-(y-1)*1.1: s(x+a, y, z+c, b)
fill(37, 39, 1, 4, 43, 45, 'blue_concrete'); fill(38, 38, 1, 2, 44, 45, None); s(38, 3, 44, None); fill(37, 39, 4, 4, 43, 45, 'white_concrete')   # the toilet, occupied
s(38, 1, 44, 'waiting_patient'); s(38, 3, 45, 'white_concrete')
fill(20, 26, 1, 1, 46, 46, None); fill(20, 26, 2, 5, 46, 46, 'white_concrete'); fill(20, 20, 1, 1, 46, 46, 'spruce_fence'); fill(26, 26, 1, 1, 46, 46, 'spruce_fence')   # the board by the gate
for x in (30, 32): s(x, 1, 45, 'orange_concrete'); s(x, 2, 45, 'lantern')
for i in range(260):
    x, z = R.randint(0, W-1), R.randint(0, D-1)
    if g(x, 0, z) in ('grass_block', 'podzol', 'moss_block') and not g(x, 1, z): s(x, 1, z, R.choice(['short_grass']*5+['fern', 'dead_bush', 'red_mushroom']))
for z in (31, 38, 44):
    for x in (28, 34): s(x, 1, z, 'spruce_fence'); s(x, 2, z, 'spruce_fence'); s(x, 3, z, 'lantern')

# ---- can a player walk the whole raid? (1 block steps up, falls of 3, 2 blocks of headroom)
SOFT = {'beard', 'red_carpet', 'vine_n', 'vine_s', 'vine_e', 'vine_w', 'short_grass', 'fern', 'dead_bush', 'red_mushroom', 'moss_carpet', 'tl_lamp_on', 'tl_lamp_off', 'cobweb', 'potted_dead_bush', 'bouwhek_open_w', 'bouwhek_open_s', 'number_display_n', 'number_display_w', 'scaffolding'}
free = lambda x, y, z: g(x, y, z) is None or g(x, y, z) in SOFT
stand = lambda x, y, z: free(x, y, z) and free(x, y+1, z) and not free(x, y-1, z)
seen = {(31, 1, 40)}; todo = [(31, 1, 40)]
for x, y, z in todo:
    for a, b in ((1,0),(-1,0),(0,1),(0,-1)):
        for c in (1, 0, -1, -2, -3):
            q = (x+a, y+c, z+b)
            if 0 <= q[0] < W and 0 <= q[2] < D and q not in seen and stand(*q) and (c < 1 or free(x, y+2, z)) and (c > -1 or free(x+a, y+1, z+b) and all(free(x+a, k, z+b) for k in range(y+c, y+2))): seen.add(q); todo.append(q)
for name, (x, y, z) in {'ticket machine': (39, 1, 22), 'boss': (49, 1, 18), 'lever': (41, -5, 12), 'morgue': (19, -5, 17), 'ward': (12, 6, 18), 'iron lungs': (43, 6, 18), 'theatre': (16, 11, 18), 'NEXT button': (50, 11, 19), 'roof crate': (18, 16, 14)}.items():
    print('reach', name, any((x+a, y+c, z+b) in seen for a in range(-2, 3) for b in range(-2, 3) for c in (-1, 0, 1)))
for w, bound in (('basement', -5), ('first floor', 6), ('second floor', 11)):   # the only way there past the fences is over the balconies
    assert any(y == bound for _, y, _ in seen), w

# ---- names here -> blocks in the game
def bed(name, part, facing='north'): return f'{name}[facing={facing},part={part}]'
SIDE = {'n': 'north', 's': 'south', 'w': 'west', 'e': 'east'}
STATES = {
    'mint_concrete': 'hospimc:mint_linoleum', 'tl_lamp_on': 'hospimc:tl_lamp[axis=x,lit=true]', 'tl_lamp_off': 'hospimc:tl_lamp[axis=x,lit=false]',
    'smooth_quartz_slab': 'smooth_quartz_slab', 'stone_brick_slab': 'stone_brick_slab', 'spruce_slab': 'spruce_slab[type=top]', 'dark_oak_top_slab': 'dark_oak_slab[type=top]',
    'dark_oak_stairs_e': 'dark_oak_stairs[facing=east]', 'birch_stairs_e': 'birch_stairs[facing=east]',
    'quartz_stairs_e': 'quartz_stairs[facing=east]', 'quartz_stairs_w': 'quartz_stairs[facing=west]',
    'loot_barrel': 'barrel[facing=up]', 'barrel': 'barrel[facing=up]', 'beard': 'light_gray_carpet', 'skull': 'skeleton_skull', 'blue_lamp': 'soul_lantern', 'furnace_w': 'furnace[facing=west]',
    'spruce_leaves': 'spruce_leaves[persistent=true]', 'birch_leaves': 'birch_leaves[persistent=true]', 'campfire': 'campfire[lit=true]', 'iron_chain': 'iron_chain',
    'waiting_bench': 'hospimc:waiting_bench[facing=south]', 'waiting_patient': 'hospimc:waiting_patient[facing=south]', 'number_743': 'hospimc:number_743[facing=south]',
    'ticket_machine': 'hospimc:ticket_machine[facing=north]', 'number_display_n': 'hospimc:number_display[facing=north]', 'number_display_w': 'hospimc:number_display[facing=west]',
    'emergency_generator': 'hospimc:emergency_generator[facing=south]', 'next_button': 'hospimc:next_button[facing=west]', 'morgue_drawer': 'hospimc:morgue_drawer[facing=east]',
    'bouwhek_open_w': 'hospimc:bouwhek[facing=west,open=true]', 'bouwhek_open_s': 'hospimc:bouwhek[facing=south,open=true]', 'bouwhek_shut_s': 'hospimc:bouwhek[facing=south,open=false]',
    'iv_pole': 'hospimc:iv_pole[half=lower]', 'iv_pole_top': 'hospimc:iv_pole[half=upper]', 'icu_monitor': 'hospimc:icu_monitor[facing=south]', 'lab_bench': 'hospimc:lab_bench[facing=north]',
    'medicine_cabinet': 'hospimc:medicine_cabinet[facing=west]', 'archiefkast': 'hospimc:archiefkast[facing=south]',
    'iron_lung_head_e': bed('hospimc:iron_lung', 'head', 'east'), 'iron_lung_foot_e': bed('hospimc:iron_lung', 'foot', 'east'),
    'operating_table_head': bed('hospimc:operating_table', 'head', 'west'), 'operating_table_foot': bed('hospimc:operating_table', 'foot', 'west'),
    'scaffolding': 'scaffolding[distance=0]',
}
for p in ('head', 'foot'):
    for b in ('iron_lung', 'hospital_bed', 'autopsy_table'): STATES[f'{b}_{p}'] = bed('hospimc:' + b, p)
for c in ('white', 'mint', 'light_blue', 'gray'): STATES[c + '_linoleum'] = f'hospimc:{c}_linoleum'
for k, v in SIDE.items(): STATES['vine_' + k] = f'vine[{v}=true]'

# Nobody should get rich by demolishing the place: the drawing's costly blocks become cheap ones that look alike.
STATES |= {'smooth_quartz': 'white_concrete', 'sea_lantern': 'shroomlight', 'iron_block': 'smooth_stone', 'waxed_copper_block': 'terracotta', 'coal_block': 'black_concrete'}

JOINS = {'iron_bars', 'glass_pane'}
THIN = JOINS | SOFT | {k for k, v in STATES.items() if v.startswith('hospimc:') and 'linoleum' not in v} | {
    'smooth_quartz_slab', 'stone_brick_slab', 'spruce_slab', 'dark_oak_top_slab', 'dark_oak_stairs_e', 'birch_stairs_e', 'quartz_stairs_e', 'quartz_stairs_w',
    'spruce_fence', 'lantern', 'blue_lamp', 'skull', 'iron_chain', 'campfire', 'spruce_leaves', 'birch_leaves'}

def state(x, y, z):
    b = B[x, y, z]
    if b == 'bookshelf' and (x * 7 + y * 13 + z * 5) % 4: return 'chiseled_bookshelf[facing=south]'   # three in four were emptied long ago
    if b not in JOINS: return STATES.get(b, b)
    on = [side for side, (a, c) in {'east': (1, 0), 'north': (0, -1), 'south': (0, 1), 'west': (-1, 0)}.items()
          if (n := g(x+a, y, z+c)) and (n in JOINS or n not in THIN)]
    return b + ('[' + ','.join(f'{o}=true' for o in on) + ']' if on else '')

for (x, y, z), b in list(B.items()):
    if b == 'iv_pole' and not g(x, y+1, z): B[x, y+1, z] = 'iv_pole_top'

# Rooms and the air above the garden are written as air, so no hill or cave is left in them. Everything else stays as the world made it.
def is_air(x, y, z):
    if y < 0: return 14 < x < 48 and 9 < z < 25 and y > -7 or 24 < x < 38 and 4 < z < 25 and y > -7
    return y <= 12 or y <= 32 and 3 <= x <= 59 and 3 <= z <= 32

# ---- the file
def nbt(v):
    """(type id, bytes) of a value: str, int, float, list or dict."""
    if isinstance(v, bool): return 1, struct.pack('>b', v)
    if isinstance(v, int): return 3, struct.pack('>i', v)
    if isinstance(v, float): return 6, struct.pack('>d', v)
    if isinstance(v, str): return 8, struct.pack('>H', len(v.encode())) + v.encode()
    if isinstance(v, F32): return 5, struct.pack('>f', v.v)
    if isinstance(v, list):
        items = [nbt(i) for i in v]
        return 9, bytes([items[0][0] if items else 0]) + struct.pack('>i', len(items)) + b''.join(i[1] for i in items)
    out = b''
    for k, i in v.items():
        t, data = nbt(i)
        out += bytes([t]) + nbt(k)[1] + data
    return 10, out + b'\0'

class F32:
    def __init__(self, v): self.v = v

def text(x, y, z, size, lines, background=0):
    """Fixed letters on a wall that looks south."""
    f = lambda *a: [F32(i) for i in a]
    return {'pos': [x, y - Y0, z], 'blockPos': [int(x), int(y) - Y0, int(z)], 'nbt': {
        'id': 'minecraft:text_display', 'text': {'text': '', 'extra': lines}, 'billboard': 'fixed', 'background': background, 'line_width': 400, 'Rotation': f(0., 0.),
        'transformation': {'translation': f(0., 0., 0.), 'left_rotation': f(0., 0., 0., 1.), 'scale': f(size, size, size), 'right_rotation': f(0., 0., 0., 1.)}}}

def line(t, color, **style): return {'text': t, 'color': color, **style}

ENTITIES = [
    text(31.5, 13.9, 30.08, 4., [line('JESSA ZIEKENHUIS', '#1b5fa8', bold=True)]),
    text(23.5, 2.2, 47.08, 1.6, [line('BOUWWERF\n', '#d4380d', bold=True), line('Verboden voor patiënten\n', '#222222'), line('Opening: ', '#222222'),
                                 line('1953', '#888888', strikethrough=True), line(' ', '#222222'), line('1987', '#888888', strikethrough=True), line(' ', '#222222'),
                                 line('2004', '#888888', strikethrough=True), line(' soon', '#1f8a3b', bold=True)]),
]

if __name__ == '__main__':
    palette, blocks = {}, []
    for y in range(Y0, Y1+1):
        for z in range(D):
            for x in range(W):
                if (x, y, z) in B: name = state(x, y, z)
                elif is_air(x, y, z): name = 'air'
                else: continue
                b = {'pos': [x, y - Y0, z], 'state': palette.setdefault(name, len(palette))}
                if g(x, y, z) == 'loot_barrel': b['nbt'] = {'id': 'minecraft:barrel', 'LootTable': 'hospimc:chests/jessa_bouwwerf'}
                blocks.append(b)
    def entry(s):
        name, _, props = s.partition('[')
        e = {'id': name if ':' in name else 'minecraft:' + name}
        if props: e['properties'] = dict(p.split('=') for p in props[:-1].split(','))
        return e
    root = {'DataVersion': 5141, 'size': [W, Y1-Y0+1, D], 'palette': [entry(s) for s in palette], 'blocks': blocks, 'entities': ENTITIES}
    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/data/hospimc/structure/jessa_bouwwerf.nbt')
    os.makedirs(os.path.dirname(out), exist_ok=True)
    data = b'\x0a\0\0' + nbt(root)[1]
    with open(out, 'wb') as f: f.write(gzip.compress(data, 9, mtime=0))
    print(len(palette), 'states,', len(blocks), 'blocks,', os.path.getsize(out) // 1024, 'KB')
