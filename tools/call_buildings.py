"""Draws what stands at the address of every call but the Code Zwarts: data/hospimc/structure/call/*.nbt, see world/CallBuilding.java.
Usage: python3 tools/call_buildings.py      (x = west-east, y = up, z = north-south, the front faces +z, the ground is y 0)

They are only there during the call, and nobody can break them. No chests or other blocks with something in them, and no entities:
the game only puts back blocks. Doorways are open and at least 3 high, because monsters don't open doors. check() counts the places
they can walk to; the game only uses those. Each one goes with a kind of call in CallBuilding.Kind."""
from small_structures import Build

LAMP = 'hospimc:tl_lamp[axis=%s,lit=true]'
OPPOSITE = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}
# You walk through these, and these are too high to step on.
THIN = ('carpet', 'sign', 'torch', 'button', 'short_grass', 'fern', 'poppy', 'dandelion', 'dead_bush', 'cobweb', 'snow[', 'open=true', 'water', 'tl_lamp', 'lantern', 'rail', 'puddle', 'pressure')
TALL = ('fence', '_wall', 'glass_pane', 'iron_bars', 'iv_pole', 'skeleton[', 'curtain')


def h(name, facing='south', **more):
    """One of the mod's own blocks, its front to that side."""
    return f'hospimc:{name}[' + ','.join([f'facing={facing}'] + [f'{k}={v}' for k, v in more.items()]) + ']'


def chair(looks, wood='spruce'): return f'{wood}_stairs[facing={OPPOSITE[looks]}]'


def shell(s, x0, x1, z0, z1, high, wall, floor, roof, base='stone_bricks'):
    """Four walls with a floor (y 0) and a flat roof on top."""
    s.fill(x0, x1, 0, 0, z0, z1, floor); s.walls(x0, x1, 0, 0, z0, z1, base)
    s.walls(x0, x1, 1, high, z0, z1, wall); s.fill(x0, x1, high + 1, high + 1, z0, z1, roof)


def gable(s, x0, x1, z0, z1, y, stairs, inside, end):
    """A roof with the ridge east-west, filled up: nobody gets lost in the attic."""
    i = 0
    while z0 + i <= z1 - i:
        a, b = z0 + i, z1 - i
        s.fill(x0 + 1, x1 - 1, y + i, y + i, a, b, inside)
        for x in (x0 + 1, x1 - 1): s.fill(x, x, y + i, y + i, a, b, end)
        for x in range(x0, x1 + 1):
            if a == b: s.set(x, y + i, a, stairs.replace('_stairs', '_slab')); continue
            s.set(x, y + i, a, f'{stairs}[facing=south]'); s.set(x, y + i, b, f'{stairs}[facing=north]')
        i += 1


def lamps(s, y, xs, zs, axis='x'):
    for x in xs:
        for z in zs: s.set(x, y, z, LAMP % axis)


def spots(s):
    """Where CallBuilding lets patients turn up: a floor, two blocks of air and a roof. And whether you can walk there from outside."""
    def at(x, y, z): return s.b.get((x, y, z))
    def free(x, y, z): b = at(x, y, z); return b is None or any(k in b for k in THIN)
    def stand(x, y, z): return free(x, y, z) and free(x, y + 1, z) and (y == 1 or not free(x, y - 1, z)) and not any(k in (at(x, y - 1, z) or '') for k in TALL)
    seen = {(x, 1, z) for x in range(s.w) for z in range(s.d) if (x in (0, s.w - 1) or z in (0, s.d - 1)) and stand(x, 1, z)}
    todo = list(seen)
    while todo:
        x, y, z = todo.pop()
        for a, c in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for up in (1, 0, -1, -2, -3):
                n = (x + a, y + up, z + c)
                if n in seen or n[1] < 1 or not (0 <= n[0] < s.w and 0 <= n[2] < s.d) or not stand(*n): continue
                if up > 0 and not free(x, y + 2, z) or up < 0 and not all(free(n[0], i, n[2]) for i in range(n[1], y + 2)): continue
                seen.add(n); todo.append(n)
    from small_structures import NOT_SOLID, JOIN
    def solid(b): return b and not any(k in b for k in NOT_SOLID) and not b.endswith(JOIN) and not b.startswith('hospimc:') or b and 'linoleum' in b and 'slab' not in b and 'stairs' not in b
    return {(x, y, z): (x, y, z) in seen for x in range(s.w) for z in range(s.d) for y in range(1, s.h - 1)
            if at(x, y, z) is None and at(x, y + 1, z) is None and (solid(at(x, y - 1, z)) or y == 1 and at(x, 0, z) is None)
            and any(at(x, i, z) for i in range(y + 2, s.h))}


def check(s, outdoors=False):
    found = spots(s)
    good = [p for p, ok in found.items() if ok]
    roomy = sum(all((x, y + i, z) not in s.b for i in range(3)) for x, y, z in good)
    print(f'   {len(good)} places for patients, {roomy} of them for tall ones; {len(found) - len(good)} left out, nobody can walk there')
    return outdoors or roomy > 80


def krot():
    """The house call. The estate agent says: charming, needs some work."""
    s = Build('krot', 13, 14, 13, 'call')
    wall = ['bricks'] * 5 + ['mossy_cobblestone', 'cracked_stone_bricks', 'mud_bricks']
    floor = ['spruce_planks', 'spruce_planks', 'dark_oak_planks']
    s.fill(1, 11, 0, 0, 1, 9, floor); s.walls(1, 11, 0, 0, 1, 9, 'cobblestone'); s.fill(4, 8, 0, 0, 10, 11, ['cobblestone', 'mossy_cobblestone'])
    s.walls(1, 11, 1, 3, 1, 9, wall); s.fill(1, 11, 4, 4, 1, 9, floor); s.walls(1, 11, 4, 4, 1, 9, 'dark_oak_planks'); s.walls(1, 11, 5, 7, 1, 9, wall)
    for x in (1, 11):
        for z in (1, 9): s.fill(x, x, 1, 7, z, z, 'dark_oak_log')
    for i in range(6):                                              # gable roof, ridge east-west
        for x in range(13):
            for z, f in ((i - 0, 'south'), (10 - i, 'north')):
                if i < 5 and s.r.random() < .88: s.set(x, 7 + i, z, f'dark_oak_stairs[facing={f}]')
        for x in (1, 11):
            if i < 5: s.fill(x, x, 8, 7 + i, i, i, wall); s.fill(x, x, 8, 7 + i, 10 - i, 10 - i, wall)
    s.fill(0, 12, 12, 12, 5, 5, 'dark_oak_slab'); s.fill(1, 1, 8, 11, 5, 5, wall); s.fill(11, 11, 8, 11, 5, 5, wall)
    s.fill(9, 9, 9, 13, 2, 2, 'bricks'); s.set(9, 13, 2, 'campfire[lit=false]')
    # the way in: a door that hangs open, and a hole in the side wall
    s.fill(6, 6, 1, 2, 9, 9, None); s.door(6, 1, 9, 'dark_oak', open=True); s.fill(11, 11, 1, 2, 5, 6, None); s.set(11, 3, 5, None)
    s.fill(5, 5, 1, 2, 11, 11, 'dark_oak_fence'); s.fill(7, 7, 1, 2, 11, 11, 'dark_oak_fence'); s.fill(4, 8, 3, 3, 10, 11, 'dark_oak_slab')
    for x in (3, 9):
        for y in (2, 6): s.set(x, y, 9, 'glass_pane'); s.set(x, y, 1, 'glass_pane')
    s.set(9, 6, 9, None); s.set(3, 2, 9, 'dark_oak_trapdoor[facing=south,half=bottom,open=true]'); s.set(1, 6, 5, 'glass_pane'); s.set(1, 2, 5, 'glass_pane')
    s.sign(5, 2, 10, 'south', 'Beware of', 'the dog', '(deceased)', wood='dark_oak'); s.sign(8, 2, 10, 'south', 'NO advertising.', 'NO doctors.', 'NO rusthuis.', wood='dark_oak')
    s.sign(2, 1, 11, 1, 'FOR SALE', 'Charming, needs', 'some work', 'EPC label: Z', wood='oak'); s.set(10, 1, 11, 'dead_bush'); s.set(10, 0, 11, 'coarse_dirt')
    # downstairs
    for i in range(4): s.fill(2, 2, 1, i, 6 - i, 6 - i, 'spruce_planks'); s.set(2, 1 + i, 6 - i, 'spruce_stairs[facing=north]')
    s.fill(2, 2, 4, 4, 4, 6, None)
    s.set(8, 1, 2, 'campfire[lit=false]'); s.fill(9, 9, 1, 3, 2, 2, 'bricks'); s.fill(7, 7, 1, 3, 2, 2, 'bricks'); s.set(8, 3, 2, 'bricks'); s.set(8, 2, 2, 'candle[candles=3,lit=true]')
    s.set(8, 2, 2, None); s.set(6, 1, 2, 'spruce_fence'); s.set(6, 2, 2, 'candle[candles=3,lit=true]'); s.set(8, 1, 5, 'spruce_stairs[facing=south]'); s.set(10, 1, 3, 'bookshelf'); s.set(10, 2, 3, 'potted_dead_bush')
    s.fill(4, 6, 1, 1, 5, 5, 'red_carpet'); s.fill(4, 6, 1, 1, 6, 6, 'red_carpet'); s.set(4, 1, 2, 'cauldron'); s.set(10, 3, 8, 'cobweb'); s.set(2, 3, 8, 'cobweb')
    s.sign(8, 3, 3, 'south', 'Last visit by', 'the huisarts:', '12 March 1987', wood='dark_oak')
    # upstairs
    s.bed(9, 2, 5, 'white_bed'); s.set(10, 5, 2, 'dark_oak_slab'); s.set(10, 6, 2, 'candle[candles=2,lit=true]'); s.set(8, 5, 2, 'skeleton_skull[rotation=1]'); s.set(10, 7, 8, 'cobweb'); s.set(4, 7, 2, 'cobweb')
    s.set(6, 5, 2, 'bookshelf'); s.set(6, 6, 2, 'bookshelf'); s.set(5, 5, 8, 'spruce_stairs[facing=south]')
    s.sign(8, 7, 2, 'south', 'My pills:', 'Mon Tue Wed', 'Thu Fri (1986)', wood='dark_oak')
    s.set(7, 7, 5, 'soul_lantern[hanging=true]'); s.set(7, 8, 5, 'iron_chain[axis=y]')
    for y in range(9, 12): s.set(7, y, 5, 'iron_chain[axis=y]')
    s.set(5, 3, 7, 'soul_lantern[hanging=true]')
    s.scatter(16, 1, ['short_grass', 'dead_bush', 'fern'], 0, 12, 10, 12)
    return s


