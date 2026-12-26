"""Builds the ten small structures you stumble on in the overworld and everything the game needs to place them.
Usage: python3 tools/small_structures.py      (x = west-east, y = up, z = north-south, the front faces +z, the ground is y 0)

Writes data/hospimc/: structure/small/*.nbt, loot_table/chests/small/*.json, worldgen/{structure,template_pool,structure_set}/ and the
biome tags. They are plain jigsaw structures of one piece, so there is no Java behind them. Every land biome belongs to exactly one, also
those of the Terralith mod (TERRALITH below)."""
import gzip, json, os, random, struct

DATA = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/data/hospimc')
SPACING, SEPARATION = 20, 8          # chunks: about one per 320 by 320 blocks of land
SIDES = {'north': (0, -1), 'east': (1, 0), 'south': (0, 1), 'west': (-1, 0)}
JOIN = ('glass_pane', 'iron_bars', '_fence')                     # these connect to their neighbours
NOT_SOLID = ('carpet', 'sign', 'slab', 'stairs', 'lantern', 'torch', 'campfire', 'chain', 'button', 'ladder', 'potted', 'skull', 'head', 'cobweb', 'water',
             'candle', 'trapdoor', 'cauldron', '_bed', 'iv_pole', 'tl_lamp', 'shelf', 'leaves', 'chest', 'vine', 'air', 'short_grass',
             'decorated_pot', 'composter', 'poppy', 'fern', 'door', 'mushroom', 'pressure_plate', 'snow[', 'azalea', 'dead_bush', 'cake')


class F32:
    def __init__(self, v): self.v = v


def nbt(v):
    """(type id, bytes) of a value: bool, int, float (double), F32, str, list or dict."""
    if isinstance(v, bool): return 1, struct.pack('>b', v)
    if isinstance(v, int): return 3, struct.pack('>i', v)
    if isinstance(v, float): return 6, struct.pack('>d', v)
    if isinstance(v, F32): return 5, struct.pack('>f', v.v)
    if isinstance(v, str): return 8, struct.pack('>H', len(v.encode())) + v.encode()
    if isinstance(v, list):
        items = [nbt(i) for i in v]
        return 9, bytes([items[0][0] if items else 0]) + struct.pack('>i', len(items)) + b''.join(i[1] for i in items)
    out = b''
    for k, i in v.items():
        t, data = nbt(i)
        out += bytes([t]) + nbt(k)[1] + data
    return 10, out + b'\0'


class Build:
    def __init__(self, id, w, h, d):
        self.id, self.w, self.h, self.d = id, w, h, d
        self.b, self.data, self.entities, self.r = {}, {}, [], random.Random(id)

    def set(self, x, y, z, b, data=None):
        assert 0 <= x < self.w and 0 <= y < self.h and 0 <= z < self.d, (self.id, x, y, z)
        if isinstance(b, (list, tuple)): b = self.r.choice(b)
        self.data.pop((x, y, z), None)
        if b is None: self.b.pop((x, y, z), None); return
        self.b[x, y, z] = b
        if data: self.data[x, y, z] = data

    def fill(self, x0, x1, y0, y1, z0, z1, b):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1): self.set(x, y, z, b)

    def walls(self, x0, x1, y0, y1, z0, z1, b):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1): self.fill(x, x, y0, y1, z, z, b)

    def scatter(self, n, y, blocks, x0=0, x1=None, z0=0, z1=None):
        """Loose things on the ground, only where there's nothing yet."""
        for _ in range(n):
            x, z = self.r.randint(x0, (self.w if x1 is None else x1 + 1) - 1), self.r.randint(z0, (self.d if z1 is None else z1 + 1) - 1)
            if (x, y, z) not in self.b: self.set(x, y, z, blocks)

    def loot(self, x, y, z, facing='south', kind='chest'):
        self.set(x, y, z, f'{kind}[facing={facing}]', {'id': f'minecraft:{kind}', 'LootTable': f'hospimc:chests/small/{self.id}'})

    def sign(self, x, y, z, facing, *lines, wood='oak', color='black'):
        """On the wall behind it, or with a facing of 0-15 on a post (0 = looks south)."""
        wall = isinstance(facing, str)
        lines = [*lines, '', '', '', ''][:4]
        assert all(len(l) <= 17 for l in lines), lines
        self.set(x, y, z, f'{wood}_wall_sign[facing={facing}]' if wall else f'{wood}_sign[rotation={facing}]',
                 {'id': 'minecraft:sign', 'is_waxed': True, 'front_text': {'messages': lines, 'color': color, 'has_glowing_text': False}})

    def text(self, x, y, z, size, text, color):
        """Big letters on a wall that looks south."""
        f = lambda *a: [F32(float(i)) for i in a]
        self.entities.append(((x, y, z), {
            'id': 'minecraft:text_display', 'text': {'text': text, 'color': color, 'bold': True}, 'billboard': 'fixed', 'background': 0, 'line_width': 400,
            'Rotation': f(0, 0), 'transformation': {'translation': f(0, 0, 0), 'left_rotation': f(0, 0, 0, 1), 'scale': f(size, size, size), 'right_rotation': f(0, 0, 0, 1)}}))

    def mob(self, x, y, z, kind, name=None, head=None, chest='hospimc:patient_gown', health=None):
        """Stays where it is until somebody comes, however long that takes. The hat keeps the sun off."""
        e = {'id': 'minecraft:' + kind, 'PersistenceRequired': True}
        if name: e |= {'CustomName': name, 'Tags': ['hospimc_rolled']}
        worn = {k: {'id': v, 'count': 1} for k, v in (('head', head), ('chest', chest)) if v}
        if worn: e |= {'equipment': worn, 'drop_chances': {k: F32(0.) for k in worn}}
        if health: e |= {'attributes': [{'id': 'minecraft:max_health', 'base': float(health)}], 'Health': F32(float(health))}
        self.entities.append(((x + .5, float(y), z + .5), e))

    def bed(self, x, z, y=1, block='hospimc:hospital_bed', facing='north'):
        """x, z = the head; facing = where the head points."""
        a, c = SIDES[facing]
        self.set(x, y, z, f'{block}[facing={facing},part=head]'); self.set(x - a, y, z - c, f'{block}[facing={facing},part=foot]')

    def iv(self, x, y, z):
        self.set(x, y, z, 'hospimc:iv_pole[half=lower]'); self.set(x, y + 1, z, 'hospimc:iv_pole[half=upper]')

    def door(self, x, y, z, wood, facing='north', open=False):
        for i, half in enumerate(('lower', 'upper')): self.set(x, y + i, z, f'{wood}_door[facing={facing},half={half},hinge=left,open={str(open).lower()}]')

    def state(self, x, y, z):
        b = self.b[x, y, z]
        if '[' in b or not b.endswith(JOIN): return b
        def joins(n): return n and (n.endswith(JOIN) if '[' not in n else False) or n and not any(k in n for k in NOT_SOLID)
        on = [side for side, (a, c) in SIDES.items() if joins(self.b.get((x + a, y, z + c)))]
        return b + ('[' + ','.join(f'{o}=true' for o in on) + ']' if on else '')

    def save(self):
        palette, blocks = {}, []
        for y in range(self.h):
            for z in range(self.d):
                for x in range(self.w):
                    if (x, y, z) in self.b: s = self.state(x, y, z)
                    elif y: s = 'air'                     # no hill sticks into it; the ground stays as the world made it
                    else: continue
                    e = {'pos': [x, y, z], 'state': palette.setdefault(s, len(palette))}
                    if (x, y, z) in self.data: e['nbt'] = self.data[x, y, z]
                    blocks.append(e)
        def entry(s):
            name, _, props = s.partition('[')
            e = {'id': name if ':' in name else 'minecraft:' + name}
            if props: e['properties'] = dict(p.split('=') for p in props[:-1].split(','))
            return e
        root = {'DataVersion': 5141, 'size': [self.w, self.h, self.d], 'palette': [entry(s) for s in palette], 'blocks': blocks,
                'entities': [{'pos': [float(i) for i in p], 'blockPos': [int(i) for i in p], 'nbt': e} for p, e in self.entities]}
        path = os.path.join(DATA, 'structure/small', self.id + '.nbt')
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, 'wb') as f: f.write(gzip.compress(b'\x0a\0\0' + nbt(root)[1], 9, mtime=0))
        print(f'{self.id}: {self.w}x{self.h}x{self.d}, {len(self.b)} blocks, {os.path.getsize(path)} bytes')


