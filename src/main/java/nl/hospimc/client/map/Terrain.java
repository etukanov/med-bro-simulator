package nl.hospimc.client.map;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * Turns a loaded chunk into map colors, like a vanilla map item does: the top block's map color, a bit lighter when the
 * ground rises to the north and darker when it drops, water darker when deep. Nether-like dimensions (with a roof) are
 * scanned from just above the player's feet instead.
 */
final class Terrain {
    static final int UNKNOWN = Integer.MIN_VALUE;

    private Terrain() {}

    static LevelChunk chunk(ClientLevel level, int cx, int cz) {
        return level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
    }

    /**
     * The 16 × 16 colors of a chunk in vanilla's packed form (color id and brightness in one byte, 0 = nothing there), row by
     * row from the north west. False when the chunk to the north isn't loaded, so the first row had nothing to compare with.
     */
    static boolean scan(ClientLevel level, LevelChunk chunk, int playerY, byte[] out) {
        boolean roof = level.dimensionType().hasCeiling();
        int bx = chunk.getPos().getMinBlockX(), bz = chunk.getPos().getMinBlockZ();
        LevelChunk north = chunk(level, chunk.getPos().x(), chunk.getPos().z() - 1);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            int prev = north == null ? UNKNOWN : surface(level, north, pos, bx + x, bz - 1, roof, playerY);
            for (int z = 0; z < 16; z++) {
                int y = surface(level, chunk, pos, bx + x, bz + z, roof, playerY);
                byte packed = 0;
                if (y != UNKNOWN) {
                    MapColor color = chunk.getBlockState(pos).getMapColor(level, pos);
                    MapColor.Brightness b;
                    if (color == MapColor.WATER) {
                        int depth = 0;
                        while (depth < 12 && y - depth - 1 > level.getMinY()) {
                            pos.setY(y - depth - 1);
                            if (chunk.getBlockState(pos).getFluidState().isEmpty()) break;
                            depth++;
                        }
                        b = depth < 2 ? MapColor.Brightness.HIGH : depth < 5 ? MapColor.Brightness.NORMAL : MapColor.Brightness.LOW;
                    } else {
                        b = prev == UNKNOWN || prev == y ? MapColor.Brightness.NORMAL : y > prev ? MapColor.Brightness.HIGH : MapColor.Brightness.LOW;
                    }
                    packed = color.getPackedId(b);
                }
                out[z * 16 + x] = packed;
                prev = y;
            }
        }
        return north != null;
    }

    /** The height of the block you see on the map, with pos left on it; UNKNOWN over the void. */
    private static int surface(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos pos, int x, int z, boolean roof, int playerY) {
        int minY = level.getMinY();
        int y = roof ? roofSurface(chunk, pos, x, z, playerY, minY) : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
        if (y < minY) return UNKNOWN;
        pos.set(x, y, z);
        int guard = 0;
        // glass and the like have no color: look through it
        while (chunk.getBlockState(pos).getMapColor(level, pos) == MapColor.NONE) {
            if (y <= minY || guard++ >= 64) return UNKNOWN;
            pos.setY(--y);
        }
        return y;
    }

    /** In a dimension with a roof: the floor below the player's head, so you see the cave you're in, not bedrock. */
    private static int roofSurface(LevelChunk chunk, BlockPos.MutableBlockPos pos, int x, int z, int playerY, int minY) {
        int y = playerY + 2;
        pos.set(x, y, z);
        int guard = 0;
        // inside rock: climb down until we reach air
        while (!chunk.getBlockState(pos).isAir() && guard++ < 24 && y > minY) pos.setY(--y);
        guard = 0;
        // then fall to the floor
        while (chunk.getBlockState(pos).isAir() && guard++ < 64 && y > minY) pos.setY(--y);
        return y;
    }
}
