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
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Rooms;

/** The Waiting Room's room block: right-click to sit down, right-click again (or sneak + right-click) for its menu. */
public class WaitingBenchBlock extends RoomBlock implements BenchSeat.Seat {
    public WaitingBenchBlock(Properties props, Rooms.Room room, VoxelShape shape) {
        super(props, room, shape);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSecondaryUseActive() || player.getVehicle() instanceof BenchSeat) return super.useWithoutItem(state, level, pos, player, hit);
        if (player instanceof ServerPlayer p) {
            Player taken = BenchSeat.sitter(p.level(), pos);
            if (taken != null) p.sendOverlayMessage(Component.literal(taken.getPlainTextName() + " was here first. Take a number.").withStyle(ChatFormatting.RED));
            else if (BenchSeat.sit(p, pos, state.getValue(FACING))) {
                boolean staff = Claims.isMember(p, Claims.ownerAt(level, pos));
                p.sendOverlayMessage(Component.literal(staff ? "Right-click again for the Waiting Room menu. Sneak to get up." : "The doctor will see you in 3 to 5 working days. Sneak to get up.").withStyle(ChatFormatting.AQUA));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