# ---------------------------------------------------------------- the ten buildings

def wachtapotheek():
    """The pharmacy on duty. It isn't."""
    s = Build('wachtapotheek', 13, 12, 12)
    wall = ['white_concrete'] * 5 + ['calcite', 'light_gray_concrete']
    s.fill(1, 11, 0, 0, 1, 9, 'hospimc:white_linoleum'); s.fill(1, 11, 0, 0, 10, 11, ['stone_bricks', 'cracked_stone_bricks', 'mossy_stone_bricks'])
    s.walls(1, 11, 0, 0, 1, 9, 'stone_bricks')
    s.walls(1, 11, 1, 4, 1, 9, wall); s.fill(1, 11, 5, 5, 1, 9, 'light_gray_concrete'); s.walls(1, 11, 6, 6, 1, 9, 'smooth_stone_slab')
    s.fill(2, 4, 2, 3, 9, 9, 'glass_pane'); s.fill(8, 10, 2, 3, 9, 9, 'glass_pane'); s.set(3, 3, 9, None); s.set(9, 2, 9, 'cobweb')
    s.fill(5, 7, 1, 3, 9, 9, 'white_concrete'); s.door(6, 1, 9, 'iron', open=True); s.set(6, 0, 9, 'stone_bricks')
    s.fill(4, 8, 4, 4, 10, 10, 'green_concrete'); s.text(6.5, 4.25, 11.05, 1.1, 'WACHTAPOTHEEK', '#ffffff')
    for x in range(4, 9):                                         # the green cross on the roof
        for y in range(6, 11):
            if x == 6 or y == 8: s.set(x, y, 8, 'lime_concrete')
    s.sign(5, 2, 10, 'south', 'On duty tonight:', 'not us. Nearest', 'pharmacy: 47 km')
    s.sign(7, 2, 10, 'south', 'Ring the bell.', 'It was stolen.', 'Ring anyway.')
    s.fill(2, 7, 1, 1, 5, 5, 'smooth_stone'); s.set(6, 2, 5, 'potted_dead_bush')
    for x in (2, 3, 4, 7, 8): s.fill(x, x, 1, 2, 2, 2, 'birch_shelf[facing=south]')
    for x in (2, 3, 8, 9, 10): s.set(x, 3, 2, 'spruce_slab[type=top]')
    s.loot(5, 1, 2); s.loot(10, 1, 2, 'south', 'barrel'); s.set(10, 1, 3, 'barrel[facing=up]'); s.set(10, 2, 2, 'barrel[facing=up]')
    s.sign(5, 3, 2, 'south', 'Painkillers:', 'only for people', 'with pain')
    s.set(6, 4, 4, 'hospimc:tl_lamp[axis=x]'); s.set(2, 4, 2, 'cobweb'); s.set(10, 4, 8, 'cobweb'); s.fill(2, 2, 1, 1, 7, 8, 'birch_stairs[facing=west]')
    s.mob(8, 1, 7, 'zombie', 'Customer Without a Prescription'); s.mob(4, 1, 3, 'zombie', 'Trainee Pharmacist', chest='hospimc:white_coat')
    s.scatter(16, 1, ['short_grass', 'short_grass', 'poppy', 'fern'], 0, 0); s.scatter(8, 1, ['short_grass', 'dandelion'], 12, 12)
    return s


def frituur_de_bypass():
    """Fries, sponsored by cardiology."""
    s = Build('frituur_de_bypass', 15, 9, 13)
    s.fill(2, 12, 0, 0, 1, 6, 'smooth_stone'); s.fill(1, 13, 0, 0, 7, 11, ['gravel', 'gravel', 'coarse_dirt', 'stone_brick_slab[type=double]'])
    for x in range(2, 13):
        c = 'red_concrete' if x % 2 else 'white_concrete'
        s.fill(x, x, 1, 4, 1, 1, c); s.fill(x, x, 1, 1, 6, 6, c); s.set(x, 4, 6, c)
        s.set(x, 4, 7, ('red' if x % 2 else 'white') + '_wool'); s.set(x, 3, 8, ('red' if x % 2 else 'white') + '_wool')
    for x in (2, 12):
        for z in range(1, 7): s.fill(x, x, 1, 4, z, z, 'white_concrete' if z % 2 else 'red_concrete')
    for x in (2, 12): s.fill(x, x, 1, 2, 8, 8, 'spruce_fence')
    s.fill(2, 12, 5, 5, 1, 6, 'smooth_stone_slab'); s.fill(3, 11, 2, 2, 6, 6, 'smooth_stone_slab'); s.fill(4, 10, 6, 7, 5, 5, 'yellow_concrete')
    s.set(3, 6, 5, 'yellow_concrete'); s.set(11, 6, 5, 'yellow_concrete'); s.text(7.5, 6.55, 6.05, 1.35, 'FRITUUR DE BYPASS', '#c0201c')
    for x, y in ((5, 8), (7, 8), (9, 8)): s.set(x, y, 5, 'yellow_concrete')                      # the fries stick out of the sign
    s.door(12, 1, 3, 'spruce', 'west', True)
    s.fill(3, 7, 1, 1, 2, 2, 'smoker[facing=south,lit=false]'); s.set(8, 1, 2, 'smooth_stone'); s.set(8, 2, 2, 'cake')
    s.loot(10, 1, 2); s.loot(9, 1, 2, 'south', 'barrel'); s.set(3, 3, 2, 'cobweb'); s.set(11, 3, 5, 'cobweb'); s.set(7, 4, 3, 'hospimc:tl_lamp[axis=x]')
    s.sign(5, 3, 2, 'south', 'Large: 1 stent', 'Family: 4 stents'); s.sign(7, 3, 2, 'south', 'Frying fat last', 'changed: 1998')
    s.sign(3, 1, 7, 'south', 'Salad?', 'Second opinion.'); s.sign(7, 1, 7, 'south', 'Sponsored by', 'Cardiologie', 'UZ. See you soon!'); s.sign(11, 1, 7, 'south', 'AED: behind', 'the mayonnaise')
    for x in (4, 10):                                                 # picnic tables
        s.fill(x - 1, x + 1, 1, 1, 10, 10, 'spruce_slab[type=top]'); s.fill(x - 1, x + 1, 1, 1, 12, 12, 'spruce_stairs[facing=south]'); s.set(x, 2, 10, 'potted_cactus' if x > 5 else 'candle[candles=1,lit=false]')
    s.mob(7, 1, 4, 'zombie', 'Fritkot Owner, BMI 41', head='minecraft:carved_pumpkin', chest=None, health=40); s.mob(12, 1, 10, 'zombie', 'Loyal Customer')
    s.scatter(14, 1, ['short_grass', 'fern'], 0, 1); s.scatter(6, 1, ['short_grass'], 13, 14)
    return s


