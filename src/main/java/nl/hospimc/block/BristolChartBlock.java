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
import nl.hospimc.world.Calls;

/** The Bristol stool chart on the wall, set to one of its seven types. Click it to set the next one. */
public class BristolChartBlock extends FurnitureBlock {
    public static final IntegerProperty TYPE = IntegerProperty.create("type", 1, 7);
    private static final String[] NAMES = {"separate hard lumps", "lumpy sausage", "sausage with cracks", "smooth snake. Gold standard", "soft blobs", "mushy", "entirely liquid. Step back"};

    public BristolChartBlock(Properties props) {
        super(props, box(2, 1, 15, 14, 15, 16));
        registerDefaultState(defaultBlockState().setValue(TYPE, 4));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(TYPE);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || Calls.useSite(p, pos, this)) return InteractionResult.SUCCESS;
        BlockState next = state.cycle(TYPE);
        level.setBlock(pos, next, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 1f);
        p.sendOverlayMessage(Component.literal(text(next)).withStyle(ChatFormatting.GOLD));
        return InteractionResult.SUCCESS;
    }

    /** "Type 4: smooth snake. Gold standard." */
    public static String text(BlockState state) { return "Type " + state.getValue(TYPE) + ": " + NAMES[state.getValue(TYPE) - 1] + "."; }
}
