package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** A blackboard from the UHasselt, with one of four drawings. Click it for the next one. */
public class BlackboardBlock extends FurnitureBlock {
    public static final IntegerProperty TYPE = IntegerProperty.create("type", 1, 4);
    private static final String[] LINES = {"\"This follows trivially.\"", "The patient. Not to scale, not to be saved.", "Workload against days left. The exam is off the chart.", "Hangman. Somebody lost, during cardiology."};

    public BlackboardBlock(Properties props) {
        super(props, box(0, 1, 14, 16, 16, 16));
        registerDefaultState(defaultBlockState().setValue(TYPE, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(TYPE);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        BlockState next = state.cycle(TYPE);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1f, 1.4f);
        p.sendOverlayMessage(Component.literal(LINES[next.getValue(TYPE) - 1]).withStyle(ChatFormatting.GRAY));
        return InteractionResult.SUCCESS;
    }
}