def mug_crash():
    """The MUG helicopter that found the only cactus for miles."""
    s = Build('mug_crash', 19, 9, 15)
    for x in range(3, 17):                                          # the skid mark
        for z in range(4, 11):
            if abs(z - 7) < 3 - (x < 6) + s.r.random() - .5: s.set(x, 0, z, ['coarse_dirt', 'gravel', 'black_concrete_powder', 'coarse_dirt'])
    Y, W, R = 'yellow_concrete', 'white_concrete', 'red_concrete'
    s.fill(4, 9, 1, 4, 5, 9, W); s.fill(4, 9, 2, 2, 5, 9, R); s.fill(4, 9, 4, 4, 5, 9, Y); s.fill(5, 9, 2, 3, 6, 8, None); s.fill(5, 9, 1, 1, 6, 8, 'gray_concrete')
    s.fill(3, 3, 1, 2, 5, 9, Y); s.fill(3, 3, 3, 3, 6, 8, 'black_stained_glass'); s.fill(4, 4, 3, 3, 5, 9, 'black_stained_glass'); s.fill(4, 4, 2, 2, 6, 8, 'gray_concrete'); s.set(3, 3, 7, None)
    s.fill(6, 7, 2, 3, 9, 9, None); s.fill(6, 7, 1, 1, 10, 10, 'smooth_stone_slab'); s.set(9, 4, 5, None); s.set(9, 3, 5, None); s.set(8, 4, 5, None)
    s.fill(10, 10, 1, 3, 6, 8, Y); s.set(10, 3, 6, None); s.fill(11, 11, 2, 2, 7, 7, Y)
    s.fill(13, 16, 1, 1, 9, 9, Y); s.set(14, 1, 9, W); s.fill(17, 17, 1, 3, 9, 9, R); s.set(16, 2, 9, 'iron_bars'); s.set(18, 3, 9, 'iron_bars')      # the tail came off
    s.fill(7, 7, 5, 6, 7, 7, 'light_gray_concrete')
    for i in range(1, 6): s.set(7 - i, 6, 7, 'smooth_stone_slab')
    for i in range(1, 4): s.set(7, 6, 7 + i, 'smooth_stone_slab')
    s.fill(10, 15, 1, 1, 12, 12, 'smooth_stone_slab'); s.set(12, 1, 3, 'smooth_stone_slab'); s.set(13, 1, 3, 'smooth_stone_slab'); s.set(14, 1, 2, 'smooth_stone_slab')
    s.set(10, 4, 7, 'campfire[lit=true,signal_fire=true]'); s.set(12, 1, 7, 'fire'); s.set(12, 0, 7, 'netherrack')
    s.text(6, 4.1, 10.03, 1.2, 'MUG', '#c0201c')
    s.loot(8, 2, 6); s.bed(9, 7, 2, facing='east'); s.iv(9, 2, 8); s.loot(13, 1, 11, 'south', 'barrel'); s.set(15, 1, 6, 'barrel[facing=east]')
    s.sign(5, 1, 11, 0, 'We have landed.', 'Technically.', '', '- the pilot'); s.sign(1, 1, 7, 4, 'PARKING', 'max. 30 minutes', 'Helicopters: €80')
    s.set(2, 1, 6, 'chiseled_sandstone'); s.set(2, 2, 6, 'potted_cactus')
    s.mob(12, 1, 10, 'husk', 'Pilot, 4,000 Landings, 3,999 Good', health=30); s.mob(14, 1, 5, 'husk', 'Passenger Who Said "I Know a Shortcut"'); s.mob(5, 1, 12, 'husk')
    s.scatter(8, 1, ['dead_bush', 'dead_bush', 'stone_button[face=floor]'])
    return s


def quarantainekamp():
    """Two weeks to flatten the curve."""
    s = Build('quarantainekamp', 23, 8, 21)
    for x in range(23):
        for z in range(21):
            edge = x in (0, 22) or z in (0, 20)
            if edge and not (z == 20 and 10 <= x <= 12):
                if (x + z) % 5 == 0: s.fill(x, x, 1, 3, z, z, 'yellow_concrete' if (x + z) % 2 else 'black_concrete')
                elif s.r.random() < .9: s.fill(x, x, 1, 2, z, z, 'dark_oak_fence')
            elif not edge and (10 <= x <= 12 or z == 12): s.set(x, 0, z, ['gravel', 'coarse_dirt', 'packed_mud'])
    def tent(x0, z0, colour):
        s.fill(x0, x0 + 6, 0, 0, z0, z0 + 5, 'hospimc:gray_linoleum')
        for i, y in ((0, 1), (0, 2), (1, 3), (2, 4), (3, 4)):
            for x in {x0 + i, x0 + 6 - i}:
                for z in range(z0, z0 + 6): s.set(x, y, z, colour if z not in (z0 + 2, z0 + 3) or y > 2 else 'white_concrete')
        s.fill(x0 + 1, x0 + 5, 1, 2, z0, z0, colour); s.fill(x0 + 2, x0 + 4, 3, 3, z0, z0, colour)
        s.set(x0 + 3, 3, z0 + 2, 'hospimc:tl_lamp[axis=z]')
    for x0, z0, c in ((2, 2, 'light_blue_concrete'), (14, 2, 'white_concrete'), (2, 13, 'lime_concrete')): tent(x0, z0, c)
    for x0, z0 in ((2, 2), (14, 2)):
        for x in (1, 3, 5): s.bed(x0 + x, z0 + 1, block='hospimc:hospital_bed' if x == 3 else 'white_bed')
    s.iv(4, 1, 3)
    s.loot(18, 1, 3); s.loot(3, 1, 14); s.loot(4, 1, 14, 'south', 'barrel'); s.fill(6, 7, 1, 1, 14, 14, 'smooth_stone'); s.set(6, 2, 14, 'candle[candles=2,lit=false]'); s.set(7, 2, 14, 'potted_red_mushroom')
    for x, y, z in ((15, 1, 14), (16, 1, 14), (17, 1, 14), (18, 1, 14), (15, 1, 15), (16, 1, 15), (17, 1, 15), (15, 2, 14), (16, 2, 14), (17, 2, 14), (15, 2, 15), (16, 3, 14)): s.set(x, y, z, 'white_wool')   # the national reserve of toilet paper
    s.sign(16, 1, 17, 0, 'STRATEGIC STOCK', 'Toilet paper', '1 sheet p.p.')
    s.fill(13, 14, 0, 0, 17, 18, 'smooth_stone'); s.walls(13, 15, 1, 1, 17, 19, 'yellow_concrete'); s.set(14, 1, 19, None); s.set(14, 1, 18, 'spruce_stairs[facing=south]')     # check-in
    s.sign(9, 1, 19, 0, 'QUARANTINE', 'Two weeks to', 'flatten the curve', 'Day 2,114'); s.sign(8, 1, 11, 0, 'Keep 1.5 metres', 'or one cow', 'apart')
    s.sign(11, 1, 10, 0, 'Bubble of 1.', 'You are the one.')
    for z in (6, 9): s.set(11, 1, z, 'yellow_carpet')
    s.fill(11, 11, 1, 3, 1, 1, 'spruce_fence'); s.set(11, 4, 1, 'lantern')
    hat = 'hospimc:surgical_cap'
    for x, z, n in ((5, 9, 'Patient 14B'), (17, 9, 'Patient Who "Only Has Allergies"'), (11, 13, 'Super Spreader'), (6, 17, 'Amateur Virologist')): s.mob(x, 1, z, 'zombie', n, head=hat, health=40 if 'Super' in n else None)
    s.mob(12, 1, 4, 'zombie_villager', 'Contact Tracer', head=hat)
    s.scatter(30, 1, ['short_grass', 'short_grass', 'dead_bush'], 1, 21, 1, 19)
    return s


