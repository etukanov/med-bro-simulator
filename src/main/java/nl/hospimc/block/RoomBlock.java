package nl.hospimc.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import nl.hospimc.menu.RoomMenu;
import nl.hospimc.registry.ModBlocks;
import nl.hospimc.world.Claims;
import nl.hospimc.world.Rooms;
import nl.hospimc.world.Rooms.Room;

import java.util.List;
import java.util.UUID;

/**
 * A room block (medicine cabinet, lab bench, ...). Placed inside a hospital that bought the matching
 * upgrade, it switches that upgrade on, as long as the blocks it needs are within RANGE blocks.
 */
public class RoomBlock extends FurnitureBlock implements EntityBlock {
    public static final int RANGE = 8;
    public final Room room;

    public RoomBlock(Properties props, Room room, VoxelShape shape) {
        super(props, shape);
        this.room = room;
    }

    /** How many of each requirement are near pos, in the order of room.needs(). */
    public static int[] countNeeds(Level level, BlockPos pos, Room room) {
        List<Rooms.Need> needs = room.needs();
        int[] found = new int[needs.size()];
        for (BlockPos b : BlockPos.betweenClosed(pos.offset(-RANGE, -RANGE, -RANGE), pos.offset(RANGE, RANGE, RANGE))) {
            BlockState s = level.getBlockState(b);
            if (s.isAir()) continue;
            for (int i = 0; i < needs.size(); i++) if (needs.get(i).test().test(s)) found[i]++;
        }
        return found;
    }

    /** What is still missing near pos ("1× Archiefkast, 2× bed"), or "" if the room has everything. */
    public static String missing(Level level, BlockPos pos, Room room) {
        int[] f = countNeeds(level, pos, room);
        List<Rooms.Need> needs = room.needs();
        List<String> out = new java.util.ArrayList<>();
        for (int i = 0; i < f.length; i++) if (f[i] < needs.get(i).count()) out.add(needs.get(i).count() + "× " + needs.get(i).label());
        return String.join(", ", out);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlocks.ROOM_ENTITY && type != ModBlocks.NUMBER_ENTITY) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<Entity>) RoomBlock::tick;
    }

    private static void tick(Level level, BlockPos pos, BlockState state, Entity be) {
        if (++be.ticks % 100 != 1 || !(state.getBlock() instanceof RoomBlock rb)) return;
        UUID owner = Claims.ownerAt(level, pos);
        if (be.owner != null && !be.owner.equals(owner)) Rooms.blockStopped(level, pos, be.owner, rb.room, "");
        be.owner = owner;
        if (owner != null && Rooms.has(owner, rb.room)) {
            String missing = missing(level, pos, rb.room);
            if (missing.isEmpty()) Rooms.blockWorks(level, pos, owner, rb.room);
            else Rooms.blockStopped(level, pos, owner, rb.room, missing);
        }
        if (level instanceof ServerLevel sl) nl.hospimc.world.Doctors.atRoom(sl, pos, rb.room, owner);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        UUID owner = Claims.ownerAt(sl, pos);
        if (owner == null) {
            p.sendOverlayMessage(Component.literal("Place the " + room.displayName + " block inside your hospital.").withStyle(ChatFormatting.RED));
        } else if (!Claims.isMember(p, owner)) {
            p.sendOverlayMessage(Component.literal("This isn't your hospital.").withStyle(ChatFormatting.RED));
        } else {
            openMenu(p, owner, pos);
        }
        return InteractionResult.SUCCESS;
    }

    public void openMenu(ServerPlayer p, UUID owner, BlockPos pos) {
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new RoomMenu(id, inv, p, owner, room, pos, this),
                Component.literal(room.displayName)));
    }

    /** Remembers which hospital it switched on, to switch it off again when broken or moved. */
    public static class Entity extends BlockEntity {
        int ticks;
        UUID owner;

        public Entity(BlockPos pos, BlockState state) {
            this(ModBlocks.ROOM_ENTITY, pos, state);
        }

        protected Entity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            if (owner != null && state.getBlock() instanceof RoomBlock rb) Rooms.blockStopped(level, pos, owner, rb.room, "");
            if (level instanceof ServerLevel sl) nl.hospimc.world.Doctors.removeAt(sl, pos);
            super.preRemoveSideEffects(pos, state);
        }
    }
}
