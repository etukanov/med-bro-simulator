package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.world.Rooms;

/**
 * A room block at its real size: the MRI scanner, the lab bench and the ICU monitor. The front left block is the room block; clicks on the
 * others go there. Before 2.2.0 these were one block, and what already stood stays like that, see {@link BigParts}.
 */
public class BigRoomBlock extends RoomBlock {
    public final BigParts parts;

    /** old: its shape when it was one block. */
    public BigRoomBlock(Properties props, Rooms.Room room, VoxelShape old, BigParts parts) {
        super(props, room, old);
        this.parts = parts;
        registerDefaultState(defaultBlockState().setValue(BigParts.PART, BigParts.OLD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(BigParts.PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return state.getValue(BigParts.PART) == BigParts.OLD ? super.getShape(state, level, pos, ctx) : parts.shape(state); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) { return parts.place(defaultBlockState(), ctx); }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        parts.finish(level, pos, state);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos otherPos, BlockState other, RandomSource random) {
        if (!parts.holds(state, dir, other)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, dir, otherPos, other, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        parts.breaking(level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return super.useWithoutItem(state, level, parts.main(state, pos), player, hit);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(BigParts.PART) <= BigParts.MAIN ? super.newBlockEntity(pos, state) : null;
    }
}