def pesthuis():
    """Plague house. The doctor still practises, and needs to."""
    s = Build('pesthuis', 13, 15, 13)
    stone = ['cobblestone', 'cobblestone', 'mossy_cobblestone', 'stone_bricks', 'cracked_stone_bricks']
    s.fill(2, 10, 0, 0, 2, 10, 'spruce_planks'); s.walls(2, 10, 0, 1, 2, 10, stone); s.fill(5, 7, 0, 0, 11, 12, stone)
    fill = ['mushroom_stem', 'mushroom_stem', 'white_terracotta', 'mud_bricks']
    s.walls(2, 10, 2, 4, 2, 10, fill); s.fill(1, 11, 5, 5, 1, 11, 'dark_oak_planks'); s.walls(1, 11, 6, 8, 1, 11, fill)
    for y in range(1, 5):
        for x in (2, 6, 10):
            for z in (2, 6, 10):
                if (x, z) != (6, 6): s.set(x, y, z, 'dark_oak_log')
    for y in range(6, 9):
        for x in (1, 6, 11):
            for z in (1, 6, 11):
                if (x, z) != (6, 6): s.set(x, y, z, 'dark_oak_log')
    for i in range(6):                                              # gable roof, ridge east-west
        for x in range(0, 13):
            for z, f in ((i, 'south'), (12 - i, 'north')):
                if s.r.random() < .92: s.set(x, 8 + i, z, f'dark_oak_stairs[facing={f}]')
        for x in (1, 11):
            for z in (i, 12 - i): s.fill(x, x, 9, 7 + i, z, z, fill)
    s.fill(1, 1, 9, 12, 6, 6, 'dark_oak_log'); s.fill(11, 11, 9, 12, 6, 6, 'dark_oak_log'); s.fill(0, 12, 13, 13, 6, 6, 'dark_oak_slab')
    s.set(6, 1, 10, None); s.door(6, 1, 10, 'dark_oak', open=True); s.set(6, 3, 10, 'dark_oak_log[axis=x]'); s.set(6, 4, 10, 'dark_oak_log[axis=x]')
    for x in (4, 8): s.set(x, 3, 10, 'glass_pane'); s.set(x, 3, 2, 'glass_pane')
    for x in (3, 9): s.fill(x, x, 7, 7, 11, 11, 'glass_pane'); s.fill(x, x, 7, 7, 1, 1, 'glass_pane')
    for z in (4, 8): s.set(2, 3, z, 'glass_pane'); s.set(10, 3, z, 'glass_pane')
    s.sign(5, 2, 11, 'south', 'Bloodletting:', '2 for 1', 'on Tuesdays', wood='dark_oak'); s.sign(8, 2, 11, 'south', 'You have plague.', 'If not: wait.', wood='dark_oak')
    s.set(4, 1, 12, 'pumpkin'); s.fill(9, 9, 1, 2, 12, 12, 'dark_oak_fence'); s.set(9, 3, 12, 'lantern')
    for y in range(1, 6): s.set(3, y, 3, 'ladder[facing=south]')
    s.fill(7, 9, 1, 1, 3, 3, 'dark_oak_slab[type=top]'); s.set(7, 2, 3, 'candle[candles=3,lit=true]'); s.set(9, 2, 3, 'skeleton_skull[rotation=0]'); s.set(5, 1, 3, 'cauldron'); s.set(6, 1, 3, 'decorated_pot')
    s.sign(8, 3, 3, 'south', 'Leeches: washed', '(once)', wood='dark_oak'); s.loot(9, 1, 5, 'west', 'barrel')
    s.set(3, 1, 9, 'hay_block'); s.set(3, 1, 8, 'red_carpet'); s.set(9, 1, 9, 'bookshelf'); s.set(9, 2, 9, 'bookshelf'); s.set(6, 4, 6, 'lantern[hanging=true]')
    for x, z in ((3, 9), (5, 9), (8, 9)): s.set(x, 6, z, 'hay_block'); s.set(x, 6, z - 1, 'white_carpet')
    s.loot(9, 6, 3); s.set(8, 6, 3, 'bookshelf'); s.set(8, 7, 3, 'cobweb'); s.set(2, 8, 10, 'cobweb'); s.set(10, 8, 10, 'cobweb'); s.set(4, 6, 6, 'potted_dead_bush')
    s.mob(7, 1, 6, 'witch', 'Plague Doctor, Still Practising', chest=None); s.mob(5, 6, 5, 'zombie_villager', 'It Is Just a Cough'); s.mob(8, 6, 7, 'zombie_villager', 'Third Bloodletting Today'); s.mob(4, 1, 6, 'bogged')
    s.scatter(16, 1, ['brown_mushroom', 'fern', 'short_grass', 'red_mushroom'], 0, 12, 11, 12); s.scatter(10, 1, ['brown_mushroom', 'short_grass'], 0, 1)
    return s


