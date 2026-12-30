package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.world.Calls;

/** Something that bars the way in one of the Code Zwart buildings, like a panel of construction fence. An open one is out of the way: you can't see it, touch it or bump into it. */
public class BouwhekBlock extends FurnitureBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    private final String otherwise;

    /** otherwise: what it says when there is no call. */
    public BouwhekBlock(Properties props, String otherwise) {
        super(props, box(0, 0, 7, 16, 16, 9));
        this.otherwise = otherwise;
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(OPEN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(OPEN) ? Shapes.empty() : super.getShape(state, level, pos, ctx);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return state.getValue(OPEN) ? RenderShape.INVISIBLE : super.getRenderShape(state); }

    /** Monsters find their way through it when it's open; furniture is in their way. */
    @Override
    protected boolean isPathfindable(BlockState state, net.minecraft.world.level.pathfinder.PathComputationType type) { return state.getValue(OPEN); }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext ctx) { return state.getValue(OPEN) || super.canBeReplaced(state, ctx); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) {
            boolean call = Calls.useSite(p, pos, this);
            if (!call) Calls.openStairs(p.level(), pos);
            if (!call) p.sendOverlayMessage(Component.literal(otherwise).withStyle(ChatFormatting.GOLD));
        }
        return InteractionResult.SUCCESS;
    }
}
