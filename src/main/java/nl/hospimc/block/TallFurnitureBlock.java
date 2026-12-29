package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Furniture that is two blocks tall. The lower half is the one that counts: it drops the item. */
public abstract class TallFurnitureBlock extends FurnitureBlock {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    protected TallFurnitureBlock(Properties props, VoxelShape shape) {
        super(props, shape);
        registerDefaultState(defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(HALF);
    }

    static boolean isLower(BlockState state) { return state.getValue(HALF) == DoubleBlockHalf.LOWER; }

    static BlockPos lower(BlockPos pos, BlockState state) { return isLower(state) ? pos : pos.below(); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos above = ctx.getClickedPos().above();
        if (!ctx.getLevel().isInsideBuildHeight(above) || !ctx.getLevel().getBlockState(above).canBeReplaced(ctx)) return null;
        return super.getStateForPlacement(ctx);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos otherPos, BlockState other, RandomSource random) {
        if (dir == (isLower(state) ? Direction.UP : Direction.DOWN) && (!other.is(this) || isLower(other) == isLower(state))) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, dir, otherPos, other, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Creative: breaking the top must not leave an item from the bottom.
        if (!level.isClientSide() && player.preventsBlockDrops() && !isLower(state) && level.getBlockState(pos.below()).is(this))
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 35);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
