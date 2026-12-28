package nl.hospimc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/** Somebody with keys: opens the doors on their way, and closes them again behind them. */
public final class DoorKeys {
    private static final double REACH = 2.5;
    /** The doors they opened and still have to close. */
    private final Set<BlockPos> open = new HashSet<>();

    /** Call this a few times a second. mayOpen: which doors the keys are for. */
    public void use(Mob mob, Predicate<BlockPos> mayOpen) {
        Level level = mob.level();
        open.removeIf(pos -> {
            if (pos.distToCenterSqr(mob.position()) < REACH * REACH) return false;
            HospitalDoorBlock.staffDoor(level, pos, false);
            return true;
        });
        var path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) return;
        for (int i = path.getNextNodeIndex(); i < Math.min(path.getNodeCount(), path.getNextNodeIndex() + 2); i++) {
            BlockPos pos = path.getNodePos(i);
            if (pos.distToCenterSqr(mob.position()) < REACH * REACH && mayOpen.test(pos) && HospitalDoorBlock.staffDoor(level, pos, true)) open.add(pos);
        }
    }

    /** They are gone: close everything they left open. */
    public void closeAll(Level level) {
        for (BlockPos pos : open) HospitalDoorBlock.staffDoor(level, pos, false);
        open.clear();
    }

    public void forget() { open.clear(); }
}
