package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** IV drip: a two-block-tall drip stand. Everyone within 3 blocks gets Regeneration I. The block entity lives in the lower half. */
public class IvPoleBlock extends Block implements EntityBlock {
    public static final int RADIUS = 3;
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    private static final VoxelShape LOWER = Block.box(4, 0, 4, 12, 16, 12);
    private static final VoxelShape UPPER = Block.box(5, 0, 5, 11, 12, 11);

    public IvPoleBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(HALF);
    }

    /** True for the half that counts (and ticks): the lower one. */
    public static boolean isBase(BlockState s) {
        return s.getBlock() instanceof IvPoleBlock && s.getValue(HALF) == DoubleBlockHalf.LOWER;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        Level level = ctx.getLevel();
        if (!level.isInsideBuildHeight(pos.above()) || !level.getBlockState(pos.above()).canBeReplaced(ctx)) return null;
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos otherPos, BlockState other, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        boolean towardsPartner = dir.getAxis() == Direction.Axis.Y && (half == DoubleBlockHalf.LOWER) == (dir == Direction.UP);
        if (towardsPartner && !(other.is(this) && other.getValue(HALF) != half)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, dir, otherPos, other, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Creative: breaking the top must not leave a drop from the bottom.
        if (!level.isClientSide() && player.isCreative() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            if (level.getBlockState(below).is(this)) level.setBlock(below, Blocks.AIR.defaultBlockState(), 35);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state) { return Shapes.empty(); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER : UPPER;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new Entity(pos, state) : null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlocks.IV_POLE_ENTITY) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<Entity>) IvPoleBlock::tick;
    }

    private static void tick(Level level, BlockPos pos, BlockState state, Entity be) {
        if (++be.ticks % 40 != 0 || !(level instanceof ServerLevel sl)) return;
        boolean any = false;
        for (Player p : sl.getEntitiesOfClass(Player.class, new AABB(pos).inflate(RADIUS))) {
            if (p.isSpectator()) continue;
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, true, true));
            any = true;
        }
        if (any) sl.sendParticles(ParticleTypes.DRIPPING_WATER, pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, 2, 0.05, 0.05, 0.05, 0);
    }

    /** Only keeps a tick counter. */
    public static class Entity extends BlockEntity {
        int ticks;

        public Entity(BlockPos pos, BlockState state) {
            super(ModBlocks.IV_POLE_ENTITY, pos, state);
        }
    }
}
