package nl.hospimc.world;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import nl.hospimc.HospiMC;
import nl.hospimc.career.Wallet;
import nl.hospimc.gear.Gear;
import nl.hospimc.item.TrinketItem;
import nl.hospimc.registry.ModBlocks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The MUG: a ride from the Spoedbord to your hospital's call, one way. After {@link #WAIT_TICKS} everyone of the hospital near the
 * board goes along (sneak to stay) and gets out just outside the zone. The ride back, once the call is
 * cleared, is the {@link Ambulance}'s.
 * - only while the team is still on its way, so nobody respawns and rides straight back into the fight;
 * - to other dimensions too. Until the call is cleared there's no way back from there without a portal, so it warns;
 * - whoever takes damage while waiting misses the ride, so it's no way out of a fight;
 * - whoever calls it pays for everyone, and only when it leaves. A level III Helipad flies one team a day for free.
 */
public final class MugRide {
    public enum Ride { MUG, HELICOPTER }

    public static final int WAIT_TICKS = 200, PRICE = 25, PRICE_ZWART = 100;
    /** As far from the board as colleagues are signed up for a call. */
    public static final int NEAR = 16;
    /** How far outside the zone it stops, nearest first. Less than the gap between two calls' zones. */
    private static final int[] STOPS = {8, 20, 32};

