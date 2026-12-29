package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.world.RoomDecor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The curtain between two beds. A row of them on one rail opens and closes together. Everybody can walk through it, so it
 * never keeps a patient away from their bed; it only takes away the view.
 */
public class PrivacyCurtainBlock extends TallFurnitureBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** The longest row that moves in one go, to either side. */
    private static final int RAIL = 16;
    private static final Map<Direction, VoxelShape> BUNCH = Shapes.rotateHorizontal(box(0, 0, 5.5, 5, 16, 10.5)),
            BUNCH_AND_RAIL = Shapes.rotateHorizontal(Shapes.or(box(0, 0, 5.5, 5, 16, 10.5), box(0, 14, 7, 16, 16, 9)));

    public PrivacyCurtainBlock(Properties props) {
        super(props, box(0, 0, 6.5, 16, 16, 9.5));
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(OPEN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(OPEN) ? (isLower(state) ? BUNCH : BUNCH_AND_RAIL).get(state.getValue(FACING)) : super.getShape(state, level, pos, ctx);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return true; }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || RoomDecor.tooSoon(p)) return InteractionResult.SUCCESS;
        boolean open = !state.getValue(OPEN);
        for (BlockPos q : rail(level, lower(pos, state), state)) for (BlockPos half : List.of(q, q.above())) {
            BlockState s = level.getBlockState(half);
            if (s.is(this)) level.setBlock(half, s.setValue(OPEN, open), Block.UPDATE_ALL);
        }
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 1f, open ? 1.3f : 1f);
        if (!open) RoomDecor.overheard(p);
        return InteractionResult.SUCCESS;
    }

    /** The lower halves of this curtain and all the ones that hang on the same rail. */
    private List<BlockPos> rail(Level level, BlockPos base, BlockState state) {
        List<BlockPos> row = new ArrayList<>(List.of(base));
        for (Direction d : List.of(state.getValue(FACING).getClockWise(), state.getValue(FACING).getCounterClockWise()))
            for (int i = 1; i <= RAIL; i++) {
                BlockPos q = base.relative(d, i);
                if (!level.isLoaded(q)) break;
                BlockState s = level.getBlockState(q);
                if (!s.is(this) || !isLower(s) || s.getValue(FACING).getAxis() != state.getValue(FACING).getAxis()) break;
                row.add(q);
            }
        return row;
    }
}