def bloedmobiel():
    """Blood donation bus. Night shifts only."""
    s = Build('bloedmobiel', 17, 8, 11)
    s.fill(2, 14, 0, 0, 1, 10, ['gravel', 'gravel', 'coarse_dirt', 'andesite'])
    s.fill(2, 14, 2, 5, 2, 6, 'white_concrete'); s.fill(3, 13, 3, 4, 3, 5, None); s.fill(3, 13, 2, 2, 3, 5, 'hospimc:white_linoleum')
    s.fill(2, 14, 3, 3, 2, 2, 'red_concrete'); s.fill(2, 14, 3, 3, 6, 6, 'red_concrete')
    for x in (6, 7, 10, 11): s.set(x, 4, 6, 'black_stained_glass'); s.set(x, 4, 2, 'black_stained_glass')
    s.fill(14, 14, 3, 4, 3, 5, 'black_stained_glass'); s.fill(15, 15, 2, 2, 2, 6, 'light_gray_concrete'); s.set(15, 2, 3, 'yellow_concrete'); s.set(15, 2, 5, 'yellow_concrete')
    for x in (4, 12):
        for z in (2, 6): s.set(x, 1, z, 'black_concrete')
    s.set(3, 1, 6, 'black_concrete'); s.fill(5, 11, 1, 1, 3, 5, 'gray_concrete')
    s.fill(4, 4, 3, 4, 6, 6, None); s.set(4, 2, 7, 'diorite_stairs[facing=north]'); s.set(4, 1, 7, 'polished_diorite'); s.set(4, 1, 8, 'diorite_stairs[facing=north]')
    s.text(9.5, 5.1, 7.03, 1.5, 'BLOEDMOBIEL', '#8c1010')
    s.set(8, 6, 4, 'red_concrete'); s.set(8, 7, 4, 'red_concrete'); s.set(7, 6, 4, 'red_concrete'); s.set(9, 6, 4, 'red_concrete'); s.set(8, 6, 3, 'red_concrete'); s.set(8, 6, 5, 'red_concrete')     # a drop
    s.bed(6, 3, 3, facing='west'); s.iv(8, 3, 3); s.set(3, 3, 3, 'potted_poppy'); s.loot(9, 3, 3)
    s.fill(11, 13, 3, 3, 3, 3, 'dark_oak_planks'); s.fill(11, 13, 4, 4, 3, 3, 'dark_oak_trapdoor[facing=north,half=bottom,open=false]'); s.fill(10, 12, 3, 3, 5, 5, 'dark_oak_slab')      # somebody lives here
    s.set(13, 3, 5, 'candle[candles=4,lit=true]'); s.set(11, 4, 5, 'red_candle[candles=2,lit=true]'); s.set(3, 4, 5, 'cobweb'); s.set(13, 4, 4, 'cobweb')
    s.sign(3, 4, 7, 'south', 'Open:', 'sunset - sunrise', 'No garlic please', wood='dark_oak'); s.sign(8, 2, 7, 'south', 'Give blood!', 'We already took', 'the first litre', wood='dark_oak')
    s.sign(9, 4, 5, 'north', 'Free cookie', 'after 0.5 L', 'Free coffin', 'after 5 L', wood='dark_oak')
    s.fill(10, 12, 1, 1, 9, 9, 'spruce_slab[type=top]'); s.set(10, 2, 9, 'red_candle[candles=1,lit=false]'); s.loot(13, 1, 9, 'south', 'barrel'); s.sign(9, 1, 9, 0, 'Your type?', 'Tall, dark,', 'O negative', wood='dark_oak')
    s.mob(10, 3, 4, 'zombie', 'Count D., Volunteer Since 1431', head='hospimc:surgical_cap', chest='hospimc:white_coat', health=40)
    for i in range(3): s.mob(5 + i, 4, 4, 'bat', 'Nurse on Nights' if i else 'Head Nurse on Nights', chest=None)
    s.mob(6, 1, 9, 'zombie', 'Donor Who Did Not Eat Breakfast', head='minecraft:leather_helmet')
    s.scatter(16, 1, ['short_grass', 'poppy'], 0, 1); s.scatter(8, 1, ['short_grass', 'poppy'], 15, 16)
    return s


def boomhut():
    """Institute for Tropical Medicine, tree department."""
    s = Build('boomhut', 13, 19, 13)
    for x, z in ((2, 2), (10, 2), (2, 10), (10, 10)): s.fill(x, x, 0, 6, z, z, 'jungle_log')
    s.fill(5, 7, 0, 16, 5, 7, 'jungle_log'); s.fill(1, 11, 7, 7, 1, 11, 'jungle_planks'); s.fill(5, 7, 7, 16, 5, 7, 'jungle_log')
    s.walls(1, 11, 8, 8, 1, 11, 'jungle_fence')
    s.walls(2, 10, 8, 10, 2, 9, ['bamboo_mosaic', 'bamboo_mosaic', 'bamboo_planks'])
    for x in (2, 10):
        for z in (2, 9): s.fill(x, x, 8, 10, z, z, 'stripped_jungle_log')
    s.fill(1, 11, 11, 11, 1, 10, 'moss_block'); s.fill(2, 10, 12, 12, 2, 9, 'jungle_leaves[persistent=true]'); s.walls(0, 12, 11, 11, 0, 11, 'jungle_leaves[persistent=true]')
    s.fill(5, 7, 11, 16, 5, 7, 'jungle_log')
    for x in range(1, 12):
        for z in range(1, 12):
            for y in range(14, 19):
                if (x - 6) ** 2 + (z - 6) ** 2 + ((y - 15.5) * 2) ** 2 < 24 + s.r.random() * 8 and (x, y, z) not in s.b: s.set(x, y, z, 'jungle_leaves[persistent=true]')
    s.fill(4, 4, 8, 9, 9, 9, None); s.set(8, 9, 9, 'glass_pane'); s.set(2, 9, 5, 'glass_pane'); s.set(10, 9, 5, 'glass_pane'); s.set(2, 9, 6, 'glass_pane'); s.set(10, 9, 6, 'glass_pane')
    for y in range(1, 8): s.set(6, y, 8, 'ladder[facing=south]')
    s.set(6, 8, 8, None); s.set(6, 7, 8, 'ladder[facing=south]')
    s.fill(4, 8, 9, 9, 11, 11, None); s.set(4, 9, 11, 'lantern'); s.set(8, 9, 11, 'lantern')
    s.text(6.5, 10.1, 10.06, .95, 'TROPISCHE GENEESKUNDE\nafdeling Boom', '#0a2410')
    s.sign(7, 2, 8, 'south', 'Institute for', 'Tropical Medicine', 'Budget cuts: up', wood='jungle'); s.sign(5, 2, 8, 'south', 'No lift.', 'Itchy? Also up.', wood='jungle')
    s.fill(3, 4, 8, 8, 3, 3, 'bamboo_planks'); s.set(3, 9, 3, 'potted_red_mushroom'); s.set(4, 9, 3, 'candle[candles=2,lit=false]'); s.set(5, 8, 3, 'composter'); s.set(5, 10, 3, 'cobweb')
    s.loot(8, 8, 3); s.loot(9, 8, 3, 'south', 'barrel'); s.bed(9, 6, 8); s.set(9, 8, 5, 'potted_fern'); s.set(3, 8, 7, 'potted_bamboo'); s.set(3, 10, 5, 'lantern[hanging=true]')
    s.sign(7, 10, 3, 'south', 'Mosquito count:', '1, but BIG', wood='jungle'); s.sign(4, 10, 3, 'south', 'Do not lick', 'the samples', wood='jungle')
    s.set(6, 10, 3, 'cobweb'); s.set(9, 10, 8, 'cobweb'); s.set(3, 10, 8, 'cobweb')
    for x, z, d in ((1, 0, 'south'), (6, 0, 'south'), (11, 0, 'south')):
        for y in range(3, 8): s.set(x, y, z, f'vine[{d}=true]') if y > 7 - s.r.randint(2, 4) else None
    s.mob(4, 8, 5, 'cave_spider', 'Tropical Mosquito (Baby)', chest=None); s.mob(8, 8, 5, 'spider', 'Lab Result: Positive', chest=None)
    s.mob(8, 1, 11, 'zombie', 'Backpacker Who Drank the Tap Water', head='minecraft:leather_helmet')
    s.scatter(26, 1, ['short_grass', 'fern', 'fern'])
    return s


