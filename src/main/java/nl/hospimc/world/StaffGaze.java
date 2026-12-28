package nl.hospimc.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Where the department NPCs look: at a player who comes close, else at the block they belong to ({@link Doctors#anchorOf}).
 * They have no AI, so nothing else turns them. Goes for every NPC with {@link Doctors#TAG}; the receptionist keeps facing the desk.
 */
final class StaffGaze {
    /** How close a player must be, in blocks. */
    static final double RANGE = 5;
    /** Degrees per tick, so they turn around instead of snapping. */
    private static final float TURN = 15;

    private static final Set<Mob> STAFF = new HashSet<>();

    private StaffGaze() {}

    static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e instanceof Mob m && m.entityTags().contains(Doctors.TAG)) STAFF.add(m);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((e, level) -> {
            if (e instanceof Mob m) STAFF.remove(m);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> STAFF.clear());   // the next singleplayer world has its own
        ServerTickEvents.END_SERVER_TICK.register(server -> STAFF.forEach(StaffGaze::turn));
    }

    private static void turn(Mob npc) {
        Vec3 at = target(npc);
        if (at == null) return;
        double dx = at.x - npc.getX(), dz = at.z - npc.getZ();
        if (dx * dx + dz * dz < 0.01) return;   // right above or below them: no direction to turn to
        float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
        if (Math.abs(Mth.wrapDegrees(want - npc.getYRot())) < 0.5f) return;
        float yaw = Mth.approachDegrees(npc.getYRot(), want, TURN);
        npc.setYRot(yaw);
        npc.setYBodyRot(yaw);
        npc.setYHeadRot(yaw);
    }

    private static Vec3 target(Mob npc) {
        if (npc.level().getNearestPlayer(npc.getX(), npc.getY(), npc.getZ(), RANGE,
                p -> !p.isSpectator() && npc.hasLineOfSight(p)) instanceof ServerPlayer p) return p.position();
        BlockPos block = Doctors.anchorOf(npc);
        return block == null ? null : Vec3.atCenterOf(block);
    }
}
