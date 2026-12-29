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
import nl.hospimc.world.RoomDecor;

/** The lightbox on the wall of Radiology. Right-click hangs up another X-ray, and once in a while there's a key on it. */
public class LightboxBlock extends FurnitureBlock {
    /** The X-ray on it: 0 = none, and the light is off. */
    public static final IntegerProperty FILM = IntegerProperty.create("film", 0, 6);
    /** The belly with the key. */
    public static final int KEY = 6;
    private static final int KEY_ODDS = 8;

    public LightboxBlock(Properties props) {
        super(props, box(0, 1, 14, 16, 15, 16));
        registerDefaultState(defaultBlockState().setValue(FILM, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(FILM);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || RoomDecor.tooSoon(p)) return InteractionResult.SUCCESS;
        int now = state.getValue(FILM), next = 0;
        if (!p.isSecondaryUseActive()) {
            next = level.getRandom().nextInt(KEY_ODDS) == 0 && now != KEY ? KEY : 1 + level.getRandom().nextInt(KEY - 1);
            if (next == now) next = next % (KEY - 1) + 1;   // always another one
        }
        level.setBlock(pos, state.setValue(FILM, next), Block.UPDATE_ALL);
        level.playSound(null, pos, next == 0 ? SoundEvents.STONE_BUTTON_CLICK_OFF : SoundEvents.BOOK_PAGE_TURN.value(), SoundSource.BLOCKS, 0.8f, next == 0 ? 0.6f : 1.4f);
        RoomDecor.film(p, next);
        return InteractionResult.SUCCESS;
    }
}