def strandpost():
    """First-aid post on the beach: plasters, jellyfish and sunburn."""
    s = Build('strandpost', 13, 12, 14)
    s.fill(0, 12, 0, 0, 0, 13, 'sand')                               # beaches are narrow: without this, half of it stands on a lawn
    for x, z in ((3, 2), (9, 2), (3, 7), (9, 7)): s.fill(x, x, 0, 3, z, z, 'stripped_birch_log')
    s.fill(2, 10, 4, 4, 1, 9, 'birch_planks'); s.walls(2, 10, 5, 5, 1, 9, 'birch_fence')
    for y in (5, 6, 7): s.walls(3, 9, y, y, 2, 7, 'red_concrete' if y % 2 else 'white_concrete')
    s.fill(2, 10, 8, 8, 1, 8, 'birch_slab'); s.fill(4, 8, 9, 9, 3, 6, 'red_concrete'); s.fill(5, 7, 10, 10, 4, 5, 'white_concrete')
    s.fill(6, 6, 5, 6, 7, 7, None); s.fill(4, 4, 6, 6, 7, 7, 'glass_pane'); s.fill(8, 8, 6, 6, 7, 7, 'glass_pane'); s.set(3, 6, 4, 'glass_pane'); s.set(9, 6, 4, 'glass_pane')
    for i in range(4): s.fill(5, 7, 4 - i, 4 - i, 10 + i, 10 + i, 'birch_stairs[facing=north]')
    s.fill(5, 7, 5, 5, 9, 9, None); s.text(6.5, 7.15, 8.05, 1.1, 'STRANDPOST', '#ffffff')
    s.loot(4, 5, 3); s.set(5, 5, 3, 'birch_shelf[facing=south]'); s.bed(8, 3, 5); s.set(6, 7, 4, 'hospimc:tl_lamp[axis=x]'); s.set(4, 5, 6, 'barrel[facing=up]')
    s.sign(5, 6, 8, 'south', 'EHBO', 'Jellyfish sting?', 'We only have', 'pickle juice'); s.sign(7, 6, 8, 'south', 'Red flag: sea', 'Green flag: bar'); s.sign(6, 7, 3, 'south', 'Sun cream', 'factor: "inside"')
    s.fill(11, 11, 1, 9, 12, 12, 'birch_fence'); s.fill(12, 12, 8, 9, 12, 12, 'red_wool')                        # the red flag
    s.sign(9, 1, 12, 0, 'SEA CLOSED', 'Reason: wet')
    s.fill(1, 1, 1, 2, 11, 11, 'birch_fence'); s.fill(0, 2, 3, 3, 10, 12, 'yellow_wool'); s.set(1, 4, 11, 'yellow_carpet'); s.set(2, 1, 11, 'birch_stairs[facing=north]')          # parasol
    s.loot(6, 1, 3, 'south', 'barrel'); s.set(7, 1, 3, 'barrel[facing=up]'); s.set(4, 1, 5, 'cobweb')
    s.mob(6, 5, 5, 'zombie', 'Lifeguard, Swimming Diploma Pending', chest=None, health=30); s.mob(5, 1, 6, 'zombie', 'Tourist, Third-Degree Pink', head='minecraft:leather_helmet', chest=None)
    return s


def gipskamer():
    """Ski first aid. Everybody leaves with a cast."""
    s = Build('gipskamer', 15, 12, 13)
    s.fill(2, 12, 0, 0, 2, 9, 'spruce_planks'); s.walls(2, 12, 0, 1, 2, 9, ['cobblestone', 'stone_bricks']); s.fill(2, 12, 0, 0, 10, 11, 'spruce_planks')
    s.walls(2, 12, 2, 4, 2, 9, 'spruce_planks')
    for x in (2, 7, 12):
        for z in (2, 9): s.fill(x, x, 1, 4, z, z, 'spruce_log')
    for i in range(5):                                             # steep roof, ridge east-west
        for x in range(1, 14):
            for z, f in ((1 + i, 'south'), (10 - i, 'north')):
                s.set(x, 5 + i, z, f'spruce_stairs[facing={f}]')
        for x in (2, 12):
            if i: s.fill(x, x, 5, 4 + i, 1 + i, 1 + i, 'spruce_planks'); s.fill(x, x, 5, 4 + i, 10 - i, 10 - i, 'spruce_planks')
    s.fill(1, 13, 10, 10, 5, 6, 'spruce_slab')
    s.fill(7, 7, 1, 2, 9, 9, None); s.door(7, 1, 9, 'spruce', open=True); s.set(7, 0, 9, 'spruce_planks'); s.set(7, 3, 9, 'spruce_log[axis=x]'); s.set(7, 4, 9, 'spruce_log[axis=x]')
    for x in (4, 5, 9, 10): s.set(x, 2, 9, 'glass_pane'); s.set(x, 3, 9, 'glass_pane'); s.set(x, 3, 2, 'glass_pane')
    s.text(7.5, 4.1, 10.06, 1.0, 'SKI-EHBO', '#ffffff')
    s.fill(3, 3, 1, 3, 3, 3, 'bricks'); s.set(3, 1, 3, 'campfire[lit=true,facing=south]'); s.set(3, 2, 3, None); s.set(3, 3, 3, None); s.set(4, 1, 3, 'cobblestone_slab')
    s.fill(3, 3, 0, 0, 3, 3, 'bricks')
    for z in (3, 5, 7): s.bed(11, z, 1, 'hospimc:hospital_bed' if z == 5 else 'white_bed', 'east')
    s.set(11, 2, 4, 'cobweb'); s.iv(11, 1, 4); s.loot(7, 1, 3); s.loot(3, 1, 7, 'east', 'barrel')
    for x, y, z in ((5, 1, 3), (6, 1, 3), (5, 2, 3), (4, 1, 8)): s.set(x, y, z, 'bone_block')                       # fresh casts
    s.set(6, 2, 3, 'skeleton_skull[rotation=0]'); s.set(7, 4, 6, 'lantern[hanging=true]'); s.set(6, 1, 6, 'white_carpet'); s.set(7, 1, 6, 'red_carpet')
    s.sign(8, 3, 3, 'south', 'Legs broken', 'today: 41', 'Record: 43', wood='spruce'); s.sign(5, 3, 3, 'south', 'Sign the cast:', '€2. Drawings: €5', wood='spruce')
    s.sign(6, 2, 10, 'south', 'Apres-ski: 16:00', 'Apres-apres-ski:', '16:05, in here', wood='spruce'); s.sign(8, 2, 10, 'south', 'Blue slope: left', 'Black slope:', 'also in here', wood='spruce')
    s.fill(3, 3, 1, 3, 10, 10, 'spruce_fence'); s.fill(4, 4, 1, 3, 10, 10, 'spruce_fence'); s.set(11, 1, 10, 'snow_block'); s.set(11, 2, 10, 'carved_pumpkin[facing=south]'); s.set(12, 1, 10, 'snow_block')
    s.mob(6, 1, 7, 'stray', 'Blue-Slope Skills, Black-Slope Confidence', chest=None, health=30); s.mob(9, 1, 5, 'stray', 'Snowboarder With Two Left Casts', chest=None); s.mob(9, 1, 11, 'stray')
    return s


