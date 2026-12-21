package nl.hospimc.client.map;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * Reads the blocks the client already has loaded and turns them into map colors, like a vanilla map item does:
 * the top block's map color, a bit lighter when the ground rises to the north and darker when it drops, water darker
 * when deep. Nether-like dimensions (with a roof) are scanned from just above the player's feet instead.
 * Chunks that are not loaded come back as 0 (unknown) and are drawn as background.
 */
final class Terrain {
    private Terrain() {}

    /**
     * Colors (ARGB, 0 = unknown) of a cols × rows grid. Cell (0,0) is centred on world (x0, z0), each cell is bpc blocks.
     */
    static int[] sample(ClientLevel level, int x0, int z0, int bpc, int cols, int rows, int playerY) {
        int[] out = new int[cols * rows];
        int[] prevHeight = new int[cols];
        boolean roof = level.dimensionType().hasCeiling();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minY = level.getMinY();
        // the row just north of the grid, for shading the first row
        for (int c = 0; c < cols; c++) prevHeight[c] = Integer.MIN_VALUE;
        for (int r = 0; r < rows; r++) {
            int z = z0 + r * bpc;
            for (int c = 0; c < cols; c++) {
                int x = x0 + c * bpc;
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    prevHeight[c] = Integer.MIN_VALUE;
                    continue;
                }
                int y = roof ? roofSurface(level, pos, x, z, playerY) : level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                if (y < minY) {
                    prevHeight[c] = Integer.MIN_VALUE;
                    continue;
                }
                pos.set(x, y, z);
                BlockState state = level.getBlockState(pos);
                MapColor color = state.getMapColor(level, pos);
                int guard = 0;
                while (color == MapColor.NONE && y > minY && guard++ < 64) {
                    pos.setY(--y);
                    state = level.getBlockState(pos);
                    color = state.getMapColor(level, pos);
                }
                if (color == MapColor.NONE) {
                    prevHeight[c] = Integer.MIN_VALUE;
                    continue;
                }
                MapColor.Brightness b;
                if (color == MapColor.WATER) {
                    int depth = 0;
                    while (depth < 12 && y - depth - 1 > minY) {
                        pos.setY(y - depth - 1);
                        if (!level.getBlockState(pos).getFluidState().isEmpty()) depth++;
                        else break;
                    }
                    b = depth < 2 ? MapColor.Brightness.HIGH : depth < 5 ? MapColor.Brightness.NORMAL : MapColor.Brightness.LOW;
                } else {
                    int north = prevHeight[c];
                    b = north == Integer.MIN_VALUE || north == y ? MapColor.Brightness.NORMAL
                            : y > north ? MapColor.Brightness.HIGH : MapColor.Brightness.LOW;
                }
                prevHeight[c] = y;
                out[r * cols + c] = 0xFF000000 | color.calculateARGBColor(b);
            }
        }
        return out;
    }

    /** In a dimension with a roof: the floor below the player's head, so you see the cave you're in, not bedrock. */
    private static int roofSurface(ClientLevel level, BlockPos.MutableBlockPos pos, int x, int z, int playerY) {
        int y = playerY + 2;
        int minY = level.getMinY();
        pos.set(x, y, z);
        int guard = 0;
        // inside rock: climb down until we reach air
        while (!level.getBlockState(pos).isAir() && guard++ < 24 && y > minY) pos.setY(--y);
        guard = 0;
        // then fall to the floor
        while (level.getBlockState(pos).isAir() && guard++ < 64 && y > minY) pos.setY(--y);
        return y;
    }
}
