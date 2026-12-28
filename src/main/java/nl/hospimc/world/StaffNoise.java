package nl.hospimc.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The "Staff noises" house rule: the department NPCs and the receptionist hum like the villagers they are, unless their
 * hospital wants quiet. A sound the mod plays for them itself must ask {@link #quiet} first.
 */
public final class StaffNoise {
    private static final Set<Mob> STAFF = new HashSet<>();

    private StaffNoise() {}

    static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
            if (e instanceof Mob m && (m.entityTags().contains(Doctors.TAG) || m.entityTags().contains(Receptionist.TAG))) STAFF.add(m);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((e, level) -> {
            if (e instanceof Mob m) STAFF.remove(m);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> STAFF.clear());   // the next singleplayer world has its own
        // Also catches NPCs that loaded before the hospitals did, and hospitals that moved.
        ServerTickEvents.END_SERVER_TICK.register(server -> { if (server.getTickCount() % 20 == 0) refresh(); });
    }

    /** Does this hospital want its staff to keep it down? */
    public static boolean quiet(UUID hospital) { return HospitalSettings.on(hospital, HospitalSettings.Switch.QUIET_STAFF); }

    /** Everyone follows the setting of their hospital, right now. */
    static void refresh() { STAFF.forEach(StaffNoise::apply); }

    static void apply(Entity npc) {
        UUID hospital = Receptionist.hospitalOf(npc);
        if (hospital == null) hospital = Doctors.hospitalOf(npc);
        if (hospital != null && npc.isSilent() != quiet(hospital)) npc.setSilent(quiet(hospital));
    }
}
