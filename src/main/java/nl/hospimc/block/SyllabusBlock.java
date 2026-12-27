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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A pile of course notes. Click it to study, for about one sentence. */
public class SyllabusBlock extends FurnitureBlock {
    private static final String[] LINES = {"Page 1 of 1.412. That's enough for today.", "Somebody highlighted everything.", "\"See the slides.\" The slides say: \"See the notes.\"",
            "In the margin: \"Ask in the group chat.\"", "This chapter isn't on the exam. It says so in 2014.", "A summary of a summary. It's 300 pages."};

    public SyllabusBlock(Properties props) { super(props, box(2, 0, 2, 14, 11, 14)); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 0.9f);
        p.sendOverlayMessage(Component.literal("📚 " + LINES[level.getRandom().nextInt(LINES.length)]).withStyle(ChatFormatting.AQUA));
        return InteractionResult.SUCCESS;
    }
}
