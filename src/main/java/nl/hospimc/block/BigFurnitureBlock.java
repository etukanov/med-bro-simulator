package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;

/** Furniture of several blocks, see {@link BigParts}. A click anywhere on it is a click on its front left block. */
public class BigFurnitureBlock extends FurnitureBlock {
    public final BigParts parts;
    private final PlaceBlock.Otherwise use;

    /** use: what a right-click does, or null if you only look at it (and can put things on top without sneaking). */
    public BigFurnitureBlock(Properties props, BigParts parts, PlaceBlock.Otherwise use) {
        super(props, Shapes.block());
        this.parts = parts;
        this.use = use;
        registerDefaultState(defaultBlockState().setValue(BigParts.PART, BigParts.MAIN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(BigParts.PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return parts.shape(state); }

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
        if (use == null) return super.useWithoutItem(state, level, pos, player, hit);
        if (player instanceof ServerPlayer p) use.use(p, parts.main(state, pos), hit);
        return InteractionResult.SUCCESS;
    }
}
