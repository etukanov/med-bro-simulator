package nl.hospimc.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import nl.hospimc.Config;
import nl.hospimc.HospiMC;
import nl.hospimc.registry.ModBlocks;

/** The helicopter event that operators can start with /medbro admin drop: Common crates scattered around spawn. Never on its own. */
public final class SupplyDrops {
    private SupplyDrops() {}

    /** Places crates now. Returns how many landed. */
    public static int drop(MinecraftServer server, int count) {
        ServerLevel level = server.overworld();
        RandomSource r = level.getRandom();
        BlockPos spawn = level.getRespawnData().pos();
        Config c = Config.get();
        int placed = 0;
        server.getPlayerList().broadcastSystemMessage(Component.literal("━━━ 🚁 SUPPLY DROP! ━━━").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        for (int i = 0; i < count; i++) {
            for (int attempt = 0; attempt < 8; attempt++) {
                double angle = r.nextDouble() * Math.PI * 2;
                int dist = c.supplyDropMinRadius + r.nextInt(Math.max(1, c.supplyDropMaxRadius - c.supplyDropMinRadius));
                int x = spawn.getX() + (int) (Math.cos(angle) * dist);
                int z = spawn.getZ() + (int) (Math.sin(angle) * dist);
                level.getChunk(x >> 4, z >> 4); // load/generate the chunk so the heightmap is real
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
                BlockState below = level.getBlockState(top.below());
                if (!below.getFluidState().isEmpty() || top.getY() <= level.getMinY() + 1) continue; // no crates in the ocean
                if (Claims.ownerAt(level, top) != null) continue; // or in somebody's base, where nobody else may open it
                level.setBlockAndUpdate(top, ModBlocks.SUPPLY_CRATE.defaultBlockState());
                int fuzz = Math.max(1, c.supplyDropAnnounceFuzz);
                int ax = Math.round((float) x / fuzz) * fuzz;
                int az = Math.round((float) z / fuzz) * fuzz;
                server.getPlayerList().broadcastSystemMessage(Component.literal("  Crate spotted near X " + ax + ", Z " + az + " (±" + fuzz + ")")
                        .withStyle(ChatFormatting.YELLOW), false);
                HospiMC.LOGGER.info("Supply crate at {}", top);
                placed++;
                break;
            }
        }
        return placed;
    }
}
