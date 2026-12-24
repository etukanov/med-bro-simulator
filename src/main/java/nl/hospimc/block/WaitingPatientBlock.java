package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

/** Somebody who has been on that bench for too long: a skeleton, or Number 743 himself. Talk to them. */
public class WaitingPatientBlock extends FurnitureBlock {
    private final String[] lines;

    public WaitingPatientBlock(Properties props, String... lines) {
        super(props, Shapes.or(box(0, 0, 1, 16, 8, 13), box(3, 8, 6, 13, 16, 13.5)));
        this.lines = lines;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) p.sendOverlayMessage(Component.literal(lines[level.getRandom().nextInt(lines.length)]).withStyle(ChatFormatting.GRAY));
        return InteractionResult.SUCCESS;
    }
}
