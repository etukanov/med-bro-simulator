package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/**
 * A blackboard from the UHasselt, with one of four drawings or nothing at all. Click it for the next one.
 * Boards next to or above each other that face the same way join into one big board; each block keeps its own drawing.
 */
public class BlackboardBlock extends FurnitureBlock {
    public static final IntegerProperty TYPE = IntegerProperty.create("type", 1, 5);
    /** The sides that join another board. Left and right are as you see them from the front. */
    public static final BooleanProperty LEFT = BooleanProperty.create("left"), RIGHT = BooleanProperty.create("right"),
            UP = BlockStateProperties.UP, DOWN = BlockStateProperties.DOWN;
    private static final String[] LINES = {"\"This follows trivially.\"", "The patient. Not to scale, not to be saved.", "Workload against days left. The exam is off the chart.", "Hangman. Somebody lost, during cardiology.",
            "Empty. Somebody dared to wipe it."};
    /** With a board below it, the board reaches the floor of its block. */
    private static final Map<Direction, VoxelShape> LOW = Shapes.rotateHorizontal(box(0, 0, 14, 16, 16, 16));

    public BlackboardBlock(Properties props) {
        super(props, box(0, 1, 14, 16, 16, 16));
        registerDefaultState(defaultBlockState().setValue(TYPE, 1).setValue(LEFT, false).setValue(RIGHT, false).setValue(UP, false).setValue(DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(TYPE, LEFT, RIGHT, UP, DOWN);
    }

    /** The side of the board in that direction, or null for its front and back. */
    private static BooleanProperty side(BlockState state, Direction dir) {
        if (dir == Direction.UP) return UP;
        if (dir == Direction.DOWN) return DOWN;
        Direction left = state.getValue(FACING).getClockWise();
        return dir == left ? LEFT : dir == left.getOpposite() ? RIGHT : null;
    }

    private BlockState join(BlockState state, Direction dir, BlockState other) {
        BooleanProperty side = side(state, dir);
        return side == null ? state : state.setValue(side, other.is(this) && other.getValue(FACING) == state.getValue(FACING));
    }

    private BlockState joinAll(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction dir : Direction.values()) state = join(state, dir, level.getBlockState(pos.relative(dir)));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return joinAll(super.getStateForPlacement(ctx), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos otherPos, BlockState other, RandomSource random) {
        return join(super.updateShape(state, level, ticks, pos, dir, otherPos, other, random), dir, other);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(DOWN) ? LOW.get(state.getValue(FACING)) : super.getShape(state, level, pos, ctx);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror m) {
        BlockState mirrored = super.mirror(state, m);
        return m == Mirror.NONE ? mirrored : mirrored.setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        // joinAll: boards from before they could join do so at the first click
        BlockState next = joinAll(state.cycle(TYPE), level, pos);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1f, 1.4f);
        p.sendOverlayMessage(Component.literal(LINES[next.getValue(TYPE) - 1]).withStyle(ChatFormatting.GRAY));
        return InteractionResult.SUCCESS;
    }
}
