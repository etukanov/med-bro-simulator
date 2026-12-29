package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import nl.hospimc.HospiMC;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Where a hospital's calls take place. Dispatch remembers the last few addresses, so the next calls go somewhere else:
 * the board offers directions you haven't been to lately, and a new address stays away from the old ones.
 * Code Zwart calls are at a building instead: of those it only remembers the day, because a hospital gets one a day.
 * It also counts how often a hospital asked for other calls today.
 */
final class CallPlaces {
    /** How many addresses are remembered. */
    static final int REMEMBERED = 10;
    /** A new address is at least this far from the remembered ones, if there is room: more than two zones side by side. */
    static final int SPACING = 100;
    /** The board avoids the directions of this many calls. Fewer than there are directions, so there is always something to choose. */
    private static final int RECENT_DIRECTIONS = 4;
    /** How many places are looked at in the direction the board promised, and in any other direction. */
    private static final int PROMISED = 10, ANYWHERE = 14;

    /** Hospital id → the places of its last calls, oldest first. */
    private static final AttachmentType<Map<UUID, List<BlockPos>>> LAST = AttachmentRegistry.create(HospiMC.id("call_places"),
            b -> b.persistent(Codec.unboundedMap(UUIDUtil.STRING_CODEC, BlockPos.CODEC.listOf())).initializer(Map::of));

    /** Hospital id → the Minecraft day it last took a Code Zwart. */
    private static final AttachmentType<Map<UUID, Long>> ZWART = AttachmentRegistry.create(HospiMC.id("last_code_zwart"),
            b -> b.persistent(Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG)).initializer(Map::of));

    /** Hospital id → how often it asked for other calls, and on which Minecraft day: [day, times]. */
    private static final AttachmentType<Map<UUID, List<Long>>> REFRESHED = AttachmentRegistry.create(HospiMC.id("call_refreshes"),
            b -> b.persistent(Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG.listOf())).initializer(Map::of));

    private CallPlaces() {}

    /** How often this hospital asked for other calls on this day. */
    static int refreshes(MinecraftServer server, UUID hospital, long day) {
        List<Long> last = server.overworld().getAttachedOrElse(REFRESHED, Map.of()).get(hospital);
        return last != null && last.size() == 2 && last.getFirst() == day ? last.getLast().intValue() : 0;
    }

    static void rememberRefresh(MinecraftServer server, UUID hospital, long day) {
        Map<UUID, List<Long>> m = new HashMap<>(server.overworld().getAttachedOrElse(REFRESHED, Map.of()));
        m.put(hospital, List.of(day, refreshes(server, hospital, day) + 1L));
        server.overworld().setAttached(REFRESHED, Map.copyOf(m));
    }

    /** Whether this hospital already took its Code Zwart on this day. */
    static boolean hadZwart(MinecraftServer server, UUID hospital, long day) {
        Long last = server.overworld().getAttachedOrElse(ZWART, Map.of()).get(hospital);
        return last != null && last == day;
    }

    static void rememberZwart(MinecraftServer server, UUID hospital, long day) {
        Map<UUID, Long> m = new HashMap<>(server.overworld().getAttachedOrElse(ZWART, Map.of()));
        m.put(hospital, day);
        server.overworld().setAttached(ZWART, Map.copyOf(m));
    }

    /** Makes sure the attachment type is registered. */
    static void init() {}

    private static Map<UUID, List<BlockPos>> all(MinecraftServer server) { return server.overworld().getAttachedOrElse(LAST, Map.of()); }

    static List<BlockPos> last(MinecraftServer server, UUID hospital) { return all(server).getOrDefault(hospital, List.of()); }

    static void remember(MinecraftServer server, UUID hospital, BlockPos zone) {
        List<BlockPos> places = new ArrayList<>(last(server, hospital));
        places.add(zone.immutable());
        while (places.size() > REMEMBERED) places.removeFirst();
        Map<UUID, List<BlockPos>> m = new HashMap<>(all(server));
        m.put(hospital, List.copyOf(places));
        server.overworld().setAttached(LAST, Map.copyOf(m));
    }

    /** The hospital is gone for good. */
    static void forget(MinecraftServer server, UUID hospital) {
        Map<UUID, List<BlockPos>> m = new HashMap<>(all(server));
        if (m.remove(hospital) != null) server.overworld().setAttached(LAST, Map.copyOf(m));
        Map<UUID, Long> z = new HashMap<>(server.overworld().getAttachedOrElse(ZWART, Map.of()));
        if (z.remove(hospital) != null) server.overworld().setAttached(ZWART, Map.copyOf(z));
        Map<UUID, List<Long>> r = new HashMap<>(server.overworld().getAttachedOrElse(REFRESHED, Map.of()));
        if (r.remove(hospital) != null) server.overworld().setAttached(REFRESHED, Map.copyOf(r));
    }

    /** All eight directions in random order, those of the latest calls at the end. Give every call on the board its own. */
    static List<Integer> directions(BlockPos core, List<BlockPos> last, RandomSource r) {
        List<Integer> free = new ArrayList<>(), used = new ArrayList<>();
        for (BlockPos p : last.subList(Math.max(0, last.size() - RECENT_DIRECTIONS), last.size())) used.add(bearing(core, p));
        for (int i = 0; i < 8; i++) if (!used.contains(i)) free.add(r.nextInt(free.size() + 1), i);
        for (int b : used) if (!free.contains(b)) free.add(b);   // the longest ago first
        return free;
    }

    /** The direction from core to p, as {@link Calls#bearingText} counts them. */
    private static int bearing(BlockPos core, BlockPos p) {
        double degrees = Math.toDegrees(Math.atan2(core.getX() - p.getX(), p.getZ() - core.getZ()));
        return Math.floorMod((int) Math.round(degrees / 45), 8);
    }

    /**
     * Places to try for a call, best first (y is 0): far enough from the last calls, in the direction the board promised;
     * then far enough in any direction, for when the first are all ocean; then the rest, the furthest from the last calls first.
     */
    static List<BlockPos> candidates(BlockPos core, int bearing, int minDist, int maxDist, List<BlockPos> last, RandomSource r) {
        List<BlockPos> fresh = new ArrayList<>(), rest = new ArrayList<>();
        for (int i = 0; i < PROMISED + ANYWHERE; i++) {
            double angle = Math.toRadians(i < PROMISED ? bearing * 45 - 22.5 + r.nextDouble() * 45 : r.nextDouble() * 360);
            // Spread over the area, not over the distance: otherwise most calls end up close to the hospital.
            double min2 = (double) minDist * minDist, max2 = (double) maxDist * maxDist;
            double dist = Math.sqrt(min2 + r.nextDouble() * (max2 - min2));
            BlockPos p = new BlockPos(core.getX() + (int) Math.round(-Math.sin(angle) * dist), 0, core.getZ() + (int) Math.round(Math.cos(angle) * dist));
            (toNearest(p, last) >= (double) SPACING * SPACING ? fresh : rest).add(p);
        }
        rest.sort(Comparator.comparingDouble((BlockPos p) -> toNearest(p, last)).reversed());
        fresh.addAll(rest);
        return fresh;
    }

    /** Horizontal distance from p to the nearest of these places, squared. */
    private static double toNearest(BlockPos p, List<BlockPos> places) {
        double best = Double.MAX_VALUE;
        for (BlockPos q : places) {
            double dx = p.getX() - q.getX(), dz = p.getZ() - q.getZ();
            best = Math.min(best, dx * dx + dz * dz);
        }
        return best;
    }
}
