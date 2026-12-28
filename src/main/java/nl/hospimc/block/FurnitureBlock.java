package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/**
 * Hospital furniture: a block with a real shape and a front. FACING is where the front looks: at whoever places it.
 * The models come from tools/room_furniture.py.
 */
public class FurnitureBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private final Map<Direction, VoxelShape> shapes;

    /** shape: with the front looking north, see {@link #box}. */
    public FurnitureBlock(Properties props, VoxelShape shape) {
        super(props);
        this.shapes = Shapes.rotateHorizontal(shape);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** A box as someone in front of the block sees it: x from the left, y from the floor, z from the front, in 1/16 blocks. */
    public static VoxelShape box(double x0, double y0, double z0, double x1, double y1, double z1) {
        return Block.box(16 - x1, y0, z0, 16 - x0, y1, z1);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    /** Mobs walk around it. Otherwise they keep walking into it, because it isn't a full block. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    /** Nothing: the shape is simpler than the model, and MoreCulling hides the blocks next to it by this shape. */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state) { return Shapes.empty(); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return shapes.get(state.getValue(FACING)); }

    @Override
    protected BlockState rotate(BlockState state, Rotation r) { return state.setValue(FACING, r.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror m) { return rotate(state, m.getRotation(state.getValue(FACING))); }
}
