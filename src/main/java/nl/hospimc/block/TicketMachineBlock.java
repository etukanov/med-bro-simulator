package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.world.Calls;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Places;
import nl.hospimc.world.Rooms;

import java.util.UUID;

/**
 * The Waiting Room's room block. Staff of a hospital with a Waiting Room get its menu, everybody else (or sneak + right-click) takes a number.
 * It also stands in some of the call buildings, where it means something else.
 */
public class TicketMachineBlock extends RoomBlock {
    public TicketMachineBlock(Properties props, VoxelShape shape) { super(props, Rooms.Room.WAITING_ROOM, shape); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer p) || Calls.useSite(p, pos, this) || Places.use(p, pos, this, hit)) return InteractionResult.SUCCESS;
        UUID owner = Claims.ownerAt(level, pos);
        if (!p.isSecondaryUseActive() && owner != null && Claims.isMember(p, owner) && Rooms.has(owner, room)) openMenu(p, owner, pos);
        else NumberBlock.takeNumber(p, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new NumberBlock.Entity(pos, state); }
}
