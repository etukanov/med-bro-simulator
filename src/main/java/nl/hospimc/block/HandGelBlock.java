package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import nl.hospimc.world.Calls;

/** The hand gel dispenser from the MS Norovirus. On board it counts, at home it only stings. */
public class HandGelBlock extends FurnitureBlock {
    private static final String[] LINES = {"Thirty seconds. Between the fingers too.", "It finds every paper cut you have.", "Empty. No, wait. There's a drop.", "Smells like a night shift."};

    public HandGelBlock(Properties props) {
        super(props, Shapes.or(box(4, 0, 4, 12, 1, 12), box(7, 1, 7.5, 9, 9, 9), box(5, 9, 6, 11, 16, 10)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        level.playSound(null, pos, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.8f, 1.6f);
        ((ServerLevel) level).sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY() + 1, p.getZ(), 8, 0.2, 0.1, 0.2, 0);
        if (!Calls.useSite(p, pos, this)) p.sendOverlayMessage(Component.literal("🧴 " + LINES[level.getRandom().nextInt(LINES.length)]).withStyle(ChatFormatting.AQUA));
        return InteractionResult.SUCCESS;
    }
}
