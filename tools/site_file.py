"""What the Code Zwart buildings share: writes a drawing as a structure file (data/hospimc/structure/<name>.nbt), with fixed letters on its
walls, and checks that a player can walk to every step of the raid. Used by jessa_bouwwerf.py, ms_norovirus.py, mutualiteit.py, parking.py and uhasselt.py."""
import gzip, os, struct

class F32:
    def __init__(self, v): self.v = v

def nbt(v):
    """(type id, bytes) of a value: str, int, float, list or dict."""
    if isinstance(v, bool): return 1, struct.pack('>b', v)
    if isinstance(v, int): return 3, struct.pack('>i', v)
    if isinstance(v, float): return 6, struct.pack('>d', v)
    if isinstance(v, str): return 8, struct.pack('>H', len(v.encode())) + v.encode()
    if isinstance(v, F32): return 5, struct.pack('>f', v.v)
    if isinstance(v, list):
        items = [nbt(i) for i in v]
        assert len({i[0] for i in items}) < 2, f'mixed list {v}'
        return 9, bytes([items[0][0] if items else 0]) + struct.pack('>i', len(items)) + b''.join(i[1] for i in items)
    out = b''
    for k, i in v.items():
        t, data = nbt(i)
        out += bytes([t]) + nbt(k)[1] + data
    return 10, out + b'\0'

def text(x, y, z, size, lines, y0, background=0, yaw=0.):
    """Fixed letters on a wall. yaw: where they look, 0 = south, 90 = west, 180 = north, 270 = east. y0: the lowest layer of the drawing."""
    f = lambda *a: [F32(i) for i in a]
    return {'pos': [float(x), float(y - y0), float(z)], 'blockPos': [int(x), int(y) - y0, int(z)], 'nbt': {
        'id': 'minecraft:text_display', 'text': {'text': '', 'extra': lines}, 'billboard': 'fixed', 'background': background, 'line_width': 400, 'Rotation': f(yaw, 0.),
        'transformation': {'translation': f(0., 0., 0.), 'left_rotation': f(0., 0., 0., 1.), 'scale': f(size, size, size), 'right_rotation': f(0., 0., 0., 1.)}}}

def line(t, color, **style): return {'text': t, 'color': color, **style}

def entry(s):
    name, _, props = s.partition('[')
    e = {'id': name if ':' in name else 'minecraft:' + name}
    if props: e['properties'] = dict(p.split('=') for p in props[:-1].split(','))
    return e

def save(name, size, blocks_at, state, is_air, entities, data={}):
    """blocks_at: {(x, y, z): name}; state(x, y, z): the block state to write there; is_air(x, y, z): write air where there is no block;
    data: {(x, y, z): what else the block remembers, like the lines of a sign}."""
    W, D, Y0, Y1 = size
    palette, blocks = {}, []
    for y in range(Y0, Y1+1):
        for z in range(D):
            for x in range(W):
                if (x, y, z) in blocks_at: s = state(x, y, z)
                elif is_air(x, y, z): s = 'air'
                else: continue
                b = {'pos': [x, y - Y0, z], 'state': palette.setdefault(s, len(palette))}
                if blocks_at.get((x, y, z)) == 'loot_barrel': b['nbt'] = {'id': 'minecraft:barrel', 'LootTable': f'hospimc:chests/{name}'}
                if (x, y, z) in data: b['nbt'] = data[x, y, z]
                blocks.append(b)
    root = {'DataVersion': 5141, 'size': [W, Y1-Y0+1, D], 'palette': [entry(s) for s in palette], 'blocks': blocks, 'entities': entities}
    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), f'../src/main/resources/data/hospimc/structure/{name}.nbt')
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, 'wb') as f: f.write(gzip.compress(b'\x0a\0\0' + nbt(root)[1], 9, mtime=0))
    print(len(palette), 'states,', len(blocks), 'blocks,', os.path.getsize(out) // 1024, 'KB')

class Drawing:
    """x = west-east, y = up, z = north-south, the ground is y 0."""
    def __init__(self, W, D, Y0, Y1): self.size, self.B = (W, D, Y0, Y1), {}

    def s(self, x, y, z, b):
        W, D, Y0, Y1 = self.size
        if 0 <= x < W and 0 <= z < D and Y0 <= y <= Y1:
            if b: self.B[x, y, z] = b
            else: self.B.pop((x, y, z), None)

    def g(self, x, y, z): return self.B.get((x, y, z))

    def fill(self, x0, x1, y0, y1, z0, z1, b):
        for x in range(x0, x1+1):
            for y in range(y0, y1+1):
                for z in range(z0, z1+1): self.s(x, y, z, b() if callable(b) else b)

    def walk(self, start, soft, half=()):
        """Everywhere a player gets on foot: 1 block steps up, falls of 3, 2 blocks of headroom. soft: no obstacle."""
        W, D, _, _ = self.size
        free = lambda x, y, z: self.g(x, y, z) is None or self.g(x, y, z) in soft
        stand = lambda x, y, z: free(x, y, z) and free(x, y+1, z) and not free(x, y-1, z)
        seen, todo = {start}, [start]
        for x, y, z in todo:
            for a, b in ((1,0),(-1,0),(0,1),(0,-1)):
                for c in (1, 0, -1, -2, -3):
                    q = (x+a, y+c, z+b)
                    if 0 <= q[0] < W and 0 <= q[2] < D and q not in seen and stand(*q) and (c < 1 or free(x, y+2, z)) and (c > -1 or all(free(x+a, k, z+b) for k in range(y+c, y+2))): seen.add(q); todo.append(q)
        return seen

    def check(self, start, soft, places):
        """places: {name: (x, y, z)}; stops when a step of the raid can't be reached."""
        seen = self.walk(start, soft)
        lost = [n for n, (x, y, z) in places.items() if not any((x+a, y+c, z+b) in seen for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1))]
        assert not lost, ('not reached', lost)
        print(len(seen), 'spots reached')

    def joined(self, x, y, z, joins, thin):
        """The state of a pane or bar, with its arms."""
        on = [side for side, (a, c) in {'east': (1, 0), 'north': (0, -1), 'south': (0, 1), 'west': (-1, 0)}.items()
              if (n := self.g(x+a, y, z+c)) and (n in joins or n not in thin)]
        return ('[' + ','.join(f'{o}=true' for o in on) + ']') if on else ''

def bed(x, y, z, facing, draw, name='white_bed'):
    """A bed with its head end at x, y, z; facing: from the feet to the head."""
    a, b = {'north': (0, 1), 'south': (0, -1), 'west': (1, 0), 'east': (-1, 0)}[facing]
    draw.s(x, y, z, f'{name}[facing={facing},part=head]'); draw.s(x+a, y, z+b, f'{name}[facing={facing},part=foot]')
