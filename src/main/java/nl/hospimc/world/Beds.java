package nl.hospimc.world;

import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import nl.hospimc.block.RoomBlock;
import nl.hospimc.helper.PatientEntity;
import nl.hospimc.world.Rooms.Room;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The beds patients lie on, in the Emergency Department and on the Ward. A bed is known by its head end. */
public final class Beds {
    /** The rooms with patients in bed. A bed near two of them belongs to the closest one. */
    private static final List<Room> ROOMS = List.of(Room.EMERGENCY, Room.WARD);

    private Beds() {}

    public static void init() {
        // A patient in bed is hard to click, so the bed counts too.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer p) || p.isSpectator()) return InteractionResult.PASS;
            PatientEntity e = lying(level, hit.getBlockPos());
            if (e == null) return InteractionResult.PASS;
            e.openFile(p);
            return InteractionResult.SUCCESS;
        });
        EntitySleepEvents.ALLOW_SLEEPING.register((player, pos) -> {
            if (lying(player.level(), pos) == null) return null;
            player.sendOverlayMessage(Component.literal("There's a patient in it.").withStyle(ChatFormatting.RED));
            return Player.BedSleepingProblem.OTHER_PROBLEM;
        });
    }

    /** How many patients can be in the beds of this room. */
    static int max(UUID hospital, Room room) {
        int level = Rooms.working(hospital, room);
        return level == 0 ? 0 : level + 1;
    }

    /** The free bed closest to the room's block, or null. */
    static BlockPos find(ServerLevel level, UUID hospital, Room room) {
        BlockPos at = Rooms.blockOf(hospital, room, level);
        if (at == null || Rooms.working(hospital, room) == 0) return null;
        Set<BlockPos> taken = new HashSet<>(Spreekuur.bedsInUse(hospital));
        taken.addAll(Ward.bedsInUse(hospital));
        BlockPos best = null;
        int r = RoomBlock.RANGE;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-r, -r, -r), at.offset(r, r, r)))
            if (usable(level, pos) && !taken.contains(pos) && (best == null || pos.distSqr(at) < best.distSqr(at)) && hospital.equals(Claims.ownerAt(level, pos))
                    && belongsTo(level, hospital, pos, room, at) && besides(level, pos) != null) best = pos.immutable();
        return best;
    }

    private static boolean belongsTo(ServerLevel level, UUID hospital, BlockPos bed, Room room, BlockPos at) {
        for (Room o : ROOMS) if (o != room && Rooms.working(hospital, o) > 0) {
            BlockPos other = Rooms.blockOf(hospital, o, level);
            if (other != null && inRange(other, bed) && other.distSqr(bed) < at.distSqr(bed)) return false;
        }
        return true;
    }

    private static boolean inRange(BlockPos room, BlockPos bed) {
        return Math.max(Math.abs(room.getX() - bed.getX()), Math.max(Math.abs(room.getY() - bed.getY()), Math.abs(room.getZ() - bed.getZ()))) <= RoomBlock.RANGE;
    }

    /** The head end of a bed nobody sleeps in, with room above it. */
    static boolean usable(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof BedBlock && s.getValue(BedBlock.PART) == BedPart.HEAD && !s.getValue(BedBlock.OCCUPIED) && Doctors.open(level, pos.above());
    }

    /** The floor next to a bed, or null if nobody can get there. */
    static BlockPos besides(ServerLevel level, BlockPos head) {
        Direction facing = level.getBlockState(head).getValue(BedBlock.FACING);
        for (BlockPos part : new BlockPos[]{head, head.relative(facing.getOpposite())}) for (Direction d : Direction.Plane.HORIZONTAL)
            if (Doctors.canStand(level, part.relative(d))) return part.relative(d);
        return null;
    }

    static void lie(PatientEntity e, BlockPos head) {
        e.getNavigation().stop();
        e.setPos(head.getX() + 0.5, head.getY() + 0.6875, head.getZ() + 0.5);
        e.setSleepingPos(head);   // without marking the bed as occupied: that is saved, and patients aren't
        e.setPose(Pose.SLEEPING);
        e.setDeltaMovement(0, 0, 0);
    }

    /** The patient in the bed at pos (either end), or null. */
    private static PatientEntity lying(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof BedBlock)) return null;
        BlockPos head = s.getValue(BedBlock.PART) == BedPart.HEAD ? pos : pos.relative(s.getValue(BedBlock.FACING));
        for (PatientEntity e : level.getEntitiesOfClass(PatientEntity.class, new AABB(head).inflate(0.5))) if (e.getSleepingPos().filter(head::equals).isPresent()) return e;
        return null;
    }
}
