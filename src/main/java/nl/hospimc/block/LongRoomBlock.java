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
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.world.Rooms;

import java.util.Map;

/**
 * A room block two blocks long, like a bed: the operating table, the autopsy table, the trauma bay and the therapy couch.
 * FACING is where the head end goes: away from whoever places it. The head half is the room block; clicks on the foot half go there.
 */
public class LongRoomBlock extends RoomBlock {
    public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;
    private final Map<Direction, VoxelShape> foot, head;

    /** Both shapes as seen from the foot end, see {@link #box}. */
    public LongRoomBlock(Properties props, Rooms.Room room, VoxelShape foot, VoxelShape head) {
        super(props, room, foot);
        this.foot = Shapes.rotateHorizontal(foot);
        this.head = Shapes.rotateHorizontal(head);
        registerDefaultState(defaultBlockState().setValue(PART, BedPart.HEAD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return (state.getValue(PART) == BedPart.FOOT ? foot : head).get(state.getValue(FACING).getOpposite());
    }

    /** From this half to the other one. */
    private static Direction toOther(BlockState s) {
        return s.getValue(PART) == BedPart.FOOT ? s.getValue(FACING) : s.getValue(FACING).getOpposite();
    }

    private boolean isOther(BlockState s, BlockState other) {
        return other.is(this) && other.getValue(PART) != s.getValue(PART) && other.getValue(FACING) == s.getValue(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction away = ctx.getHorizontalDirection();
        BlockPos head = ctx.getClickedPos().relative(away);
        Level level = ctx.getLevel();
        if (!level.getBlockState(head).canBeReplaced(ctx) || !level.getWorldBorder().isWithinBounds(head)) return null;
        return defaultBlockState().setValue(FACING, away).setValue(PART, BedPart.FOOT);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (!level.isClientSide()) level.setBlock(pos.relative(state.getValue(FACING)), state.setValue(PART, BedPart.HEAD), 3);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos otherPos, BlockState other, RandomSource random) {
        if (dir == toOther(state) && !isOther(state, other)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, dir, otherPos, other, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Creative: breaking the foot must not leave a drop from the head.
        if (!level.isClientSide() && player.isCreative() && state.getValue(PART) == BedPart.FOOT) {
            BlockPos head = pos.relative(toOther(state));
            if (isOther(state, level.getBlockState(head))) level.setBlock(head, Blocks.AIR.defaultBlockState(), 35);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return super.useWithoutItem(state, level, state.getValue(PART) == BedPart.HEAD ? pos : pos.relative(toOther(state)), player, hit);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == BedPart.HEAD ? super.newBlockEntity(pos, state) : null;
    }
}
