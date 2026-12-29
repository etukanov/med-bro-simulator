package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import nl.hospimc.world.Gadgets;

/** The big lamp above the operating table. It hangs under a ceiling, and counts as a lamp for the Operating Room while it's on. */
public class SurgicalLampBlock extends GadgetBlock {
    public SurgicalLampBlock(Properties props) {
        super(props, BigParts.single(BigParts.at(0, 5, 0, 16, 8.5, 16), BigParts.at(5.5, 8.5, 5.5, 10.5, 16, 10.5)), Gadgets::lamp);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (canSurvive(defaultBlockState(), ctx.getLevel(), ctx.getClickedPos())) return super.getStateForPlacement(ctx);
        if (ctx.getPlayer() instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal("💡 A Surgical Lamp hangs under a ceiling.").withStyle(ChatFormatting.RED));
        return null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) { return Block.canSupportCenter(level, pos.above(), Direction.DOWN); }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos otherPos, BlockState other, RandomSource random) {
        if (dir == Direction.UP && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, dir, otherPos, other, random);
    }
}