def thermen():
    """The baths of Spa. Reimbursed for 0%."""
    s = Build('thermen', 19, 10, 17)
    floor = ['white_concrete', 'white_concrete', 'polished_diorite', 'calcite', 'mossy_cobblestone']
    s.fill(1, 17, 0, 0, 1, 15, floor); s.fill(7, 11, 0, 0, 16, 16, floor)
    s.walls(4, 14, 1, 1, 4, 11, 'white_concrete'); s.fill(5, 13, 0, 0, 5, 10, ['light_blue_concrete', 'light_blue_concrete', 'cyan_concrete']); s.fill(5, 13, 1, 1, 5, 10, 'water')
    s.fill(7, 11, 1, 1, 12, 12, 'diorite_stairs[facing=north]')
    broken = {(1, 11): 2, (17, 6): 3, (12, 15): 2, (17, 15): 1}
    for x, z in [(x, z) for x in (1, 6, 12, 17) for z in (1, 15)] + [(x, z) for x in (1, 17) for z in (6, 11)]:
        h = broken.get((x, z), 5)
        s.fill(x, x, 1, h, z, z, 'polished_diorite'); s.set(x, 1, z, 'chiseled_stone_bricks')
        if h == 5: s.set(x, 5, z, 'chiseled_stone_bricks')
    s.fill(1, 17, 6, 6, 1, 2, ['white_concrete'] * 6 + [None]); s.fill(1, 2, 6, 6, 1, 7, 'white_concrete'); s.fill(1, 7, 6, 6, 14, 15, ['white_concrete'] * 6 + [None]); s.fill(1, 7, 6, 6, 15, 15, 'white_concrete')
    s.fill(4, 14, 7, 7, 1, 1, 'white_concrete'); s.fill(6, 12, 8, 8, 1, 1, 'white_concrete'); s.fill(8, 10, 9, 9, 1, 1, 'white_concrete'); s.fill(2, 16, 1, 5, 1, 1, ['mossy_stone_bricks', 'white_concrete', 'white_concrete', 'white_concrete'])
    s.set(6, 6, 2, 'white_concrete'); s.text(9.5, 6.95, 2.06, 1.7, 'THERMEN VAN SPA', '#b08a2e')
    for x in (6, 12): s.fill(x, x, 1, 5, 1, 1, 'polished_diorite')
    s.set(15, 1, 12, 'polished_diorite'); s.set(14, 1, 13, 'polished_diorite'); s.set(13, 1, 13, 'polished_diorite'); s.set(16, 1, 10, 'smooth_stone_slab')
    s.loot(9, 1, 2); s.loot(3, 1, 2, 'south', 'barrel'); s.set(8, 1, 2, 'potted_fern'); s.set(10, 1, 2, 'potted_fern')
    for z in (6, 8): s.set(2, 1, z, 'birch_stairs[facing=west]')
    s.set(16, 1, 3, 'white_wool'); s.set(16, 2, 3, 'light_blue_carpet'); s.set(15, 1, 3, 'white_carpet')
    s.sign(11, 3, 2, 'south', 'Healing water', 'Reimbursed: 0%', 'Heals: your', 'wallet from money'); s.sign(7, 3, 2, 'south', 'Shower first.', 'We can tell.')
    s.sign(6, 2, 16, 'south', 'Towel on a chair', '= life sentence'); s.sign(4, 2, 2, 'south', 'Temperature:', '37.0 C', '(we all pee)')
    for x, z in ((3, 14), (16, 13), (2, 4)): s.set(x, 1, z, 'azalea')
    s.fill(3, 5, 5, 5, 16, 16, 'vine[north=true]'); s.fill(4, 4, 4, 4, 16, 16, 'vine[north=true]')
    s.mob(14, 1, 14, 'zombie', 'Regular Since 1987', head='minecraft:leather_helmet'); s.mob(4, 1, 13, 'zombie', 'Man Who Claimed the Best Chair', head='minecraft:leather_helmet', chest=None); s.mob(9, 1, 7, 'drowned', 'Aqua Gym Instructor', chest=None)
    s.scatter(14, 1, ['fern', 'moss_carpet'], 0, 18, 0, 16)
    return s


# ---------------------------------------------------------------- loot and places

