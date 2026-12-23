package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.item.WayfindingLineItem;
import nl.hospimc.registry.ModItems;

/**
 * Linoleum and checkered tiles. A wayfinding line can be stuck on top; it joins lines of the same color next to it.
 * The line is part of the floor block, so doors, beds and furniture can stand on it.
 */
public class HospitalFloorBlock extends Block {
    public enum Line implements StringRepresentable {
        NONE("none"), RED("red"), BLUE("blue"), YELLOW("yellow"), GREEN("green");

        private final String id;

        Line(String id) { this.id = id; }

        @Override
        public String getSerializedName() { return id; }
    }

    public static final EnumProperty<Line> LINE = EnumProperty.create("line", Line.class);
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH, EAST = BlockStateProperties.EAST,
            SOUTH = BlockStateProperties.SOUTH, WEST = BlockStateProperties.WEST;

    public HospitalFloorBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(LINE, Line.NONE)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LINE, NORTH, EAST, SOUTH, WEST);
    }

    private static BooleanProperty side(Direction d) {
        return switch (d) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> throw new IllegalArgumentException("Not a horizontal side: " + d);
        };
    }

    private static boolean joins(BlockState state, BlockState other) {
        return state.getValue(LINE) != Line.NONE && other.getBlock() instanceof HospitalFloorBlock && other.getValue(LINE) == state.getValue(LINE);
    }

    /** This floor with the given line, joined to the lines around it. */
    private static BlockState withLine(BlockState state, Line line, LevelReader level, BlockPos pos) {
        BlockState s = state.setValue(LINE, line);
        for (Direction d : Direction.Plane.HORIZONTAL) s = s.setValue(side(d), joins(s, level.getBlockState(pos.relative(d))));
        return s;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState();
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                     BlockPos otherPos, BlockState other, RandomSource random) {
        BlockState s = super.updateShape(state, level, ticks, pos, dir, otherPos, other, random);
        return dir.getAxis().isHorizontal() ? s.setValue(side(dir), joins(s, other)) : s;
    }

    /** A line item sticks a line on the floor (or swaps the color), shears peel it off again. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        Line now = state.getValue(LINE);
        Line next;
        if (stack.getItem() instanceof WayfindingLineItem item) next = item.line();
        else if (stack.is(Items.SHEARS) && now != Line.NONE) next = Line.NONE;
        else return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (hit.getDirection() != Direction.UP || !player.mayBuild()) return InteractionResult.PASS;
        if (next == now) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;

        level.setBlock(pos, withLine(state, next, level, pos), Block.UPDATE_ALL);
        Item old = ModItems.wayfindingLine(now);
        if (old != null && !player.hasInfiniteMaterials()) popResourceFromFace(level, pos, Direction.UP, new ItemStack(old));
        if (next == Line.NONE) stack.hurtAndBreak(1, player, hand);
        else stack.consume(1, player);
        level.playSound(null, pos, next == Line.NONE ? SoundEvents.SHEEP_SHEAR : SoundEvents.HONEYCOMB_WAX_ON.value(), SoundSource.BLOCKS, 0.7f, 1.2f);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState s = state;
        for (Direction d : Direction.Plane.HORIZONTAL) s = s.setValue(side(rotation.rotate(d)), state.getValue(side(d)));
        return s;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState s = state;
        for (Direction d : Direction.Plane.HORIZONTAL) s = s.setValue(side(mirror.mirror(d)), state.getValue(side(d)));
        return s;
    }
}
