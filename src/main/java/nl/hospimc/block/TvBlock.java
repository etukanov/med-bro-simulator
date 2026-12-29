package nl.hospimc.block;

import net.minecraft.core.BlockPos;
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
import nl.hospimc.world.Gadgets;
import nl.hospimc.world.RoomDecor;

/** The TV on the wall. Right-click for the next channel, sneak + right-click to switch it off. The channels are in tools/big_furniture.py. */
public class TvBlock extends BigFurnitureBlock {
    /** 0 = off. */
    public static final int CHANNELS = 5;
    public static final IntegerProperty CHANNEL = IntegerProperty.create("channel", 0, CHANNELS);

    public TvBlock(Properties props) {
        super(props, new BigParts(2, 1, 1, 0, BigParts.at(1, 0, 13.4, 31, 16, 16)), null);
        registerDefaultState(defaultBlockState().setValue(CHANNEL, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(CHANNEL);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || RoomDecor.tooSoon(p)) return InteractionResult.SUCCESS;
        int now = state.getValue(CHANNEL), next = p.isSecondaryUseActive() ? (now == 0 ? 1 : 0) : now % CHANNELS + 1;
        parts.set(level, parts.main(state, pos), CHANNEL, next);
        level.playSound(null, pos, next == 0 ? SoundEvents.STONE_BUTTON_CLICK_OFF : SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6f, 1.4f);
        Gadgets.channel(p, next);
        return InteractionResult.SUCCESS;
    }
}
