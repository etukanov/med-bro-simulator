package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Furniture you can sit on: the Waiting Room Bench, the armchair, the wheelchair and the old benches in the Wachtzaal. */
public class SeatBlock extends FurnitureBlock implements BenchSeat.Seat {
    private final String line;

    /** line: what you read when you sit down. */
    public SeatBlock(Properties props, VoxelShape shape, String line) {
        super(props, shape);
        this.line = line;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSecondaryUseActive() || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        LivingEntity taken = BenchSeat.sitter(p.level(), pos);
        if (taken != null && taken != p) p.sendOverlayMessage(Component.literal((taken instanceof Player other ? other.getPlainTextName() : "A patient") + " was here first.").withStyle(ChatFormatting.RED));
        else if (BenchSeat.sit(p, pos, state.getValue(FACING))) p.sendOverlayMessage(Component.literal(line + " Sneak to get up.").withStyle(ChatFormatting.AQUA));
        return InteractionResult.SUCCESS;
    }
}