# Small places are common and easy, so nothing here may beat a village: no ore, quartz or iron blocks, no room blocks (those are bought for the
# hospital), and about as much metal per chest as in a dungeon.
# item: (weight, min, max). Two to four of these per chest; world/LootHooks.java adds the usual medical loot on top.
COMMON = {'bread': (6, 1, 3), 'iron_ingot': (5, 1, 3), 'gold_ingot': (2, 1, 2), 'emerald': (1, 1, 1), 'hospimc:bandage': (6, 1, 3)}
PLACES = {
    wachtapotheek: (['plains', 'sunflower_plains', 'mushroom_fields'],
        {'hospimc:dafalgan': (8, 1, 2), 'hospimc:vervallen_dafalgan': (8, 1, 3), 'hospimc:placebo': (6, 1, 2), 'hospimc:oogdruppels': (5, 1, 2), 'hospimc:ventolin': (4, 1, 1), 'glass_bottle': (5, 1, 4)}),
    frituur_de_bypass: (['forest', 'dappled_forest', 'windswept_forest'],
        {'baked_potato': (14, 3, 8), 'poisonous_potato': (5, 1, 2), 'cooked_beef': (6, 1, 3), 'hospimc:statines': (8, 1, 2), 'hospimc:coffee': (5, 1, 2)}),
    mug_crash: (['desert', 'badlands', 'eroded_badlands', 'wooded_badlands'],
        {'hospimc:perfusie': (8, 1, 2), 'hospimc:adrenaline': (2, 1, 1), 'hospimc:sterile_steel': (5, 1, 2), 'hospimc:circuit_board': (2, 1, 1), 'redstone': (6, 2, 6), 'hospimc:halskraag': (1, 1, 1)}),
    quarantainekamp: (['savanna', 'savanna_plateau', 'windswept_savanna'],
        {'hospimc:vaccine': (7, 1, 2), 'hospimc:neusmasker': (1, 1, 1), 'hospimc:covid_suit': (1, 1, 1), 'hospimc:medical_fabric': (7, 1, 4), 'paper': (10, 4, 12), 'hospimc:patient_file': (1, 1, 1)}),
    pesthuis: (['swamp', 'mangrove_swamp', 'dark_forest', 'pale_garden'],
        {'hospimc:huismiddeltje': (8, 1, 2), 'hospimc:blood_sample': (8, 1, 3), 'spider_eye': (5, 1, 3), 'bone': (6, 1, 4), 'golden_apple': (1, 1, 1), 'hospimc:patient_file': (1, 1, 1), 'book': (5, 1, 2)}),
    bloedmobiel: (['birch_forest', 'old_growth_birch_forest', 'flower_forest', 'cherry_grove', 'meadow'],
        {'hospimc:blood_sample': (12, 1, 4), 'cookie': (10, 2, 8), 'beetroot_soup': (4, 1, 1), 'hospimc:perfusie': (5, 1, 2), 'hospimc:slaapmasker': (1, 1, 1), 'red_dye': (4, 1, 4)}),
    boomhut: (['jungle', 'bamboo_jungle', 'sparse_jungle'],
        {'hospimc:imodium': (10, 1, 3), 'hospimc:vaccine': (6, 1, 2), 'melon_slice': (8, 2, 6), 'cocoa_beans': (7, 2, 5), 'spider_eye': (4, 1, 2), 'hospimc:antislipsokken': (1, 1, 1)}),
    strandpost: (['beach', 'snowy_beach', 'stony_shore'],
        {'cooked_cod': (8, 1, 4), 'hospimc:vervallen_dafalgan': (6, 1, 2), 'hospimc:oogdruppels': (6, 1, 2), 'nautilus_shell': (3, 1, 1), 'hospimc:badeendje': (1, 1, 1), 'prismarine_shard': (4, 1, 4)}),
    gipskamer: (['snowy_plains', 'ice_spikes', 'snowy_taiga', 'grove', 'snowy_slopes', 'frozen_peaks', 'jagged_peaks'],
        {'bone_meal': (8, 2, 8), 'hospimc:valium': (5, 1, 1), 'hospimc:dafalgan': (6, 1, 2), 'hospimc:loopgips': (1, 1, 1), 'hospimc:heupbeschermer': (1, 1, 1), 'hospimc:coffee': (6, 1, 2), 'rabbit_stew': (3, 1, 1)}),
    thermen: (['taiga', 'old_growth_pine_taiga', 'old_growth_spruce_taiga', 'windswept_hills', 'windswept_gravelly_hills', 'stony_peaks'],
        {'hospimc:klevertje': (8, 1, 4), 'gold_nugget': (8, 3, 12), 'hospimc:lavement': (6, 1, 2), 'hospimc:steunkousen': (1, 1, 1), 'hospimc:badeendje': (1, 1, 1), 'white_wool': (5, 1, 3), 'quartz': (5, 2, 6)}),
}

# The same for the biomes of Terralith 3.0.0. They are optional in the tags, so the mod also runs without it. Left out: the skylands (floating
# islands, a building would hang over the edge), rivers, seas and caves.
TERRALITH = {
    wachtapotheek: 'alpha_islands alpine_highlands blooming_plateau brushland highlands hot_shrubland lush_valley mirage_isles shrubland steppe valley_clearing',
    frituur_de_bypass: 'cloud_forest temperate_highlands yosemite_lowlands',
    mug_crash: 'ancient_sands bryce_canyon desert_canyon desert_oasis desert_spires lush_desert painted_mountains red_oasis sandstone_valley volcanic_crater volcanic_peaks warped_mesa white_mesa',
    quarantainekamp: 'arid_highlands ashen_savanna fractured_savanna savanna_badlands savanna_slopes',
    pesthuis: 'ice_marsh orchid_swamp',
    bloedmobiel: 'birch_taiga blooming_valley lavender_forest lavender_valley moonlight_grove moonlight_valley sakura_grove sakura_valley snowy_cherry_grove',
    boomhut: 'amethyst_canyon amethyst_rainforest jungle_mountains rocky_jungle tropical_jungle',
    strandpost: 'basalt_cliffs frozen_cliffs granite_cliffs gravel_beach white_cliffs',
    gipskamer: 'alpha_islands_winter alpine_grove cold_shrubland emerald_peaks glacial_chasm gravel_desert old_growth_snowy_taiga rocky_mountains rocky_shrubland scarlet_mountains snowy_badlands snowy_maple_forest snowy_shield tundra wintry_forest wintry_lowlands',
    thermen: 'caldera forested_highlands haze_mountain shield shield_clearing siberian_grove siberian_taiga stony_spires windswept_spires yellowstone yosemite_cliffs',
}


def write(path, data):
    path = os.path.join(DATA, path + '.json')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f: f.write(json.dumps(data, indent=2) + '\n')


if __name__ == '__main__':
    for make, (biomes, loot) in PLACES.items():
        id = make.__name__
        make().save()
        name = lambda i: i if ':' in i else 'minecraft:' + i
        entries = [{'type': 'minecraft:item', 'name': name(i), 'weight': w}
                   | ({'modifier': {'type': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}}} if hi > 1 else {}) for i, (w, lo, hi) in (loot | COMMON).items()]
        write(f'loot_table/chests/small/{id}', {'type': 'minecraft:chest', 'pools': [{'rolls': {'type': 'minecraft:uniform', 'min': 2, 'max': 4}, 'entries': entries}], 'random_sequence': f'hospimc:chests/small/{id}'})
        write(f'tags/worldgen/biome/has_structure/{id}', {'values': [name(b) for b in biomes] + [{'id': f'terralith:{b}', 'required': False} for b in TERRALITH[make].split()]})
        write(f'worldgen/template_pool/small/{id}', {'fallback': 'minecraft:empty', 'elements': [{'weight': 1, 'element': {
            'element_type': 'minecraft:single_pool_element', 'location': f'hospimc:small/{id}', 'processors': 'minecraft:empty', 'projection': 'rigid'}}]})
        write(f'worldgen/structure/{id}', {'type': 'minecraft:jigsaw', 'biomes': f'#hospimc:has_structure/{id}', 'start_pool': f'hospimc:small/{id}', 'size': 1, 'max_distance_from_center': 80,
            'project_start_to_heightmap': 'WORLD_SURFACE_WG', 'start_height': {'absolute': 0}, 'spawn_overrides': {}, 'step': 'surface_structures', 'terrain_adaptation': 'beard_thin', 'use_expansion_hack': False})
    write('worldgen/structure_set/small', {
        'placement': {'type': 'minecraft:random_spread', 'salt': 20261224, 'spacing': SPACING, 'separation': SEPARATION, 'exclusion_zone': {'other_set': 'minecraft:villages', 'chunk_count': 6}},
        'structures': [{'structure': f'hospimc:{m.__name__}', 'weight': 1} for m in PLACES]})
