"""Draws what stands at the address of two special calls: data/hospimc/structure/call/*.nbt, see world/CallBuilding.java.
Usage: python3 tools/call_buildings.py      (x = west-east, y = up, z = north-south, the front faces +z, the ground is y 0)

They are only there during the call, and nobody can break them. No chests or other blocks with something in them, and no entities:
the game only puts back blocks."""
from small_structures import Build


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


if __name__ == '__main__':
    for draw in (krot, springkasteel): draw().save()
