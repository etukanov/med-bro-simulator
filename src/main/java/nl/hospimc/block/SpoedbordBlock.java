package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.menu.SpoedbordMenu;

import java.util.Map;

/**
 * The Spoedbord: the emergency board in your hospital where you take calls (raids). See {@link nl.hospimc.world.Calls}.
 * A pinboard that hangs on the wall you click, or stands on legs anywhere else. FACING is where its front looks.
 */
public class SpoedbordBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty STANDING = BooleanProperty.create("standing");
    private static final Map<Direction, VoxelShape> WALL = Map.of(
            Direction.NORTH, Block.box(0, 0, 14, 16, 16, 16), Direction.SOUTH, Block.box(0, 0, 0, 16, 16, 2),
            Direction.WEST, Block.box(14, 0, 0, 16, 16, 16), Direction.EAST, Block.box(0, 0, 0, 2, 16, 16));
    private static final VoxelShape STAND_X = Block.box(6.5, 0, 0, 9.5, 16, 16), STAND_Z = Block.box(0, 0, 6.5, 16, 16, 9.5);

    public SpoedbordBlock(Properties props) {
        super(props);
        // Boards from before they had a direction load as this: on legs, so they never need a wall.
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STANDING, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, STANDING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction side = ctx.getClickedFace();
        if (side.getAxis().isHorizontal() && !ctx.replacingClickedOnBlock()) return defaultBlockState().setValue(FACING, side).setValue(STANDING, false);
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction f = state.getValue(FACING);
        return !state.getValue(STANDING) ? WALL.get(f) : f.getAxis() == Direction.Axis.X ? STAND_X : STAND_Z;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation r) { return state.setValue(FACING, r.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror m) { return rotate(state, m.getRotation(state.getValue(FACING))); }

    /** The free floor next to the board's front where the Spoedarts stands, or null if there is no room. */
    public static BlockPos besideFront(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof SpoedbordBlock)) return null;
        Direction f = s.getValue(FACING);
        BlockPos front = pos.relative(f);
        for (BlockPos at : new BlockPos[]{front.relative(f.getClockWise()), front.relative(f.getCounterClockWise()), front.relative(f)}) {
            for (int down = 0; down <= 2; down++) {   // a board on the wall hangs above the floor
                BlockPos feet = at.below(down);
                if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) break;
                if (level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                        && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) return feet;
            }
        }
        return null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) open(p, pos);
        return InteractionResult.SUCCESS;
    }

    /** Opens the board's menu, and calls the Spoedarts over if the hospital has a working Emergency Department. */
    public static void open(ServerPlayer p, BlockPos pos) {
        java.util.UUID h = nl.hospimc.world.Claims.ownerAt(p.level(), pos);
        if (h != null && h.equals(nl.hospimc.world.Claims.hospitalOf(p))) nl.hospimc.world.Doctors.atBoard(p.level(), pos, h, p);
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new SpoedbordMenu(id, inv, p, pos), Component.literal("Spoedbord")));
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean moved) {
        // The Spoedarts goes home when the board is gone.
        for (var m : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(pos).inflate(6),
                m -> pos.equals(nl.hospimc.world.Doctors.anchorOf(m)))) m.discard();
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
    }
}
