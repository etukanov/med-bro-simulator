package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import nl.hospimc.world.RoomDecor;

/** The inkblot on the wall of the PAAZ. It tells you what you see, and what you really see. */
public class InkblotBlock extends FurnitureBlock {
    public static final int BLOTS = 4;
    public static final IntegerProperty BLOT = IntegerProperty.create("blot", 1, BLOTS);

    public InkblotBlock(Properties props) {
        super(props, box(1, 0, 15, 15, 16, 16));
        registerDefaultState(defaultBlockState().setValue(BLOT, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(BLOT);
    }

    /** Paintings next to each other start with a different blot. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos at = ctx.getClickedPos();
        return super.getStateForPlacement(ctx).setValue(BLOT, 1 + Math.floorMod(at.getX() + at.getY() * 2 + at.getZ(), BLOTS));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || RoomDecor.tooSoon(p)) return InteractionResult.SUCCESS;
        if (p.isSecondaryUseActive()) {
            level.setBlock(pos, state.cycle(BLOT), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 0.8f);
        } else RoomDecor.inkblot(p, state.getValue(BLOT));
        return InteractionResult.SUCCESS;
    }
}