    /** Hospital id → in-game day of its last free flight. */
    private static final AttachmentType<Map<UUID, Long>> FLIGHTS = AttachmentRegistry.create(HospiMC.id("mug_flights"),
            b -> b.persistent(Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG)).initializer(Map::of));

    private static final class Wait {
        final UUID hospital, caller;
        final Ride ride;
        final BlockPos board;
        final Set<UUID> hurt = new HashSet<>();
        int ticks;

        Wait(UUID hospital, UUID caller, Ride ride, BlockPos board) {
            this.hospital = hospital;
            this.caller = caller;
            this.ride = ride;
            this.board = board;
        }
    }

    /** By the id of the call they drive to. */
    private static final Map<UUID, Wait> WAITING = new HashMap<>();

    private MugRide() {}

    /** Makes sure the attachment type is registered. */
    public static void init() {}

    public static void clear() { WAITING.clear(); }

    /** The hospital is gone for good. */
    static void forget(MinecraftServer server, UUID hospital) {
        WAITING.values().removeIf(w -> w.hospital.equals(hospital));
        Map<UUID, Long> m = new HashMap<>(flights(server));
        if (m.remove(hospital) != null) server.overworld().setAttached(FLIGHTS, Map.copyOf(m));
    }

    private static Map<UUID, Long> flights(MinecraftServer server) { return server.overworld().getAttachedOrElse(FLIGHTS, Map.of()); }

    /** What this ride would cost p now (as for a normal call, when there is none). */
    public static int price(ServerPlayer p, Ride ride) { return price(p, Calls.rideCall(p), ride); }

    /** Half with a Parkeerkaart Personeel, rounded down. */
    static int price(ServerPlayer p, Calls.MapCall call, Ride ride) {
        int full = ride == Ride.HELICOPTER ? 0 : call != null && call.zwart() ? PRICE_ZWART : PRICE;
        return Gear.has(p, TrinketItem.Perk.PARKING_CARD) ? full / 2 : full;
    }

    /** True if p has called this ride and it isn't here yet. */
    public static boolean called(ServerPlayer p, Ride ride) {
        for (Wait w : WAITING.values()) if (w.ride == ride && w.caller.equals(p.getUUID())) return true;
        return false;
    }

    /** Why p can't call this ride right now, or null. */
    public static String blocker(ServerPlayer p, Ride ride) {
        UUID h = Claims.hospitalOf(p);
        Calls.MapCall call = Calls.rideCall(p);
        if (call != null && WAITING.containsKey(call.id())) return "Your ride is already on its way.";
        if (call != null && call.stage() != Calls.Stage.TRAVEL) return "Your team is already there. Latecomers walk.";
        return rideBlocker(p, h, call, ride);
    }

    /** What must be true both when p calls the ride and when it leaves. */
    private static String rideBlocker(ServerPlayer p, UUID h, Calls.MapCall call, Ride ride) {
        if (call == null) return "Take a call first.";
        if (!Calls.isHome(p, h)) return "Rides leave from the Spoedbord inside your own hospital.";
        if (Exams.inExam(p)) return "Finish your exam first.";
        if (ride == Ride.HELICOPTER) {
            if (Rooms.working(h, Rooms.Room.HELIPAD) < 3) return "Needs a working Helipad, level III.";
            Long last = flights(p.level().getServer()).get(h);
            if (last != null && last == DayLength.dayNumber(p.level().getServer().overworld())) return "Already flew today. The pilot is on mandatory rest.";
        } else if (Wallet.balance(p) < price(p, call, ride)) {
            return "You need " + Wallet.format(price(p, call, ride)) + " and have " + Wallet.format(Wallet.balance(p)) + ".";
        }
        return null;
    }

    /** True if p's next ride goes to another dimension: there is no way back without a portal until the call is cleared. */
    public static boolean throughPortal(ServerPlayer p) {
        Calls.MapCall call = Calls.rideCall(p);
        return call != null && call.dim() != Level.OVERWORLD;
    }

    /** The ride p gets without picking one: the one already called, else the free helicopter if it can fly, else the MUG. */
    public static Ride best(ServerPlayer p) {
        return !called(p, Ride.MUG) && (called(p, Ride.HELICOPTER) || blocker(p, Ride.HELICOPTER) == null) ? Ride.HELICOPTER : Ride.MUG;
    }

    /** A click at the Spoedbord: calls the ride, or cancels the one p called. Returns why it can't be called, or null if the click worked. */
    public static String toggle(ServerPlayer p, Ride ride, BlockPos board) {
        UUID h = Claims.hospitalOf(p);
        if (called(p, ride)) {
            for (Map.Entry<UUID, Wait> e : List.copyOf(WAITING.entrySet())) if (e.getValue().caller.equals(p.getUUID())) cancel(p.level(), e.getKey(), "🚑 " + p.getPlainTextName() + " cancelled the ride. The driver was already putting on their shoes.");
            return null;
        }
        String why = blocker(p, ride);
        Calls.MapCall call = Calls.rideCall(p);
        if (why == null && stop(p.level().getServer().getLevel(call.dim()), ride, call, board) == null) why = "The driver can't find a safe place to stop out there. Nothing was paid.";
        if (why != null) return why;
        WAITING.put(call.id(), new Wait(h, p.getUUID(), ride, board.immutable()));
        for (ServerPlayer m : near(p.level(), h, call.id(), board)) m.sendSystemMessage(Component.literal((ride == Ride.MUG ? "🚑 " : "🚁 ") + p.getPlainTextName() + " called the "
                + (ride == Ride.MUG ? "MUG" : "MUG helicopter") + ". It takes everyone within " + NEAR + " blocks of the Spoedbord to the call in " + WAIT_TICKS / 20
                + " seconds. Not coming? Sneak or walk away. Get hit and you miss it.").withStyle(ChatFormatting.AQUA));
        return null;
    }

    /** Everyone of the hospital close enough to the board to go along, and not on another call. */
    private static List<ServerPlayer> near(ServerLevel level, UUID hospital, UUID call, BlockPos board) {
        return level.players().stream().filter(p -> Claims.isMember(p, hospital) && !Calls.onOtherCall(p, call) && p.isAlive() && !p.isSpectator()
                && p.distanceToSqr(board.getX() + 0.5, board.getY() + 0.5, board.getZ() + 0.5) <= NEAR * NEAR).map(p -> (ServerPlayer) p).toList();
    }

    private static void cancel(ServerLevel level, UUID call, String message) {
        Wait w = WAITING.remove(call);
        for (ServerPlayer m : near(level, w.hospital, call, w.board)) m.sendSystemMessage(Component.literal(message + " Nothing was paid.").withStyle(ChatFormatting.RED));
    }

    public static void tick(MinecraftServer server) {
        for (Map.Entry<UUID, Wait> e : List.copyOf(WAITING.entrySet())) tick(server, e.getKey(), e.getValue());
    }

    private static void tick(MinecraftServer server, UUID id, Wait w) {
        ServerLevel level = server.overworld();   // calls are only taken by hospitals in the overworld
        ServerPlayer caller = server.getPlayerList().getPlayer(w.caller);
        Calls.MapCall call = Calls.mapCall(id);
        List<ServerPlayer> near = near(level, w.hospital, id, w.board);
        for (ServerPlayer p : near) if (p.hurtTime > 0 && w.hurt.add(p.getUUID()) && p != caller)
            p.sendSystemMessage(Component.literal("🚑 You got hit, so you miss the ride. The MUG only picks up healthy doctors.").withStyle(ChatFormatting.RED));
        String broke = null;
        if (call == null || call.stage() == Calls.Stage.EXTRACT) broke = "🚑 There's no call to drive to any more.";
        else if (caller == null || !near.contains(caller)) broke = "🚑 Whoever called the ride left. The driver turns around.";
        else if (w.hurt.contains(w.caller)) broke = "🚑 " + caller.getPlainTextName() + " got hit. The driver doesn't stop for a fight.";
        else if (!level.getBlockState(w.board).is(ModBlocks.SPOEDBORD)) broke = "🚑 The Spoedbord is gone. The driver can't find you.";
        if (broke != null) {
            cancel(level, id, broke);
            return;
        }
        w.ticks++;
        if (w.ticks >= WAIT_TICKS) {
            leave(level, w, call, caller, near);
            return;
        }
        if (w.ticks % 20 != 1) return;
        for (ServerPlayer p : near) if (!w.hurt.contains(p.getUUID())) p.sendOverlayMessage(Component.literal((w.ride == Ride.MUG ? "🚑 MUG" : "🚁 Helicopter")
                + " leaves in " + (WAIT_TICKS - w.ticks + 19) / 20 + "s (sneak to stay here)").withStyle(ChatFormatting.AQUA));
        if (w.ride == Ride.MUG) level.playSound(null, w.board, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8f, w.ticks % 40 == 1 ? 1.6f : 1.2f);
        else level.playSound(null, w.board, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.5f, 1.4f);
    }

    private static void leave(ServerLevel level, Wait w, Calls.MapCall call, ServerPlayer caller, List<ServerPlayer> near) {
        String why = rideBlocker(caller, w.hospital, call, w.ride);
        ServerLevel there = level.getServer().getLevel(call.dim());
        BlockPos stop = why == null ? stop(there, w.ride, call, w.board) : null;
        if (why == null && stop == null) why = "The driver can't find a safe place to stop out there.";
        int price = price(caller, call, w.ride);
        if (why == null && price > 0 && !Wallet.spend(caller, price)) why = "Not enough euros.";
        if (why != null) {
            cancel(level, call.id(), "🚑 " + why);
            return;
        }
        WAITING.remove(call.id());
        if (w.ride == Ride.HELICOPTER) {
            Map<UUID, Long> m = new HashMap<>(flights(level.getServer()));
            m.put(w.hospital, DayLength.dayNumber(level));
            level.setAttached(FLIGHTS, Map.copyOf(m));
        }
        List<ServerPlayer> riders = near.stream().filter(p -> p == caller || !p.isShiftKeyDown() && !w.hurt.contains(p.getUUID()) && !Exams.inExam(p)).toList();
        Calls.board(call.id(), riders);
        List<BlockPos> spots = spots(there, stop);
        boolean wet = !there.getFluidState(stop.below()).isEmpty();
        for (int i = 0; i < riders.size(); i++) {
            ServerPlayer p = riders.get(i);
            BlockPos at = spots.get(i % spots.size());
            p.closeContainer();
            if (p.isSleeping()) p.stopSleeping();
            p.stopRiding();
            double x = at.getX() + 0.5, z = at.getZ() + 0.5;
            float yaw = (float) Math.toDegrees(Math.atan2(x - call.zone().getX() - 0.5, call.zone().getZ() + 0.5 - z));
            p.teleportTo(there, x, at.getY(), z, Set.of(), yaw, 0, true);
            p.resetFallDistance();
            Advancements.grant(p, "mug_ride");
            p.sendSystemMessage(Component.literal((there != level ? (w.ride == Ride.MUG ? "🚑 The MUG" : "🚁 The helicopter") + " squeezes through a portal and drops you off at the address" : stop.equals(Calls.landing(call.id())) ? "🚁 The helicopter lands on the helideck" : w.ride == Ride.MUG ? "🚑 The MUG drops you off just outside the zone" : "🚁 The helicopter drops you off just outside the zone")
                    + (wet ? ", in the water. \"You can swim, right?\"" : ". \"This is as close as my insurance lets me go.\"")
                    + (p == caller && price > 0 ? " (-" + Wallet.format(price) + ")" : "") + " The ride home is free, once the call is cleared.").withStyle(ChatFormatting.GREEN));
            if (there != level) p.sendSystemMessage(Component.literal("⚠ Leaving before that? Then you need your own portal.").withStyle(ChatFormatting.GOLD));
        }
        there.sendParticles(ParticleTypes.CLOUD, stop.getX() + 0.5, stop.getY() + 0.3, stop.getZ() + 0.5, 30, 1.5, 0.2, 1.5, 0.05);
        there.playSound(null, stop, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1f, 0.8f);
    }

    // ── where it stops ──

    /** A helicopter lands at the building itself where that has a place for it. Under a roof (the Nether) the MUG stops there too: there is no surface to look for. */
    private static BlockPos stop(ServerLevel level, Ride ride, Calls.MapCall call, BlockPos from) {
        if (level == null) return null;
        BlockPos deck = ride == Ride.HELICOPTER || level.dimensionType().hasCeiling() ? Calls.landing(call.id()) : null;
        if (level.dimensionType().hasCeiling()) return deck == null ? null : spots(level, deck).stream().findFirst().orElse(null);
        return deck != null && surface(level, deck.getX(), deck.getZ()) != null ? deck : stop(level, call, from);
    }

    /**
     * The place to get out: just outside the zone, on the hospital's side if possible, on solid ground at the surface.
     * If it's all water out there (an ocean monument) it stops on the water. Null if there is nothing but lava or other bases.
     */
    private static BlockPos stop(ServerLevel level, Calls.MapCall call, BlockPos from) {
        BlockPos zone = call.zone();
        double home = Math.atan2(from.getZ() - zone.getZ(), from.getX() - zone.getX());
        List<BlockPos> sea = new ArrayList<>();
        for (int out : STOPS) for (int i = 0; i < 16; i++) {
            double angle = home + (i % 2 == 0 ? i / 2 : -(i + 1) / 2) * Math.PI / 8;
            int r = call.radius() + out;
            BlockPos at = new BlockPos(zone.getX() + (int) Math.round(Math.cos(angle) * r), 0, zone.getZ() + (int) Math.round(Math.sin(angle) * r));
            if (isSea(level, at)) {
                sea.add(at);
                continue;
            }
            BlockPos stop = surface(level, at.getX(), at.getZ());
            if (stop != null && level.getFluidState(stop.below()).isEmpty()) return stop;
            if (stop != null) sea.add(at);   // a lake
        }
        for (BlockPos at : sea) {
            BlockPos stop = surface(level, at.getX(), at.getZ());
            if (stop != null) return stop;
        }
        return null;
    }

    /** What the world generator would make here, so a search over open sea doesn't freeze the server generating it all. */
    private static boolean isSea(ServerLevel level, BlockPos at) {
        var source = level.getChunkSource();
        return source.getGenerator().getFirstFreeHeight(at.getX(), at.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState()) < level.getSeaLevel();
    }

    /** Places next to each other for the whole team, the stop itself first. */
    private static List<BlockPos> spots(ServerLevel level, BlockPos stop) {
        List<BlockPos> out = new ArrayList<>();
        if (level.dimensionType().hasCeiling()) {
            for (int dx = -4; dx <= 4; dx += 2) for (int dz = -4; dz <= 4; dz += 2) for (int dy : new int[]{0, 1, -1, 2, -2}) {
                BlockPos at = stop.offset(dx, dy, dz);
                level.getChunk(at);
                if (Claims.ownerAt(level, at) != null || !level.getFluidState(at.below()).isEmpty() || !safe(level, at)) continue;
                out.add(at);
                break;
            }
            out.sort(Comparator.comparingDouble(stop::distSqr));
            return out;
        }
        out.add(stop);
        boolean wet = !level.getFluidState(stop.below()).isEmpty();
        for (int dx = -4; dx <= 4; dx += 2) for (int dz = -4; dz <= 4; dz += 2) {   // two apart: elbow room
            BlockPos at = dx == 0 && dz == 0 ? null : surface(level, stop.getX() + dx, stop.getZ() + dz);
            if (at != null && Math.abs(at.getY() - stop.getY()) <= 2 && level.getFluidState(at.below()).isEmpty() != wet) out.add(at);
        }
        out.sort(Comparator.comparingDouble(stop::distSqr));
        return out;
    }

    /** The surface at x, z if you can safely stand (or swim) there, or null. */
    private static BlockPos surface(ServerLevel level, int x, int z) {
        if (!level.getWorldBorder().isWithinBounds(new BlockPos(x, 0, z)) || Claims.ownerAt(level, new BlockPos(x, 0, z)) != null) return null;
        level.getChunk(x >> 4, z >> 4);   // load or generate the chunk so the heightmap is real
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        return safe(level, at) ? at : null;
    }

    /** You can stand (or swim) here. */
    private static boolean safe(ServerLevel level, BlockPos at) {
        BlockPos below = at.below();
        BlockState floor = level.getBlockState(below);
        if (at.getY() <= level.getMinY() + 1 || !free(level, at) || !free(level, at.above())) return false;
        if (!floor.getFluidState().isEmpty()) return floor.getFluidState().is(FluidTags.WATER);
        boolean hot = floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE) || floor.is(Blocks.CACTUS);
        return !hot && floor.isFaceSturdy(level, below, Direction.UP);
    }

    static boolean free(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.getFluidState().isEmpty() && s.getCollisionShape(level, pos).isEmpty()
                && !s.is(Blocks.POWDER_SNOW) && !s.is(Blocks.FIRE) && !s.is(Blocks.SOUL_FIRE) && !s.is(Blocks.SWEET_BERRY_BUSH) && !s.is(Blocks.WITHER_ROSE);
    }
}
