package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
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
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.menu.HospitalSignMenu;
import nl.hospimc.world.Rooms.Room;

import java.util.Locale;
import java.util.Map;

/**
 * A sign for one of the special rooms. On a wall it is a plate of one block; from the ceiling it is a board two blocks
 * wide, printed on both sides, that shrinks to one block where there is no space. Art and models: tools/sign_assets.py.
 */
public class HospitalSignBlock extends Block {
    public enum Mount implements StringRepresentable {
        WALL, HANGING, HANGING_SMALL;
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    /** Where the arrow points, as you see it from the front. */
    public enum Arrow implements StringRepresentable {
        NONE, LEFT, RIGHT;
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
        public Arrow fromBehind() { return this == LEFT ? RIGHT : this == RIGHT ? LEFT : NONE; }
    }

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Mount> MOUNT = EnumProperty.create("mount", Mount.class);
    public static final EnumProperty<Arrow> ARROW = EnumProperty.create("arrow", Arrow.class);
    public static final EnumProperty<Room> ROOM = EnumProperty.create("room", Room.class);

    private static final Map<Direction, VoxelShape> WALL = Map.of(
            Direction.NORTH, Block.box(1, 1, 15, 15, 15, 16), Direction.SOUTH, Block.box(1, 1, 0, 15, 15, 1),
            Direction.WEST, Block.box(15, 1, 1, 16, 15, 15), Direction.EAST, Block.box(0, 1, 1, 1, 15, 15));
    private static final VoxelShape HANG_X = Block.box(7, 0, 0, 9, 16, 16), HANG_Z = Block.box(0, 0, 7, 16, 16, 9);

    public HospitalSignBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MOUNT, Mount.HANGING)
                .setValue(ARROW, Arrow.NONE).setValue(ROOM, Room.EMERGENCY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, MOUNT, ARROW, ROOM); }

    /** The wall or ceiling you click; anywhere else the ceiling right above, then the wall you look at. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Direction toPlayer = ctx.getHorizontalDirection().getOpposite(), side = ctx.getClickedFace();
        BlockState base = defaultBlockState().setValue(ROOM, nearestRoom(level, pos));
        BlockState hanging = base.setValue(FACING, toPlayer);
        hanging = hanging.setValue(MOUNT, hangingSize(hanging, level, pos));
        BlockState wall = base.setValue(MOUNT, Mount.WALL);
        if (side.getAxis().isHorizontal() && wall.setValue(FACING, side).canSurvive(level, pos)) return wall.setValue(FACING, side);
        if (hanging.canSurvive(level, pos)) return hanging;
        if (wall.setValue(FACING, toPlayer).canSurvive(level, pos)) return wall.setValue(FACING, toPlayer);
        if (ctx.getPlayer() instanceof ServerPlayer p)
            p.sendOverlayMessage(Component.literal("A sign needs a wall or a ceiling to hang on.").withStyle(ChatFormatting.RED));
        return null;
    }

    /** A new sign guesses its room: the closest room block, if there is one nearby. */
    private static Room nearestRoom(Level level, BlockPos pos) {
        Room best = Room.EMERGENCY;
        double dist = Double.MAX_VALUE;
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-8, -4, -8), pos.offset(8, 2, 8))) {
            Block b = level.getBlockState(q).getBlock();
            if (q.distSqr(pos) >= dist) continue;
            for (Room r : Room.values()) if (r.block() == b) { best = r; dist = q.distSqr(pos); }
        }
        return best;
    }

    /** The long board needs half a block of space on both sides. */
    private static Mount hangingSize(BlockState state, BlockGetter level, BlockPos pos) {
        Direction f = state.getValue(FACING);
        return free(level, pos.relative(f.getClockWise()), f) && free(level, pos.relative(f.getCounterClockWise()), f) ? Mount.HANGING : Mount.HANGING_SMALL;
    }

    @SuppressWarnings("deprecation")
    private static boolean free(BlockGetter level, BlockPos pos, Direction facing) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof HospitalSignBlock) return s.getValue(MOUNT) == Mount.WALL || s.getValue(FACING).getAxis() != facing.getAxis();
        return !s.isSolid();
    }

    @SuppressWarnings("deprecation")
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(MOUNT) == Mount.WALL) return level.getBlockState(pos.relative(state.getValue(FACING).getOpposite())).isSolid();
        return canSupportCenter(level, pos.above(), Direction.DOWN);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos from, BlockState neighbor, RandomSource random) {
        if (!state.canSurvive(level, pos)) return Blocks.AIR.defaultBlockState();
        return state.getValue(MOUNT) == Mount.WALL ? state : state.setValue(MOUNT, hangingSize(state, level, pos));
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state) { return Shapes.empty(); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction f = state.getValue(FACING);
        return state.getValue(MOUNT) == Mount.WALL ? WALL.get(f) : f.getAxis() == Direction.Axis.X ? HANG_X : HANG_Z;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation r) { return state.setValue(FACING, r.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror m) {
        return rotate(state, m.getRotation(state.getValue(FACING))).setValue(ARROW, m == Mirror.NONE ? state.getValue(ARROW) : state.getValue(ARROW).fromBehind());
    }

    /** Like a vanilla sign: hanging it up asks at once what it should say. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (by instanceof ServerPlayer p) open(p, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) open(p, pos);
        return InteractionResult.SUCCESS;
    }

    private static void open(ServerPlayer p, BlockPos pos) {
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new HospitalSignMenu(id, inv, p, pos), Component.literal("Where does this sign point?")));
    }
}
