package nl.hospimc.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.world.entity.Mob;

import java.util.ArrayList;
import java.util.List;

/**
 * Event mobs (examiners, call patients, Rampenplan patients, night-shift patients) are saved with the world, but the event they belong to is not:
 * after a restart, or when their chunk unloaded before the event ended, they would stand around forever.
 * So whenever one is loaded without its event, it goes home.
 */
public final class Leftovers {
    private static final List<Mob> LOADED = new ArrayList<>();

    private Leftovers() {}

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob m && m.entityTags().stream().anyMatch(t ->
                    t.startsWith(Exams.TAG) || t.equals(Calls.TAG) || t.equals(Rampenplan.TAG) || t.equals(NightShift.TAG))) LOADED.add(m);
        });
    }

    /** Runs at the end of the tick, so a mob that was only just spawned already belongs to its event. */
    public static void tick() {
        if (LOADED.isEmpty()) return;
        for (Mob m : List.copyOf(LOADED)) if (!m.isRemoved() && !hasEvent(m)) m.discard();
        LOADED.clear();
    }

    public static void clear() { LOADED.clear(); }

    private static boolean hasEvent(Mob m) {
        if (m.entityTags().contains(Calls.TAG)) return Calls.isRunning(m);
        if (m.entityTags().contains(Rampenplan.TAG)) return Rampenplan.isRunning(m);
        if (m.entityTags().contains(NightShift.TAG)) return NightShift.isActive();
        return Exams.isRunning(m.getUUID());
    }
}