def springkasteel():
    """Rented for a birthday. Maximum eight kids, says the sign. There are twenty."""
    s = Build('springkasteel', 13, 9, 14, 'call')
    s.fill(0, 12, 0, 0, 0, 13, 'grass_block')
    s.fill(0, 12, 1, 1, 0, 10, 'slime_block')
    for x in range(13):
        for z in range(11):
            edge = x in (0, 12) or z == 0
            if edge:
                c = ('red', 'yellow', 'light_blue')[(x + z) // 2 % 3] + '_wool'
                s.fill(x, x, 1, 3, z, z, c)
                if (x + z) % 2 == 0: s.set(x, 4, z, c)
    s.fill(1, 11, 1, 1, 10, 10, 'yellow_wool')                       # the step you climb on
    for x0, z0, c in ((0, 0, 'red'), (11, 0, 'light_blue'), (0, 9, 'light_blue'), (11, 9, 'red')):
        s.fill(x0, x0 + 1, 1, 5, z0, z0 + 1, c + '_wool'); s.fill(x0, x0 + 1, 6, 6, z0, z0 + 1, 'yellow_wool'); s.set(x0 + (x0 > 0), 7, z0 + (z0 > 0), c + '_wool')
    s.fill(2, 10, 5, 5, 10, 10, 'yellow_wool'); s.fill(5, 7, 6, 6, 10, 10, 'pink_wool'); s.set(6, 7, 10, 'pink_wool')        # the arch
    s.sign(3, 1, 12, 0, 'SPRINGKASTEEL', 'Max. 8 kids', 'SHOES OFF', 'Not our fault'); s.sign(9, 1, 12, 0, 'Trampoline', 'surgeon on', 'speed dial', '- mama')
    s.set(5, 1, 12, 'light_gray_carpet'); s.set(6, 1, 12, 'pink_carpet'); s.set(11, 1, 12, 'spruce_fence'); s.set(11, 2, 12, 'red_wool'); s.set(1, 1, 12, 'spruce_fence'); s.set(1, 2, 12, 'yellow_wool')
    return s


def rijhuis():
    """A Routine Call: a perfectly ordinary Flemish house, with a gnome."""
    s = Build('rijhuis', 17, 13, 14, 'call')
    shell(s, 1, 15, 1, 10, 4, 'bricks', 'oak_planks', 'spruce_planks')
    gable(s, 0, 16, 0, 11, 6, 'dark_oak_stairs', 'dark_oak_planks', 'bricks')
    s.fill(3, 3, 6, 12, 3, 3, 'bricks'); s.fill(7, 8, 1, 3, 10, 10, None); s.fill(6, 9, 4, 4, 11, 11, 'dark_oak_slab[type=top]')
    for x in (3, 4, 11, 12, 13): s.fill(x, x, 2, 3, 10, 10, 'glass_pane'); s.set(x, 1, 11, ['potted_red_tulip', 'potted_allium', 'potted_dandelion'])
    s.fill(11, 12, 1, 3, 1, 1, None); s.fill(4, 5, 2, 3, 1, 1, 'glass_pane'); s.fill(1, 1, 2, 3, 4, 6, 'glass_pane'); s.fill(15, 15, 2, 3, 4, 6, 'glass_pane')
    s.fill(9, 9, 1, 4, 2, 5, 'white_terracotta'); s.fill(9, 9, 1, 3, 3, 4, None)                     # kitchen in the back
    s.fill(13, 14, 1, 1, 2, 2, 'smooth_stone'); s.set(14, 1, 3, 'smooth_stone'); s.set(14, 1, 4, 'cauldron'); s.set(14, 2, 2, 'hospimc:dirty_dishes[facing=west]')
    s.fill(3, 5, 1, 1, 6, 7, 'green_carpet'); s.fill(3, 5, 1, 1, 8, 8, chair('north')); s.set(2, 1, 6, h('armchair', 'east')); s.set(4, 1, 6, 'spruce_slab')
    s.fill(3, 5, 1, 1, 2, 2, 'bookshelf'); s.set(4, 2, 2, 'black_concrete'); s.set(2, 1, 2, 'potted_fern')
    s.set(12, 1, 7, 'spruce_fence'); s.set(12, 2, 7, 'white_carpet'); s.set(11, 1, 7, chair('east')); s.set(13, 1, 7, chair('west')); s.set(7, 1, 2, h('rollator', 'south'))
    s.set(6, 4, 6, 'lantern[hanging=true]'); s.set(12, 4, 5, 'lantern[hanging=true]')
    s.fill(0, 16, 0, 0, 12, 13, 'grass_block'); s.fill(7, 8, 0, 0, 11, 13, 'stone_bricks')
    for x in [*range(0, 7), *range(9, 17)]: s.set(x, 1, 13, 'birch_fence')
    s.set(2, 1, 12, 'red_wool'); s.set(2, 2, 12, 'red_carpet')
    s.sign(9, 2, 11, 'south', 'Fam. Peeters', 'Doctor: ring', 'twice. Everyone', 'else: not home')
    s.sign(6, 2, 11, 'south', 'Beware of', 'the husband'); s.scatter(14, 1, ['poppy', 'dandelion', 'short_grass'], 0, 16, 12, 12)
    return s


def frituur():
    """The other Routine Call. Somebody choked on a bicky burger."""
    s = Build('frituur', 17, 14, 15, 'call')
    s.fill(0, 16, 0, 0, 9, 14, 'smooth_stone')
    shell(s, 1, 15, 1, 8, 4, 'white_concrete', ['white_concrete', 'light_gray_concrete'], 'white_concrete', 'red_concrete')
    for x in range(1, 16): s.set(x, 4, 8, ('red' if x % 2 else 'white') + '_concrete'); s.set(x, 4, 9, 'red_nether_brick_slab[type=top]' if x % 2 else 'quartz_slab[type=top]')
    s.walls(1, 15, 1, 1, 1, 8, 'red_concrete'); s.fill(3, 6, 2, 3, 8, 8, 'glass_pane'); s.fill(10, 13, 2, 3, 8, 8, 'glass_pane')
    s.fill(7, 9, 1, 3, 8, 8, None); s.fill(1, 1, 1, 3, 5, 6, None); s.fill(15, 15, 1, 3, 5, 6, None); s.fill(4, 12, 3, 3, 1, 1, 'black_concrete')
    s.fill(3, 13, 1, 1, 3, 3, 'red_concrete'); s.set(8, 1, 3, None); s.fill(3, 7, 2, 2, 3, 3, 'white_carpet'); s.set(4, 2, 3, 'hospimc:pizza_box[facing=south]')
    for x in (4, 6, 10, 12): s.set(x, 1, 1, 'red_concrete'); s.set(x, 1, 2, 'cauldron')
    s.set(11, 2, 3, 'potted_dead_bush'); s.set(13, 2, 3, h('beer_crate', 'south')); s.set(2, 1, 7, h('beer_crate', 'south')); s.set(14, 1, 7, h('beer_crate', 'west'))
    lamps(s, 4, (4, 8, 12), (5,))
    s.sign(4, 3, 2, 'south', 'Grote friet 3.50', 'Bicky 4.00', 'Defibrillator', '1500.00'); s.sign(12, 3, 2, 'south', 'Sauces:', 'mayo, andalouse,', 'samurai,', 'statins')
    s.fill(6, 6, 6, 6, 4, 6, 'white_concrete'); s.fill(10, 10, 6, 6, 4, 6, 'white_concrete')
    s.sign(6, 2, 9, 'south', "FRITUUR 't", 'INFARCTJE', 'open till late'); s.sign(10, 2, 9, 'south', 'Now with', 'free ECG', '(second portion)')
    for y, r in ((6, 1), (7, 2), (8, 2)):                                       # the cone of fries on the roof
        for x in range(8 - r, 9 + r): s.fill(x, x, y, y, 4, 6, 'red_concrete' if (x + y) % 3 else 'white_concrete')
    for x in range(6, 11):
        for z in range(4, 7): s.fill(x, x, 9, 9 + s.r.randint(1, 4), z, z, 'yellow_concrete')
    for x, c in ((3, 'red'), (13, 'yellow')):                                   # parasols
        s.fill(x, x, 1, 3, 12, 12, 'oak_fence'); s.fill(x - 1, x + 1, 4, 4, 11, 13, c + '_wool'); s.set(x, 5, 12, c + '_carpet')
        s.set(x - 1, 1, 12, chair('east')); s.set(x + 1, 1, 12, chair('west')); s.set(x, 1, 13, 'oak_slab')
    return s


def kinderdagverblijf():
    """Pediatric Ward Outbreak: the daycare. Nap time is over."""
    s = Build('kinderdagverblijf', 19, 11, 18, 'call')
    s.fill(0, 18, 0, 0, 11, 17, 'grass_block')
    shell(s, 1, 17, 1, 11, 4, 'white_concrete', 'birch_planks', 'light_blue_concrete')
    cols = ('red', 'orange', 'yellow', 'lime', 'light_blue', 'magenta')
    for x in range(1, 18):
        for z in (1, 11): s.set(x, 1, z, cols[x % 6] + '_concrete')
    for z in range(1, 12):
        for x in (1, 17): s.set(x, 1, z, cols[z % 6] + '_concrete')
    for i, x in enumerate(range(2, 17, 3)): s.fill(x, x + 1, 6, 7, 5, 6, cols[i % 6] + '_wool'); s.set(x, 8, 5, cols[(i + 2) % 6] + '_wool')   # toy blocks on the roof
    s.fill(8, 10, 1, 3, 11, 11, None); s.fill(7, 11, 4, 4, 12, 12, 'yellow_concrete'); s.fill(17, 17, 1, 3, 8, 9, None); s.fill(3, 4, 1, 3, 1, 1, None)
    for x in (3, 4, 5, 13, 14, 15): s.fill(x, x, 2, 3, 11, 11, 'glass_pane')
    for z in (4, 5, 6): s.fill(1, 1, 2, 3, z, z, 'glass_pane')
    for x in range(12, 17):                                                     # the ball pit
        for z in range(2, 6): s.set(x, 1, z, cols[(x * 2 + z * 3) % 6] + '_carpet')
    s.walls(11, 16, 1, 1, 2, 6, 'orange_wool'); s.set(16, 1, 2, 'orange_wool'); s.fill(12, 15, 1, 1, 3, 5, [c + '_carpet' for c in cols])
    for x in (6, 8): s.bed(x, 2, 1, 'light_blue_bed' if x == 6 else 'pink_bed')
    s.fill(3, 7, 1, 1, 6, 8, 'lime_carpet'); s.set(3, 1, 8, 'red_wool'); s.set(3, 2, 8, 'yellow_wool'); s.set(4, 1, 8, 'light_blue_wool'); s.set(7, 1, 6, 'orange_wool')
    s.set(12, 1, 8, 'birch_slab'); s.set(11, 1, 8, chair('east', 'birch')); s.set(13, 1, 8, chair('west', 'birch')); s.set(15, 1, 10, 'cake')
    s.sign(9, 3, 2, 'south', 'NAP TIME', '13:00 - 13:04'); s.set(9, 3, 1, 'white_concrete'); s.sign(2, 2, 9, 'east', 'Days without', 'biting:', '0')
    lamps(s, 4, (5, 9, 13), (4, 8))
    s.sign(6, 2, 12, 'south', 'Kinderdag-', 'verblijf', 'DE BIJTERTJES'); s.sign(12, 2, 12, 'south', 'Runny nose?', 'Welcome!', 'Everybody has one')
    s.fill(2, 2, 1, 3, 14, 14, 'yellow_concrete'); s.set(3, 1, 14, 'red_concrete'); s.set(3, 2, 14, 'red_concrete'); s.set(4, 1, 14, 'red_concrete'); s.set(1, 1, 14, 'ladder[facing=west]'); s.set(1, 2, 14, 'ladder[facing=west]'); s.set(1, 3, 14, 'ladder[facing=west]')
    s.fill(13, 13, 1, 4, 15, 15, 'oak_log'); s.fill(17, 17, 1, 4, 15, 15, 'oak_log'); s.fill(13, 17, 5, 5, 15, 15, 'oak_log[axis=x]')       # the swing
    for x in (14, 16): s.fill(x, x, 2, 4, 15, 15, 'iron_chain[axis=y]'); s.set(x, 1, 15, 'oak_slab[type=top]')
    s.fill(6, 8, 0, 0, 14, 16, 'sand'); s.scatter(16, 1, ['dandelion', 'short_grass', 'poppy'], 0, 18, 13, 17)
    return s


def vaccinatiecentrum():
    """Flu Season: the vaccination tent, with the queue."""
    s = Build('vaccinatiecentrum', 19, 12, 18, 'call')
    s.fill(0, 18, 0, 0, 15, 17, 'light_gray_concrete')
    shell(s, 1, 17, 1, 14, 4, 'white_wool', 'hospimc:mint_linoleum', 'white_wool', 'smooth_stone')
    for x in range(1, 18, 4): s.fill(x, x, 1, 4, 14, 14, 'light_blue_wool'); s.fill(x, x, 1, 4, 1, 1, 'light_blue_wool')
    for i in range(4):                                                          # three little peaks
        for x0 in (1, 7, 13):
            if i < 3: s.fill(x0 + i, x0 + 4 - i, 6 + i, 6 + i, 3 + i, 12 - i, 'white_wool')
            else: s.fill(x0 + 2, x0 + 2, 9, 9, 6, 9, 'light_blue_wool')
    s.fill(8, 10, 1, 3, 14, 14, None); s.fill(1, 1, 1, 3, 9, 10, None); s.fill(17, 17, 1, 3, 9, 10, None)
    for x in (5, 9, 13): s.fill(x, x, 1, 3, 2, 5, 'light_blue_concrete')        # cubicles along the back wall
    for x in (3, 7, 11, 15): s.set(x, 1, 2, h('armchair', 'south')); s.set(x + 1, 1, 2, 'smooth_stone_slab') if x < 15 else None; s.sign(x, 3, 2, 'south', f'Booth {x // 4 + 1}', ['Left arm', 'Right arm', 'Other left arm', 'Surprise'][x // 4])
    for x in (4, 8, 12): s.set(x, 2, 2, 'potted_cactus') if x == 4 else s.set(x, 2, 2, 'candle[candles=3]')
    s.fill(4, 7, 1, 1, 8, 8, 'birch_fence'); s.fill(11, 14, 1, 1, 8, 8, 'birch_fence'); s.fill(5, 7, 1, 1, 11, 11, 'birch_fence'); s.fill(11, 13, 1, 1, 11, 11, 'birch_fence')
    for x in (2, 3, 4): s.set(x, 1, 13, h('waiting_bench', 'north'))
    for x in (14, 15, 16): s.set(x, 1, 13, h('waiting_bench', 'north'))
    s.iv(16, 1, 5); s.iv(2, 1, 5); lamps(s, 4, (3, 7, 11, 15), (4, 7, 11))
    s.sign(7, 2, 15, 'south', 'FLU SHOTS', 'Queue here', 'Estimated wait:', 'next winter'); s.sign(11, 2, 15, 'south', 'Cough into', 'your elbow.', 'YOUR elbow.')
    s.fill(4, 4, 1, 1, 16, 17, 'birch_fence'); s.fill(14, 14, 1, 1, 16, 17, 'birch_fence')
    return s


def stakerspost():
    """Strike Day: the picket line. Three unions, one barbecue."""
    s = Build('stakerspost', 19, 9, 17, 'call')
    s.fill(0, 18, 0, 0, 0, 16, ['gray_concrete', 'gray_concrete', 'gray_concrete_powder', 'light_gray_concrete_powder'])
    for x0, c, name in ((1, 'red', 'The red one'), (7, 'lime', 'The green one'), (13, 'blue', 'The blue one')):    # the tents
        for x in (x0, x0 + 4):
            for z in (1, 5): s.fill(x, x, 1, 3, z, z, 'spruce_fence')
        s.fill(x0, x0 + 4, 4, 4, 1, 5, c + '_wool'); s.fill(x0 + 1, x0 + 3, 5, 5, 2, 4, c + '_wool'); s.set(x0 + 2, 6, 3, 'white_wool'); s.fill(x0, x0 + 4, 1, 3, 0, 0, c + '_wool')
        s.fill(x0 + 1, x0 + 3, 1, 1, 2, 2, 'spruce_slab'); s.set(x0 + 1, 2, 2, h('beer_crate', 'south')); s.set(x0 + 3, 2, 2, h('pizza_box', 'south')); s.set(x0 + 2, 3, 1, 'lantern[hanging=true]')
        s.set(x0 + 2, 4, 1, c + '_wool'); s.sign(x0 + 2, 2, 1, 'south', 'Union no. ' + str(x0 // 6 + 1), name, 'Coffee: free', 'Work: no')
    for x in [*range(0, 7), *range(12, 19)]:                                    # the barricade of pallets
        s.fill(x, x, 1, s.r.randint(1, 3), 14, 14, ['spruce_planks', 'stripped_oak_log', 'spruce_planks', 'oak_planks']); s.set(x, 1, 15, ['spruce_slab', 'oak_slab', 'spruce_trapdoor[half=bottom,facing=south,open=false]'])
    for x, z in ((4, 9), (14, 9), (9, 11)):                                     # burning barrels
        s.set(x, 1, z, 'cauldron'); s.set(x, 2, z, 'campfire[lit=true]')
        for a, c, d in ((-1, 0, 'east'), (1, 0, 'west')): s.set(x + a * 2, 1, z, 'oak_log[axis=z]')
    for x, c in ((1, 'red'), (17, 'blue'), (8, 'lime'), (10, 'red')):           # flags
        z, x1 = 12 if x in (1, 17) else 7, x + {1: 1, 17: -1, 8: -1, 10: 1}[x]
        s.fill(x, x, 1, 5, z, z, 'oak_fence'); s.fill(min(x, x1), max(x, x1), 6, 7, z, z, c + '_wool')
    s.sign(6, 1, 16, 0, 'STRIKE!', 'We want more', 'nurses and', 'better coffee'); s.sign(12, 1, 16, 0, 'Emergencies?', 'Us too.', 'Honk if you', 'are bleeding'); s.sign(9, 1, 13, 0, 'Management', 'was here', '(1998)')
    s.set(16, 1, 11, 'red_wool'); s.set(16, 2, 11, 'white_wool'); s.set(2, 1, 11, 'red_wool'); s.set(2, 2, 11, 'white_wool')
    return s


def sterrenwacht():
    """Full Moon: the observatory. Somebody had to look at it."""
    s = Build('sterrenwacht', 19, 17, 19, 'call')
    def disc(y, r, b, edge=None):
        for x in range(19):
            for z in range(19):
                d = ((x - 9) ** 2 + (z - 9) ** 2) ** .5
                if d <= r + .3 and (edge is None or d > r - .8): s.set(x, y, z, b)
    disc(0, 8, 'stone_bricks'); disc(0, 7, 'dark_oak_planks')
    for y in range(1, 6): disc(y, 8, ['stone_bricks'] * 5 + ['cracked_stone_bricks', 'polished_andesite'], 1)
    disc(6, 8, 'polished_andesite', 1)
    for i, r in enumerate((8, 7.6, 7, 6, 4.6, 2.8)):                            # the dome, thick enough to close
        disc(7 + i, r, 'oxidized_cut_copper')
        inner = (7, 6.6, 5.8, 4.4, 2.6, 0)[i]
        if inner: disc(7 + i, inner, None)
    disc(13, 1, 'oxidized_cut_copper')
    s.fill(8, 10, 8, 13, 10, 17, None)                                          # the slit it looks out of
    for i in range(8): s.fill(8, 10, 4 + i, 5 + i, 8 + i, 9 + i, 'black_concrete') if i % 7 else s.fill(8, 10, 4 + i, 5 + i, 8 + i, 9 + i, 'gold_block')
    s.fill(9, 9, 1, 4, 8, 8, 'iron_block'); s.fill(8, 10, 1, 1, 7, 9, 'polished_andesite')
    for z in (17, 16, 1, 2): s.fill(8, 10, 1, 3, z, z, None)
    s.fill(7, 7, 1, 3, 17, 17, 'stone_bricks'); s.fill(11, 11, 1, 3, 17, 17, 'stone_bricks')
    for x, z in ((1, 9), (17, 9)): s.fill(x, x, 2, 4, z - 1, z + 1, 'glass_pane')
    s.fill(3, 3, 1, 3, 6, 7, 'bookshelf'); s.fill(15, 15, 1, 3, 6, 7, 'bookshelf'); s.set(4, 1, 12, 'spruce_slab'); s.set(5, 1, 12, chair('west')); s.set(4, 2, 12, 'candle[candles=3,lit=true]')
    s.set(14, 1, 12, 'cartography_table'); s.set(13, 1, 12, chair('east')); s.fill(6, 12, 1, 1, 11, 13, 'blue_carpet'); s.set(9, 1, 12, 'yellow_carpet'); s.set(7, 1, 11, 'white_carpet'); s.set(11, 1, 13, 'white_carpet')
    for x, z in ((4, 9), (14, 9)): s.fill(x, x, 1, 1, z, z, 'stone_brick_wall'); s.set(x, 2, z, 'lantern')
    s.sign(7, 2, 18, 'south', 'STERRENWACHT', 'Open at night.', 'Howling in the', 'garden only'); s.sign(11, 2, 18, 'south', 'Full moon:', 'yes. Again.')
    s.set(9, 0, 18, 'stone_bricks'); s.set(8, 0, 18, 'stone_bricks'); s.set(10, 0, 18, 'stone_bricks')
    return s


def elektriciteitscentrale():
    """Power Outage: where the power should come from."""
    s = Build('elektriciteitscentrale', 19, 16, 16, 'call')
    s.fill(0, 18, 0, 0, 13, 15, 'gray_concrete')
    shell(s, 1, 17, 1, 12, 5, ['light_gray_concrete'] * 4 + ['stone'], 'polished_andesite', 'gray_concrete', 'gray_concrete')
    s.walls(1, 17, 1, 1, 1, 12, 'gray_concrete'); s.walls(1, 17, 7, 7, 1, 12, 'smooth_stone_slab')
    for x in range(2, 17, 3): s.set(x, 1, 12, 'yellow_concrete'); s.set(x + 1, 1, 12, 'black_concrete')
    s.fill(8, 10, 1, 3, 12, 12, None); s.fill(1, 1, 1, 3, 8, 9, None); s.fill(17, 17, 1, 3, 8, 9, None)
    s.fill(4, 6, 4, 4, 12, 12, 'gray_stained_glass'); s.fill(12, 14, 4, 4, 12, 12, 'gray_stained_glass')
    for x0 in (4, 11):                                                          # two generators, both off
        s.fill(x0, x0 + 3, 1, 1, 4, 7, 'gray_concrete'); s.fill(x0, x0 + 3, 2, 3, 4, 7, 'yellow_concrete'); s.fill(x0 + 1, x0 + 2, 2, 2, 7, 7, 'redstone_lamp[lit=false]'); s.fill(x0 + 1, x0 + 2, 4, 5, 5, 5, 'iron_block')
        s.fill(x0 + 1, x0 + 2, 3, 3, 7, 7, 'black_concrete')
    for x in range(3, 16, 2): s.fill(x, x, 2, 3, 2, 2, 'redstone_lamp[lit=false]'); s.set(x, 1, 2, 'black_concrete'); s.set(x + 1, 1, 2, 'gray_concrete') if x < 15 else None; s.fill(x + 1, x + 1, 2, 3, 2, 2, 'gray_concrete') if x < 15 else None
    s.sign(6, 2, 3, 'south', 'DO NOT TOUCH', '(this is how', 'it happened)'); s.sign(12, 2, 3, 'south', 'Generator test:', 'every month', 'Last test: 2009')
    s.set(3, 1, 11, 'spruce_slab'); s.set(4, 1, 11, chair('west')); s.set(3, 2, 11, 'candle[candles=2,lit=true]'); s.set(15, 1, 11, 'candle[candles=3,lit=true]')
    s.set(9, 5, 9, 'soul_lantern[hanging=true]'); s.set(9, 5, 3, 'soul_lantern[hanging=true]')
    for x0 in (3, 13):                                                          # pylons on the roof
        s.fill(x0 + 1, x0 + 1, 7, 13, 4, 4, 'iron_bars'); s.fill(x0, x0 + 2, 10, 10, 4, 4, 'iron_bars'); s.fill(x0 - 1, x0 + 3, 12, 12, 4, 4, 'iron_bars')
        for x in (x0 - 1, x0 + 3): s.set(x, 11, 4, 'white_concrete')
    s.fill(6, 11, 12, 12, 4, 4, 'iron_chain[axis=x]')
    s.sign(7, 2, 13, 'south', 'EMERGENCY', 'GENERATOR', '(is being', 'looked at)'); s.sign(11, 2, 13, 'south', 'DANGER', 'High voltage', '(normally)')
    return s


def blokbib():
    """Exam Week: the study library, three days before Boron & Boulpaep."""
    s = Build('blokbib', 19, 12, 17, 'call')
    shell(s, 1, 17, 1, 14, 5, ['bricks', 'bricks', 'bricks', 'brown_terracotta'], 'dark_oak_planks', 'smooth_stone')
    s.walls(0, 18, 6, 6, 0, 15, 'smooth_stone_slab[type=top]'); s.fill(4, 14, 7, 7, 4, 11, 'light_blue_stained_glass'); s.walls(4, 14, 7, 7, 4, 11, 'smooth_stone'); s.fill(5, 13, 6, 6, 5, 10, 'sea_lantern')
    s.fill(8, 10, 1, 3, 14, 14, None); s.fill(1, 1, 1, 3, 11, 12, None); s.fill(17, 17, 1, 3, 11, 12, None)
    for x in (3, 5, 13, 15): s.fill(x, x, 2, 4, 14, 14, 'glass_pane')
    for x in range(2, 17): s.fill(x, x, 1, 3, 2, 2, 'bookshelf') if x != 9 else None
    for z in (5, 8):
        for x0 in (3, 12): s.fill(x0, x0 + 3, 1, 2, z, z, 'bookshelf')
    for x in (3, 6, 12, 15): s.set(x, 1, 11, 'spruce_slab[type=top]'); s.set(x, 1, 12, chair('north')); s.set(x, 2, 11, ['candle[candles=2,lit=true]', h('syllabus', 'south')])
    s.fill(8, 10, 1, 1, 4, 12, 'red_carpet'); s.set(9, 1, 2, 'spruce_planks'); s.set(9, 2, 2, h('syllabus', 'south'))
    s.set(2, 1, 13, h('pizza_box', 'north')); s.set(16, 1, 13, h('beer_crate', 'north')); s.set(9, 5, 7, 'lantern[hanging=true]')
    s.sign(9, 3, 3, 'south', 'SILENCE', 'Crying is', 'allowed in the', 'toilets'); s.set(9, 3, 2, 'bookshelf')
    s.sign(4, 2, 9, 'south', 'Chapter 37', 'is NOT', 'exam material', '(it is)'); s.sign(13, 2, 9, 'south', 'Reserved for', 'med students', 'since 6:00 AM')
    s.fill(7, 11, 7, 7, 15, 15, 'smooth_stone'); s.fill(7, 11, 8, 9, 15, 15, 'brown_wool'); s.fill(8, 10, 8, 9, 15, 15, 'white_wool'); s.fill(9, 9, 8, 9, 15, 15, 'brown_wool')    # an open book over the door
    s.sign(7, 2, 15, 'south', 'STUDY LIBRARY', 'Open 24/7', 'in the blok'); s.sign(11, 2, 15, 'south', 'Free places:', '0 of 12')
    s.fill(7, 11, 0, 0, 15, 16, 'stone_bricks')
    return s


def rizivkantoor():
    """RIZIV Audit: the inspector's own office. Everything is grey, and stamped."""
    s = Build('rizivkantoor', 19, 14, 17, 'call')
    s.fill(0, 18, 0, 0, 15, 16, 'smooth_stone')
    shell(s, 1, 17, 1, 14, 4, 'light_gray_concrete', 'hospimc:gray_linoleum', 'gray_concrete', 'gray_concrete')
    for y in (6, 7, 9, 10):                                                     # floors nobody has ever been to
        s.walls(1, 17, y, y, 1, 14, 'light_gray_concrete')
        for x in range(3, 17, 2): s.set(x, y, 14, 'gray_stained_glass'); s.set(x, y, 1, 'gray_stained_glass')
        for z in range(3, 14, 2): s.set(1, y, z, 'gray_stained_glass'); s.set(17, y, z, 'gray_stained_glass')
    s.fill(2, 16, 6, 7, 2, 13, 'gray_concrete'); s.fill(1, 17, 8, 8, 1, 14, 'gray_concrete'); s.fill(2, 16, 9, 10, 2, 13, 'gray_concrete'); s.fill(1, 17, 11, 11, 1, 14, 'gray_concrete')
    s.fill(4, 7, 12, 12, 4, 7, 'light_gray_concrete')
    s.fill(8, 10, 1, 3, 14, 14, None); s.fill(1, 1, 1, 3, 7, 8, None); s.fill(17, 17, 1, 3, 7, 8, None)
    for x in (3, 4, 5, 13, 14, 15): s.fill(x, x, 2, 3, 14, 14, 'glass_pane')
    for x0 in (3, 7, 11, 15):                                                   # the counters
        s.set(x0, 1, 4, h('info_desk', 'south', lit='true')); s.set(x0 - 1, 1, 4, 'gray_concrete'); s.set(x0 + 1, 1, 4, 'gray_concrete') if x0 < 15 else None
        s.fill(x0 + 1, x0 + 1, 1, 3, 2, 4, 'gray_concrete') if x0 < 15 else None
        s.sign(x0, 3, 2, 'south', f'LOKET {x0 // 4 + 1}', ['CLOSED', 'CLOSED', 'BACK IN 5 MIN', 'WRONG LOKET'][x0 // 4])
    for x in (3, 7, 11): s.set(x, 1, 4, None)
    for x in (4, 5, 6, 12, 13, 14):
        s.set(x, 1, 10, h('waiting_bench', 'north'))
    for z in (6, 11, 12): s.fill(2, 2, 1, 2, z, z, 'bookshelf'); s.fill(16, 16, 1, 2, z, z, 'bookshelf')
    s.set(16, 1, 5, h('printer', 'west')); s.set(2, 1, 13, 'potted_dead_bush'); s.set(16, 1, 13, 'potted_dead_bush'); lamps(s, 4, (4, 9, 14), (6, 9, 12))
    s.sign(7, 2, 15, 'south', 'R.I.Z.I.V.', 'Inspection', 'Bring 3 copies', 'of everything'); s.sign(11, 2, 15, 'south', 'Form 27B/6', 'is mandatory', 'to enter')
    return s


def parochiezaal():
    """Hypochondriac Convention: the parish hall, two hundred chairs and one microphone."""
    s = Build('parochiezaal', 17, 15, 20, 'call')
    shell(s, 1, 15, 1, 17, 5, ['bricks', 'bricks', 'bricks', 'terracotta'], 'oak_planks', 'spruce_planks')
    for i in range(8):                                                          # gable to the street
        s.fill(1 + i, 15 - i, 6 + i, 6 + i, 1, 17, 'bricks')
        s.fill(1 + i, 1 + i, 6 + i, 6 + i, 0, 18, 'deepslate_tile_stairs[facing=east]') if i < 7 else s.fill(8, 8, 13, 13, 0, 18, 'deepslate_tile_slab')
        s.fill(15 - i, 15 - i, 6 + i, 6 + i, 0, 18, 'deepslate_tile_stairs[facing=west]') if i < 7 else None
    s.fill(0, 0, 5, 5, 0, 18, 'deepslate_tile_stairs[facing=east]'); s.fill(16, 16, 5, 5, 0, 18, 'deepslate_tile_stairs[facing=west]')
    s.fill(7, 9, 1, 3, 17, 17, None); s.fill(1, 1, 1, 3, 12, 13, None); s.fill(15, 15, 1, 3, 12, 13, None); s.fill(7, 9, 8, 9, 17, 17, 'yellow_stained_glass')
    for z in (5, 8, 10): s.fill(1, 1, 2, 4, z, z, 'glass_pane'); s.fill(15, 15, 2, 4, z, z, 'glass_pane')
    s.fill(2, 14, 1, 1, 2, 4, 'spruce_planks'); s.fill(2, 2, 2, 5, 2, 4, 'red_wool'); s.fill(14, 14, 2, 5, 2, 4, 'red_wool'); s.fill(3, 13, 2, 5, 2, 2, 'red_wool')   # the stage
    s.set(8, 2, 4, 'birch_fence'); s.set(8, 3, 4, 'flower_pot'); s.set(5, 2, 3, 'skeleton_skull[rotation=0]')
    for z in (7, 9, 11):
        for x in (3, 4, 5, 6, 10, 11, 12, 13): s.set(x, 1, z, chair('north', 'birch')) if s.r.random() < .85 else None
    s.fill(2, 4, 1, 1, 16, 16, 'spruce_slab[type=top]'); s.set(2, 2, 16, h('beer_crate', 'north')); s.set(4, 2, 16, h('dirty_dishes', 'north')); s.set(3, 2, 16, 'cake'); s.set(13, 1, 16, h('wheelchair', 'north')); s.set(12, 1, 16, h('rollator', 'north'))
    s.sign(8, 4, 3, 'south', 'Hypochondriacs', 'Anonymous', "It's probably", 'a tumour')
    lamps(s, 5, (5, 11), (7, 11, 15))
    s.sign(6, 2, 18, 'south', 'TONIGHT:', 'Rare diseases', 'and how you', 'have them all'); s.sign(10, 2, 18, 'south', 'TOMORROW:', 'Bingo', '(if still alive)')
    s.fill(6, 10, 0, 0, 18, 19, 'stone_bricks')
    return s


def gerechtsgebouw():
    """Lawyers on Site: they brought their own courthouse."""
    s = Build('gerechtsgebouw', 21, 14, 20, 'call')
    s.fill(1, 19, 0, 0, 14, 18, 'smooth_quartz'); s.fill(0, 20, 0, 0, 19, 19, 'polished_andesite'); s.fill(0, 0, 0, 0, 14, 18, 'polished_andesite'); s.fill(20, 20, 0, 0, 14, 18, 'polished_andesite')
    shell(s, 1, 19, 1, 14, 5, 'smooth_quartz', 'dark_oak_planks', 'smooth_quartz', 'polished_andesite')
    s.fill(1, 19, 6, 6, 14, 18, 'smooth_quartz')
    for x in (2, 5, 8, 12, 15, 18): s.fill(x, x, 1, 5, 17, 17, 'quartz_pillar[axis=y]')
    for i in range(5): s.fill(1 + 2 * i, 19 - 2 * i, 7 + i, 7 + i, 15, 18, 'smooth_quartz'); s.fill(2 + 2 * i, 18 - 2 * i, 7 + i, 7 + i, 1, 14, 'gray_concrete')
    s.fill(9, 11, 8, 9, 18, 18, 'gold_block'); s.set(10, 8, 18, 'smooth_quartz')
    s.fill(9, 11, 1, 3, 14, 14, None); s.fill(1, 1, 1, 3, 9, 10, None); s.fill(19, 19, 1, 3, 9, 10, None)
    for x in (4, 6, 14, 16): s.fill(x, x, 2, 4, 14, 14, 'glass_pane')
    for x in (1, 19): s.fill(x, x, 2, 4, 5, 6, 'glass_pane')
    s.fill(7, 13, 1, 1, 2, 3, 'dark_oak_planks'); s.fill(7, 13, 2, 2, 3, 3, 'dark_oak_planks'); s.set(10, 2, 2, chair('south', 'dark_oak')); s.fill(8, 12, 3, 5, 1, 1, 'red_concrete')     # the bench
    s.set(9, 2, 2, None); s.set(6, 1, 2, 'dark_oak_stairs[facing=east]'); s.set(14, 1, 2, 'dark_oak_stairs[facing=west]')
    s.fill(4, 6, 1, 1, 6, 6, 'dark_oak_slab[type=top]'); s.fill(14, 16, 1, 1, 6, 6, 'dark_oak_slab[type=top]'); s.set(5, 1, 7, chair('north', 'dark_oak')); s.set(15, 1, 7, chair('north', 'dark_oak'))
    s.set(4, 2, 6, h('syllabus', 'south')); s.set(16, 2, 6, h('syllabus', 'south'))
    for z in (9, 11):
        for x0 in (3, 13): s.fill(x0, x0 + 4, 1, 1, z, z, chair('north', 'dark_oak'))
    s.fill(9, 11, 1, 1, 5, 13, 'red_carpet')
    for x in (3, 17): s.fill(x, x, 1, 3, 2, 2, 'bookshelf')
    s.sign(10, 4, 2, 'south', 'ALL RISE', '(if your knees', 'allow it)'); s.sign(5, 2, 13, 'north', 'No cure?', 'NO PAY!', '(for the doctor)'); s.set(5, 2, 14, 'smooth_quartz')
    for x in (5, 10, 15): s.set(x, 5, 8, 'lantern[hanging=true]')
    s.sign(8, 2, 15, 'south', 'Lawyers Janssen', '& Janssen', '& Janssen', '(no relation)'); s.sign(12, 2, 15, 'south', 'Slipped on ice?', 'Sue the doctor!')
    return s


def snijzaal():
    """Anatomy Night: the old anatomical theatre, with rows to look down from."""
    s = Build('snijzaal', 19, 14, 19, 'call')
    def ring(y0, y1, r0, r1, b):
        for x in range(19):
            for z in range(19):
                d = max(abs(x - 9), abs(z - 9), (abs(x - 9) + abs(z - 9)) * .72)
                if r0 <= d < r1: s.fill(x, x, y0, y1, z, z, b)
    ring(0, 0, 0, 9, 'hospimc:white_linoleum'); ring(0, 0, 8, 9, 'stone_bricks')
    ring(1, 6, 8, 9, ['stone_bricks', 'stone_bricks', 'stone_bricks', 'mossy_stone_bricks', 'polished_andesite'])
    ring(1, 1, 5, 8, 'dark_oak_planks'); ring(2, 2, 6.4, 8, 'dark_oak_planks')
    ring(7, 7, 0, 9, 'dark_oak_planks'); ring(8, 8, 0, 8, 'deepslate_tiles'); ring(9, 9, 0, 6, 'deepslate_tiles'); ring(10, 10, 0, 4, 'deepslate_tiles'); ring(11, 11, 0, 2, 'glass'); ring(7, 10, 0, 2, 'sea_lantern')
    for z in range(11, 19): s.fill(8, 10, 1, 3, z, z, None)                     # the way in, straight to the table
    for z in range(0, 8): s.fill(8, 10, 1, 3, z, z, None)
    for x in range(8, 11):
        for z in (1, 17): s.set(x, 0, z, 'stone_bricks')
    for x, z in ((1, 6), (1, 12), (17, 6), (17, 12)): s.fill(x, x, 4, 5, z, z, 'glass_pane')
    s.set(9, 1, 8, 'hospimc:autopsy_table[facing=north,part=head]'); s.set(9, 1, 9, 'hospimc:autopsy_table[facing=north,part=foot]')
    s.set(6, 1, 7, 'smooth_stone_slab'); s.set(6, 2, 7, 'skeleton_skull[rotation=2]'); s.set(12, 1, 11, h('organ_scale', 'north')); s.set(12, 1, 7, 'cauldron')
    for x, z in ((3, 6), (3, 12), (15, 6), (15, 12)): s.set(x, 2, z, None)
    for x, z, y in ((2, 9, 3), (16, 9, 3), (4, 5, 2), (14, 13, 2)): s.set(x, y, z, 'skeleton_skull[rotation=%d]' % s.r.randint(0, 15))
    s.sign(7, 3, 18, 'south', 'Theatrum', 'Anatomicum', 'Tonight: the leg', '(find it first)'); s.sign(11, 3, 18, 'south', 'Do NOT feed', 'the teaching', 'material'); s.fill(7, 7, 1, 6, 17, 17, 'stone_bricks'); s.fill(11, 11, 1, 6, 17, 17, 'stone_bricks')
    s.sign(9, 5, 2, 'south', 'Counting bones', 'since 1876.', 'Still 206.', '(205)')
    for x, z in ((5, 9), (13, 9)): s.set(x, 6, z, 'soul_lantern[hanging=true]')
    return s


def duikclub():
    """Diving Club Party: a pool, and the decompression chamber they rented."""
    s = Build('duikclub', 21, 11, 18, 'call')
    s.fill(0, 20, 0, 0, 15, 17, 'smooth_stone')
    shell(s, 1, 19, 1, 14, 6, 'light_blue_concrete', ['white_concrete', 'light_blue_terracotta', 'white_concrete'], 'white_concrete', 'prismarine_bricks')
    s.walls(1, 19, 1, 1, 1, 14, 'dark_prismarine'); s.walls(1, 19, 2, 2, 1, 14, 'prismarine_bricks'); s.fill(5, 15, 7, 7, 4, 11, 'light_blue_stained_glass')
    s.fill(9, 11, 1, 3, 14, 14, None); s.fill(1, 1, 1, 3, 11, 12, None); s.fill(19, 19, 1, 3, 11, 12, None)
    for x in (3, 4, 5, 6, 14, 15, 16, 17): s.fill(x, x, 3, 4, 14, 14, 'glass_pane')
    s.fill(3, 11, 1, 1, 3, 9, 'prismarine_bricks'); s.fill(4, 10, 1, 1, 4, 8, 'water[level=0]'); s.fill(4, 10, 0, 0, 4, 8, 'sea_lantern')       # the pool stands on the floor
    s.set(7, 2, 9, 'smooth_quartz_slab'); s.fill(7, 7, 1, 1, 10, 10, 'prismarine_brick_stairs[facing=north]')
    for y, z0, z1 in ((1, 4, 7), (2, 3, 8), (3, 3, 8), (4, 4, 7)): s.fill(13, 17, y, y, z0, z1, 'yellow_concrete')       # the chamber
    for z in (4, 5, 6, 7): s.fill(13, 13, 2, 3, z, z, 'iron_block')
    s.set(13, 3, 5, 'black_stained_glass'); s.set(13, 3, 6, 'black_stained_glass'); s.fill(15, 15, 2, 3, 8, 8, 'black_stained_glass')
    s.sign(14, 2, 9, 'south', 'DECOMPRESSION', 'CHAMBER', 'Max. 4 people', 'or 1 DJ'); s.sign(16, 2, 9, 'south', 'Rented until', '5 AM')
    s.fill(3, 7, 1, 1, 13, 13, 'spruce_slab'); s.fill(14, 17, 1, 1, 13, 13, 'spruce_slab[type=top]'); s.set(14, 2, 13, h('beer_crate', 'north')); s.set(16, 2, 13, h('beer_crate', 'north')); s.set(17, 2, 13, h('dirty_dishes', 'north'))
    s.set(2, 1, 2, h('sink', 'south')); lamps(s, 6, (4, 10, 16), (3, 12)); s.sign(9, 4, 13, 'north', 'No running.', 'No bombs.', 'No breathing.')
    s.fill(2, 2, 6, 6, 4, 12, 'red_wool'); s.fill(18, 18, 6, 6, 4, 12, 'yellow_wool')
    s.fill(8, 12, 8, 8, 14, 14, 'red_concrete'); s.fill(8, 12, 9, 9, 14, 14, 'red_concrete'); s.set(8, 9, 14, 'white_concrete'); s.set(9, 9, 14, 'white_concrete') ; s.set(11, 8, 14, 'white_concrete'); s.set(12, 8, 14, 'white_concrete'); s.set(10, 8, 14, 'white_concrete'); s.set(10, 9, 14, 'white_concrete')    # the diver's flag
    s.fill(8, 12, 7, 7, 14, 14, 'white_concrete')
    s.sign(8, 2, 15, 'south', 'Diving club', 'DE BENDS', 'PARTY TONIGHT'); s.sign(12, 2, 15, 'south', 'Dress code:', 'wetsuit')
    return s


def congrescentrum():
    """Pharma Congress: a hall full of free pens. Wide open: the CEO is a big man."""
    s = Build('congrescentrum', 23, 13, 21, 'call')
    s.fill(0, 22, 0, 0, 18, 20, 'polished_andesite')
    shell(s, 1, 21, 1, 17, 6, 'white_concrete', ['light_gray_concrete', 'light_gray_concrete', 'white_concrete'], 'white_concrete', 'polished_andesite')
    for x in range(2, 21):
        if x % 4: s.fill(x, x, 1, 5, 17, 17, 'light_blue_stained_glass'); s.fill(x, x, 3, 5, 1, 1, 'light_blue_stained_glass')
    s.fill(9, 13, 1, 4, 17, 17, None); s.fill(1, 1, 1, 4, 11, 13, None); s.fill(21, 21, 1, 4, 11, 13, None); s.fill(9, 13, 0, 0, 5, 20, 'red_concrete')
    for x in range(6, 17):                                                      # the pill on the roof
        for y in range(7, 11):
            for z in range(7, 11):
                if not (x in (6, 16) and (y in (7, 10) or z in (7, 10))): s.set(x, y, z, 'red_concrete' if x < 11 else 'white_concrete')
    for x0, c, a, b in ((2, 'lime', 'STATINS!', 'For everyone.'), (2, 'magenta', 'New antacid', 'Tastes of money'), (17, 'orange', 'Opioids?', 'No no. Mints.'), (17, 'cyan', 'Free pens', 'Doctors only')):
        z = 3 if c in ('lime', 'orange') else 8                                 # the stands
        s.fill(x0, x0 + 3, 1, 3, z, z, c + '_concrete'); s.fill(x0, x0 + 3, 4, 4, z, z + 1, c + '_concrete')
        s.set(x0 + (1 if x0 < 9 else 2), 1, z + 2, c + '_concrete'); s.set(x0 + (1 if x0 < 9 else 2), 2, z + 2, 'flower_pot' if c != 'lime' else 'potted_cactus')
        s.sign(x0 + (1 if x0 < 9 else 2), 2, z + 1, 'south', a, b)
    s.fill(8, 14, 1, 1, 2, 3, 'black_concrete'); s.fill(9, 13, 2, 4, 1, 1, 'blue_concrete'); s.sign(11, 3, 2, 'south', 'KEYNOTE', 'Side effects:', 'a feature'); s.set(13, 2, 3, 'birch_fence'); s.set(13, 3, 3, 'flower_pot')
    s.fill(3, 6, 1, 1, 15, 15, 'smooth_quartz_slab[type=top]'); s.set(3, 2, 15, 'cake'); s.set(4, 2, 15, h('dirty_dishes', 'north')); s.set(6, 2, 15, h('pizza_box', 'north')); s.fill(16, 19, 1, 1, 15, 15, 'smooth_quartz_slab[type=top]'); s.set(17, 2, 15, h('beer_crate', 'north')); s.set(19, 2, 15, 'cake')
    lamps(s, 6, (4, 8, 14, 18), (5, 10, 14))
    s.sign(8, 2, 18, 'south', 'PHARMA CONGRESS', 'Lunch: free', 'Conscience:', 'cloakroom'); s.sign(14, 2, 18, 'south', 'Badge required.', 'Badge = lunch'); s.fill(8, 8, 1, 5, 17, 17, 'white_concrete'); s.fill(14, 14, 1, 5, 17, 17, 'white_concrete')
    return s


def privekliniek():
    """Private Clinic: marble, gold, and a waiting room without anybody waiting. The stairs go up to the Platinum floor."""
    s = Build('privekliniek', 21, 15, 20, 'call')
    s.fill(0, 20, 0, 0, 15, 19, 'grass_block'); s.fill(8, 12, 0, 0, 15, 19, 'smooth_quartz')
    shell(s, 1, 19, 1, 14, 4, 'smooth_quartz', ['calcite', 'smooth_quartz'], 'calcite', 'gold_block')
    s.walls(1, 19, 6, 9, 1, 14, 'smooth_quartz'); s.fill(1, 19, 10, 10, 1, 14, 'smooth_quartz'); s.walls(0, 20, 10, 10, 0, 15, 'quartz_slab[type=bottom]'); s.walls(2, 18, 11, 11, 2, 13, 'quartz_slab')
    s.walls(1, 19, 5, 5, 1, 14, 'gold_block')
    s.fill(9, 11, 1, 3, 14, 14, None); s.fill(1, 1, 1, 3, 10, 11, None); s.fill(19, 19, 1, 3, 10, 11, None)
    for x in (3, 4, 5, 15, 16, 17): s.fill(x, x, 1, 4, 14, 14, 'glass'); s.fill(x, x, 6, 9, 14, 14, 'glass')
    s.fill(8, 12, 6, 9, 14, 14, 'glass')
    for x in (7, 13): s.fill(x, x, 1, 5, 17, 17, 'quartz_pillar[axis=y]')
    s.fill(6, 14, 5, 5, 15, 18, 'smooth_quartz'); s.walls(6, 14, 6, 6, 15, 18, 'quartz_slab')
    for i in range(5): s.fill(2, 3, 1, i, 9 - i, 9 - i, 'smooth_quartz') if i else None; s.fill(2, 3, 1 + i, 1 + i, 9 - i, 9 - i, 'smooth_quartz_stairs[facing=north]')
    s.fill(2, 3, 5, 5, 6, 9, None); s.fill(4, 4, 6, 6, 6, 9, 'birch_fence'); s.fill(2, 3, 6, 6, 10, 10, 'birch_fence')
    s.fill(9, 11, 1, 1, 7, 7, 'gold_block'); s.set(10, 2, 7, 'potted_white_tulip'); s.fill(9, 11, 1, 1, 8, 13, 'white_carpet'); s.fill(7, 13, 1, 4, 3, 3, 'smooth_quartz'); s.fill(9, 11, 2, 3, 3, 3, 'gold_block')
    s.sign(10, 4, 4, 'south', 'Welcome.', 'Card first,', 'then symptoms')
    for x in (15, 17): s.set(x, 1, 7, h('armchair', 'south')); s.set(x, 1, 11, h('armchair', 'north'))
    s.set(16, 1, 9, 'smooth_quartz_slab'); s.set(6, 1, 12, 'potted_azalea_bush'); s.set(14, 1, 12, 'potted_azalea_bush')
    for x in (8, 12, 16): s.bed(x, 2, 6); s.iv(x + 1, 6, 2)                     # the Platinum floor
    s.sign(8, 8, 2, 'south', 'PLATINUM', 'Pillow: 80/night', 'Bed: extra'); s.sign(12, 8, 2, 'south', 'GOLD', 'Doctor included', '(photo of)'); s.sign(16, 8, 2, 'south', 'BASIC', 'Bring your own', 'blood')
    s.fill(7, 16, 6, 6, 8, 10, 'yellow_carpet'); s.set(17, 6, 12, h('armchair', 'west')); s.set(6, 6, 12, 'potted_azalea_bush')
    lamps(s, 4, (6, 10, 16), (6, 11)); lamps(s, 9, (7, 12, 16), (5, 10))
    for x in (2, 4, 16, 18): s.fill(x, x, 1, 2, 17, 17, 'oak_leaves[persistent=true]')
    s.sign(8, 2, 15, 'south', 'KLINIEK DE', 'GOUDEN HEUP', 'Insured only'); s.sign(12, 2, 15, 'south', 'Visiting hours:', 'depends on', 'your bank')
    return s


def brandwondencentrum():
    """Burns Unit Overflow: the wing where it started. The sprinklers were on the list for next year."""
    s = Build('brandwondencentrum', 19, 11, 18, 'call')
    wall = ['white_concrete', 'white_concrete', 'light_gray_concrete', 'black_concrete', 'gray_concrete', 'polished_blackstone_bricks']
    s.fill(0, 18, 0, 0, 15, 17, ['gray_concrete_powder', 'coarse_dirt', 'gravel'])
    shell(s, 1, 17, 1, 14, 4, wall, ['light_gray_concrete', 'gray_concrete', 'black_concrete', 'hospimc:white_linoleum'], ['gray_concrete', 'black_concrete', 'blackstone'], 'blackstone')
    s.walls(1, 17, 6, 6, 1, 14, ['gray_concrete', 'black_concrete', 'light_gray_concrete'])
    for x, z in ((4, 5), (5, 5), (4, 6), (5, 6), (6, 5), (13, 10), (14, 10), (13, 11), (12, 10)): s.set(x, 5, z, None)      # holes in the roof
    for _ in range(12): x, z = s.r.choice([(s.r.randint(1, 17), 14), (s.r.randint(1, 17), 1), (1, s.r.randint(1, 14)), (17, s.r.randint(1, 14))]); s.set(x, 6, z, None)
    s.fill(8, 10, 1, 3, 14, 14, None); s.fill(1, 1, 1, 3, 7, 9, None); s.fill(17, 17, 1, 3, 5, 6, None); s.fill(13, 14, 1, 2, 1, 1, None); s.fill(13, 13, 1, 3, 1, 1, None)
    for x in (3, 4, 14, 15): s.fill(x, x, 2, 3, 14, 14, 'iron_bars')
    for x in (3, 7, 11, 15): s.bed(x, 2, 1); s.set(x + 1, 1, 2, ['coal_block', 'smooth_stone_slab'] if x < 15 else 'coal_block')
    for x in (5, 9, 13): s.fill(x, x, 1, 1, 4, 4, 'iron_bars') if x != 13 else None
    for x, z in ((3, 11), (15, 11), (6, 8), (12, 7)): s.set(x, 1, z, 'netherrack' if (x + z) % 2 else 'coal_block'); s.set(x, 2, z, 'campfire[lit=true]')
    for x, z in ((4, 11), (14, 12), (7, 8), (12, 8)): s.set(x, 1, z, ['blackstone_slab', 'cobbled_deepslate_slab'])
    s.set(9, 4, 8, 'red_concrete'); s.set(5, 4, 11, LAMP.replace('true', 'false') % 'x'); s.set(13, 4, 4, LAMP % 'x'); s.set(5, 4, 3, LAMP % 'x'); s.set(16, 3, 12, 'cobweb'); s.set(2, 3, 13, 'cobweb')
    for x in (3, 9, 15): s.fill(x, x, 7, 8, 5, 5, 'black_concrete') if x != 9 else s.set(9, 6, 7, 'campfire[lit=true,signal_fire=true]')
    for x, z in ((4, 9), (11, 3), (15, 7)): s.set(x, 6, z, 'campfire[lit=true]')
    s.sign(7, 2, 15, 'south', 'BURNS UNIT', 'Full. Please', 'burn somewhere', 'else'); s.sign(11, 2, 15, 'south', 'Fire drill:', 'today. Very', 'realistic.')
    s.sign(9, 3, 2, 'south', 'NO SMOKING', '(we mean it', 'this time)'); s.scatter(8, 1, ['dead_bush', 'cobblestone_slab', 'dead_bush'], 0, 18, 16, 17)
    return s


def gesloten_afdeling():
    """Closed Ward Open Day: one corridor, eight padded rooms, all of them open."""
    s = Build('gesloten_afdeling', 21, 11, 18, 'call')
    s.fill(8, 12, 0, 0, 16, 17, 'stone_bricks')
    shell(s, 1, 19, 1, 15, 4, ['light_gray_terracotta', 'light_gray_terracotta', 'white_terracotta'], 'hospimc:light_blue_linoleum', 'gray_concrete')
    s.walls(1, 19, 6, 6, 1, 15, 'stone_brick_wall')
    s.fill(2, 18, 1, 4, 5, 5, 'light_blue_terracotta'); s.fill(2, 18, 1, 4, 11, 11, 'light_blue_terracotta')
    s.fill(9, 11, 1, 3, 15, 15, None); s.fill(8, 8, 1, 4, 11, 14, 'light_blue_terracotta'); s.fill(12, 12, 1, 4, 11, 14, 'light_blue_terracotta'); s.fill(9, 11, 1, 3, 11, 11, None)   # the hall
    s.fill(1, 1, 1, 3, 7, 9, None); s.fill(19, 19, 1, 3, 7, 9, None)
    rooms = [(2, 5, 2, 4), (7, 9, 2, 4), (11, 13, 2, 4), (15, 18, 2, 4), (2, 7, 12, 14), (13, 18, 12, 14)]
    for x in (6, 10, 14): s.fill(x, x, 1, 4, 1, 4, 'white_wool')
    for i, (x0, x1, z0, z1) in enumerate(rooms):                                # padded, with a barred window to the corridor
        back, front = (1, 5) if z0 == 2 else (15, 11)
        s.fill(x0, x1, 1, 3, back, back, 'white_wool'); s.fill(x0, x1, 0, 0, z0, z1, 'white_wool')
        s.fill(x0, x0 + 1, 1, 3, front, front, None); s.set(x1, 2, front, 'iron_bars'); s.set(x1, 3, front, 'iron_bars')
        s.set(x1, 1, 2 if z0 == 2 else 14, 'white_wool')
    for x in (1, 19):
        for z0 in (2, 12): s.fill(x, x, 1, 3, z0, z0 + 2, 'white_wool')
    for x, a, b in ((6, 'Room 1', 'Napoleon'), (10, 'Room 2', 'Also Napoleon'), (14, 'Room 3', 'The real one')): s.sign(x, 2, 6, 'south', a, b); s.set(x, 2, 5, 'light_blue_terracotta')
    s.set(3, 1, 13, h('armchair', 'east')); s.set(17, 1, 13, h('wheelchair', 'west')); s.sign(8, 2, 10, 'north', 'SHHHHH', 'No running.', 'They hear you.'); s.sign(12, 2, 10, 'north', 'Way out:', '<-- or -->', '(voices differ)')
    lamps(s, 4, (4, 10, 16), (8,)); lamps(s, 4, (4, 8, 12, 16), (3,), 'z'); s.set(10, 4, 13, LAMP % 'x'); s.set(4, 4, 13, LAMP.replace('true', 'false') % 'x'); s.set(16, 4, 13, LAMP % 'x')
    s.fill(8, 12, 5, 5, 16, 16, 'gray_concrete'); s.fill(8, 12, 7, 8, 15, 15, 'light_gray_terracotta'); s.set(10, 8, 15, 'black_concrete')
    s.sign(8, 2, 16, 'south', 'CLOSED WARD', 'Open day!', '(that was', 'the mistake)'); s.sign(12, 2, 16, 'south', 'Please close', 'the door.', 'PLEASE.')
    for x in (3, 5, 15, 17): s.set(x, 3, 15, 'iron_bars')
    return s


def kersthuis():
    """Man Stuck in a Chimney: the house below him. The top of the chimney, with the boots, is world/Chimney.java: it stands on the block at KERST_CHIMNEY."""
    s = Build('kersthuis', 19, 13, 18, 'call')
    s.fill(0, 18, 0, 0, 14, 17, 'snow_block'); s.fill(8, 10, 0, 0, 13, 17, 'spruce_planks')
    shell(s, 2, 16, 2, 13, 4, 'spruce_planks', 'oak_planks', 'spruce_planks', 'cobblestone')
    for x in (2, 16):
        for z in (2, 13): s.fill(x, x, 1, 5, z, z, 'spruce_log')
    gable(s, 1, 17, 1, 14, 6, 'smooth_quartz_stairs', 'spruce_planks', 'spruce_planks')   # white: it snowed
    s.fill(8, 10, 1, 3, 13, 13, None); s.fill(2, 2, 1, 3, 9, 10, None); s.fill(16, 16, 1, 3, 9, 10, None)
    for x in (4, 5, 13, 14): s.fill(x, x, 2, 3, 13, 13, 'glass_pane'); s.set(x, 1, 14, 'spruce_leaves[persistent=true]')
    s.fill(8, 10, 1, 12, 2, 4, 'bricks'); s.set(9, 1, 4, 'campfire[lit=false]'); s.set(9, 2, 4, None); s.fill(7, 11, 3, 3, 5, 5, 'spruce_slab[type=top]')     # the fireplace, and all the way up
    s.set(7, 2, 5, None); s.set(8, 4, 5, 'candle[candles=3,lit=true]'); s.set(10, 4, 5, 'candle[candles=2,lit=true]')
    s.fill(7, 11, 1, 1, 6, 8, 'red_carpet'); s.set(5, 1, 7, h('armchair', 'east')); s.set(13, 1, 7, h('armchair', 'west'))
    s.set(13, 1, 11, 'spruce_log'); s.fill(12, 14, 2, 2, 10, 12, 'spruce_leaves[persistent=true]'); s.fill(13, 13, 3, 4, 11, 11, 'spruce_leaves[persistent=true]')            # the tree
    for x, z in ((12, 11), (14, 11), (13, 10), (13, 12)): s.set(x, 3, z, 'spruce_leaves[persistent=true]')
    s.set(11, 1, 11, 'red_wool'); s.set(12, 1, 9, 'lime_wool'); s.set(14, 1, 9, 'light_blue_wool')
    s.set(4, 1, 4, 'spruce_fence'); s.set(4, 2, 4, 'white_carpet'); s.set(3, 1, 4, chair('east')); s.set(5, 1, 4, chair('west')); s.set(14, 1, 4, 'cake')
    for x, z in ((5, 9), (13, 6), (9, 9)): s.set(x, 4, z, 'lantern[hanging=true]')
    s.sign(6, 3, 3, 'south', 'Milk + cookies', '= 640 kcal', '(x 400 million)'); s.set(6, 3, 2, 'spruce_planks')
    s.sign(7, 2, 14, 'south', 'The chimney is', 'NOT a door.', 'The door is', 'a door.'); s.sign(11, 2, 14, 'south', 'Merry X-ray')
    s.set(3, 1, 16, 'snow_block'); s.set(3, 2, 16, 'white_wool'); s.set(3, 3, 16, 'carved_pumpkin[facing=south]')
    for x in (6, 12): s.set(x, 1, 16, 'spruce_fence'); s.set(x, 2, 16, 'lantern')
    return s


ALL = (krot, springkasteel, rijhuis, frituur, kinderdagverblijf, vaccinatiecentrum, stakerspost, sterrenwacht, elektriciteitscentrale, blokbib, rizivkantoor, parochiezaal, gerechtsgebouw,
       snijzaal, duikclub, congrescentrum, privekliniek, brandwondencentrum, gesloten_afdeling, kersthuis)

if __name__ == '__main__':
    for draw in ALL:
        s = draw(); s.save()
        if draw not in (krot, springkasteel): assert check(s, draw is stakerspost), s.id
